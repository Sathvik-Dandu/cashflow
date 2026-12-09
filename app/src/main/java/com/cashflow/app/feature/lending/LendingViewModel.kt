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
import com.cashflow.app.data.lending.OwedKind
import com.cashflow.app.data.lending.Repayment
import com.cashflow.app.data.ledger.MAX_DESCRIPTION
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import android.os.SystemClock
import java.util.UUID
import javax.inject.Inject

data class LendingData(
    val loaded: Boolean = false,
    /** Which read this came from; bumped by [OwedViewModel.refresh]. */
    val generation: Int = 0,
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
    /** Already paid back (edit only). */
    val repaid: Paise = Paise.ZERO,
    /** Already moved to expenses (edit only). Together with [repaid], the floor for the amount. */
    val converted: Paise = Paise.ZERO,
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

data class OwedScope(val uid: String, val wpId: String)

@HiltViewModel
class LendingViewModel @Inject constructor(
    sessions: SessionRepository, repo: LendingRepository, connectivity: ConnectivityMonitor, messenger: Messenger, appScope: CoroutineScope,
) : OwedViewModel(OwedKind.LENDING, sessions, repo, connectivity, messenger, appScope)

/** Paid on behalf, which can also move what's still owed to expenses (Transfer to Expense). */
@HiltViewModel
class OnBehalfViewModel @Inject constructor(
    sessions: SessionRepository, repo: LendingRepository, connectivity: ConnectivityMonitor, messenger: Messenger, appScope: CoroutineScope,
) : OwedViewModel(OwedKind.ON_BEHALF, sessions, repo, connectivity, messenger, appScope) {

    private val _convert = MutableStateFlow<ConvertState?>(null)
    val convert: StateFlow<ConvertState?> = _convert.asStateFlow()

    fun startConvert(l: Lending) {
        if (l.isSettled) return
        val what = l.description.ifBlank { "Paid" }
        _convert.value = ConvertState(
            recordId = l.id,
            description = "$what for ${l.person}".take(MAX_DESCRIPTION),
            occurredAtMillis = System.currentTimeMillis(),
        )
    }

    fun editConvert(transform: (ConvertState) -> ConvertState) = _convert.update { it?.let(transform)?.copy(error = null) }

    fun closeConvert() { _convert.value = null }

    /** Asks for the final confirmation (the button on the sheet). */
    fun requestConvert() = _convert.update { it?.copy(confirming = true, error = null) }

    fun cancelConfirm() = _convert.update { it?.copy(confirming = false) }

    /** After the final confirmation: closes the sheet and moves the money in one atomic write. */
    fun confirmConvert(validCategoryIds: Set<String>) {
        val e = _convert.value ?: return
        val sc = scope.value ?: return
        val l = data.value.byId[e.recordId]
        if (l == null || l.isSettled) {
            _convert.value = e.copy(confirming = false, error = "Nothing is owed on this record any more.")
            return
        }
        if (!connectivity.currentlyOnline()) {
            _convert.value = e.copy(confirming = false, error = AppError.NoInternet.userMessage())
            return
        }
        _convert.value = null
        val amount = l.outstanding
        appScope.launch {
            val r = repo.convertToExpense(
                sc.uid, sc.wpId, l, e.description.trim().take(MAX_DESCRIPTION),
                e.categoryId?.takeIf { it in validCategoryIds }, e.occurredAtMillis,
            )
            when (r) {
                is AppResult.Ok -> messenger.show(UiMessage("${amount.toInr()} moved to expenses", actionLabel = "Undo") {
                    // The record as it now stands, pointing at its new expense.
                    undoConversion(l.copy(converted = amount, linkedExpenseId = r.value))
                })
                is AppResult.Err -> messenger.error(failure("move this to expenses", r.error))
            }
        }
    }

    /** Takes the expense back out: the amount is owed again. */
    fun undoConversion(l: Lending) {
        val sc = scope.value ?: return
        if (l.linkedExpenseId == null) return
        if (!connectivity.currentlyOnline()) {
            messenger.error(AppError.NoInternet.userMessage())
            return
        }
        background("the undo") { repo.undoConversion(sc.uid, sc.wpId, l) }
    }
}

/** The Transfer to Expense sheet. The amount is not editable: it is exactly what's still owed. */
data class ConvertState(
    val recordId: String,
    val description: String,
    val categoryId: String? = null,
    val occurredAtMillis: Long,
    val confirming: Boolean = false,
    val error: String? = null,
)

/** Lent money or paid on behalf (see [OwedKind]) for the selected workplace: list, details and both sheets. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class OwedViewModel(
    val kind: OwedKind,
    sessions: SessionRepository,
    protected val repo: LendingRepository,
    protected val connectivity: ConnectivityMonitor,
    protected val messenger: Messenger,
    protected val appScope: CoroutineScope,
) : ViewModel() {

    val terms = kind.terms()

    private val workplaceId = MutableStateFlow<String?>(null)

    protected val scope: StateFlow<OwedScope?> = combine(sessions.session, workplaceId) { s, wp ->
        if (s is Session.SignedIn && wp != null) OwedScope(s.uid, wp) else null
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setWorkplace(id: String?) {
        if (workplaceId.value != id) {
            workplaceId.value = id
            filter.value = LendingFilter()
            openId.value = null
        }
    }

    /** Bumped to restart the cloud listeners (pull to refresh, Try again). */
    private val generation = MutableStateFlow(0)
    val data: StateFlow<LendingData> = combine(scope, generation) { sc, g -> sc to g }.flatMapLatest { (sc, g) ->
        if (sc == null) flowOf(LendingData())
        else repo.observeLendings(kind, sc.uid, sc.wpId)
            .map { LendingData(loaded = true, generation = g, lendings = it) }
            .catch { emit(LendingData(loaded = true, generation = g, error = it.toAppError(connectivity.currentlyOnline()).userMessage())) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LendingData())

    // ---- Refresh ----

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    /**
     * Re-reads from the cloud. The spinner stays until the restarted read has answered (from the
     * server, or from this phone's copy when offline), and at least briefly so it doesn't flicker.
     */
    fun refresh(announce: Boolean = true) {
        if (_refreshing.value || scope.value == null) return
        _refreshing.value = true
        val target = generation.value + 1
        generation.value = target
        viewModelScope.launch {
            val started = SystemClock.elapsedRealtime()
            withTimeoutOrNull(REFRESH_TIMEOUT_MS) { data.first { it.loaded && it.generation == target } }
            delay((MIN_SPIN_MS - (SystemClock.elapsedRealtime() - started)).coerceAtLeast(0))
            _refreshing.value = false
            if (announce && !connectivity.currentlyOnline()) messenger.show(UiMessage(OFFLINE_REFRESH))
        }
    }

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
            else repo.observeRepayments(kind, sc.uid, sc.wpId, id).catch { emit(emptyList()) }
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
            notes = l.notes, createdAtMillis = l.createdAtMillis, repaid = l.repaid, converted = l.converted,
        )
    }

    fun edit(transform: (LendingEditorState) -> LendingEditorState) = _editor.update { it?.let(transform)?.copy(error = null) }

    fun closeEditor() { _editor.value = null }

    fun save(): Boolean {
        val e = _editor.value ?: return false
        val sc = scope.value ?: return false
        val person = e.person.trim().replace(Regex("\\s+"), " ")
        val parsed = AmountParser.parse(e.amount)
        val personError = if (person.isEmpty()) terms.personMissing else null
        val amountErr = when {
            parsed is AmountParser.Result.Invalid -> amountError(parsed.reason)
            (parsed as AmountParser.Result.Ok).amount < e.repaid + e.converted -> when {
                e.converted.isZero -> "${e.repaid.toInr()} is already ${terms.backLabel.lowercase()}, so the amount can't be less than that."
                else -> "${(e.repaid + e.converted).toInr()} is already settled, so the amount can't be less than that."
            }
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
            amount = (parsed as AmountParser.Result.Ok).amount, repaid = e.repaid, converted = e.converted, lentAtMillis = e.lentAtMillis,
            notes = e.notes.trim().take(MAX_NOTES), dueAtMillis = e.dueAtMillis, createdAtMillis = e.createdAtMillis,
        )
        _editor.value = null
        background("this ${terms.recordNoun}") { repo.saveLending(kind, sc.uid, sc.wpId, l, e.isNew) }
        return true
    }

    /** Deletes the record with its payments; Undo puts all of it back. */
    fun delete(l: Lending, onDeleted: () -> Unit = {}) {
        val sc = scope.value ?: return
        if (!connectivity.currentlyOnline()) {
            _editor.update { it?.copy(error = AppError.NoInternet.userMessage()) }
            return
        }
        _editor.value = null
        onDeleted()
        appScope.launch {
            when (val r = repo.deleteLending(kind, sc.uid, sc.wpId, l)) {
                is AppResult.Ok -> messenger.show(UiMessage(terms.deleted(l.person), actionLabel = "Undo") {
                    background("the restored ${terms.recordNoun}") { repo.restoreLending(kind, sc.uid, sc.wpId, l, r.value) }
                })
                is AppResult.Err -> messenger.error(failure("delete this ${terms.recordNoun}", r.error))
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
        background("this ${terms.paymentNoun}") { repo.saveRepayment(kind, sc.uid, sc.wpId, e.lendingId, p, e.previous) }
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
            when (val r = repo.deleteRepayment(kind, sc.uid, sc.wpId, lendingId, p)) {
                is AppResult.Ok -> messenger.show(UiMessage("${terms.payment} deleted", actionLabel = "Undo") {
                    background("the restored ${terms.paymentNoun}") { repo.saveRepayment(kind, sc.uid, sc.wpId, lendingId, p.copy(pending = false), previous = null) }
                })
                is AppResult.Err -> messenger.error(failure("delete this ${terms.paymentNoun}", r.error))
            }
        }
    }

    // ---- Helpers ----

    protected fun background(what: String, write: suspend () -> AppResult<Unit>) {
        appScope.launch {
            val r = write()
            if (r is AppResult.Err) messenger.error(failure("save $what", r.error))
        }
    }

    protected fun failure(action: String, error: AppError): String = when (error) {
        AppError.ServerUnavailable -> "The cloud is slow to respond. Cashflow keeps trying to $action and marks it as syncing until it's done."
        else -> "Couldn't $action. ${error.userMessage()}"
    }
}

private const val REFRESH_TIMEOUT_MS = 10_000L
private const val MIN_SPIN_MS = 600L
private const val OFFLINE_REFRESH = "You're offline. Showing what's saved on this phone."
