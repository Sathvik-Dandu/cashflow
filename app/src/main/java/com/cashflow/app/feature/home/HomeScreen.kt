package com.cashflow.app.feature.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import com.cashflow.app.core.ui.components.AmountSign
import com.cashflow.app.core.ui.components.QuietButton
import com.cashflow.app.core.ui.components.RowBadge
import com.cashflow.app.data.ledger.TxType
import com.cashflow.app.feature.ledger.HistoryFilter
import com.cashflow.app.feature.ledger.LedgerViewModel
import com.cashflow.app.feature.ledger.TransactionRow
import com.cashflow.app.feature.ledger.TypeFilter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cashflow.app.core.ui.components.AmountText
import com.cashflow.app.core.ui.components.Group
import com.cashflow.app.core.ui.components.GroupDivider
import com.cashflow.app.core.ui.components.GroupHeading
import com.cashflow.app.core.ui.components.GroupRow
import com.cashflow.app.core.ui.components.LogoMark
import com.cashflow.app.core.ui.components.PrimaryButton
import com.cashflow.app.core.ui.components.SecondaryButton
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Radius
import com.cashflow.app.core.ui.theme.Space
import com.cashflow.app.data.auth.Session
import com.cashflow.app.data.workplace.Workplace
import com.cashflow.app.feature.main.MainViewModel
import com.cashflow.app.feature.main.ProfileStatus
import com.cashflow.app.feature.main.WorkplacesState

/**
 * Home for the open workplace. Until transactions arrive (Phase 4) the available balance is
 * the opening balance; the full dashboard replaces the lower half in Phase 5.
 */
@Composable
fun HomeScreen(
    vm: MainViewModel,
    ledger: LedgerViewModel,
    onOpenSwitcher: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenCategories: () -> Unit,
) {
    val state by vm.workplaces.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val name = (profile as? ProfileStatus.Ready)?.name?.takeIf { it.isNotBlank() }
        ?: (session as? Session.SignedIn)?.displayName.orEmpty()

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding()) {
            when (val s = state) {
                WorkplacesState.Loading -> CenteredLoading()
                is WorkplacesState.SetupFailed -> SetupFailed(s.reason, onRetry = vm::retry, name = name, onOpenAccount = onOpenAccount)
                is WorkplacesState.Ready -> {
                    val selected = s.selected
                    if (selected == null) NoWorkplaces(name = name, onCreate = vm::startCreate, onOpenAccount = onOpenAccount)
                    else WorkplaceHome(selected, name, ledger, onOpenSwitcher, onOpenAccount, onEdit = { vm.startEdit(selected) }, onOpenHistory, onOpenCategories)
                }
            }
        }
    }
}

@Composable
private fun TopBar(name: String, onOpenAccount: () -> Unit, start: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = Space.gutter, end = Space.gutter - 4.dp, top = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) { start() }
        Avatar(name, onOpenAccount)
    }
}

/** "Personal ▾" — the workplace switcher, top left as in the layout sketch. */
@Composable
private fun SwitcherChip(name: String, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(Radius.Pill)
            .background(Cashflow.colors.group)
            .clickable(onClickLabel = "Switch workplace", role = Role.Button, onClick = onClick)
            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
            .semantics { contentDescription = "Workplace: $name. Switch workplace" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 220.dp))
        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun Avatar(name: String, onClick: () -> Unit) {
    val initials = name.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        .let { parts -> parts.firstOrNull { it.trimEnd('.').length > 1 } ?: parts.firstOrNull() }
        ?.first()?.uppercase() ?: "?"
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClickLabel = "Open account", role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Account" },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(Cashflow.colors.brand), contentAlignment = Alignment.Center) {
            Text(initials, style = MaterialTheme.typography.titleSmall, color = Cashflow.colors.onBrand)
        }
    }
}

