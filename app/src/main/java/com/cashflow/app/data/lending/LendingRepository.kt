package com.cashflow.app.data.lending

import com.cashflow.app.core.money.Paise
import com.cashflow.app.core.network.ConnectivityMonitor
import com.cashflow.app.core.result.AppResult
import com.cashflow.app.core.result.cloudWrite
import com.cashflow.app.data.ledger.TxSource
import com.cashflow.app.data.ledger.TxType
import com.cashflow.app.data.remote.FirestoreProvider
import com.cashflow.app.data.workplace.WorkplacePaths.TRANSACTIONS
import com.cashflow.app.data.workplace.WorkplacePaths.WORKPLACES
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lent money and paid-on-behalf records with their payments back, for one workplace. Every call
 * takes the [OwedKind] it works on.
 *
 * Each payment write is a batch that also moves the record's running total (`repaidPaise` or
 * `reimbursedPaise`) by exactly the same amount, and the security rules check that the two agree.
 * So the total can never drift from the payments, and it can never exceed the original amount.
 *
 * Like the ledger, writes show up instantly from the on-phone cache (marked pending) and the
 * suspend functions return only once the cloud has confirmed.
 */
@Singleton
class LendingRepository @Inject constructor(
    private val firestore: FirestoreProvider,
    private val connectivity: ConnectivityMonitor,
) {
    private val online = { connectivity.currentlyOnline() }

    private fun records(k: OwedKind, uid: String, wpId: String) =
        firestore.db.collection("users").document(uid).collection(WORKPLACES).document(wpId).collection(k.collection)

    private fun transactions(uid: String, wpId: String) =
        firestore.db.collection("users").document(uid).collection(WORKPLACES).document(wpId).collection(TRANSACTIONS)

    private fun payments(k: OwedKind, uid: String, wpId: String, recordId: String) =
        records(k, uid, wpId).document(recordId).collection(k.payments)

    fun observeLendings(k: OwedKind, uid: String, wpId: String): Flow<List<Lending>> = callbackFlow {
        val reg = records(k, uid, wpId).addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            trySend(snap?.documents.orEmpty().mapNotNull { it.toLending(k) })
        }
        awaitClose { reg.remove() }
    }

    fun observeRepayments(k: OwedKind, uid: String, wpId: String, lendingId: String): Flow<List<Repayment>> = callbackFlow {
        val reg = payments(k, uid, wpId, lendingId).addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            trySend(
                snap?.documents.orEmpty().mapNotNull { it.toRepayment() }
                    .sortedWith(compareByDescending<Repayment> { it.paidAtMillis }.thenByDescending { it.createdAtMillis }),
            )
        }
        awaitClose { reg.remove() }
    }

    /** Creates (with nothing paid back yet) or edits a record. Editing never touches the running total. */
    suspend fun saveLending(k: OwedKind, uid: String, wpId: String, l: Lending, isNew: Boolean): AppResult<Unit> = cloudWrite(online) {
        val ref = records(k, uid, wpId).document(l.id)
        val data = mutableMapOf<String, Any?>(
            "person" to l.person.trim(),
            "description" to l.description.trim(),
            "amountPaise" to l.amount.value,
            k.dateField to Timestamp(Date(l.lentAtMillis)),
            "notes" to l.notes.trim(),
            "dueAt" to l.dueAtMillis?.let { Timestamp(Date(it)) },
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (isNew) {
            data[k.backField] = 0L
            data["createdAt"] = FieldValue.serverTimestamp()
            ref.set(data).await()
        } else {
            ref.update(data).await()
        }
        Unit
    }

    /** What a delete removed, so Undo can put all of it back. */
    class Deleted(val payments: List<Repayment>, internal val expense: Map<String, Any>?)

    /**
     * Deletes a record and all its payments in one atomic batch. A record whose remainder was moved
     * to expenses takes that expense with it: the money it described never happened.
     */
    suspend fun deleteLending(k: OwedKind, uid: String, wpId: String, l: Lending): AppResult<Deleted> = cloudWrite(online) {
        val pays = payments(k, uid, wpId, l.id).get().await()
        val expenseRef = l.linkedExpenseId?.let { transactions(uid, wpId).document(it) }
        val expense = expenseRef?.get()?.await()?.data
        val batch = firestore.db.batch()
        pays.documents.forEach { batch.delete(it.reference) }
        expenseRef?.let { batch.delete(it) }
        batch.delete(records(k, uid, wpId).document(l.id))
        batch.commit().await()
        Deleted(pays.documents.mapNotNull { it.toRepayment() }, expense)
    }

    /** Puts back a deleted record exactly as it was, payments and moved expense included. */
    suspend fun restoreLending(k: OwedKind, uid: String, wpId: String, l: Lending, deleted: Deleted): AppResult<Unit> = cloudWrite(online) {
        val pays = deleted.payments
        val ref = records(k, uid, wpId).document(l.id)
        val batch = firestore.db.batch()
        val restoreExpense = l.linkedExpenseId != null && deleted.expense != null
        batch.set(
            ref,
            buildMap {
                if (restoreExpense) {
                    put("convertedPaise", l.converted.value)
                    put("linkedExpenseId", l.linkedExpenseId)
                }
            } + mapOf(
                "person" to l.person, "description" to l.description, "amountPaise" to l.amount.value,
                k.backField to pays.fold(0L) { acc, p -> Math.addExact(acc, p.amount.value) },
                k.dateField to Timestamp(Date(l.lentAtMillis)), "notes" to l.notes,
                "dueAt" to l.dueAtMillis?.let { Timestamp(Date(it)) },
                "createdAt" to Timestamp(Date(l.createdAtMillis.takeIf { it > 0 } ?: System.currentTimeMillis())),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        if (restoreExpense) {
            batch.set(transactions(uid, wpId).document(l.linkedExpenseId!!), deleted.expense!! + ("updatedAt" to FieldValue.serverTimestamp()))
        }
        pays.forEach { p -> batch.set(ref.collection(k.payments).document(p.id), repaymentData(p, isNew = true)) }
        batch.commit().await()
        Unit
    }

    /**
     * Records or edits a payment back. [previous] is the amount it had before an edit (null when
     * new); the record's running total moves by the difference in the same batch.
     */
    suspend fun saveRepayment(k: OwedKind, uid: String, wpId: String, lendingId: String, p: Repayment, previous: Paise?): AppResult<Unit> = cloudWrite(online) {
        val lending = records(k, uid, wpId).document(lendingId)
        val delta = p.amount.value - (previous?.value ?: 0L)
        val batch = firestore.db.batch()
        val ref = lending.collection(k.payments).document(p.id)
        if (previous == null) batch.set(ref, repaymentData(p, isNew = true)) else batch.update(ref, repaymentData(p, isNew = false))
        batch.update(lending, mapOf(k.backField to FieldValue.increment(delta), "updatedAt" to FieldValue.serverTimestamp()))
        batch.commit().await()
        Unit
    }

    suspend fun deleteRepayment(k: OwedKind, uid: String, wpId: String, lendingId: String, p: Repayment): AppResult<Unit> = cloudWrite(online) {
        val lending = records(k, uid, wpId).document(lendingId)
        val batch = firestore.db.batch()
        batch.delete(lending.collection(k.payments).document(p.id))
        batch.update(lending, mapOf(k.backField to FieldValue.increment(-p.amount.value), "updatedAt" to FieldValue.serverTimestamp()))
        batch.commit().await()
        Unit
    }

    /**
     * Transfer to Expense: moves what's still owed on a paid-on-behalf record into an expense, in one
     * atomic batch. The expense ID is derived from the record, so a retry writes the same document
     * instead of a second expense. The security rules accept the two writes only together.
     */
    suspend fun convertToExpense(
        uid: String, wpId: String, l: Lending, description: String, categoryId: String?, occurredAtMillis: Long,
    ): AppResult<String> = cloudWrite(online) {
        val amount = l.outstanding
        require(amount.isPositive) { "Nothing left to move" }
        val expenseId = conversionExpenseId(l.id)
        val batch = firestore.db.batch()
        batch.set(
            transactions(uid, wpId).document(expenseId),
            mapOf(
                "type" to TxType.EXPENSE.wire,
                "amountPaise" to amount.value,
                "description" to description.trim(),
                "categoryId" to categoryId,
                "occurredAt" to Timestamp(Date(occurredAtMillis)),
                "source" to TxSource.TRANSFER,
                "linkedRecordId" to l.id,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.update(
            records(OwedKind.ON_BEHALF, uid, wpId).document(l.id),
            mapOf("convertedPaise" to amount.value, "linkedExpenseId" to expenseId, "updatedAt" to FieldValue.serverTimestamp()),
        )
        batch.commit().await()
        expenseId
    }

    /** Reverses a move: the expense goes and the amount is owed again, in one atomic batch. */
    suspend fun undoConversion(uid: String, wpId: String, l: Lending): AppResult<Unit> = cloudWrite(online) {
        val expenseId = l.linkedExpenseId ?: return@cloudWrite Unit
        val batch = firestore.db.batch()
        batch.delete(transactions(uid, wpId).document(expenseId))
        batch.update(
            records(OwedKind.ON_BEHALF, uid, wpId).document(l.id),
            mapOf("convertedPaise" to 0L, "linkedExpenseId" to null, "updatedAt" to FieldValue.serverTimestamp()),
        )
        batch.commit().await()
        Unit
    }

    private fun repaymentData(p: Repayment, isNew: Boolean): Map<String, Any> = buildMap {
        put("amountPaise", p.amount.value)
        put("paidAt", Timestamp(Date(p.paidAtMillis)))
        put("note", p.note.trim())
        put("updatedAt", FieldValue.serverTimestamp())
        if (isNew) put("createdAt", if (p.createdAtMillis > 0) Timestamp(Date(p.createdAtMillis)) else FieldValue.serverTimestamp())
    }

    private fun DocumentSnapshot.toLending(k: OwedKind): Lending? {
        val person = getString("person") ?: return null
        val amount = getLong("amountPaise") ?: return null
        return Lending(
            id = id,
            person = person,
            description = getString("description").orEmpty(),
            amount = Paise(amount),
            repaid = Paise(getLong(k.backField) ?: 0L),
            lentAtMillis = getTimestamp(k.dateField)?.toDate()?.time ?: 0L,
            notes = getString("notes").orEmpty(),
            dueAtMillis = getTimestamp("dueAt")?.toDate()?.time,
            createdAtMillis = getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis(),
            converted = Paise(getLong("convertedPaise") ?: 0L),
            linkedExpenseId = getString("linkedExpenseId"),
            pending = metadata.hasPendingWrites(),
        )
    }

    private fun DocumentSnapshot.toRepayment(): Repayment? {
        val amount = getLong("amountPaise") ?: return null
        return Repayment(
            id = id,
            amount = Paise(amount),
            paidAtMillis = getTimestamp("paidAt")?.toDate()?.time ?: 0L,
            note = getString("note").orEmpty(),
            createdAtMillis = getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis(),
            pending = metadata.hasPendingWrites(),
        )
    }
}

/** The expense a paid-on-behalf record turns into. Fixed per record, so moving it twice is impossible. */
fun conversionExpenseId(recordId: String) = "conv-$recordId"
