package com.cashflow.app.feature.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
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
                    else WorkplaceHome(selected, s.workplaces, vm::select, name, ledger, lending, onBehalf, onOpenSwitcher, onOpenAccount, onOpenHistory, onOpenCategories, onOpenLending, onOpenOnBehalf)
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
    workplaces: List<Workplace>,
    onSelect: (String) -> Unit,
    name: String,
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
                Spacer(Modifier.height(Space.md))
                BalanceCard(
                    wp = wp,
                    workplaces = workplaces,
                    available = if (ready) sheet.available else null,
                    onSwitch = onSelect,
                    onBreakdown = { showBreakdown = true },
                    onExpense = { ledger.startAdd(TxType.EXPENSE) },
                    onIncome = { ledger.startAdd(TxType.INCOME) },
                )
                if (error != null) {
                    Spacer(Modifier.height(Space.md))
                    LoadErrorCard(error, onRetry = refreshAll)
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
                    GroupRow("Opening balance", subtitle = "Set when the workplace was created") {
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

/**
 * The balance on the theme's gradient, with quick adds. Swipe sideways to move to the next or
 * previous workplace; the dots show where you are.
 */
@Composable
private fun BalanceCard(
    wp: Workplace,
    workplaces: List<Workplace>,
    available: Paise?,
    onSwitch: (String) -> Unit,
    onBreakdown: () -> Unit,
    onExpense: () -> Unit,
    onIncome: () -> Unit,
) {
    val c = Cashflow.colors
    val index = workplaces.indexOfFirst { it.id == wp.id }.coerceAtLeast(0)
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val threshold = with(LocalDensity.current) { 72.dp.toPx() }
    val canSwipe = workplaces.size > 1

    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { translationX = drag.value * 0.35f; alpha = 1f - (kotlin.math.abs(drag.value) / (threshold * 6)).coerceAtMost(0.25f) }
            .clip(Radius.Hero)
            .background(Brush.linearGradient(c.gradient))
            .then(
                if (!canSwipe) Modifier else Modifier.pointerInput(wp.id, workplaces.size) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val d = drag.value
                            val target = when {
                                d <= -threshold -> workplaces[(index + 1) % workplaces.size]
                                d >= threshold -> workplaces[(index - 1 + workplaces.size) % workplaces.size]
                                else -> null
                            }
                            scope.launch { drag.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                            target?.let { onSwitch(it.id) }
                        },
                        onDragCancel = { scope.launch { drag.animateTo(0f) } },
                    ) { change, dx ->
                        change.consume()
                        scope.launch { drag.snapTo(drag.value + dx) }
                    }
                },
            )
            .padding(Space.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(wp.name, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "wpName", modifier = Modifier.weight(1f)) { n ->
                Text(n, style = MaterialTheme.typography.titleSmall, color = c.onGradient.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (canSwipe) Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.semantics { contentDescription = "Workplace ${index + 1} of ${workplaces.size}. Swipe the card to switch." }) {
                workplaces.forEachIndexed { i, _ ->
                    val on = i == index
                    val w by animateDpAsState(if (on) 16.dp else 6.dp, label = "dot")
                    Box(Modifier.height(6.dp).width(w).clip(Radius.Pill).background(c.onGradient.copy(alpha = if (on) 0.95f else 0.35f)))
                }
            }
        }
        Spacer(Modifier.height(Space.md))
        Column(Modifier.clickable(interactionSource = null, indication = null, enabled = available != null, onClickLabel = "Show how Available is worked out", onClick = onBreakdown)) {
            if (available == null) {
                Box(Modifier.padding(vertical = 10.dp).size(width = 190.dp, height = 48.dp).clip(Radius.Input).background(c.onGradient.copy(alpha = 0.14f)))
            } else {
                AnimatedContent(
                    targetState = wp.id to available,
                    transitionSpec = {
                        if (initialState.first != targetState.first) fadeIn(tween(260)) togetherWith fadeOut(tween(140))
                        else {
                            val up = targetState.second > initialState.second
                            (slideInVertically(tween(260)) { if (up) it / 2 else -it / 2 } + fadeIn(tween(260)))
                                .togetherWith(slideOutVertically(tween(200)) { if (up) -it / 2 else it / 2 } + fadeOut(tween(160)))
                        }
                    },
                    label = "balance",
                ) { (_, amount) -> AmountText(amount, style = MaterialTheme.typography.displayLarge, color = c.onGradient) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Available", style = MaterialTheme.typography.bodyLarge, color = c.onGradient.copy(alpha = 0.85f))
                Icon(Icons.Rounded.Info, contentDescription = null, tint = c.onGradient.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(Space.lg))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            CardButton("Expense", Icons.Rounded.Remove, onExpense, Modifier.weight(1f), filled = true)
            CardButton("Income", Icons.Rounded.Add, onIncome, Modifier.weight(1f), filled = false)
        }
    }
}

@Composable
private fun CardButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier, filled: Boolean) {
    val c = Cashflow.colors
    val fg = if (filled) c.gradient.getOrElse(1) { c.brand } else c.onGradient
    Row(
        modifier.height(48.dp).clip(Radius.Pill)
            .background(if (filled) c.onGradient else c.onGradient.copy(alpha = 0.16f))
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, color = fg)
    }
}