@Composable
private fun WorkplaceHome(
    wp: Workplace,
    name: String,
    ledger: LedgerViewModel,
    onOpenSwitcher: () -> Unit,
    onOpenAccount: () -> Unit,
    onEdit: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenCategories: () -> Unit,
) {
    val c = Cashflow.colors
    val data by ledger.data.collectAsStateWithLifecycle()
    val totals = data.totals
    val available = wp.openingBalance + totals.income - totals.expenses
    val recent = data.transactions.take(RECENT_COUNT)

    TopBar(name, onOpenAccount) { SwitcherChip(wp.name, onOpenSwitcher) }
    LazyColumn(contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, bottom = Space.xl)) {
        item(key = "balance") {
            Column {
                Spacer(Modifier.height(Space.xl))
                // The balance: the one loud element. It rolls up or down when it changes.
                AnimatedContent(
                    targetState = available,
                    transitionSpec = {
                        val up = targetState > initialState
                        (slideInVertically(tween(260)) { if (up) it / 2 else -it / 2 } + fadeIn(tween(260)))
                            .togetherWith(slideOutVertically(tween(200)) { if (up) -it / 2 else it / 2 } + fadeOut(tween(160)))
                    },
                    label = "balance",
                ) { amount ->
                    AmountText(amount, style = MaterialTheme.typography.displayLarge)
                }
                Text("Available", style = MaterialTheme.typography.bodyLarge, color = c.textSecondary)
                Spacer(Modifier.height(Space.lg))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    PrimaryButton("Expense", onClick = { ledger.startAdd(TxType.EXPENSE) }, icon = Icons.Rounded.Remove, modifier = Modifier.weight(1f))
                    SecondaryButton("Income", onClick = { ledger.startAdd(TxType.INCOME) }, icon = Icons.Rounded.Add, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(Space.lg))
                Group {
                    GroupRow("Opening balance", subtitle = "Tap to change", onClick = onEdit) {
                        AmountText(wp.openingBalance, style = MaterialTheme.typography.bodyLarge)
                    }
                    GroupDivider()
                    GroupRow("Income", onClick = { ledger.updateFilter { HistoryFilter(type = TypeFilter.INCOME) }; onOpenHistory() }) {
                        AmountText(totals.income, style = MaterialTheme.typography.bodyLarge, color = if (totals.income.isZero) Color.Unspecified else c.income, sign = if (totals.income.isZero) AmountSign.AUTO else AmountSign.PLUS)
                    }
                    GroupDivider()
                    GroupRow("Expenses", onClick = { ledger.updateFilter { HistoryFilter(type = TypeFilter.EXPENSE) }; onOpenHistory() }) {
                        AmountText(totals.expenses, style = MaterialTheme.typography.bodyLarge, sign = if (totals.expenses.isZero) AmountSign.AUTO else AmountSign.MINUS)
                    }
                }
                Spacer(Modifier.height(Space.lg))
                GroupHeading("Recent") {
                    if (data.transactions.isNotEmpty()) QuietButton("See all", onClick = { ledger.updateFilter { HistoryFilter() }; onOpenHistory() })
                }
            }
        }
        if (data.loaded && recent.isEmpty()) {
            item(key = "empty") {
                Group(Modifier.animateItem()) {
                    Column(Modifier.fillMaxWidth().padding(Space.md)) {
                        Text("Nothing here yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Log what you spend or earn with the buttons above. It saves to the cloud as you go.",
                            style = MaterialTheme.typography.bodyMedium, color = c.textSecondary,
                        )
                    }
                }
            }
        }
        items(recent, key = { it.id }) { tx ->
            val first = tx.id == recent.first().id
            val last = tx.id == recent.last().id
            val shape = when {
                first && last -> Radius.Group
                first -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                last -> RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)
                else -> RectangleShape
            }
            Column(Modifier.animateItem().clip(shape).background(c.group)) {
                if (!first) GroupDivider()
                TransactionRow(tx, data.categoryName(tx.categoryId), onClick = { ledger.startEdit(tx) }, showDate = true)
            }
        }
        item(key = "categories") {
            Column(Modifier.animateItem()) {
                Spacer(Modifier.height(Space.lg))
                Group {
                    GroupRow(
                        "Categories",
                        subtitle = if (data.categories.isEmpty()) "Optional. Add your own labels" else "${data.categories.size} in this workplace",
                        onClick = onOpenCategories,
                        leading = { RowBadge(Icons.Rounded.Sell, c.textSecondary, MaterialTheme.colorScheme.background) },
                    ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.textFaint) }
                }
            }
        }
    }
}

private const val RECENT_COUNT = 6

@Composable
private fun NoWorkplaces(name: String, onCreate: () -> Unit, onOpenAccount: () -> Unit) {
    TopBar(name, onOpenAccount) { LogoMark(size = 32.dp) }
    Column(Modifier.fillMaxSize().padding(horizontal = Space.gutter), verticalArrangement = Arrangement.Center) {
        Text("No workplaces yet", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(Space.xs))
        Text(
            "A workplace is a separate book of accounts, like Personal or Business. Each has its own balance and records.",
            style = MaterialTheme.typography.bodyLarge,
            color = Cashflow.colors.textSecondary,
        )
        Spacer(Modifier.height(Space.lg))
        PrimaryButton("Create a workplace", onClick = onCreate, icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(Space.xxl))
    }
}

@Composable
private fun SetupFailed(reason: String, onRetry: () -> Unit, name: String, onOpenAccount: () -> Unit) {
    TopBar(name, onOpenAccount) { LogoMark(size = 32.dp) }
    Column(Modifier.fillMaxSize().padding(horizontal = Space.gutter), verticalArrangement = Arrangement.Center) {
        Text("Couldn't open your books", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(Space.xs))
        Text(reason, style = MaterialTheme.typography.bodyLarge, color = Cashflow.colors.textSecondary)
        Spacer(Modifier.height(Space.lg))
        SecondaryButton("Try again", onClick = onRetry, icon = Icons.Rounded.Refresh, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(Space.xxl))
    }
}

@Composable
private fun CenteredLoading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Cashflow.colors.brand, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
    }
}

/** "D. Sathvik" -> "Sathvik"; skips initials so a greeting uses a real name. */
internal fun friendlyFirstName(fullName: String): String {
    val parts = fullName.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
    return parts.firstOrNull { it.trimEnd('.').length > 1 }?.trimEnd('.') ?: parts.firstOrNull() ?: "there"
}
