package com.cashflow.app.data.ledger

import com.cashflow.app.core.money.Paise
import com.cashflow.app.core.network.ConnectivityMonitor
import com.cashflow.app.core.result.AppResult
import com.cashflow.app.core.result.cloudWrite
import com.cashflow.app.data.remote.FirestoreProvider
import com.cashflow.app.data.workplace.WorkplacePaths.CATEGORIES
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
 * Income, expenses and categories of one workplace.
 *
 * Writes are optimistic but honest: Firestore applies a write to the on-phone cache the moment
 * it is made (so lists update instantly, marked [Transaction.pending]), and the suspend
 * functions here only return [AppResult.Ok] once the cloud has confirmed it. A write the cloud
 * rejects is rolled back from the cache automatically.
 */
@Singleton
class LedgerRepository @Inject constructor(
    private val firestore: FirestoreProvider,
    private val connectivity: ConnectivityMonitor,
) {
    private val online = { connectivity.currentlyOnline() }

    private fun workplace(uid: String, wpId: String) =
        firestore.db.collection("users").document(uid).collection(WORKPLACES).document(wpId)

    private fun transactions(uid: String, wpId: String) = workplace(uid, wpId).collection(TRANSACTIONS)
    private fun categories(uid: String, wpId: String) = workplace(uid, wpId).collection(CATEGORIES)

    fun observeTransactions(uid: String, wpId: String): Flow<List<Transaction>> = callbackFlow {
        val reg = transactions(uid, wpId).addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            trySend(snap?.documents.orEmpty().mapNotNull { it.toTransaction() })
        }
        awaitClose { reg.remove() }
    }

    fun observeCategories(uid: String, wpId: String): Flow<List<Category>> = callbackFlow {
        val reg = categories(uid, wpId).addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            trySend(snap?.documents.orEmpty().mapNotNull { it.toCategory() }.sortedBy { it.name.lowercase() })
        }
        awaitClose { reg.remove() }
    }

    /**
     * Creates or replaces a transaction under its client-chosen [Transaction.id], so a retry or a
     * double tap writes the same document instead of adding a second one.
     */
    suspend fun saveTransaction(uid: String, wpId: String, tx: Transaction, isNew: Boolean): AppResult<Unit> = cloudWrite(online) {
        val ref = transactions(uid, wpId).document(tx.id)
        val data = mutableMapOf<String, Any?>(
            "type" to tx.type.wire,
            "amountPaise" to tx.amount.value,
            "description" to tx.description.trim(),
            "categoryId" to tx.categoryId,
            "occurredAt" to Timestamp(Date(tx.occurredAtMillis)),
            "source" to tx.source,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (isNew) {
            // Undo of a delete restores the original creation time.
            data["createdAt"] = if (tx.createdAtMillis > 0) Timestamp(Date(tx.createdAtMillis)) else FieldValue.serverTimestamp()
            ref.set(data).await()
        } else {
            ref.update(data).await()
        }
        Unit
    }

    suspend fun deleteTransaction(uid: String, wpId: String, id: String): AppResult<Unit> = cloudWrite(online) {
        transactions(uid, wpId).document(id).delete().await()
        Unit
    }

    suspend fun saveCategory(uid: String, wpId: String, category: Category, isNew: Boolean): AppResult<Unit> = cloudWrite(online) {
        val ref = categories(uid, wpId).document(category.id)
        val data = mutableMapOf<String, Any>(
            "name" to category.name.trim(),
            "type" to category.type.wire,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (isNew) {
            data["createdAt"] = FieldValue.serverTimestamp()
            ref.set(data).await()
        } else {
            ref.update(data).await()
        }
        Unit
    }

    /**
     * Deletes a category. Transactions that used it go back to Uncategorized in the same atomic
     * batches, so no transaction is left pointing at a category that no longer exists.
     */
    suspend fun deleteCategory(uid: String, wpId: String, id: String): AppResult<Unit> = cloudWrite(online, timeoutMs = 60_000) {
        val txs = transactions(uid, wpId)
        while (true) {
            val page = txs.whereEqualTo("categoryId", id).limit(BATCH).get().await()
            if (page.isEmpty) break
            val batch = firestore.db.batch()
            page.documents.forEach { batch.update(it.reference, mapOf("categoryId" to null, "updatedAt" to FieldValue.serverTimestamp())) }
            batch.commit().await()
            if (page.size() < BATCH) break
        }
        categories(uid, wpId).document(id).delete().await()
        Unit
    }

    private fun DocumentSnapshot.toTransaction(): Transaction? {
        val type = TxType.fromWire(getString("type")) ?: return null
        val amount = getLong("amountPaise") ?: return null
        return Transaction(
            id = id,
            type = type,
            amount = Paise(amount),
            description = getString("description").orEmpty(),
            categoryId = getString("categoryId"),
            occurredAtMillis = getTimestamp("occurredAt")?.toDate()?.time ?: 0L,
            // Pending server timestamps read as null: treat as "just now" so new items sort first.
            createdAtMillis = getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis(),
            source = getString("source") ?: TxSource.MANUAL,
            linkedRecordId = getString("linkedRecordId"),
            pending = metadata.hasPendingWrites(),
        )
    }

    private fun DocumentSnapshot.toCategory(): Category? {
        val name = getString("name") ?: return null
        val type = TxType.fromWire(getString("type")) ?: return null
        return Category(id, name, type, pending = metadata.hasPendingWrites())
    }

    private companion object { const val BATCH = 400L }
}
