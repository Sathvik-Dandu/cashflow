package com.cashflow.app.feature.ledger

import androidx.compose.foundation.layout.width
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cashflow.app.core.ui.components.ListSkeleton
import com.cashflow.app.core.ui.components.LoadErrorCard
import com.cashflow.app.core.ui.components.PullableArea
import com.cashflow.app.core.ui.components.RefreshBox
import com.cashflow.app.core.ui.components.AmountSign
import com.cashflow.app.core.ui.components.AmountText
import com.cashflow.app.core.ui.components.CashflowTextField
import com.cashflow.app.core.ui.components.Group
import com.cashflow.app.core.ui.components.GroupDivider
import com.cashflow.app.core.ui.components.GroupRow
import com.cashflow.app.core.ui.components.PrimaryButton
import com.cashflow.app.core.ui.components.SecondaryButton
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Space
import com.cashflow.app.data.ledger.TxType
import com.cashflow.app.feature.main.CashflowSheet
import com.cashflow.app.feature.main.SheetTitle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun HistoryScreen(vm: LedgerViewModel, onBack: (() -> Unit)?, onManageCategories: () -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    val filter by vm.historyFilter.collectAsStateWithLifecycle()
    val list by vm.history.collectAsStateWithLifecycle()
    var sheet by rememberSaveable { mutableStateOf<String?>(null) } // "category" | "dates"
    var sortOpen by remember { mutableStateOf(false) }
    val c = Cashflow.colors

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = Space.gutter - 12.dp, end = Space.gutter - 12.dp, top = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                else Spacer(Modifier.width(8.dp))
                Text("History", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).padding(start = 4.dp))
                IconButton(onClick = { vm.startAdd(TxType.EXPENSE) }) { Icon(Icons.Rounded.Add, contentDescription = "Add transaction", tint = c.brand) }
            }

            CashflowTextField(
                value = filter.query,
                onValueChange = { q -> vm.updateFilter { it.copy(query = q) } },
                label = "Search description, category or amount",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                trailingIcon = {
                    if (filter.query.isNotEmpty()) IconButton(onClick = { vm.updateFilter { it.copy(query = "") } }) { Icon(Icons.Rounded.Close, "Clear search") }
                    else Icon(Icons.Rounded.Search, null)
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.gutter),
            )
            Spacer(Modifier.height(Space.sm))

            LazyRow(contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                item { Pill("All", filter.type == TypeFilter.ALL, { vm.updateFilter { it.copy(type = TypeFilter.ALL) } }) }
                item { Pill("Expenses", filter.type == TypeFilter.EXPENSE, { vm.updateFilter { it.copy(type = TypeFilter.EXPENSE) } }) }
                item { Pill("Income", filter.type == TypeFilter.INCOME, { vm.updateFilter { it.copy(type = TypeFilter.INCOME) } }) }
                item {
                    val label = when (val cf = filter.category) {
                        CategoryFilter.Any -> "Category"
                        CategoryFilter.Uncategorized -> UNCATEGORIZED
                        is CategoryFilter.Only -> data.categoriesById[cf.id]?.name ?: "Category"
                    }
                    Pill(label, filter.category != CategoryFilter.Any, { sheet = "category" }, trailing = { Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(16.dp)) })
                }
                item {
                    Pill(
                        filter.range?.let { rangeLabel(it) } ?: "Dates", filter.range != null, { sheet = "dates" },
                        leading = { Icon(Icons.Rounded.CalendarToday, null, Modifier.size(14.dp)) },
                    )
                }
                item {
                    Box {
                        Pill(
                            filter.sort.label, filter.sort != SortOrder.NEWEST, { sortOpen = true },
                            leading = { Icon(Icons.AutoMirrored.Rounded.Sort, null, Modifier.size(16.dp)) },
                        )
                        DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                            SortOrder.entries.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(s.label) },
                                    onClick = { vm.updateFilter { it.copy(sort = s) }; sortOpen = false },
                                    trailingIcon = { if (s == filter.sort) Icon(Icons.Rounded.Check, null, tint = c.brand) },
                                )
                            }
                        }
                    }
                }
            }

            val refreshing by vm.refreshing.collectAsStateWithLifecycle()
            RefreshBox(refreshing, { vm.refresh() }, Modifier.fillMaxSize()) {
            when {
                !data.loaded -> ListSkeleton()
                data.error != null -> PullableArea { LoadErrorCard(data.error!!, onRetry = { vm.refresh() }, modifier = Modifier.padding(Space.gutter)) }
                data.transactions.isEmpty() -> PullableArea { EmptyHistory(
                    "No transactions yet",
                    "Add your first income or expense and it shows up here.",
                ) { PrimaryButton("Add expense", onClick = { vm.startAdd(TxType.EXPENSE) }, icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth()) } }
                list.isEmpty() -> PullableArea {
                    EmptyHistory("Nothing matches", "Try a different search, or clear the filters.") {
                        SecondaryButton("Clear filters", onClick = { vm.updateFilter { HistoryFilter(sort = it.sort) } }, modifier = Modifier.fillMaxWidth())
                    }
                }
                else -> {
                    val chronological = filter.sort == SortOrder.NEWEST || filter.sort == SortOrder.OLDEST
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, bottom = Space.xl)) {
                        item(key = "summary") {
                            val t = totals(list)
                            Row(Modifier.fillMaxWidth().padding(top = Space.md, start = 4.dp, end = 4.dp), horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
                                SummaryFigure("In", t.income, c.income, AmountSign.PLUS)
                                SummaryFigure("Out", t.expenses, MaterialTheme.colorScheme.onBackground, AmountSign.MINUS)
                                Spacer(Modifier.weight(1f))
                                Text(
                                    if (list.size == 1) "1 entry" else "${list.size} entries",
                                    style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                                    modifier = Modifier.align(Alignment.Bottom),
                                )
                            }
                        }
                        if (chronological) {
                            groupByDay(list).forEach { (day, txs) ->
                                item(key = "day-$day") {
                                    Column(Modifier.animateItem()) {
                                        val net = totals(txs).net
                                        DayHeader(dayLabel(day)) {
                                            AmountText(net, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, sign = if (net.isPositive) AmountSign.PLUS else AmountSign.AUTO)
                                        }
                                        Group(Modifier.animateContentSize()) {
                                            txs.forEachIndexed { i, tx ->
                                                if (i > 0) GroupDivider()
                                                TransactionRow(tx, data.categoryName(tx.categoryId), onClick = { vm.startEdit(tx) })
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            item(key = "spacer") { Spacer(Modifier.height(Space.sm)) }
                            item(key = "flat") {
                                Group(Modifier.animateContentSize().animateItem()) {
                                    list.forEachIndexed { i, tx ->
                                        if (i > 0) GroupDivider()
                                        TransactionRow(tx, data.categoryName(tx.categoryId), onClick = { vm.startEdit(tx) }, showDate = true)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }

    when (sheet) {
        "category" -> CategoryFilterSheet(
            data = data,
            type = filter.type,
            selected = filter.category,
            onPick = { cf -> vm.updateFilter { it.copy(category = cf) }; sheet = null },
            onManage = { sheet = null; onManageCategories() },
            onDismiss = { sheet = null },
        )
        "dates" -> DateRangeDialog(
            range = filter.range,
            onPick = { r -> vm.updateFilter { it.copy(range = r) }; sheet = null },
            onDismiss = { sheet = null },
        )
    }
}

@Composable
private fun SummaryFigure(label: String, amount: com.cashflow.app.core.money.Paise, color: androidx.compose.ui.graphics.Color, sign: AmountSign) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Cashflow.colors.textSecondary)
        AmountText(amount, style = MaterialTheme.typography.titleMedium, color = if (amount.isZero) MaterialTheme.colorScheme.onBackground else color, sign = if (amount.isZero) AmountSign.AUTO else sign)
    }
}

@Composable
private fun EmptyHistory(title: String, body: String, action: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.gutter, vertical = Space.xxl)) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(Space.xxs))
        Text(body, style = MaterialTheme.typography.bodyLarge, color = Cashflow.colors.textSecondary)
        Spacer(Modifier.height(Space.lg))
        action()
    }
}

@Composable
private fun CategoryFilterSheet(
    data: LedgerData,
    type: TypeFilter,
    selected: CategoryFilter,
    onPick: (CategoryFilter) -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Cashflow.colors
    val cats = data.categories.filter {
        when (type) {
            TypeFilter.ALL -> true
            TypeFilter.INCOME -> it.type == TxType.INCOME
            TypeFilter.EXPENSE -> it.type == TxType.EXPENSE
        }
    }
    CashflowSheet(onDismiss) {
        SheetTitle("Filter by category")
        Group {
            val check: @Composable (Boolean) -> Unit = { on -> if (on) Icon(Icons.Rounded.Check, "Selected", tint = c.brand) }
            GroupRow("Any category", onClick = { onPick(CategoryFilter.Any) }) { check(selected == CategoryFilter.Any) }
            GroupDivider()
            GroupRow(UNCATEGORIZED, onClick = { onPick(CategoryFilter.Uncategorized) }) { check(selected == CategoryFilter.Uncategorized) }
            cats.forEach { cat ->
                GroupDivider()
                GroupRow(
                    cat.name,
                    subtitle = if (type == TypeFilter.ALL) (if (cat.type == TxType.INCOME) "Income" else "Expense") else null,
                    onClick = { onPick(CategoryFilter.Only(cat.id)) },
                ) { check(selected == CategoryFilter.Only(cat.id)) }
            }
        }
        Spacer(Modifier.height(Space.sm))
        Group { GroupRow("Manage categories", onClick = onManage, leading = { Icon(Icons.Rounded.Tune, null, tint = c.textSecondary) }) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRangeDialog(range: DayRange?, onPick: (DayRange?) -> Unit, onDismiss: () -> Unit) {
    fun LocalDate.utc() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    fun Long.day() = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
    val today = LocalDate.now()
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = range?.from?.utc(),
        initialSelectedEndDateMillis = range?.to?.utc(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today.utc()
            override fun isSelectableYear(year: Int) = year <= today.year
        },
    )
    val brand = Cashflow.colors.brand
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val from = state.selectedStartDateMillis?.day()
                val to = state.selectedEndDateMillis?.day() ?: from
                onPick(if (from != null && to != null) DayRange(from, to) else null)
            }) { Text("Apply", color = brand) }
        },
        dismissButton = {
            Row {
                if (range != null) TextButton(onClick = { onPick(null) }) { Text("All dates") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
        colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
    ) {
        DateRangePicker(
            state = state,
            showModeToggle = false,
            title = { Text("Choose dates", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = Space.lg, top = Space.md)) },
            colors = DatePickerDefaults.colors(
                containerColor = MaterialTheme.colorScheme.background,
                selectedDayContainerColor = brand,
                dayInSelectionRangeContainerColor = brand.copy(alpha = 0.12f),
                todayDateBorderColor = brand,
                todayContentColor = brand,
            ),
            modifier = Modifier.weight(1f),
        )
    }
}

