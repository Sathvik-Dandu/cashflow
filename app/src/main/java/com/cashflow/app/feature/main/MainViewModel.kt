package com.cashflow.app.feature.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cashflow.app.core.money.AmountParser
import com.cashflow.app.core.money.Paise
import com.cashflow.app.core.network.ConnectivityMonitor
import com.cashflow.app.core.result.AppResult
import com.cashflow.app.core.result.toAppError
import com.cashflow.app.core.result.userMessage
import com.cashflow.app.core.validation.Validators
import com.cashflow.app.data.auth.ProfileSave
import com.cashflow.app.data.auth.Session
import com.cashflow.app.data.auth.SessionRepository
import com.cashflow.app.data.user.UserProfile
import com.cashflow.app.data.user.UserProfileRepository
import com.cashflow.app.data.workplace.Workplace
import com.cashflow.app.data.workplace.WorkplaceContents
import com.cashflow.app.data.workplace.WorkplaceRepository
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

sealed interface ProfileStatus {
    data object Loading : ProfileStatus
    data class Ready(val name: String, val email: String) : ProfileStatus
    /** Signed in, but the cloud profile document isn't there (yet). */
    data object Missing : ProfileStatus
    data object Saving : ProfileStatus
    data class Failed(val reason: String) : ProfileStatus
}

sealed interface WorkplacesState {
    data object Loading : WorkplacesState
    /** The first workplace couldn't be set up (offline, or the cloud refused). */
    data class SetupFailed(val reason: String) : WorkplacesState
    /** [selected] is null only when the account has no workplaces at all. */
    data class Ready(val workplaces: List<Workplace>, val selected: Workplace?) : WorkplacesState
}

/** The create / edit sheet. [id] is fixed when the sheet opens, so retrying a save never makes a duplicate. */
data class EditorState(
    val id: String,
    val isNew: Boolean,
    val name: String,
    val amount: String,
    val nameError: String? = null,
    val amountError: String? = null,
    val saving: Boolean = false,
    val error: String? = null,
    /** Shown read-only when editing; fixed at creation. */
    val openingBalance: Paise = Paise.ZERO,
)

sealed interface ContentsStatus {
    data object Loading : ContentsStatus
    data class Loaded(val contents: WorkplaceContents) : ContentsStatus
    data class Failed(val reason: String) : ContentsStatus
}

data class DeleteState(
    val workplace: Workplace,
    val contents: ContentsStatus = ContentsStatus.Loading,
    val deleting: Boolean = false,
    val error: String? = null,
)

