package com.cashflow.app.feature.ledger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cashflow.app.core.money.AmountParser
import com.cashflow.app.core.network.ConnectivityMonitor
import com.cashflow.app.core.result.AppError
import com.cashflow.app.core.result.AppResult
import com.cashflow.app.core.result.toAppError
import com.cashflow.app.core.result.userMessage
import com.cashflow.app.core.ui.Messenger
import com.cashflow.app.core.ui.UiMessage
import com.cashflow.app.data.auth.Session
import com.cashflow.app.data.auth.SessionRepository
import com.cashflow.app.data.ledger.Category
import com.cashflow.app.data.ledger.LedgerRepository
import com.cashflow.app.data.ledger.MAX_CATEGORY_NAME
import com.cashflow.app.data.ledger.MAX_DESCRIPTION
import com.cashflow.app.data.ledger.Transaction
import com.cashflow.app.data.ledger.TxSource
import com.cashflow.app.data.ledger.TxType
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
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import android.os.SystemClock
import java.util.UUID
import javax.inject.Inject

data class LedgerData(
    val loaded: Boolean = false,
    /** Which read this came from; bumped by [LedgerViewModel.refresh]. */
    val generation: Int = 0,
    /** Newest first. */
    val transactions: List<Transaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    val error: String? = null,
) {
    val categoriesById: Map<String, Category> by lazy { categories.associateBy { it.id } }
    val totals: LedgerTotals by lazy { totals(transactions) }
    fun categoryName(id: String?) = id?.let { categoriesById[it]?.name } ?: UNCATEGORIZED
}

data class TxEditorState(
    val id: String,
    val isNew: Boolean,
    val type: TxType,
    val amount: String = "",
    val description: String = "",
    val categoryId: String? = null,
    val occurredAtMillis: Long = System.currentTimeMillis(),
    val createdAtMillis: Long = 0L,
    val source: String = TxSource.MANUAL,
    /** Set for an expense moved from paid on behalf: its amount and type are fixed. */
    val linkedRecordId: String? = null,
    val amountError: String? = null,
    val error: String? = null,
) {
    val isTransfer get() = source == TxSource.TRANSFER
}

data class CategoryEditorState(
    val id: String,
    val isNew: Boolean,
    val name: String,
    val type: TxType,
    val error: String? = null,
    /** Set when opened from the transaction sheet: the new category gets picked there. */
    val pickForTransaction: Boolean = false,
)

data class CategoryDeleteState(val category: Category, val usedBy: Int, val deleting: Boolean = false, val error: String? = null)

