package com.cashflow.app.data.auth

import com.cashflow.app.core.network.ConnectivityMonitor
import com.cashflow.app.core.result.AppError
import com.cashflow.app.core.result.AppResult
import com.cashflow.app.core.result.cloudCall
import com.cashflow.app.data.remote.FirestoreProvider
import com.cashflow.app.data.user.UserProfileRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ProfileSave {
    data object Idle : ProfileSave
    data object Saving : ProfileSave
    data class Failed(val error: AppError) : ProfileSave
}

sealed interface Session {
    /** Firebase hasn't told us yet; the launch screen stays up. */
    data object Restoring : Session
    data object SignedOut : Session
    data class SignedIn(val uid: String, val email: String, val displayName: String) : Session
}

@Singleton
class SessionRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val profiles: UserProfileRepository,
    private val firestore: FirestoreProvider,
    private val connectivity: ConnectivityMonitor,
    private val google: GoogleCredentials,
    private val appScope: CoroutineScope,
) {
    private val signOutLock = Mutex()

    /** Profile save state, so the home screen can say "Saving…" or show a real failure. */
    private val _profileSave = MutableStateFlow<ProfileSave>(ProfileSave.Idle)
    val profileSave: StateFlow<ProfileSave> = _profileSave.asStateFlow()

    /**
     * Saves the profile on the app scope: signing in/up switches screens immediately, and the
     * write must not be cancelled when the sign-in screen goes away.
     */
    private suspend fun saveProfile(uid: String, name: String, email: String): AppResult<Unit> {
        _profileSave.value = ProfileSave.Saving
        val result = appScope.async { profiles.upsert(uid, name, email) }.await()
        _profileSave.value = when (result) {
            is AppResult.Ok -> ProfileSave.Idle
            is AppResult.Err -> ProfileSave.Failed(result.error)
        }
        return result
    }

    /**
     * Firebase restores the saved session from disk on start-up and refreshes tokens itself.
     * The current user is known synchronously, so an already signed-in person never sees the
     * login screen flash.
     */
    val session: StateFlow<Session> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser.toSession()) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }
        .distinctUntilChanged()
        .stateIn(appScope, SharingStarted.Eagerly, auth.currentUser.toSession())

    init {
        // If the account was deleted or disabled elsewhere, the cached session is stale:
        // check once at start-up and sign out if the server rejects it.
        appScope.launch {
            val user = auth.currentUser ?: return@launch
            if (!connectivity.currentlyOnline()) return@launch
            try {
                user.reload().await()
            } catch (e: FirebaseAuthInvalidUserException) {
                signOut()
            } catch (_: Exception) {
                // Network hiccup: keep the session; Firebase retries token refresh on its own.
            }
        }
    }

    private fun FirebaseUser?.toSession(): Session =
        if (this == null) Session.SignedOut
        else Session.SignedIn(uid, email.orEmpty(), displayName.orEmpty())

    suspend fun signIn(email: String, password: String): AppResult<Unit> {
        if (!connectivity.currentlyOnline()) return AppResult.Err(AppError.NoInternet)
        return cloudCall({ connectivity.currentlyOnline() }) {
            val user = withTimeout(20_000) { auth.signInWithEmailAndPassword(email.trim(), password).await().user }
                ?: error("No user returned")
            // Make sure the profile document exists (e.g. if it failed to save at sign-up).
            appScope.launch {
                saveProfile(user.uid, user.displayName.orEmpty().ifBlank { email.substringBefore('@') }, user.email.orEmpty())
            }
            Unit
        }
    }

    /**
     * Creates the account, stores the name on it, then saves the profile document.
     * The profile write is awaited; if it fails the error is returned, but the account exists
     * and the profile is saved again on the next sign-in.
     */
    suspend fun signUp(name: String, email: String, password: String): AppResult<Unit> {
        if (!connectivity.currentlyOnline()) return AppResult.Err(AppError.NoInternet)
        val created = cloudCall({ connectivity.currentlyOnline() }) {
            val user = withTimeout(20_000) { auth.createUserWithEmailAndPassword(email.trim(), password).await().user }
                ?: error("No user returned")
            user.updateProfile(userProfileChangeRequest { displayName = name.trim() }).await()
            user
        }
        val user = when (created) {
            is AppResult.Err -> return created
            is AppResult.Ok -> created.value
        }
        return saveProfile(user.uid, name, user.email.orEmpty())
    }

    /** Signs in (or creates the account on first use) with a Google ID token. */
    suspend fun signInWithGoogle(idToken: String): AppResult<Unit> {
        if (!connectivity.currentlyOnline()) return AppResult.Err(AppError.NoInternet)
        return cloudCall({ connectivity.currentlyOnline() }) {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val user = withTimeout(20_000) { auth.signInWithCredential(credential).await().user }
                ?: error("No user returned")
            appScope.launch {
                saveProfile(user.uid, user.displayName.orEmpty().ifBlank { user.email.orEmpty().substringBefore('@') }, user.email.orEmpty())
            }
            Unit
        }
    }

    /** Tries the profile save again for the signed-in person (e.g. after the rules were fixed). */
    suspend fun retryProfileSave(): AppResult<Unit> {
        val user = auth.currentUser ?: return AppResult.Err(AppError.NotSignedIn)
        return saveProfile(user.uid, user.displayName.orEmpty().ifBlank { user.email.orEmpty().substringBefore('@') }, user.email.orEmpty())
    }

    suspend fun sendPasswordReset(email: String): AppResult<Unit> {
        if (!connectivity.currentlyOnline()) return AppResult.Err(AppError.NoInternet)
        return cloudCall({ connectivity.currentlyOnline() }) {
            withTimeout(20_000) { auth.sendPasswordResetEmail(email.trim()).await() }
            Unit
        }
    }

    /**
     * Ends the session on this device and wipes this account's cached data.
     * Nothing in the cloud is deleted.
     */
    suspend fun signOut() = signOutLock.withLock {
        auth.signOut()
        google.clear()
        _profileSave.value = ProfileSave.Idle
        runCatching { firestore.clearLocalCache() }
    }
}
