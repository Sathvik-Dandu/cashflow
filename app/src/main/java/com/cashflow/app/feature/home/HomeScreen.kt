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
import androidx.compose.material.icons.rounded.Info
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.cashflow.app.feature.dashboard.BalanceBreakdownSheet
import com.cashflow.app.feature.lending.LendingViewModel
import com.cashflow.app.feature.lending.OnBehalfViewModel
import com.cashflow.app.feature.dashboard.BalanceEngine
import com.cashflow.app.feature.dashboard.BalanceInputs
import com.cashflow.app.feature.dashboard.MonthCard
import com.cashflow.app.feature.dashboard.monthSummary
import com.cashflow.app.feature.ledger.CategoryFilter
import com.cashflow.app.feature.ledger.DayRange
import java.time.LocalDate
import androidx.compose.foundation.background
import com.cashflow.app.core.money.Paise
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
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
import com.cashflow.app.core.ui.components.LoadErrorCard
import com.cashflow.app.core.ui.components.RefreshBox
import com.cashflow.app.core.ui.components.Skeleton
import com.cashflow.app.core.ui.components.SkeletonCard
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

/** Home for the open workplace: the available balance, quick adds, this month, totals and recent entries. */
@Composable
fun HomeScreen(
    vm: MainViewModel,
    ledger: LedgerViewModel,
    lending: LendingViewModel,
    onBehalf: OnBehalfViewModel,
    onOpenSwitcher: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenLending: () -> Unit,
    onOpenOnBehalf: () -> Unit,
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
                    else WorkplaceHome(selected, name, ledger, lending, onBehalf, onOpenSwitcher, onOpenAccount, onEdit = { vm.startEdit(selected) }, onOpenHistory, onOpenCategories, onOpenLending, onOpenOnBehalf)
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
    lending: LendingViewModel,
    onBehalf: OnBehalfViewModel,
    onOpenSwitcher: () -> Unit,
    onOpenAccount: () -> Unit,
    onEdit: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenLending: () -> Unit,
    onOpenOnBehalf: () -> Unit,
) {
    val c = Cashflow.colors
    val data by ledger.data.collectAsStateWithLifecycle()
    val lendingData by lending.data.collectAsStateWithLifecycle()
    val onBehalfData by onBehalf.data.collectAsStateWithLifecycle()
    val totals = data.totals
    val lent = lendingData.totals
    val paidFor = onBehalfData.totals
    val sheet = remember(wp.openingBalance, totals, lent, paidFor) {
        BalanceEngine.compute(
            BalanceInputs(
                opening = wp.openingBalance, income = totals.income, expenses = totals.expenses,
                lent = lent.amount, lendingRepaid = lent.repaid,
                paidOnBehalf = paidFor.amount, reimbursed = paidFor.repaid, convertedToExpense = paidFor.converted,
            ),
        )
    }
    val month = remember(data.transactions, data.categories) { monthSummary(data.transactions, data.categoriesById) }
    val recent = data.transactions.take(RECENT_COUNT)
    var showBreakdown by rememberSaveable { mutableStateOf(false) }
    val openHistory: (HistoryFilter) -> Unit = { f -> ledger.updateFilter { f }; onOpenHistory() }

    // Available needs all three lists: until they've all answered, show placeholders, never a wrong figure.
    val loaded = data.loaded && lendingData.loaded && onBehalfData.loaded
    val error = data.error ?: lendingData.error ?: onBehalfData.error
    val ready = loaded && error == null
    val ledgerRefreshing by ledger.refreshing.collectAsStateWithLifecycle()
    val lendingRefreshing by lending.refreshing.collectAsStateWithLifecycle()
    val onBehalfRefreshing by onBehalf.refreshing.collectAsStateWithLifecycle()
    val refreshAll = {
        ledger.refresh()
        lending.refresh(announce = false)
        onBehalf.refresh(announce = false)
    }

    TopBar(name, onOpenAccount) { SwitcherChip(wp.name, onOpenSwitcher) }
    RefreshBox(ledgerRefreshing || lendingRefreshing || onBehalfRefreshing, refreshAll, Modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, bottom = Space.xl)) {
        item(key = "balance") {
            Column {
                Spacer(Modifier.height(Space.xl))
                when {
                    error != null -> LoadErrorCard(error, onRetry = refreshAll)
                    !loaded -> Column {
                        Skeleton(200.dp, 64.dp, Modifier.padding(vertical = Space.xs))
                        Skeleton(96.dp, 20.dp)
                    }
                    // The balance: the one loud element. It rolls up or down when it changes; tap to see the sum.
                    else -> Column(
                    Modifier.clickable(interactionSource = null, indication = null, onClickLabel = "Show how Available is worked out") { showBreakdown = true },
                ) {
                    AnimatedContent(
                        targetState = sheet.available,
                        transitionSpec = {
                            val up = targetState > initialState
                            (slideInVertically(tween(260)) { if (up) it / 2 else -it / 2 } + fadeIn(tween(260)))
                                .togetherWith(slideOutVertically(tween(200)) { if (up) -it / 2 else it / 2 } + fadeOut(tween(160)))
                        },
                        label = "balance",
                    ) { amount -> AmountText(amount, style = MaterialTheme.typography.displayLarge) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Available", style = MaterialTheme.typography.bodyLarge, color = c.textSecondary)
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = c.textFaint, modifier = Modifier.size(16.dp))
                    }
                }
                }
                Spacer(Modifier.height(Space.lg))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    PrimaryButton("Expense", onClick = { ledger.startAdd(TxType.EXPENSE) }, icon = Icons.Rounded.Remove, modifier = Modifier.weight(1f))
                    SecondaryButton("Income", onClick = { ledger.startAdd(TxType.INCOME) }, icon = Icons.Rounded.Add, modifier = Modifier.weight(1f))
                }
                if (!loaded) HomeSkeleton()
                if (ready) {
                if (data.transactions.isNotEmpty()) {
                    Spacer(Modifier.height(Space.lg))
                    MonthCard(month, onCategoryClick = { id ->
                        val today = LocalDate.now()
                        openHistory(
                            HistoryFilter(
                                type = TypeFilter.EXPENSE,
                                category = if (id == null) CategoryFilter.Uncategorized else CategoryFilter.Only(id),
                                range = DayRange(today.withDayOfMonth(1), today),
                            ),
                        )
                    })
                }
                Spacer(Modifier.height(Space.lg))
                GroupHeading("${wp.name} totals")
                Group {
                    GroupRow("Opening balance", subtitle = "Tap to change", onClick = onEdit) {
                        AmountText(wp.openingBalance, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Spacer(Modifier.height(Space.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.height(IntrinsicSize.Min)) {
                    StatTile(
                        "Income", totals.income, Modifier.weight(1f),
                        color = if (totals.income.isZero) Color.Unspecified else c.income,
                        sign = if (totals.income.isZero) AmountSign.AUTO else AmountSign.PLUS,
                        onClick = { openHistory(HistoryFilter(type = TypeFilter.INCOME)) },
                    )
                    StatTile(
                        "Expenses", totals.expenses, Modifier.weight(1f),
                        sign = if (totals.expenses.isZero) AmountSign.AUTO else AmountSign.MINUS,
                        onClick = { openHistory(HistoryFilter(type = TypeFilter.EXPENSE)) },
                    )
                }
                Spacer(Modifier.height(Space.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.height(IntrinsicSize.Min)) {
                    StatTile(
                        "Lent out", sheet.outstandingLending, Modifier.weight(1f),
                        note = if (sheet.outstandingLending.isZero) "Nobody owes you" else "Still to come back",
                        onClick = onOpenLending,
                    )
                    StatTile(
                        "Paid on behalf", sheet.outstandingReimbursements, Modifier.weight(1f),
                        note = if (sheet.outstandingReimbursements.isZero) "Nothing pending" else "Still to be paid back",
                        onClick = onOpenOnBehalf,
                    )
                }
                Spacer(Modifier.height(Space.lg))
                GroupHeading("Recent") {
                    if (data.transactions.isNotEmpty()) QuietButton("See all", onClick = { openHistory(HistoryFilter()) })
                }
                }
            }
        }
        if (ready && recent.isEmpty()) {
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
        if (loaded) item(key = "categories") {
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

    if (showBreakdown) BalanceBreakdownSheet(sheet, onDismiss = { showBreakdown = false })
}

/** Where the totals and recent list will be, while the first read is on its way. */
@Composable
private fun HomeSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Spacer(Modifier.height(Space.lg))
        SkeletonCard(76.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            SkeletonCard(92.dp, Modifier.weight(1f))
            SkeletonCard(92.dp, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            SkeletonCard(112.dp, Modifier.weight(1f))
            SkeletonCard(112.dp, Modifier.weight(1f))
        }
        Spacer(Modifier.height(Space.sm))
        SkeletonCard(80.dp)
    }
}

private const val RECENT_COUNT = 6

/** One figure in the totals grid: a label, the amount, and an optional quiet note. */
@Composable
private fun StatTile(
    label: String,
    amount: Paise,
    modifier: Modifier = Modifier,
    note: String? = null,
    color: Color = Color.Unspecified,
    sign: AmountSign = AmountSign.AUTO,
    onClick: (() -> Unit)?,
) {
    val c = Cashflow.colors
    Column(
        modifier.fillMaxHeight().clip(Radius.Group).background(c.group)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = Space.md, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
            if (onClick != null) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.textFaint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(4.dp))
        AmountText(amount, style = MaterialTheme.typography.titleLarge, color = color, sign = sign)
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
    }
}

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