private data class Scope(val uid: String, val wpId: String)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LedgerViewModel @Inject constructor(
    sessions: SessionRepository,
    private val repo: LedgerRepository,
    private val connectivity: ConnectivityMonitor,
    private val messenger: Messenger,
    private val appScope: CoroutineScope,
) : ViewModel() {

    private val workplaceId = MutableStateFlow<String?>(null)

    /** Outcome messages from background saves, shown as snackbars by the shell. */
    val messages = messenger.messages

    private val scope: StateFlow<Scope?> = combine(sessions.session, workplaceId) { s, wp ->
        if (s is Session.SignedIn && wp != null) Scope(s.uid, wp) else null
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Called by the shell whenever the open workplace changes. */
    fun setWorkplace(id: String?) {
        if (workplaceId.value != id) {
            workplaceId.value = id
            historyFilter.value = HistoryFilter()
        }
    }

    /** Bumped to restart the cloud listeners (pull to refresh, Try again). */
    private val generation = MutableStateFlow(0)
    val data: StateFlow<LedgerData> = combine(scope, generation) { sc, g -> sc to g }.flatMapLatest { (sc, g) ->
        if (sc == null) flowOf(LedgerData())
        else combine(
            repo.observeTransactions(sc.uid, sc.wpId).map { it.sortedWith(byNewest) },
            repo.observeCategories(sc.uid, sc.wpId).onStart { emit(emptyList()) },
        ) { txs, cats -> LedgerData(loaded = true, generation = g, transactions = txs, categories = cats) }
            .catch { emit(LedgerData(loaded = true, generation = g, error = it.toAppError(connectivity.currentlyOnline()).userMessage())) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LedgerData())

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

    // ---- History ----

    val historyFilter = MutableStateFlow(HistoryFilter())

    val history: StateFlow<List<Transaction>> = combine(data, historyFilter) { d, f ->
        applyFilter(d.transactions, f, d.categoriesById)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun updateFilter(transform: (HistoryFilter) -> HistoryFilter) = historyFilter.update(transform)

    // ---- Transaction sheet ----

    private val _txEditor = MutableStateFlow<TxEditorState?>(null)
    val txEditor: StateFlow<TxEditorState?> = _txEditor.asStateFlow()

    fun startAdd(type: TxType) {
        _txEditor.value = TxEditorState(id = UUID.randomUUID().toString(), isNew = true, type = type)
    }

    fun startEdit(tx: Transaction) {
        _txEditor.value = TxEditorState(
            id = tx.id, isNew = false, type = tx.type,
            amount = AmountParser.toEditableText(tx.amount),
            description = tx.description, categoryId = tx.categoryId,
            occurredAtMillis = tx.occurredAtMillis, createdAtMillis = tx.createdAtMillis, source = tx.source,
            linkedRecordId = tx.linkedRecordId,
        )
    }

    fun closeTxEditor() { _txEditor.value = null }

    fun editTx(transform: (TxEditorState) -> TxEditorState) = _txEditor.update { it?.let(transform)?.copy(error = null) }

    fun setTxType(type: TxType) = editTx { e ->
        // A category belongs to one type; switching type drops a choice that no longer fits.
        val keep = e.categoryId?.let { data.value.categoriesById[it]?.type == type } == true
        e.copy(type = type, categoryId = if (keep) e.categoryId else null)
    }

    /** Validates, then closes the sheet at once and confirms the save in the background. */
    fun saveTx(): Boolean {
        val e = _txEditor.value ?: return false
        val sc = scope.value ?: return false
        val parsed = AmountParser.parse(e.amount)
        if (parsed is AmountParser.Result.Invalid) {
            _txEditor.value = e.copy(amountError = amountError(parsed.reason))
            return false
        }
        if (!connectivity.currentlyOnline()) {
            _txEditor.value = e.copy(error = AppError.NoInternet.userMessage())
            return false
        }
        val tx = Transaction(
            id = e.id, type = e.type, amount = (parsed as AmountParser.Result.Ok).amount,
            description = e.description.trim().take(MAX_DESCRIPTION),
            categoryId = e.categoryId?.takeIf { data.value.categoriesById.containsKey(it) },
            occurredAtMillis = e.occurredAtMillis, createdAtMillis = e.createdAtMillis, source = e.source,
        )
        _txEditor.value = null
        val what = if (tx.type == TxType.INCOME) "income" else "expense"
        background("this $what") { repo.saveTransaction(sc.uid, sc.wpId, tx, e.isNew) }
        return true
    }

    /** Deletes at once (the row disappears) and offers Undo once the cloud confirms. */
    fun deleteTx(tx: Transaction) {
        // A moved expense is removed by undoing the move on its record, never on its own.
        if (tx.isTransfer) return
        val sc = scope.value ?: return
        if (!connectivity.currentlyOnline()) {
            _txEditor.update { it?.copy(error = AppError.NoInternet.userMessage()) }
            return
        }
        _txEditor.value = null
        val what = if (tx.type == TxType.INCOME) "Income" else "Expense"
        appScope.launch {
            when (val r = repo.deleteTransaction(sc.uid, sc.wpId, tx.id)) {
                is AppResult.Ok -> messenger.show(UiMessage("$what deleted", actionLabel = "Undo") {
                    background("the restored ${what.lowercase()}") { repo.saveTransaction(sc.uid, sc.wpId, tx.copy(pending = false), isNew = true) }
                })
                is AppResult.Err -> messenger.error(failure("delete this ${what.lowercase()}", r.error))
            }
        }
    }

    // ---- Categories ----

    private val _categoryEditor = MutableStateFlow<CategoryEditorState?>(null)
    val categoryEditor: StateFlow<CategoryEditorState?> = _categoryEditor.asStateFlow()

    fun startAddCategory(type: TxType, pickForTransaction: Boolean = false) {
        _categoryEditor.value = CategoryEditorState(UUID.randomUUID().toString(), isNew = true, name = "", type = type, pickForTransaction = pickForTransaction)
    }

    fun startEditCategory(c: Category) {
        _categoryEditor.value = CategoryEditorState(c.id, isNew = false, name = c.name, type = c.type)
    }

    fun editCategory(transform: (CategoryEditorState) -> CategoryEditorState) =
        _categoryEditor.update { it?.let(transform)?.copy(error = null) }

    fun closeCategoryEditor() { _categoryEditor.value = null }

    fun saveCategory() {
        val e = _categoryEditor.value ?: return
        val sc = scope.value ?: return
        val name = e.name.trim()
        val duplicate = data.value.categories.any { it.id != e.id && it.type == e.type && it.name.equals(name, ignoreCase = true) }
        val error = when {
            name.isEmpty() -> "Give the category a name."
            name.length > MAX_CATEGORY_NAME -> "Keep it under $MAX_CATEGORY_NAME characters."
            duplicate -> "You already have this category."
            !connectivity.currentlyOnline() -> AppError.NoInternet.userMessage()
            else -> null
        }
        if (error != null) {
            _categoryEditor.value = e.copy(error = error)
            return
        }
        _categoryEditor.value = null
        if (e.pickForTransaction) _txEditor.update { it?.copy(categoryId = e.id) }
        background("the category") { repo.saveCategory(sc.uid, sc.wpId, Category(e.id, name, e.type), e.isNew) }
    }

    private val _categoryDelete = MutableStateFlow<CategoryDeleteState?>(null)
    val categoryDelete: StateFlow<CategoryDeleteState?> = _categoryDelete.asStateFlow()

    fun requestDeleteCategory(c: Category) {
        _categoryEditor.value = null
        _categoryDelete.value = CategoryDeleteState(c, usedBy = data.value.transactions.count { it.categoryId == c.id })
    }

    fun cancelDeleteCategory() {
        if (_categoryDelete.value?.deleting != true) _categoryDelete.value = null
    }

    fun confirmDeleteCategory() {
        val d = _categoryDelete.value ?: return
        val sc = scope.value ?: return
        if (d.deleting) return
        _categoryDelete.value = d.copy(deleting = true, error = null)
        viewModelScope.launch {
            when (val r = repo.deleteCategory(sc.uid, sc.wpId, d.category.id)) {
                is AppResult.Ok -> {
                    _categoryDelete.value = null
                    _txEditor.update { if (it?.categoryId == d.category.id) it.copy(categoryId = null) else it }
                }
                is AppResult.Err -> _categoryDelete.update { it?.copy(deleting = false, error = r.error.userMessage()) }
            }
        }
    }

    // ---- Helpers ----

    /** Runs a write that outlives the screen; reports a failure instead of staying silent. */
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

internal fun amountError(reason: AmountParser.Reason): String = when (reason) {
    AmountParser.Reason.EMPTY -> "Enter an amount."
    AmountParser.Reason.ZERO -> "The amount must be more than ₹0."
    AmountParser.Reason.NOT_A_NUMBER -> "Enter a number, like 250 or 1,500.50."
    AmountParser.Reason.TOO_MANY_DECIMALS -> "Use at most two digits after the point."
    AmountParser.Reason.TOO_LARGE -> "That amount is too large."
}

private const val REFRESH_TIMEOUT_MS = 10_000L
private const val MIN_SPIN_MS = 600L
private const val OFFLINE_REFRESH = "You're offline. Showing what's saved on this phone."
