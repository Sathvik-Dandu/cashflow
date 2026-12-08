package com.cashflow.app.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hands out the current Firestore instance. On logout the local cache is wiped, which needs
 * terminate() + clearPersistence(); after that a fresh instance is created, so callers must
 * always go through [db] rather than holding on to an instance.
 */
@Singleton
class FirestoreProvider @Inject constructor() {

    @Volatile private var instance: FirebaseFirestore? = null

    val db: FirebaseFirestore
        get() = instance ?: synchronized(this) {
            instance ?: FirebaseFirestore.getInstance().also { configure(it); instance = it }
        }

    private fun configure(fs: FirebaseFirestore) {
        // The local cache makes screens fast and readable offline; the cloud stays the source of truth.
        fs.firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
            .build()
    }

    /** Removes every cached document from this device. Cloud data is untouched. */
    suspend fun clearLocalCache() {
        val current = synchronized(this) { val c = instance ?: FirebaseFirestore.getInstance(); instance = null; c }
        current.terminate().await()
        current.clearPersistence().await()
    }
}
