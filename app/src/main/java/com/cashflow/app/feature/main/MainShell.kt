package com.cashflow.app.feature.main

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.navigationBars
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.currentBackStackEntryAsState
import com.cashflow.app.data.ledger.TxType
import com.cashflow.app.feature.lending.Segmented
import com.cashflow.app.feature.reports.ReportsScreen
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.MaterialTheme
import com.cashflow.app.core.ui.components.ConnectionBanner
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Palette
import com.cashflow.app.core.ui.theme.Radius
import com.cashflow.app.feature.home.HomeScreen
import com.cashflow.app.feature.ledger.CategoriesScreen
import com.cashflow.app.feature.ledger.CategorySheet
import com.cashflow.app.feature.ledger.DeleteCategoryDialog
import com.cashflow.app.feature.ledger.HistoryScreen
import com.cashflow.app.feature.ledger.LedgerViewModel
import com.cashflow.app.feature.ledger.TransactionSheet
import com.cashflow.app.feature.lending.LendingDetailScreen
import com.cashflow.app.feature.lending.LendingScreen
import com.cashflow.app.feature.lending.LendingViewModel
import com.cashflow.app.feature.lending.OnBehalfViewModel
import com.cashflow.app.feature.lending.OwedSheets
import com.cashflow.app.feature.workplace.ManageWorkplacesScreen

/**
 * Everything after sign-in. One [MainViewModel] and one [LedgerViewModel] per account ([uid]
 * keys them) are shared by the screens; sheets, dialogs and the snackbar live here so they can
 * appear over any screen.
 */
