package com.cashflow.app.feature.lending

import androidx.compose.foundation.layout.width
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cashflow.app.core.money.Paise
import com.cashflow.app.core.money.toInr
import com.cashflow.app.core.ui.components.ListSkeleton
import com.cashflow.app.core.ui.components.LoadErrorCard
import com.cashflow.app.core.ui.components.PullableArea
import com.cashflow.app.core.ui.components.RefreshBox
import com.cashflow.app.core.ui.components.AmountText
import com.cashflow.app.core.ui.components.CashflowTextField
import com.cashflow.app.core.ui.components.Group
import com.cashflow.app.core.ui.components.GroupDivider
import com.cashflow.app.core.ui.components.GroupRow
import com.cashflow.app.core.ui.components.InitialsBadge
import com.cashflow.app.core.ui.components.PrimaryButton
import com.cashflow.app.core.ui.components.SecondaryButton
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.NumeralFont
import com.cashflow.app.core.ui.theme.Space
import com.cashflow.app.feature.ledger.Pill

@Composable
fun LendingScreen(vm: OwedViewModel, onBack: (() -> Unit)?, onOpen: (String) -> Unit, header: @Composable () -> Unit = {}, title: String? = null) {
    val data by vm.data.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val list by vm.visible.collectAsStateWithLifecycle()
    var mode by rememberSaveable { mutableIntStateOf(0) } // 0 records, 1 people
    var sortOpen by remember { mutableStateOf(false) }
    val c = Cashflow.colors
    val t = vm.terms

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = Space.gutter - 12.dp, end = Space.gutter - 12.dp, top = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                else Spacer(Modifier.width(8.dp))
                Text(title ?: t.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).padding(start = 4.dp))
                IconButton(onClick = { vm.startAdd() }) { Icon(Icons.Rounded.Add, contentDescription = t.add, tint = c.brand) }
            }

            header()
            val refreshing by vm.refreshing.collectAsStateWithLifecycle()
            RefreshBox(refreshing, { vm.refresh() }, Modifier.fillMaxSize()) {
            when {
                !data.loaded -> ListSkeleton()
                data.error != null -> PullableArea { LoadErrorCard(data.error!!, onRetry = { vm.refresh() }, modifier = Modifier.padding(Space.gutter)) }
                data.lendings.isEmpty() -> PullableArea { EmptyLending(t) { vm.startAdd() } }
                else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, bottom = Space.xl)) {
                    item(key = "summary") { Summary(t, data.totals.outstanding, data.totals.amount, data.totals.repaid, data.totals.open) }
                    item(key = "mode") {
                        Segmented(listOf("Records", "People"), mode, { mode = it }, Modifier.padding(top = Space.lg, bottom = Space.sm))
                    }
                    if (mode == 0) {
                        item(key = "search") {
                            CashflowTextField(
                                value = filter.query,
                                onValueChange = { q -> vm.updateFilter { it.copy(query = q) } },
                                label = "Search name, note or amount",
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                trailingIcon = {
                                    if (filter.query.isNotEmpty()) IconButton(onClick = { vm.updateFilter { it.copy(query = "") } }) { Icon(Icons.Rounded.Close, "Clear search") }
                                    else Icon(Icons.Rounded.Search, null)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        item(key = "filters") {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(Space.xs),
                                contentPadding = PaddingValues(vertical = Space.sm),
                                modifier = Modifier.padding(horizontal = 0.dp),
                            ) {
                                filter.person?.let { key ->
                                    item(key = "person") {
                                        val name = data.people.firstOrNull { it.key == key }?.name ?: key
                                        Pill(name, true, { vm.updateFilter { it.copy(person = null) } }, trailing = { Icon(Icons.Rounded.Close, "Show everyone", Modifier.size(14.dp)) })
                                    }
                                }
                                StatusFilter.entries.forEach { s ->
                                    item(key = s.name) { Pill(t.filterLabel(s), filter.status == s, { vm.updateFilter { it.copy(status = s) } }) }
                                }
                                item(key = "sort") {
                                    Box {
                                        Pill(
                                            filter.sort.label, filter.sort != LendingSort.NEWEST, { sortOpen = true },
                                            leading = { Icon(Icons.AutoMirrored.Rounded.Sort, null, Modifier.size(16.dp)) },
                                        )
                                        DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                                            LendingSort.entries.forEach { s ->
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
                        }
                        if (list.isEmpty()) {
                            item(key = "none") {
                                Column(Modifier.fillMaxWidth().padding(vertical = Space.xl), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        if (filter.status == StatusFilter.OPEN && filter.query.isBlank() && filter.person == null) "Nothing open right now" else "Nothing matches",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Spacer(Modifier.height(Space.md))
                                    SecondaryButton("Show all records", onClick = { vm.updateFilter { LendingFilter(status = StatusFilter.ALL, sort = it.sort) } })
                                }
                            }
                        } else {
                            item(key = "list") {
                                Group(Modifier.animateContentSize().animateItem()) {
                                    list.forEachIndexed { i, l ->
                                        if (i > 0) GroupDivider()
                                        LendingRow(l, t, onClick = { onOpen(l.id) })
                                    }
                                }
                            }
                        }
                    } else {
                        item(key = "people") {
                            Group(Modifier.animateItem()) {
                                data.people.forEachIndexed { i, p ->
                                    if (i > 0) GroupDivider()
                                    GroupRow(
                                        p.name,
                                        subtitle = when {
                                            p.open == 0 -> t.personAllBack
                                            p.records == 1 -> "1 record"
                                            else -> "${p.open} open of ${p.records}"
                                        },
                                        leading = {
                                            InitialsBadge(
                                                p.name,
                                                background = if (p.outstanding.isZero) c.incomeTint else c.pendingTint,
                                                color = if (p.outstanding.isZero) c.income else c.pending,
                                            )
                                        },
                                        onClick = {
                                            vm.updateFilter { LendingFilter(person = p.key, status = StatusFilter.ALL, sort = it.sort) }
                                            mode = 0
                                        },
                                    ) {
                                        Column(horizontalAlignment = Alignment.End) {
                                            AmountText(p.outstanding, style = MaterialTheme.typography.titleMedium, color = if (p.outstanding.isZero) c.textSecondary else Color.Unspecified)
                                            Text("of ${p.lent.toInr()}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                        }
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.textFaint)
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
}

@Composable
private fun Summary(t: OwedTerms, outstanding: Paise, lent: Paise, repaid: Paise, open: Int) {
    val c = Cashflow.colors
    Column(Modifier.padding(top = Space.md)) {
        Text("Still to come back", style = MaterialTheme.typography.bodyLarge, color = c.textSecondary)
        AnimatedContent(outstanding, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }, label = "outstanding") { amount ->
            AmountText(amount, style = MaterialTheme.typography.displayMedium.copy(fontFamily = NumeralFont))
        }
        Spacer(Modifier.height(Space.sm))
        RepaidBar(if (lent.isZero) 0f else repaid.value.toFloat() / lent.value)
        Spacer(Modifier.height(Space.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
            Figure(t.amountLabel, lent, Color.Unspecified)
            Figure(t.backLabel, repaid, if (repaid.isZero) Color.Unspecified else c.income)
            Spacer(Modifier.weight(1f))
            Text(
                when (open) { 0 -> "All settled"; 1 -> "1 open"; else -> "$open open" },
                style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                modifier = Modifier.align(Alignment.Bottom),
            )
        }
    }
}

@Composable
private fun Figure(label: String, amount: Paise, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Cashflow.colors.textSecondary)
        AmountText(amount, style = MaterialTheme.typography.titleMedium, color = color)
    }
}

@Composable
private fun EmptyLending(t: OwedTerms, onAdd: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(Space.gutter).padding(top = Space.xl)) {
        Text(t.emptyTitle, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(Space.xs))
        Text(
            t.emptyBody,
            style = MaterialTheme.typography.bodyLarge, color = Cashflow.colors.textSecondary,
        )
        Spacer(Modifier.height(Space.lg))
        PrimaryButton(t.add, onClick = onAdd, icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth())
    }
}
