package com.cashflow.app.feature.lending

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cashflow.app.core.money.AmountParser
import com.cashflow.app.core.money.Paise
import com.cashflow.app.core.money.toInr
import com.cashflow.app.core.network.ConnectivityMonitor
import com.cashflow.app.core.result.AppError
import com.cashflow.app.core.result.AppResult
import com.cashflow.app.core.result.toAppError
import com.cashflow.app.core.result.userMessage
import com.cashflow.app.core.ui.Messenger
import com.cashflow.app.core.ui.UiMessage
import com.cashflow.app.data.auth.Session
import com.cashflow.app.data.auth.SessionRepository
import com.cashflow.app.data.lending.Lending
import com.cashflow.app.data.lending.LendingRepository
import com.cashflow.app.data.lending.MAX_LENDING_DESCRIPTION
import com.cashflow.app.data.lending.MAX_NOTES
import com.cashflow.app.data.lending.MAX_PERSON
import com.cashflow.app.data.lending.MAX_REPAYMENT_NOTE
import com.cashflow.app.data.lending.Repayment
import com.cashflow.app.feature.ledger.amountError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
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

data class LendingData(
    val loaded: Boolean = false,
    val lendings: List<Lending> = emptyList(),
    val error: String? = null,
) {
    val totals: LendingTotals by lazy { lendingTotals(lendings) }
    val byId: Map<String, Lending> by lazy { lendings.associateBy { it.id } }
    val people: List<PersonSummary> by lazy { personSummaries(lendings) }
    val knownPeople: List<String> by lazy { knownPeople(lendings) }
}

data class LendingEditorState(
    val id: String,
    val isNew: Boolean,
    val person: String = "",
    val amount: String = "",
    val description: String = "",
    val lentAtMillis: Long = System.currentTimeMillis(),
    val dueAtMillis: Long? = null,
    val notes: String = "",
    val createdAtMillis: Long = 0L,
    /** Already repaid (edit only): the amount can't go below it. */
    val repaid: Paise = Paise.ZERO,
    val personError: String? = null,
    val amountError: String? = null,
    val error: String? = null,
)

data class RepaymentEditorState(
    val lendingId: String,
    val id: String,
    /** Null when recording a new repayment; the amount it had before when editing. */
    val previous: Paise?,
    val amount: String = "",
    val paidAtMillis: Long = System.currentTimeMillis(),
    val note: String = "",
    val createdAtMillis: Long = 0L,
    /** The most this repayment can be: what's still owed, plus its own old amount when editing. */
    val max: Paise,
    val amountError: String? = null,
    val error: String? = null,
) {
    val isNew get() = previous == null
}

