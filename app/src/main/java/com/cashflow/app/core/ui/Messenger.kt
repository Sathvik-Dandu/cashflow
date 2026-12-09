package com.cashflow.app.core.ui

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

data class UiMessage(
    val text: String,
    val actionLabel: String? = null,
    val isError: Boolean = false,
    val onAction: (() -> Unit)? = null,
)

/**
 * App-wide snackbar queue. Background saves (which outlive the sheet that started them)
 * report their outcome here, so a failure is never silent.
 */
@Singleton
class Messenger @Inject constructor() {
    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<UiMessage> = _messages.asSharedFlow()

    fun show(message: UiMessage) {
        _messages.tryEmit(message)
    }

    fun error(text: String) = show(UiMessage(text, isError = true))
}
