package com.cashflow.app.core.result

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/** Maps any Firebase failure to an [AppError]. Never swallows errors. */
fun Throwable.toAppError(isOnline: Boolean): AppError = when (this) {
    is TimeoutCancellationException -> if (isOnline) AppError.ServerUnavailable else AppError.NoInternet
    is FirebaseFirestoreException -> when (code) {
        Code.UNAVAILABLE, Code.DEADLINE_EXCEEDED ->
            if (isOnline) AppError.ServerUnavailable else AppError.NoInternet
        Code.UNAUTHENTICATED -> AppError.NotSignedIn
        Code.PERMISSION_DENIED -> AppError.PermissionDenied
        Code.NOT_FOUND -> AppError.NotFound
        Code.ALREADY_EXISTS, Code.ABORTED, Code.FAILED_PRECONDITION -> AppError.Conflict
        Code.INVALID_ARGUMENT, Code.OUT_OF_RANGE -> AppError.Validation(message ?: "Invalid data")
        else -> AppError.Unknown(this)
    }
    is FirebaseNetworkException -> if (isOnline) AppError.ServerUnavailable else AppError.NoInternet
    is FirebaseTooManyRequestsException -> AppError.Validation("Too many attempts. Wait a few minutes and try again.")
    is FirebaseAuthUserCollisionException -> AppError.Validation("An account with this email already exists. Sign in instead.")
    is FirebaseAuthWeakPasswordException -> AppError.Validation("Choose a stronger password with at least 8 characters.")
    is FirebaseAuthInvalidCredentialsException ->
        if (errorCode == "ERROR_INVALID_EMAIL") AppError.Validation("Enter a valid email address.")
        else AppError.Validation("Email or password is incorrect.")
    is FirebaseAuthInvalidUserException -> when (errorCode) {
        "ERROR_USER_DISABLED" -> AppError.Validation("This account has been disabled.")
        "ERROR_USER_NOT_FOUND" -> AppError.Validation("Email or password is incorrect.")
        else -> AppError.NotSignedIn
    }
    is FirebaseAuthException -> AppError.Validation(localizedMessage ?: "Sign-in failed. Try again.")
    else -> AppError.Unknown(this)
}

/** Runs a suspending cloud call and converts exceptions into [AppResult.Err]. Rethrows cancellation. */
suspend inline fun <T> cloudCall(isOnline: () -> Boolean, crossinline block: suspend () -> T): AppResult<T> =
    try {
        AppResult.Ok(block())
    } catch (e: TimeoutCancellationException) {
        AppResult.Err(e.toAppError(isOnline()))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        AppResult.Err(e.toAppError(isOnline()))
    }

/**
 * A write that is only reported as successful once the server has confirmed it.
 * Firestore write Tasks complete on server commit; offline they would wait forever, so we
 * refuse up front when offline and give up after [timeoutMs].
 *
 * Note: a timed-out write may still reach the server later from the local queue. Every write in
 * the app therefore uses client-chosen document IDs, so a late or repeated write is harmless.
 */
suspend inline fun <T> cloudWrite(
    crossinline isOnline: () -> Boolean,
    timeoutMs: Long = 15_000,
    crossinline block: suspend () -> T,
): AppResult<T> {
    if (!isOnline()) return AppResult.Err(AppError.NoInternet)
    return cloudCall({ isOnline() }) { withTimeout(timeoutMs) { block() } }
}