private sealed interface ProfileRead {
    data object Pending : ProfileRead
    data class Value(val profile: UserProfile?, val save: ProfileSave) : ProfileRead
    data class Error(val message: String) : ProfileRead
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MainViewModel @Inject constructor(
    private val sessions: SessionRepository,
    profiles: UserProfileRepository,
    private val repo: WorkplaceRepository,
    private val connectivity: ConnectivityMonitor,
    private val themes: com.cashflow.app.core.ui.theme.ThemeRepository,
) : ViewModel() {

    val theme = themes.settings
    fun setThemeMode(mode: com.cashflow.app.core.ui.theme.ThemeMode) = themes.setMode(mode)
    fun setGradient(gradient: com.cashflow.app.core.ui.theme.AppGradient) = themes.setGradient(gradient)

    val session: StateFlow<Session> = sessions.session

    /** Usable internet, by Android's own validation. Drives the offline banner. */
    val online: StateFlow<Boolean> = connectivity.isOnline
    private val uid: String? get() = (sessions.session.value as? Session.SignedIn)?.uid

    private val retry = MutableStateFlow(0)

    private val profileRead = combine(sessions.session, retry) { s, _ -> s }
        .flatMapLatest { s ->
            if (s !is Session.SignedIn) flowOf(ProfileRead.Pending)
            else combine(profiles.observe(s.uid), sessions.profileSave) { p, save -> ProfileRead.Value(p, save) as ProfileRead }
                .catch { emit(ProfileRead.Error(it.toAppError(connectivity.currentlyOnline()).userMessage())) }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ProfileRead.Pending)

    val profile: StateFlow<ProfileStatus> = profileRead.map { r ->
        when (r) {
            ProfileRead.Pending -> ProfileStatus.Loading
            is ProfileRead.Error -> ProfileStatus.Failed(r.message)
            is ProfileRead.Value -> when {
                r.profile != null -> ProfileStatus.Ready(r.profile.name, r.profile.email)
                r.save is ProfileSave.Saving -> ProfileStatus.Saving
                r.save is ProfileSave.Failed -> ProfileStatus.Failed(r.save.error.userMessage())
                else -> ProfileStatus.Missing
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ProfileStatus.Loading)

    private val setupError = MutableStateFlow<String?>(null)
    private var settingUp = false

    val workplaces: StateFlow<WorkplacesState> = combine(sessions.session, retry) { s, _ -> s }
        .flatMapLatest { s ->
            if (s !is Session.SignedIn) flowOf(WorkplacesState.Loading)
            else combine(profileRead, repo.observe(s.uid).map { Result.success(it) }.catch { emit(Result.failure(it)) }, setupError) { read, list, setup ->
                resolve(s.uid, read, list, setup)
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, WorkplacesState.Loading)

    private fun resolve(uid: String, read: ProfileRead, list: Result<List<Workplace>>, setup: String?): WorkplacesState {
        val profile = (read as? ProfileRead.Value)?.profile ?: return when {
            read is ProfileRead.Error -> WorkplacesState.SetupFailed(read.message)
            read is ProfileRead.Value && read.save is ProfileSave.Failed -> WorkplacesState.SetupFailed(read.save.error.userMessage())
            else -> WorkplacesState.Loading
        }
        list.exceptionOrNull()?.let { return WorkplacesState.SetupFailed(it.toAppError(connectivity.currentlyOnline()).userMessage()) }
        if (!profile.workplacesInitialized) {
            if (setup != null) return WorkplacesState.SetupFailed(setup)
            setUpFirstWorkplace(uid)
            return WorkplacesState.Loading
        }
        val all = list.getOrThrow()
        val selected = all.firstOrNull { it.id == profile.selectedWorkplaceId } ?: all.firstOrNull()
        // The saved choice was deleted (here or on another phone): remember the fallback.
        if (selected != null && selected.id != profile.selectedWorkplaceId) repo.select(uid, selected.id)
        return WorkplacesState.Ready(all, selected)
    }

    private fun setUpFirstWorkplace(uid: String) {
        if (settingUp) return
        settingUp = true
        viewModelScope.launch {
            val result = repo.ensureInitialized(uid)
            settingUp = false
            if (result is AppResult.Err) setupError.value = result.error.userMessage()
        }
    }

    /** Tries the profile save and the first-workplace setup again. */
    fun retry() {
        viewModelScope.launch {
            if (profile.value is ProfileStatus.Failed || profile.value is ProfileStatus.Missing) sessions.retryProfileSave()
            setupError.value = null
            retry.value++
        }
    }

    fun select(id: String) {
        uid?.let { repo.select(it, id) }
    }

    // ---- Create / edit ----

    private val _editor = MutableStateFlow<EditorState?>(null)
    val editor: StateFlow<EditorState?> = _editor.asStateFlow()

    fun startCreate() {
        _editor.value = EditorState(id = UUID.randomUUID().toString(), isNew = true, name = "", amount = "")
    }

    fun startEdit(workplace: Workplace) {
        _editor.value = EditorState(
            id = workplace.id,
            isNew = false,
            name = workplace.name,
            amount = "",
            openingBalance = workplace.openingBalance,
        )
    }

    fun onEditorName(value: String) = _editor.update { it?.copy(name = value.take(40), nameError = null, error = null) }
    fun onEditorAmount(value: String) = _editor.update { it?.copy(amount = value, amountError = null, error = null) }
    fun closeEditor() {
        if (_editor.value?.saving == true) return
        _editor.value = null
    }

    fun saveEditor() {
        val e = _editor.value ?: return
        if (e.saving) return
        val uid = uid ?: return
        val nameError = Validators.workplaceName(e.name)
        val amount = if (e.amount.isBlank() || !e.isNew) AmountParser.Result.Ok(Paise.ZERO) else AmountParser.parse(e.amount, allowZero = true)
        val amountError = (amount as? AmountParser.Result.Invalid)?.let { openingBalanceError(it.reason) }
        val duplicate = (workplaces.value as? WorkplacesState.Ready)?.workplaces
            ?.any { it.id != e.id && it.name.trim().equals(e.name.trim(), ignoreCase = true) } == true
        if (nameError != null || amountError != null || duplicate) {
            _editor.value = e.copy(nameError = nameError ?: if (duplicate) "You already have a workplace with this name." else null, amountError = amountError)
            return
        }
        val opening = (amount as AmountParser.Result.Ok).amount
        _editor.value = e.copy(saving = true, error = null)
        viewModelScope.launch {
            val result = if (e.isNew) repo.create(uid, e.name.trim(), opening, e.id) else repo.rename(uid, e.id, e.name.trim())
            when (result) {
                is AppResult.Ok -> {
                    if (e.isNew) repo.select(uid, e.id)
                    _editor.value = null
                }
                is AppResult.Err -> _editor.update { it?.copy(saving = false, error = result.error.userMessage()) }
            }
        }
    }

    // ---- Delete ----

    private val _delete = MutableStateFlow<DeleteState?>(null)
    val delete: StateFlow<DeleteState?> = _delete.asStateFlow()

    fun requestDelete(workplace: Workplace) {
        _delete.value = DeleteState(workplace)
        loadContents(workplace)
    }

    fun retryContents() {
        _delete.value?.let { loadContents(it.workplace) }
    }

    private fun loadContents(workplace: Workplace) {
        val uid = uid ?: return
        _delete.update { it?.copy(contents = ContentsStatus.Loading, error = null) }
        viewModelScope.launch {
            val status = when (val r = repo.contents(uid, workplace.id)) {
                is AppResult.Ok -> ContentsStatus.Loaded(r.value)
                is AppResult.Err -> ContentsStatus.Failed(r.error.userMessage())
            }
            _delete.update { if (it?.workplace?.id == workplace.id) it.copy(contents = status) else it }
        }
    }

    fun cancelDelete() {
        if (_delete.value?.deleting == true) return
        _delete.value = null
    }

    fun confirmDelete() {
        val d = _delete.value ?: return
        if (d.deleting || d.contents !is ContentsStatus.Loaded) return
        val uid = uid ?: return
        _delete.value = d.copy(deleting = true, error = null)
        viewModelScope.launch {
            when (val r = repo.delete(uid, d.workplace.id)) {
                is AppResult.Ok -> {
                    _delete.value = null
                    if (_editor.value?.id == d.workplace.id) _editor.value = null
                }
                is AppResult.Err -> _delete.update { it?.copy(deleting = false, error = r.error.userMessage()) }
            }
        }
    }

    // ---- Account ----

    private val _signingOut = MutableStateFlow(false)
    val signingOut: StateFlow<Boolean> = _signingOut.asStateFlow()

    fun signOut() {
        if (_signingOut.value) return
        _signingOut.value = true
        viewModelScope.launch { sessions.signOut() }
    }
}

internal fun openingBalanceError(reason: AmountParser.Reason): String = when (reason) {
    AmountParser.Reason.EMPTY, AmountParser.Reason.ZERO -> "Enter an amount."
    AmountParser.Reason.NOT_A_NUMBER -> "Enter a number, like 25000 or 1,500.50."
    AmountParser.Reason.TOO_MANY_DECIMALS -> "Use at most two digits after the point."
    AmountParser.Reason.TOO_LARGE -> "That amount is too large."
}