@Composable
fun MainShell(uid: String) {
    val vm: MainViewModel = hiltViewModel(key = "main-$uid")
    val ledger: LedgerViewModel = hiltViewModel(key = "ledger-$uid")
    val lending: LendingViewModel = hiltViewModel(key = "lending-$uid")
    val onBehalf: OnBehalfViewModel = hiltViewModel(key = "onbehalf-$uid")
    val nav = rememberNavController()
    val workplaces by vm.workplaces.collectAsStateWithLifecycle()
    val editor by vm.editor.collectAsStateWithLifecycle()
    val delete by vm.delete.collectAsStateWithLifecycle()
    val txEditor by ledger.txEditor.collectAsStateWithLifecycle()
    val categoryEditor by ledger.categoryEditor.collectAsStateWithLifecycle()
    val categoryDelete by ledger.categoryDelete.collectAsStateWithLifecycle()
    val ledgerData by ledger.data.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    var showSwitcher by rememberSaveable { mutableStateOf(false) }
    var showAccount by rememberSaveable { mutableStateOf(false) }
    var peopleTab by rememberSaveable { mutableStateOf(0) } // 0 lent money, 1 paid on behalf
    val backStack by nav.currentBackStackEntryAsState()
    val currentTab = Tab.entries.firstOrNull { it.route == backStack?.destination?.route }
    val openTab: (Tab) -> Unit = { tab ->
        nav.navigate(tab.route) {
            popUpTo("home") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val snackbar = remember { SnackbarHostState() }

    val ready = workplaces as? WorkplacesState.Ready
    LaunchedEffect(ready?.selected?.id) {
        ledger.setWorkplace(ready?.selected?.id)
        lending.setWorkplace(ready?.selected?.id)
        onBehalf.setWorkplace(ready?.selected?.id)
    }

    // A "you're offline" note is stale the moment the connection is back.
    LaunchedEffect(online) {
        if (online && snackbar.currentSnackbarData?.visuals?.message?.startsWith("You're offline") == true) {
            snackbar.currentSnackbarData?.dismiss()
        }
    }

    LaunchedEffect(Unit) {
        ledger.messages.collect { m ->
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                message = m.text,
                actionLabel = m.actionLabel,
                // Anything with an action (Undo) or an error stays up long enough to read and act on.
                duration = if (m.isError || m.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) m.onAction?.invoke()
        }
    }

    // The shell owns the status-bar strip so the offline banner can slide in under it and push
    // every screen down, instead of covering their top bars.
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
        ConnectionBanner(online)
    Box(
        Modifier.weight(1f).consumeWindowInsets(WindowInsets.statusBars)
            .then(if (currentTab != null) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier),
    ) {
        NavHost(
            nav,
            startDestination = "home",
            // Tabs cross-fade; screens opened from a tab slide in from the side.
            enterTransition = { if (isTabSwitch()) fadeIn(tween(200)) else slideInHorizontally(tween(260)) { it / 4 } + fadeIn(tween(260)) },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { if (isTabSwitch()) fadeOut(tween(160)) else slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(200)) },
        ) {
            composable("home") {
                HomeScreen(
                    vm = vm,
                    ledger = ledger,
                    lending = lending,
                    onBehalf = onBehalf,
                    onOpenSwitcher = { showSwitcher = true },
                    onOpenAccount = { showAccount = true },
                    onOpenHistory = { openTab(Tab.HISTORY) },
                    onOpenCategories = { nav.navigate("categories") { launchSingleTop = true } },
                    onOpenLending = { peopleTab = 0; openTab(Tab.PEOPLE) },
                    onOpenOnBehalf = { peopleTab = 1; openTab(Tab.PEOPLE) },
                )
            }
            // Lent money and paid on behalf share one tab and one screen; only the view model differs.
            composable("people") {
                val (route, owed) = if (peopleTab == 0) "lending" to lending else "onbehalf" to onBehalf
                LendingScreen(
                    vm = owed, onBack = null, title = "People",
                    onOpen = { id -> nav.navigate("$route/$id") { launchSingleTop = true } },
                    header = {
                        Segmented(
                            listOf("Lent money", "Paid on behalf"), peopleTab, { peopleTab = it },
                            Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp),
                        )
                    },
                )
            }
            listOf("lending" to lending, "onbehalf" to onBehalf).forEach { (route, owed) ->
                composable("$route/{id}") { entry ->
                    val id = entry.arguments?.getString("id").orEmpty()
                    LendingDetailScreen(
                        vm = owed, id = id,
                        onBack = { nav.popBackStack("$route/{id}", inclusive = true) },
                        onOpenExpense = { txId -> ledgerData.transactions.firstOrNull { it.id == txId }?.let(ledger::startEdit) },
                    )
                }
            }
            composable("history") {
                HistoryScreen(
                    vm = ledger,
                    onBack = null,
                    onManageCategories = { nav.navigate("categories") { launchSingleTop = true } },
                )
            }
            composable("reports") {
                ReportsScreen(
                    vm = ledger,
                    workplaceName = ready?.selected?.name.orEmpty(),
                    onOpenHistory = { f -> ledger.updateFilter { f }; openTab(Tab.HISTORY) },
                )
            }
            composable("categories") { CategoriesScreen(vm = ledger, onBack = { nav.popBackStack() }) }
            composable("workplaces") { ManageWorkplacesScreen(vm = vm, onBack = { nav.popBackStack() }) }
        }

        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).then(if (currentTab == null) Modifier.navigationBarsPadding() else Modifier).padding(12.dp),
        ) { data ->
            Snackbar(
                data,
                shape = Radius.Input,
                containerColor = Cashflow.colors.inverse,
                contentColor = Cashflow.colors.onInverse,
                actionColor = if (Cashflow.colors.isDark) Palette.KhataDeep else Palette.Haldi,
            )
        }
    }
        AnimatedVisibility(
            visible = currentTab != null && ready?.selected != null,
            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
        ) {
            BottomBar(current = currentTab, onTab = openTab, onAdd = { ledger.startAdd(TxType.EXPENSE) })
        }
    }

    if (showSwitcher && ready != null) {
        WorkplaceSwitcherSheet(
            state = ready,
            onSelect = { vm.select(it.id); showSwitcher = false },
            onCreate = { showSwitcher = false; vm.startCreate() },
            onManage = { showSwitcher = false; nav.navigate("workplaces") { launchSingleTop = true } },
            onDismiss = { showSwitcher = false },
        )
    }
    if (showAccount) {
        AccountSheet(vm = vm, onDismiss = { showAccount = false })
    }
    editor?.let { e ->
        WorkplaceEditorSheet(
            state = e,
            onName = vm::onEditorName,
            onAmount = vm::onEditorAmount,
            onSave = vm::saveEditor,
            onDelete = { ready?.workplaces?.firstOrNull { it.id == e.id }?.let(vm::requestDelete) },
            onDismiss = vm::closeEditor,
        )
    }
    delete?.let { d ->
        DeleteWorkplaceDialog(state = d, onConfirm = vm::confirmDelete, onRetry = vm::retryContents, onDismiss = vm::cancelDelete)
    }
    txEditor?.let { e ->
        TransactionSheet(
            state = e,
            categories = ledgerData.categories,
            onType = ledger::setTxType,
            onAmount = { a -> ledger.editTx { it.copy(amount = a, amountError = null) } },
            onDescription = { d -> ledger.editTx { it.copy(description = d) } },
            onCategory = { id -> ledger.editTx { it.copy(categoryId = id) } },
            onNewCategory = { ledger.startAddCategory(e.type, pickForTransaction = true) },
            onWhen = { t -> ledger.editTx { it.copy(occurredAtMillis = t) } },
            onSave = ledger::saveTx,
            onDelete = { ledgerData.transactions.firstOrNull { it.id == e.id }?.let(ledger::deleteTx) },
            onDismiss = ledger::closeTxEditor,
            onOpenRecord = {
                e.linkedRecordId?.let { id ->
                    ledger.closeTxEditor()
                    nav.navigate("onbehalf/$id") { launchSingleTop = true }
                }
            },
        )
    }
    categoryEditor?.let { e ->
        CategorySheet(
            state = e,
            onName = { n -> ledger.editCategory { it.copy(name = n.take(30)) } },
            onType = { t -> ledger.editCategory { it.copy(type = t) } },
            onSave = ledger::saveCategory,
            onDelete = { ledgerData.categoriesById[e.id]?.let(ledger::requestDeleteCategory) },
            onDismiss = ledger::closeCategoryEditor,
        )
    }
    OwedSheets(lending, ledgerData.categories)
    OwedSheets(onBehalf, ledgerData.categories)
    categoryDelete?.let { d ->
        DeleteCategoryDialog(state = d, onConfirm = ledger::confirmDeleteCategory, onDismiss = ledger::cancelDeleteCategory)
    }
}

private val tabRoutes = Tab.entries.map { it.route }.toSet()

private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch() =
    initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes
