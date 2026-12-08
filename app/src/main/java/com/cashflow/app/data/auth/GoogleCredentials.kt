package com.cashflow.app.data.auth

import android.annotation.SuppressLint
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

sealed interface GoogleToken {
    data class Ok(val idToken: String) : GoogleToken
    /** The person closed the Google sheet. Not an error; show nothing. */
    data object Cancelled : GoogleToken
    data class Failed(val message: String) : GoogleToken
}

/**
 * Gets a Google ID token through Android's Credential Manager (the system account sheet).
 * The web client ID comes from google-services.json, which the Google Services plugin turns
 * into the `default_web_client_id` string. It is looked up at runtime so the app still builds
 * before Google sign-in is configured.
 */
@Singleton
class GoogleCredentials @Inject constructor(@ApplicationContext private val appContext: Context) {

    @SuppressLint("DiscouragedApi")
    private fun webClientId(): String? {
        val id = appContext.resources.getIdentifier("default_web_client_id", "string", appContext.packageName)
        return if (id == 0) null else appContext.getString(id).takeIf { it.isNotBlank() }
    }

    val isConfigured: Boolean get() = webClientId() != null

    /** [activityContext] must be an Activity: the account sheet is shown on top of it. */
    suspend fun requestIdToken(activityContext: Context): GoogleToken {
        val clientId = webClientId()
            ?: return GoogleToken.Failed("Google sign-in isn't set up for this build yet. Use email for now.")
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
            .build()
        return try {
            val credential = CredentialManager.create(activityContext).getCredential(activityContext, request).credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                GoogleToken.Ok(GoogleIdTokenCredential.createFrom(credential.data).idToken)
            } else {
                GoogleToken.Failed("Google returned an unexpected sign-in type. Try again.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            GoogleToken.Cancelled
        } catch (e: NoCredentialException) {
            GoogleToken.Failed("No Google account is available on this phone. Add one in Settings, or use email.")
        } catch (e: GoogleIdTokenParsingException) {
            GoogleToken.Failed("Couldn't read the Google sign-in response. Try again.")
        } catch (e: GetCredentialException) {
            GoogleToken.Failed("Google sign-in failed. Check your connection and try again.")
        }
    }

    /** Forget the chosen Google account so the next sign-in shows the account picker again. */
    suspend fun clear() {
        runCatching { CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest()) }
    }
}
