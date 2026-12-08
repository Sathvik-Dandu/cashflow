package com.cashflow.app.feature.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.cashflow.app.feature.home.HomeScreen
import com.cashflow.app.feature.workplace.ManageWorkplacesScreen

/**
 * Everything after sign-in. One [MainViewModel] per account ([uid] keys it) is shared by the
 * screens, and the sheets and dialogs live here so they can open over any screen.
 */
@Composable
fun MainShell(uid: String) {
    val vm: MainViewModel = hiltViewModel(key = "main-$uid")
    val nav = rememberNavController()
    val workplaces by vm.workplaces.collectAsStateWithLifecycle()
    val editor by vm.editor.collectAsStateWithLifecycle()
    val delete by vm.delete.collectAsStateWithLifecycle()
    var showSwitcher by rememberSaveable { mutableStateOf(false) }
    var showAccount by rememberSaveable { mutableStateOf(false) }

    NavHost(nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                vm = vm,
                onOpenSwitcher = { showSwitcher = true },
                onOpenAccount = { showAccount = true },
            )
        }
        composable("workplaces") {
            ManageWorkplacesScreen(vm = vm, onBack = { nav.popBackStack() })
        }
    }

    val ready = workplaces as? WorkplacesState.Ready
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
            onDelete = {
                ready?.workplaces?.firstOrNull { it.id == e.id }?.let(vm::requestDelete)
            },
            onDismiss = vm::closeEditor,
        )
    }
    delete?.let { d ->
        DeleteWorkplaceDialog(
            state = d,
            onConfirm = vm::confirmDelete,
            onRetry = vm::retryContents,
            onDismiss = vm::cancelDelete,
        )
    }
}
