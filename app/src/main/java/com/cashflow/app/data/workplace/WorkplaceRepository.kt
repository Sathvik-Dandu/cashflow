package com.cashflow.app.data.workplace

import com.cashflow.app.core.money.Paise
import com.cashflow.app.core.network.ConnectivityMonitor
import com.cashflow.app.core.result.AppResult
import com.cashflow.app.core.result.cloudWrite
import com.cashflow.app.data.remote.FirestoreProvider
import com.cashflow.app.data.workplace.WorkplacePaths.CHILDREN
import com.cashflow.app.data.workplace.WorkplacePaths.LENDINGS
import com.cashflow.app.data.workplace.WorkplacePaths.REIMBURSEMENTS
import com.cashflow.app.data.workplace.WorkplacePaths.TRANSACTIONS
import com.cashflow.app.data.workplace.WorkplacePaths.WORKPLACES
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkplaceRepository @Inject constructor(
    private val firestore: FirestoreProvider,
    private val connectivity: ConnectivityMonitor,
    private val appScope: CoroutineScope,
) {
    private val online = { connectivity.currentlyOnline() }
    private val initLock = Mutex()
    private val resuming = mutableSetOf<String>()

    private fun user(uid: String) = firestore.db.collection("users").document(uid)
    private fun workplaces(uid: String) = user(uid).collection(WORKPLACES)

    /** Live list of workplaces, oldest first. Ones being deleted are hidden and their deletion is resumed. */
    fun observe(uid: String): Flow<List<Workplace>> = callbackFlow {
        val reg = workplaces(uid).addSnapshotListener { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            val docs = snap?.documents.orEmpty()
            docs.filter { it.getBoolean("deleting") == true }.forEach { resumeDeletion(uid, it.id) }
            trySend(docs.filter { it.getBoolean("deleting") != true }.mapNotNull { it.toWorkplace() }.sortedBy { it.createdAtMillis })
        }
        awaitClose { reg.remove() }
    }

    /**
     * Creates the "Personal" workplace once per account, the first time the account is used.
     * Runs in a transaction with a flag on the profile, so it never runs twice (even on two
     * phones at once) and a deleted "Personal" is never recreated.
     */
    suspend fun ensureInitialized(uid: String): AppResult<Unit> = initLock.withLock {
        cloudWrite(online) {
            val db = firestore.db
            db.runTransaction { tx ->
                val profileRef = user(uid)
                val profile = tx.get(profileRef)
                if (profile.getBoolean("workplacesInitialized") == true) return@runTransaction
                val wpRef = workplaces(uid).document(WorkplacePaths.DEFAULT_ID)
                if (!tx.get(wpRef).exists()) {
                    tx.set(wpRef, newWorkplaceData(WorkplacePaths.DEFAULT_NAME, Paise.ZERO))
                }
                val update = mutableMapOf<String, Any>("workplacesInitialized" to true)
                if (profile.getString("selectedWorkplaceId") == null) update["selectedWorkplaceId"] = WorkplacePaths.DEFAULT_ID
                tx.set(profileRef, update, SetOptions.merge())
            }.await()
            Unit
        }
    }

    /**
     * Creates a workplace. The ID is chosen here, before the write, so a retry after a timeout
     * overwrites the same document instead of creating a duplicate.
     */
    suspend fun create(uid: String, name: String, openingBalance: Paise, id: String = UUID.randomUUID().toString()): AppResult<String> =
        cloudWrite(online) {
            workplaces(uid).document(id).set(newWorkplaceData(name, openingBalance)).await()
            id
        }

    /** Renames a workplace. Its opening balance is fixed at creation and never sent again. */
    suspend fun rename(uid: String, id: String, name: String): AppResult<Unit> =
        cloudWrite(online) {
            workplaces(uid).document(id).update(
                mapOf(
                    "name" to name.trim(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Unit
        }

    /** Remembers which workplace is open, per account, in the cloud profile. Applied locally at once. */
    fun select(uid: String, id: String) {
        user(uid).set(mapOf("selectedWorkplaceId" to id), SetOptions.merge())
    }

    /** Counts what would be lost, read from the server so the numbers are current. */
    suspend fun contents(uid: String, id: String): AppResult<WorkplaceContents> = cloudWrite(online) {
        val wp = workplaces(uid).document(id)
        coroutineScope {
            fun count(name: String) = async { wp.collection(name).count().get(AggregateSource.SERVER).await().count }
            val (t, l, r) = listOf(count(TRANSACTIONS), count(LENDINGS), count(REIMBURSEMENTS)).awaitAll()
            WorkplaceContents(t, l, r)
        }
    }

    /**
     * Deletes a workplace and everything inside it, without leaving orphans:
     * 1. mark it `deleting` (it disappears from the app, and the mark survives a crash);
     * 2. delete every child record, nested collections first, in batches;
     * 3. delete the workplace document.
     * If the app dies between steps, the next launch sees the mark and finishes the job.
     */
    suspend fun delete(uid: String, id: String): AppResult<Unit> {
        val marked = cloudWrite(online) {
            workplaces(uid).document(id).update("deleting", true, "updatedAt", FieldValue.serverTimestamp()).await()
            Unit
        }
        if (marked is AppResult.Err) return marked
        return cloudWrite(online, timeoutMs = 120_000) { purge(uid, id) }
    }

    private fun resumeDeletion(uid: String, id: String) {
        synchronized(resuming) { if (!resuming.add(id)) return }
        appScope.launch {
            try {
                if (connectivity.currentlyOnline()) runCatching { purge(uid, id) }
            } finally {
                synchronized(resuming) { resuming.remove(id) }
            }
        }
    }

    private suspend fun purge(uid: String, id: String) {
        val wp = workplaces(uid).document(id)
        // Collections are independent, so clear them side by side; the workplace document goes last.
        coroutineScope { CHILDREN.map { (child, nested) -> async { deleteCollection(wp.collection(child), nested) } }.awaitAll() }
        wp.delete().await()
    }

    private suspend fun deleteCollection(ref: CollectionReference, nested: List<String>) {
        while (true) {
            val page = ref.limit(BATCH).get().await()
            if (page.isEmpty) return
            for (doc in page.documents) for (sub in nested) deleteCollection(doc.reference.collection(sub), emptyList())
            val batch = firestore.db.batch()
            page.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
    }

    private fun newWorkplaceData(name: String, opening: Paise) = mapOf(
        "name" to name.trim(),
        "openingBalancePaise" to opening.value,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
        "deleting" to false,
    )

    private fun DocumentSnapshot.toWorkplace(): Workplace? {
        val name = getString("name") ?: return null
        return Workplace(
            id = id,
            name = name,
            openingBalance = Paise(getLong("openingBalancePaise") ?: 0L),
            // Pending server timestamps read as null locally; keep new items at the end.
            createdAtMillis = getTimestamp("createdAt")?.toDate()?.time ?: Long.MAX_VALUE,
        )
    }

    private companion object { const val BATCH = 400L }
}
