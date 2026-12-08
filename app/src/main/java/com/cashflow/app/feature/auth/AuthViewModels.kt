package com.cashflow.app.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cashflow.app.core.result.AppResult
import com.cashflow.app.core.result.userMessage
import com.cashflow.app.core.validation.Validators
import com.cashflow.app.data.auth.SessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SignInState(
    val email: String = "",
    val password: String = "",
    val emailError: String? = null,
    val passwordError: String? = null,
    val message: String? = null,
    val busy: Boolean = false,
)

@HiltViewModel
class SignInViewModel @Inject constructor(private val session: SessionRepository) : ViewModel() {
    private val _state = MutableStateFlow(SignInState())
    val state: StateFlow<SignInState> = _state.asStateFlow()

    fun onEmail(v: String) = _state.update { it.copy(email = v, emailError = null, message = null) }
    fun onPassword(v: String) = _state.update { it.copy(password = v, passwordError = null, message = null) }

    fun submit() {
        val s = _state.value
        if (s.busy) return // repeated taps do nothing
        val emailError = Validators.email(s.email)
        val passwordError = Validators.existingPassword(s.password)
        if (emailError != null || passwordError != null) {
            _state.update { it.copy(emailError = emailError, passwordError = passwordError) }
            return
        }
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            val result = session.signIn(s.email, s.password)
            // On success the session changes and the app moves on by itself.
            _state.update { it.copy(busy = false, message = (result as? AppResult.Err)?.error?.userMessage()) }
        }
    }
}

data class SignUpState(
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val nameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val message: String? = null,
    val busy: Boolean = false,
)

@HiltViewModel
class SignUpViewModel @Inject constructor(private val session: SessionRepository) : ViewModel() {
    private val _state = MutableStateFlow(SignUpState())
    val state: StateFlow<SignUpState> = _state.asStateFlow()

    fun onName(v: String) = _state.update { it.copy(name = v, nameError = null, message = null) }
    fun onEmail(v: String) = _state.update { it.copy(email = v, emailError = null, message = null) }
    fun onPassword(v: String) = _state.update { it.copy(password = v, passwordError = null, message = null) }

    fun submit() {
        val s = _state.value
        if (s.busy) return
        val nameError = Validators.name(s.name)
        val emailError = Validators.email(s.email)
        val passwordError = Validators.newPassword(s.password)
        if (nameError != null || emailError != null || passwordError != null) {
            _state.update { it.copy(nameError = nameError, emailError = emailError, passwordError = passwordError) }
            return
        }
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            val result = session.signUp(s.name, s.email, s.password)
            _state.update { it.copy(busy = false, message = (result as? AppResult.Err)?.error?.userMessage()) }
        }
    }
}

data class ResetState(
    val email: String = "",
    val emailError: String? = null,
    val message: String? = null,
    val sentTo: String? = null,
    val busy: Boolean = false,
)

@HiltViewModel
class ResetPasswordViewModel @Inject constructor(private val session: SessionRepository) : ViewModel() {
    private val _state = MutableStateFlow(ResetState())
    val state: StateFlow<ResetState> = _state.asStateFlow()

    fun prefill(email: String) { if (_state.value.email.isEmpty()) _state.update { it.copy(email = email) } }
    fun onEmail(v: String) = _state.update { it.copy(email = v, emailError = null, message = null) }

    fun submit() {
        val s = _state.value
        if (s.busy) return
        Validators.email(s.email)?.let { err -> _state.update { it.copy(emailError = err) }; return }
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            when (val r = session.sendPasswordReset(s.email)) {
                is AppResult.Ok -> _state.update { it.copy(busy = false, sentTo = s.email.trim()) }
                is AppResult.Err -> _state.update { it.copy(busy = false, message = r.error.userMessage()) }
            }
        }
    }
}

data class GoogleState(val busy: Boolean = false, val message: String? = null)

/** Drives the "Continue with Google" button. Used on both the sign-in and sign-up screens. */
@HiltViewModel
class GoogleSignInViewModel @Inject constructor(
    private val session: SessionRepository,
    private val google: com.cashflow.app.data.auth.GoogleCredentials,
) : ViewModel() {
    private val _state = MutableStateFlow(GoogleState())
    val state: StateFlow<GoogleState> = _state.asStateFlow()

    /** [activityContext] is only used for this call, to show the system account sheet. */
    fun start(activityContext: android.content.Context) {
        if (_state.value.busy) return
        _state.update { GoogleState(busy = true) }
        viewModelScope.launch {
            val message = when (val token = google.requestIdToken(activityContext)) {
                com.cashflow.app.data.auth.GoogleToken.Cancelled -> null
                is com.cashflow.app.data.auth.GoogleToken.Failed -> token.message
                is com.cashflow.app.data.auth.GoogleToken.Ok ->
                    (session.signInWithGoogle(token.idToken) as? AppResult.Err)?.error?.userMessage()
            }
            _state.update { GoogleState(busy = false, message = message) }
        }
    }

    fun dismissMessage() = _state.update { it.copy(message = null) }
}
