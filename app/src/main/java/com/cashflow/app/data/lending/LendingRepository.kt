package com.cashflow.app.data.lending

import com.cashflow.app.core.money.Paise
import com.cashflow.app.core.network.ConnectivityMonitor
import com.cashflow.app.core.result.AppResult
import com.cashflow.app.core.result.cloudWrite
import com.cashflow.app.data.remote.FirestoreProvider
import com.cashflow.app.data.workplace.WorkplacePaths.LENDINGS
import com.cashflow.app.data.workplace.WorkplacePaths.REPAYMENTS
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
 * Lent money and its repayments, for one workplace.
 *
 * Each repayment write is a batch that also moves the lending's `repaidPaise` by exactly the same
 * amount, and the security rules check that the two agree. So the repaid total can never drift
 * from the repayments, and it can never exceed the amount lent.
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

    private fun lendings(uid: String, wpId: String) =
        firestore.db.collection("users").document(uid).collection(WORKPLACES).document(wpId).collection(LENDINGS)

    private fun repayments(uid: String, wpId: String, lendingId: String) =
        lendings(uid, wpId).document(lendingId).collection(REPAYMENTS)

    fun observeLendings(uid: String, wpId: String): Flow<List<Lending>> = callbackFlow {
        val reg = lendings(uid, wpId).addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            trySend(snap?.documents.orEmpty().mapNotNull { it.toLending() })
        }
        awaitClose { reg.remove() }
    }

    fun observeRepayments(uid: String, wpId: String, lendingId: String): Flow<List<Repayment>> = callbackFlow {
        val reg = repayments(uid, wpId, lendingId).addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            trySend(
                snap?.documents.orEmpty().mapNotNull { it.toRepayment() }
                    .sortedWith(compareByDescending<Repayment> { it.paidAtMillis }.thenByDescending { it.createdAtMillis }),
            )
        }
        awaitClose { reg.remove() }
    }

    /** Creates (with nothing repaid yet) or edits a lending. Editing never touches the repaid total. */
    suspend fun saveLending(uid: String, wpId: String, l: Lending, isNew: Boolean): AppResult<Unit> = cloudWrite(online) {
        val ref = lendings(uid, wpId).document(l.id)
        val data = mutableMapOf<String, Any?>(
            "person" to l.person.trim(),
            "description" to l.description.trim(),
            "amountPaise" to l.amount.value,
            "lentAt" to Timestamp(Date(l.lentAtMillis)),
            "notes" to l.notes.trim(),
            "dueAt" to l.dueAtMillis?.let { Timestamp(Date(it)) },
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (isNew) {
            data["repaidPaise"] = 0L
            data["createdAt"] = FieldValue.serverTimestamp()
            ref.set(data).await()
        } else {
            ref.update(data).await()
        }
        Unit
    }

    /** Deletes a lending and all its repayments in one atomic batch. Returns the repayments, for Undo. */
    suspend fun deleteLending(uid: String, wpId: String, id: String): AppResult<List<Repayment>> = cloudWrite(online) {
        val pays = repayments(uid, wpId, id).get().await()
        val batch = firestore.db.batch()
        pays.documents.forEach { batch.delete(it.reference) }
        batch.delete(lendings(uid, wpId).document(id))
        batch.commit().await()
        pays.documents.mapNotNull { it.toRepayment() }
    }

    /** Puts back a deleted lending exactly as it was, repayments included. */
    suspend fun restoreLending(uid: String, wpId: String, l: Lending, pays: List<Repayment>): AppResult<Unit> = cloudWrite(online) {
        val ref = lendings(uid, wpId).document(l.id)
        val batch = firestore.db.batch()
        batch.set(
            ref,
            mapOf(
                "person" to l.person, "description" to l.description, "amountPaise" to l.amount.value,
                "repaidPaise" to pays.fold(0L) { acc, p -> Math.addExact(acc, p.amount.value) },
                "lentAt" to Timestamp(Date(l.lentAtMillis)), "notes" to l.notes,
                "dueAt" to l.dueAtMillis?.let { Timestamp(Date(it)) },
                "createdAt" to Timestamp(Date(l.createdAtMillis.takeIf { it > 0 } ?: System.currentTimeMillis())),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        pays.forEach { p -> batch.set(ref.collection(REPAYMENTS).document(p.id), repaymentData(p, isNew = true)) }
        batch.commit().await()
        Unit
    }

    /**
     * Records or edits a repayment. [previous] is the amount it had before an edit (null when new);
     * the lending's repaid total moves by the difference in the same batch.
     */
    suspend fun saveRepayment(uid: String, wpId: String, lendingId: String, p: Repayment, previous: Paise?): AppResult<Unit> = cloudWrite(online) {
        val lending = lendings(uid, wpId).document(lendingId)
        val delta = p.amount.value - (previous?.value ?: 0L)
        val batch = firestore.db.batch()
        val ref = lending.collection(REPAYMENTS).document(p.id)
        if (previous == null) batch.set(ref, repaymentData(p, isNew = true)) else batch.update(ref, repaymentData(p, isNew = false))
        batch.update(lending, mapOf("repaidPaise" to FieldValue.increment(delta), "updatedAt" to FieldValue.serverTimestamp()))
        batch.commit().await()
        Unit
    }

    suspend fun deleteRepayment(uid: String, wpId: String, lendingId: String, p: Repayment): AppResult<Unit> = cloudWrite(online) {
        val lending = lendings(uid, wpId).document(lendingId)
        val batch = firestore.db.batch()
        batch.delete(lending.collection(REPAYMENTS).document(p.id))
        batch.update(lending, mapOf("repaidPaise" to FieldValue.increment(-p.amount.value), "updatedAt" to FieldValue.serverTimestamp()))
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

    private fun DocumentSnapshot.toLending(): Lending? {
        val person = getString("person") ?: return null
        val amount = getLong("amountPaise") ?: return null
        return Lending(
            id = id,
            person = person,
            description = getString("description").orEmpty(),
            amount = Paise(amount),
            repaid = Paise(getLong("repaidPaise") ?: 0L),
            lentAtMillis = getTimestamp("lentAt")?.toDate()?.time ?: 0L,
            notes = getString("notes").orEmpty(),
            dueAtMillis = getTimestamp("dueAt")?.toDate()?.time,
            createdAtMillis = getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis(),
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
