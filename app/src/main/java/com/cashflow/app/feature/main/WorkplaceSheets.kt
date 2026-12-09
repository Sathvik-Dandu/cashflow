package com.cashflow.app.feature.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.cashflow.app.core.ui.components.GroupHeading
import com.cashflow.app.core.ui.theme.AppGradient
import com.cashflow.app.core.ui.theme.Radius
import com.cashflow.app.core.ui.theme.ThemeMode
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cashflow.app.core.money.Inr
import com.cashflow.app.core.ui.components.AmountText
import com.cashflow.app.core.ui.components.BannerTone
import com.cashflow.app.core.ui.components.CashflowTextField
import com.cashflow.app.core.ui.components.Group
import com.cashflow.app.core.ui.components.GroupDivider
import com.cashflow.app.core.ui.components.GroupRow
import com.cashflow.app.core.ui.components.InitialsBadge
import com.cashflow.app.core.ui.components.MessageBanner
import com.cashflow.app.core.ui.components.PrimaryButton
import com.cashflow.app.core.ui.components.RowBadge
import com.cashflow.app.core.ui.components.SecondaryButton
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Space
import com.cashflow.app.data.auth.Session
import com.cashflow.app.data.workplace.WorkplaceContents

/** Bottom sheet with the house padding; grows for the keyboard. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashflowSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(start = Space.gutter, end = Space.gutter, bottom = Space.lg),
            content = content,
        )
    }
}

@Composable
fun SheetTitle(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = Space.md))
}

@Composable
fun WorkplaceSwitcherSheet(
    state: WorkplacesState.Ready,
    onSelect: (com.cashflow.app.data.workplace.Workplace) -> Unit,
    onCreate: () -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Cashflow.colors
    CashflowSheet(onDismiss) {
        SheetTitle("Workplaces")
        if (state.workplaces.isNotEmpty()) {
            Group {
                state.workplaces.forEachIndexed { i, wp ->
                    if (i > 0) GroupDivider()
                    val selected = wp.id == state.selected?.id
                    GroupRow(
                        wp.name,
                        subtitle = if (selected) "Open now" else null,
                        leading = { InitialsBadge(wp.name, if (selected) c.brand else MaterialTheme.colorScheme.background, if (selected) c.onBrand else c.brand) },
                        onClick = { onSelect(wp) },
                        trailing = { if (selected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = c.brand) },
                    )
                }
            }
            Spacer(Modifier.height(Space.sm))
        }
        Group {
            GroupRow("New workplace", leading = { RowBadge(Icons.Rounded.Add, c.brand, MaterialTheme.colorScheme.background) }, onClick = onCreate)
            GroupDivider()
            GroupRow("Manage workplaces", leading = { RowBadge(Icons.Rounded.Tune, c.textSecondary, MaterialTheme.colorScheme.background) }, onClick = onManage)
        }
    }
}

@Composable
fun WorkplaceEditorSheet(
    state: EditorState,
    onName: (String) -> Unit,
    onAmount: (String) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    CashflowSheet(onDismiss) {
        SheetTitle(if (state.isNew) "New workplace" else "Edit workplace")
        CashflowTextField(
            value = state.name,
            onValueChange = onName,
            label = "Name",
            error = state.nameError,
            enabled = !state.saving,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Space.sm))
        if (state.isNew) {
            val amountFocus = remember { FocusRequester() }
            Spacer(Modifier.height(Space.xs))
            Text("Opening balance", style = MaterialTheme.typography.titleSmall, color = Cashflow.colors.textSecondary)
            com.cashflow.app.feature.ledger.BigAmountInput(
                amount = state.amount,
                onAmount = onAmount,
                color = MaterialTheme.colorScheme.onBackground,
                error = state.amountError,
                focusRequester = amountFocus,
            )
        }
        if (!state.isNew) {
            Group {
                GroupRow("Opening balance", subtitle = "Fixed when the workplace was created") {
                    Text(Inr.format(state.openingBalance), style = MaterialTheme.typography.bodyLarge)
                }
            }
        } else if (state.amountError == null) {
            Text(
                "Money this workplace already has today. Leave empty for ₹0. It can't be changed later.",
                style = MaterialTheme.typography.bodySmall,
                color = Cashflow.colors.textSecondary,
                modifier = Modifier.padding(start = Space.md, top = Space.xxs),
            )
        }
        state.error?.let {
            Spacer(Modifier.height(Space.md))
            MessageBanner(it, BannerTone.ERROR)
        }
        Spacer(Modifier.height(Space.lg))
        PrimaryButton(
            if (state.isNew) "Create workplace" else "Save changes",
            onClick = onSave,
            loading = state.saving,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!state.isNew) {
            Spacer(Modifier.height(Space.xs))
            TextButton(onClick = onDelete, enabled = !state.saving, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.padding(start = Space.xs))
                Text("Delete workplace", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun DeleteWorkplaceDialog(state: DeleteState, onConfirm: () -> Unit, onRetry: () -> Unit, onDismiss: () -> Unit) {
    val error = MaterialTheme.colorScheme.error
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete ${state.workplace.name}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                when (val c = state.contents) {
                    ContentsStatus.Loading -> Text("Checking what's inside…")
                    is ContentsStatus.Failed -> Text(c.reason, color = error)
                    is ContentsStatus.Loaded -> Text(deleteSummary(c.contents))
                }
                state.error?.let { Text(it, color = error) }
            }
        },
        confirmButton = {
            when (state.contents) {
                is ContentsStatus.Failed -> TextButton(onClick = onRetry) { Text("Try again", color = Cashflow.colors.brand) }
                else -> TextButton(onClick = onConfirm, enabled = state.contents is ContentsStatus.Loaded && !state.deleting) {
                    Text(if (state.deleting) "Deleting…" else "Delete", color = if (state.contents is ContentsStatus.Loaded) error else error.copy(alpha = 0.4f))
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !state.deleting) { Text("Cancel") } },
    )
}

/** "This permanently deletes 12 transactions and 1 lent record. This can't be undone." */
internal fun deleteSummary(c: WorkplaceContents): String {
    if (c.isEmpty) return "This workplace has no records. It will be removed from every phone you use."
    fun plural(n: Long, one: String, many: String) = "$n ${if (n == 1L) one else many}"
    val parts = buildList {
        if (c.transactions > 0) add(plural(c.transactions, "transaction", "transactions"))
        if (c.lendings > 0) add(plural(c.lendings, "lent record", "lent records"))
        if (c.paidOnBehalf > 0) add(plural(c.paidOnBehalf, "paid-on-behalf record", "paid-on-behalf records"))
    }
    val list = when (parts.size) {
        1 -> parts[0]
        2 -> "${parts[0]} and ${parts[1]}"
        else -> parts.dropLast(1).joinToString(", ") + " and " + parts.last()
    }
    return "This permanently deletes $list, with their repayments and payments. This can't be undone."
}

