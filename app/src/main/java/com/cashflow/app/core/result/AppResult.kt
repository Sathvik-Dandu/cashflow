package com.cashflow.app.core.result

/**
 * Every repository call returns one of these. A write is only [Ok] after the cloud
 * confirmed it — the UI never shows success for a failed database operation.
 */
sealed interface AppResult<out T> {
    data class Ok<T>(val value: T) : AppResult<T>
    data class Err(val error: AppError) : AppResult<Nothing>
}

sealed interface AppError {
    /** The phone has no usable internet connection. */
    data object NoInternet : AppError
    /** We have internet but the server could not be reached / timed out / is unavailable. */
    data object ServerUnavailable : AppError
    data object NotSignedIn : AppError
    data object PermissionDenied : AppError
    data object NotFound : AppError
    /** The record changed underneath us or the operation was already applied. */
    data object Conflict : AppError
    data class Validation(val message: String) : AppError
    data class Unknown(val cause: Throwable?) : AppError
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Ok -> AppResult.Ok(transform(value))
    is AppResult.Err -> this
}

inline fun <T> AppResult<T>.onOk(block: (T) -> Unit): AppResult<T> = also { if (it is AppResult.Ok) block(it.value) }
inline fun <T> AppResult<T>.onErr(block: (AppError) -> Unit): AppResult<T> = also { if (it is AppResult.Err) block(it.error) }

fun AppError.userMessage(): String = when (this) {
    AppError.NoInternet -> "You're offline. Connect to the internet and try again."
    AppError.ServerUnavailable -> "Couldn't reach the server. Please try again in a moment."
    AppError.NotSignedIn -> "Your session has ended. Please sign in again."
    AppError.PermissionDenied -> "The cloud refused access. Check that the Firestore security rules are published."
    AppError.NotFound -> "This record no longer exists."
    AppError.Conflict -> "This record was changed elsewhere. Refresh and try again."
    is AppError.Validation -> message
    is AppError.Unknown -> "Something went wrong. Please try again."
}
