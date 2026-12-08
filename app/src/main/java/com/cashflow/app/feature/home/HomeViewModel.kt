package com.cashflow.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cashflow.app.core.network.ConnectivityMonitor
import com.cashflow.app.core.result.toAppError
import com.cashflow.app.core.result.userMessage
import com.cashflow.app.data.auth.ProfileSave
import com.cashflow.app.data.auth.Session
import com.cashflow.app.data.auth.SessionRepository
import com.cashflow.app.data.user.UserProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ProfileStatus {
    data object Loading : ProfileStatus
    data class Ready(val name: String, val email: String) : ProfileStatus
    /** Signed in, but the cloud profile document isn't there (yet). */
    data object Missing : ProfileStatus
    data object Saving : ProfileStatus
    data class Failed(val reason: String) : ProfileStatus
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val sessions: SessionRepository,
    profiles: UserProfileRepository,
    private val connectivity: ConnectivityMonitor,
) : ViewModel() {

    val session: StateFlow<Session> = sessions.session

    private val retry = MutableStateFlow(0)

    val profile: StateFlow<ProfileStatus> = combine(sessions.session, retry) { s, _ -> s }
        .flatMapLatest { s ->
            if (s !is Session.SignedIn) flowOf(ProfileStatus.Loading)
            else combine(
                profiles.observe(s.uid).catch { throw it },
                sessions.profileSave,
            ) { p, save ->
                when {
                    p != null -> ProfileStatus.Ready(p.name, p.email)
                    save is ProfileSave.Saving -> ProfileStatus.Saving
                    save is ProfileSave.Failed -> ProfileStatus.Failed(save.error.userMessage())
                    else -> ProfileStatus.Missing
                }
            }.catch { emit(ProfileStatus.Failed(it.toAppError(connectivity.currentlyOnline()).userMessage())) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileStatus.Loading)

    private val _signingOut = MutableStateFlow(false)
    val signingOut: StateFlow<Boolean> = _signingOut.asStateFlow()

    /** Saves the profile again, then re-reads it. */
    fun retryProfile() {
        viewModelScope.launch {
            sessions.retryProfileSave()
            retry.value++
        }
    }

    fun signOut() {
        if (_signingOut.value) return
        _signingOut.value = true
        viewModelScope.launch { sessions.signOut() }
    }
}