private data class Scope(val uid: String, val wpId: String)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LendingViewModel @Inject constructor(
    sessions: SessionRepository,
    private val repo: LendingRepository,
    private val connectivity: ConnectivityMonitor,
    private val messenger: Messenger,
    private val appScope: CoroutineScope,
) : ViewModel() {

    private val workplaceId = MutableStateFlow<String?>(null)

    private val scope: StateFlow<Scope?> = combine(sessions.session, workplaceId) { s, wp ->
        if (s is Session.SignedIn && wp != null) Scope(s.uid, wp) else null
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setWorkplace(id: String?) {
        if (workplaceId.value != id) {
            workplaceId.value = id
            filter.value = LendingFilter()
            openId.value = null
        }
    }

    val data: StateFlow<LendingData> = scope.flatMapLatest { sc ->
        if (sc == null) flowOf(LendingData())
        else repo.observeLendings(sc.uid, sc.wpId)
            .map { LendingData(loaded = true, lendings = it) }
            .catch { emit(LendingData(loaded = true, error = it.toAppError(connectivity.currentlyOnline()).userMessage())) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LendingData())

    // ---- List ----

    val filter = MutableStateFlow(LendingFilter())

    val visible: StateFlow<List<Lending>> = combine(data, filter) { d, f -> applyLendingFilter(d.lendings, f) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun updateFilter(transform: (LendingFilter) -> LendingFilter) = filter.update(transform)

    // ---- Details ----

    private val openId = MutableStateFlow<String?>(null)

    fun open(id: String) { openId.value = id }

    val repayments: StateFlow<List<Repayment>> = combine(scope, openId) { sc, id -> sc to id }
        .flatMapLatest { (sc, id) ->
            if (sc == null || id == null) flowOf(emptyList())
            else repo.observeRepayments(sc.uid, sc.wpId, id).catch { emit(emptyList()) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ---- Lending sheet ----

    private val _editor = MutableStateFlow<LendingEditorState?>(null)
    val editor: StateFlow<LendingEditorState?> = _editor.asStateFlow()

    fun startAdd(person: String = "") {
        _editor.value = LendingEditorState(id = UUID.randomUUID().toString(), isNew = true, person = person)
    }

    fun startEdit(l: Lending) {
        _editor.value = LendingEditorState(
            id = l.id, isNew = false, person = l.person, amount = AmountParser.toEditableText(l.amount),
            description = l.description, lentAtMillis = l.lentAtMillis, dueAtMillis = l.dueAtMillis,
            notes = l.notes, createdAtMillis = l.createdAtMillis, repaid = l.repaid,
        )
    }

    fun edit(transform: (LendingEditorState) -> LendingEditorState) = _editor.update { it?.let(transform)?.copy(error = null) }

    fun closeEditor() { _editor.value = null }

    fun save(): Boolean {
        val e = _editor.value ?: return false
        val sc = scope.value ?: return false
        val person = e.person.trim().replace(Regex("\\s+"), " ")
        val parsed = AmountParser.parse(e.amount)
        val personError = if (person.isEmpty()) "Who did you lend to?" else null
        val amountErr = when {
            parsed is AmountParser.Result.Invalid -> amountError(parsed.reason)
            (parsed as AmountParser.Result.Ok).amount < e.repaid -> "${e.repaid.toInr()} is already paid back, so the amount can't be less than that."
            else -> null
        }
        if (personError != null || amountErr != null) {
            _editor.value = e.copy(personError = personError, amountError = amountErr)
            return false
        }
        if (!connectivity.currentlyOnline()) {
            _editor.value = e.copy(error = AppError.NoInternet.userMessage())
            return false
        }
        val l = Lending(
            id = e.id, person = person.take(MAX_PERSON), description = e.description.trim().take(MAX_LENDING_DESCRIPTION),
            amount = (parsed as AmountParser.Result.Ok).amount, repaid = e.repaid, lentAtMillis = e.lentAtMillis,
            notes = e.notes.trim().take(MAX_NOTES), dueAtMillis = e.dueAtMillis, createdAtMillis = e.createdAtMillis,
        )
        _editor.value = null
        background("this lending") { repo.saveLending(sc.uid, sc.wpId, l, e.isNew) }
        return true
    }

    /** Deletes the lending with its repayments; Undo puts all of it back. */
    fun delete(l: Lending, onDeleted: () -> Unit = {}) {
        val sc = scope.value ?: return
        if (!connectivity.currentlyOnline()) {
            _editor.update { it?.copy(error = AppError.NoInternet.userMessage()) }
            return
        }
        _editor.value = null
        onDeleted()
        appScope.launch {
            when (val r = repo.deleteLending(sc.uid, sc.wpId, l.id)) {
                is AppResult.Ok -> messenger.show(UiMessage("Lending to ${l.person} deleted", actionLabel = "Undo") {
                    background("the restored lending") { repo.restoreLending(sc.uid, sc.wpId, l, r.value) }
                })
                is AppResult.Err -> messenger.error(failure("delete this lending", r.error))
            }
        }
    }

    // ---- Repayment sheet ----

    private val _repaymentEditor = MutableStateFlow<RepaymentEditorState?>(null)
    val repaymentEditor: StateFlow<RepaymentEditorState?> = _repaymentEditor.asStateFlow()

    fun startRepayment(l: Lending) {
        _repaymentEditor.value = RepaymentEditorState(lendingId = l.id, id = UUID.randomUUID().toString(), previous = null, max = l.outstanding)
    }

    fun startEditRepayment(l: Lending, p: Repayment) {
        _repaymentEditor.value = RepaymentEditorState(
            lendingId = l.id, id = p.id, previous = p.amount, amount = AmountParser.toEditableText(p.amount),
            paidAtMillis = p.paidAtMillis, note = p.note, createdAtMillis = p.createdAtMillis, max = l.outstanding + p.amount,
        )
    }

    fun editRepayment(transform: (RepaymentEditorState) -> RepaymentEditorState) =
        _repaymentEditor.update { it?.let(transform)?.copy(error = null) }

    fun closeRepaymentEditor() { _repaymentEditor.value = null }

    fun saveRepayment(): Boolean {
        val e = _repaymentEditor.value ?: return false
        val sc = scope.value ?: return false
        val parsed = AmountParser.parse(e.amount)
        val err = when {
            parsed is AmountParser.Result.Invalid -> amountError(parsed.reason)
            (parsed as AmountParser.Result.Ok).amount > e.max -> "Only ${e.max.toInr()} is still owed."
            else -> null
        }
        if (err != null) {
            _repaymentEditor.value = e.copy(amountError = err)
            return false
        }
        if (!connectivity.currentlyOnline()) {
            _repaymentEditor.value = e.copy(error = AppError.NoInternet.userMessage())
            return false
        }
        val p = Repayment(e.id, (parsed as AmountParser.Result.Ok).amount, e.paidAtMillis, e.note.trim().take(MAX_REPAYMENT_NOTE), e.createdAtMillis)
        _repaymentEditor.value = null
        background("this repayment") { repo.saveRepayment(sc.uid, sc.wpId, e.lendingId, p, e.previous) }
        return true
    }

    fun deleteRepayment(lendingId: String, p: Repayment) {
        val sc = scope.value ?: return
        if (!connectivity.currentlyOnline()) {
            _repaymentEditor.update { it?.copy(error = AppError.NoInternet.userMessage()) }
            return
        }
        _repaymentEditor.value = null
        appScope.launch {
            when (val r = repo.deleteRepayment(sc.uid, sc.wpId, lendingId, p)) {
                is AppResult.Ok -> messenger.show(UiMessage("Repayment deleted", actionLabel = "Undo") {
                    background("the restored repayment") { repo.saveRepayment(sc.uid, sc.wpId, lendingId, p.copy(pending = false), previous = null) }
                })
                is AppResult.Err -> messenger.error(failure("delete this repayment", r.error))
            }
        }
    }

    // ---- Helpers ----

    private fun background(what: String, write: suspend () -> AppResult<Unit>) {
        appScope.launch {
            val r = write()
            if (r is AppResult.Err) messenger.error(failure("save $what", r.error))
        }
    }

    private fun failure(action: String, error: AppError): String = when (error) {
        AppError.ServerUnavailable -> "The cloud is slow to respond. Cashflow keeps trying to $action and marks it as syncing until it's done."
        else -> "Couldn't $action. ${error.userMessage()}"
    }
}