@Composable
fun AccountSheet(vm: MainViewModel, onDismiss: () -> Unit) {
    val session by vm.session.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val signingOut by vm.signingOut.collectAsStateWithLifecycle()
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    val c = Cashflow.colors
    val signedIn = session as? Session.SignedIn
    val name = (profile as? ProfileStatus.Ready)?.name?.takeIf { it.isNotBlank() } ?: signedIn?.displayName.orEmpty()

    CashflowSheet(onDismiss) {
        SheetTitle("Account")
        Group {
            GroupRow(name.ifBlank { "Your name" }, subtitle = "Name", leading = { InitialsBadge(name.ifBlank { "?" }, MaterialTheme.colorScheme.background, c.brand) })
            GroupDivider()
            GroupRow(signedIn?.email.orEmpty(), subtitle = "Email", leading = { RowBadge(Icons.Rounded.Mail, c.textSecondary, MaterialTheme.colorScheme.background) })
            GroupDivider()
            val bg = MaterialTheme.colorScheme.background
            when (val p = profile) {
                is ProfileStatus.Ready -> GroupRow("Saved to the cloud", subtitle = "Profile", leading = { RowBadge(Icons.Rounded.CloudDone, c.income, c.incomeTint) })
                ProfileStatus.Saving -> GroupRow("Saving…", subtitle = "Profile", leading = { RowBadge(Icons.Rounded.CloudOff, c.textSecondary, bg) })
                ProfileStatus.Loading -> GroupRow("Checking…", subtitle = "Profile", leading = { RowBadge(Icons.Rounded.CloudOff, c.textSecondary, bg) })
                ProfileStatus.Missing -> GroupRow("Not saved yet. Tap to try again.", subtitle = "Profile", onClick = vm::retry, leading = { RowBadge(Icons.Rounded.CloudOff, c.pending, c.pendingTint) })
                is ProfileStatus.Failed -> GroupRow(p.reason, subtitle = "Profile, tap to try again", onClick = vm::retry, leading = { RowBadge(Icons.Rounded.CloudOff, MaterialTheme.colorScheme.error, c.pendingTint) })
            }
        }
        Spacer(Modifier.height(Space.lg))
        AppearanceSection(vm)
        Spacer(Modifier.height(Space.lg))
        SecondaryButton(
            "Sign out",
            onClick = { confirmSignOut = true },
            icon = Icons.AutoMirrored.Rounded.Logout,
            loading = signingOut,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out of Cashflow?") },
            text = { Text("Your records stay safe in the cloud. Data stored on this phone is cleared, and you'll need to sign in again.") },
            confirmButton = { TextButton(onClick = { confirmSignOut = false; vm.signOut() }) { Text("Sign out", color = c.brand) } },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
        )
    }
}

