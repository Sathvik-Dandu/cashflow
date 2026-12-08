package com.cashflow.app.data.user

import com.cashflow.app.core.network.ConnectivityMonitor
import com.cashflow.app.core.result.AppResult
import com.cashflow.app.core.result.cloudWrite
import com.cashflow.app.data.remote.FirestoreProvider
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/** users/{uid} — the signed-in person's profile document. */
@Singleton
class UserProfileRepository @Inject constructor(
    private val firestore: FirestoreProvider,
    private val connectivity: ConnectivityMonitor,
) {
    private fun doc(uid: String) = firestore.db.collection("users").document(uid)

    /**
     * Creates the profile if it doesn't exist yet, or refreshes name/email if it does.
     * Merge keeps fields like selectedWorkplaceId intact.
     */
    suspend fun upsert(uid: String, name: String, email: String): AppResult<Unit> =
        cloudWrite({ connectivity.currentlyOnline() }) {
            val ref = doc(uid)
            val existing = ref.get().await()
            val data = mutableMapOf<String, Any>(
                "name" to name.trim(),
                "email" to email.trim(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!existing.exists()) data["createdAt"] = FieldValue.serverTimestamp()
            ref.set(data, SetOptions.merge()).await()
            Unit
        }

    fun observe(uid: String): Flow<UserProfile?> = callbackFlow {
        val reg = doc(uid).addSnapshotListener { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            trySend(snap?.toProfile())
        }
        awaitClose { reg.remove() }
    }

    private fun DocumentSnapshot.toProfile(): UserProfile? = if (!exists()) null else UserProfile(
        uid = id,
        name = getString("name").orEmpty(),
        email = getString("email").orEmpty(),
        selectedWorkplaceId = getString("selectedWorkplaceId"),
        workplacesInitialized = getBoolean("workplacesInitialized") == true,
    )
}