/** Opening balance line used in lists: "Opening ₹25,000". */
@Composable
fun OpeningAmount(wp: com.cashflow.app.data.workplace.Workplace) {
    AmountText(wp.openingBalance, style = MaterialTheme.typography.bodyLarge, color = Cashflow.colors.textSecondary)
}

/** Light, dark or follow the phone, and the colour theme. Applies at once and stays on this phone. */
@Composable
private fun AppearanceSection(vm: MainViewModel) {
    val theme by vm.theme.collectAsStateWithLifecycle()
    val c = Cashflow.colors
    GroupHeading("Appearance")
    Row(
        Modifier.fillMaxWidth().clip(Radius.Pill).background(c.group).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ThemeMode.entries.forEach { mode ->
            val on = theme.mode == mode
            Box(
                Modifier.weight(1f).clip(Radius.Pill)
                    .background(if (on) MaterialTheme.colorScheme.background else Color.Transparent)
                    .selectable(selected = on, role = Role.RadioButton) { vm.setThemeMode(mode) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(mode.label, style = MaterialTheme.typography.titleSmall, color = if (on) MaterialTheme.colorScheme.onBackground else c.textSecondary)
            }
        }
    }
    Spacer(Modifier.height(Space.md))
    Text("Colour", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.padding(start = Space.xxs, bottom = Space.xs))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        AppGradient.entries.forEach { g ->
            val on = theme.gradient == g
            Column(
                Modifier.width(72.dp).clip(Radius.Input)
                    .selectable(selected = on, role = Role.RadioButton) { vm.setGradient(g) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape)
                        .background(Brush.linearGradient(if (c.isDark) g.dark else g.light))
                        .then(if (on) Modifier.border(3.dp, MaterialTheme.colorScheme.background, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    if (on) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White)
                }
                Spacer(Modifier.height(4.dp))
                Text(g.label, style = MaterialTheme.typography.bodySmall, maxLines = 1, color = if (on) MaterialTheme.colorScheme.onBackground else c.textSecondary)
            }
        }
    }
}
