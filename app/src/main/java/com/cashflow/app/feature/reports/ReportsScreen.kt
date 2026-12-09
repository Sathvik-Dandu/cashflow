package com.cashflow.app.feature.reports

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cashflow.app.core.money.Inr
import com.cashflow.app.core.money.Paise
import com.cashflow.app.core.ui.components.AmountSign
import com.cashflow.app.core.ui.components.AmountText
import com.cashflow.app.core.ui.components.Group
import com.cashflow.app.core.ui.components.GroupDivider
import com.cashflow.app.core.ui.components.GroupHeading
import com.cashflow.app.core.ui.components.GroupRow
import com.cashflow.app.core.ui.components.ListSkeleton
import com.cashflow.app.core.ui.components.LoadErrorCard
import com.cashflow.app.core.ui.components.RefreshBox
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Radius
import com.cashflow.app.core.ui.theme.Space
import com.cashflow.app.feature.ledger.CategoryFilter
import com.cashflow.app.feature.ledger.DayRange
import com.cashflow.app.feature.ledger.HistoryFilter
import com.cashflow.app.feature.ledger.LedgerViewModel
import com.cashflow.app.feature.ledger.TransactionRow
import com.cashflow.app.feature.ledger.TypeFilter
import com.cashflow.app.feature.lending.Segmented
import java.time.LocalDate
import java.time.format.TextStyle

/** Where the money went: spending over a month, quarter or year, by category, with the month-by-month table. */
@Composable
fun ReportsScreen(vm: LedgerViewModel, workplaceName: String, onOpenHistory: (HistoryFilter) -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    var kindIndex by rememberSaveable { mutableStateOf(0) }
    var startEpochDay by rememberSaveable { mutableStateOf(LocalDate.now().withDayOfMonth(1).toEpochDay()) }
    val kind = PeriodKind.entries[kindIndex]
    val period = ReportPeriod.containing(kind, LocalDate.ofEpochDay(startEpochDay))
    val current = ReportPeriod.containing(kind, LocalDate.now())
    val report = remember(data.transactions, data.categoriesById, period) { buildReport(data.transactions, data.categoriesById, period) }
    val c = Cashflow.colors

    fun go(p: ReportPeriod) { kindIndex = p.kind.ordinal; startEpochDay = p.start.toEpochDay() }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding()) {
            Column(Modifier.padding(start = Space.gutter, end = Space.gutter, top = Space.sm)) {
                Text("Reports", style = MaterialTheme.typography.headlineSmall)
                Text(workplaceName, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                Spacer(Modifier.height(Space.md))
                Segmented(PeriodKind.entries.map { it.label }, kindIndex, { i -> go(ReportPeriod.containing(PeriodKind.entries[i], period.start)) })
                Row(Modifier.fillMaxWidth().padding(top = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { go(period.shift(-1)) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous ${kind.label.lowercase()}") }
                    Text(period.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    val atLatest = !period.start.isBefore(current.start)
                    IconButton(onClick = { go(period.shift(1)) }, enabled = !atLatest) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next ${kind.label.lowercase()}", tint = if (atLatest) c.line else MaterialTheme.colorScheme.onBackground)
                    }
                }
            }

            RefreshBox(refreshing, { vm.refresh() }, Modifier.fillMaxSize()) {
                when {
                    !data.loaded -> ListSkeleton()
                    data.error != null -> LoadErrorCard(data.error!!, onRetry = { vm.refresh() }, modifier = Modifier.padding(Space.gutter))
                    else -> AnimatedContent(report, contentKey = { it.period }, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "report") { r ->
                        ReportBody(r, categoryName = data::categoryName, onOpenHistory = onOpenHistory, onOpenMonth = { m -> go(ReportPeriod(PeriodKind.MONTH, m.atDay(1))) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportBody(r: Report, categoryName: (String?) -> String, onOpenHistory: (HistoryFilter) -> Unit, onOpenMonth: (java.time.YearMonth) -> Unit) {
    val c = Cashflow.colors
    val range = DayRange(r.period.start, r.period.end.minusDays(1))
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.xs, bottom = Space.xl)) {
        item(key = "hero") { Hero(r) }
        if (r.isEmpty) {
            item(key = "empty") {
                Group(Modifier.padding(top = Space.lg)) {
                    Column(Modifier.fillMaxWidth().padding(Space.md)) {
                        Text("No records in ${r.period.label}", style = MaterialTheme.typography.titleMedium)
                        Text("Income and expenses you log for this period show up here.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    }
                }
            }
            return@LazyColumn
        }
        item(key = "trend") {
            Spacer(Modifier.height(Space.lg))
            GroupHeading(if (r.period.kind == PeriodKind.MONTH) "Spending by day" else if (r.period.kind == PeriodKind.QUARTER) "Spending by week" else "Spending by month")
            Group { TrendChart(r.buckets, Modifier.padding(Space.md)) }
        }
        item(key = "split") {
            Spacer(Modifier.height(Space.lg))
            GroupHeading("Money in and out")
            Group { InOutBars(r.earned, r.spent, Modifier.padding(Space.md)) }
        }
        if (r.categories.isNotEmpty()) item(key = "cats") {
            Spacer(Modifier.height(Space.lg))
            GroupHeading("Where it went")
            Group {
                r.categories.forEachIndexed { i, share ->
                    if (i > 0) GroupDivider()
                    CategoryBar(
                        share.name, share.amount, share.share, i,
                        onClick = {
                            onOpenHistory(
                                HistoryFilter(
                                    type = TypeFilter.EXPENSE,
                                    category = share.categoryId?.let { CategoryFilter.Only(it) } ?: CategoryFilter.Uncategorized,
                                    range = range,
                                ),
                            )
                        },
                    )
                }
            }
        }
        if (r.months.isNotEmpty()) item(key = "months") {
            Spacer(Modifier.height(Space.lg))
            GroupHeading("Month by month")
            Group {
                val rows = r.months.filter { !it.spent.isZero || !it.earned.isZero }
                if (rows.isEmpty()) GroupRow("Nothing logged this year")
                rows.forEachIndexed { i, m ->
                    if (i > 0) GroupDivider()
                    GroupRow(
                        "${m.month.month.getDisplayName(TextStyle.FULL, java.util.Locale.ENGLISH)}",
                        subtitle = "In ${Inr.format(m.earned)} · Out ${Inr.format(m.spent)}",
                        onClick = { onOpenMonth(m.month) },
                    ) {
                        AmountText(m.net, style = MaterialTheme.typography.titleMedium, color = if (m.net.isNegative) MaterialTheme.colorScheme.onBackground else c.income, sign = if (m.net.isZero) AmountSign.AUTO else if (m.net.isNegative) AmountSign.MINUS else AmountSign.PLUS)
                    }
                }
            }
        }
        if (r.biggest.isNotEmpty()) item(key = "biggest") {
            Spacer(Modifier.height(Space.lg))
            GroupHeading("Biggest expenses") {
                com.cashflow.app.core.ui.components.QuietButton("See all", onClick = { onOpenHistory(HistoryFilter(type = TypeFilter.EXPENSE, range = range, sort = com.cashflow.app.feature.ledger.SortOrder.HIGHEST)) })
            }
            Group {
                r.biggest.forEachIndexed { i, tx ->
                    if (i > 0) GroupDivider()
                    TransactionRow(tx, categoryName(tx.categoryId), onClick = { onOpenHistory(HistoryFilter(query = tx.description, range = range)) }, showDate = true)
                }
            }
        }
    }
}

/** The period's headline: spent, with earned and net beside it and the change from the period before. */
@Composable
private fun Hero(r: Report) {
    val c = Cashflow.colors
    Column(
        Modifier.fillMaxWidth().clip(Radius.Hero).background(Brush.linearGradient(c.gradient)).padding(Space.lg),
    ) {
        Text("Spent", style = MaterialTheme.typography.bodyMedium, color = c.onGradient.copy(alpha = 0.8f))
        AmountText(r.spent, style = MaterialTheme.typography.displayMedium, color = c.onGradient)
        val change = r.spentChange
        val note = when {
            r.spentBefore.isZero && r.spent.isZero -> "Nothing spent"
            r.spentBefore.isZero -> "Nothing spent in ${r.period.previousName}"
            change.isZero -> "Same as ${r.period.previousName}"
            change.isPositive -> "${Inr.format(change)} more than ${r.period.previousName}"
            else -> "${Inr.format(-change)} less than ${r.period.previousName}"
        }
        Text(note, style = MaterialTheme.typography.bodyMedium, color = c.onGradient.copy(alpha = 0.8f))
        Spacer(Modifier.height(Space.md))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            HeroFigure("Earned", r.earned, AmountSign.AUTO, Modifier.weight(1f))
            HeroFigure("Net", r.net, if (r.net.isZero) AmountSign.AUTO else if (r.net.isNegative) AmountSign.MINUS else AmountSign.PLUS, Modifier.weight(1f))
            HeroFigure("Records", null, AmountSign.AUTO, Modifier.weight(1f), count = r.count)
        }
    }
}

@Composable
private fun HeroFigure(label: String, amount: Paise?, sign: AmountSign, modifier: Modifier, count: Int = 0) {
    val c = Cashflow.colors
    Column(modifier.clip(Radius.Input).background(c.onGradient.copy(alpha = 0.12f)).padding(horizontal = Space.sm, vertical = Space.xs)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = c.onGradient.copy(alpha = 0.8f))
        if (amount != null) AmountText(amount, style = MaterialTheme.typography.titleMedium, color = c.onGradient, sign = sign)
        else Text(count.toString(), style = MaterialTheme.typography.titleMedium, color = c.onGradient)
    }
}

/** Bars of spending per bucket; the biggest is labelled so the scale reads without an axis. */
@Composable
private fun TrendChart(buckets: List<Bucket>, modifier: Modifier = Modifier) {
    val c = Cashflow.colors
    val max = buckets.maxOfOrNull { it.spent.value } ?: 0L
    val peak = buckets.maxByOrNull { it.spent.value }
    val grow by animateFloatAsState(1f, tween(500), label = "bars")
    val desc = if (peak == null || max == 0L) "No spending" else "Highest: ${Inr.format(peak.spent)} on ${peak.label}"
    Column(modifier.semantics { contentDescription = desc }) {
        if (peak != null && max > 0) {
            Text("Highest ${Inr.format(peak.spent)}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            Spacer(Modifier.height(Space.xs))
        }
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val n = buckets.size.coerceAtLeast(1)
            val slot = size.width / n
            val barW = (slot * 0.62f).coerceAtMost(28.dp.toPx())
            buckets.forEachIndexed { i, b ->
                val x = i * slot + (slot - barW) / 2
                drawRoundRect(c.line, Offset(x, 0f), Size(barW, size.height), CornerRadius(barW / 2))
                if (max > 0 && b.spent.value > 0) {
                    val h = (size.height * b.spent.value / max.toFloat()).coerceAtLeast(barW) * grow
                    drawRoundRect(if (b == peak) c.brand else c.brand.copy(alpha = 0.55f), Offset(x, size.height - h), Size(barW, h), CornerRadius(barW / 2))
                }
            }
        }
        Spacer(Modifier.height(Space.xs))
        Row(Modifier.fillMaxWidth()) {
            val step = when { buckets.size > 20 -> 7; buckets.size > 8 -> 3; else -> 1 }
            buckets.forEachIndexed { i, b ->
                Text(
                    if (i % step == 0) b.label else "",
                    style = MaterialTheme.typography.labelSmall, color = c.textFaint, maxLines = 1, softWrap = false,
                    overflow = TextOverflow.Visible, modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun InOutBars(earned: Paise, spent: Paise, modifier: Modifier = Modifier) {
    val c = Cashflow.colors
    val max = maxOf(earned.value, spent.value).coerceAtLeast(1)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        listOf(Triple("In", earned, c.income), Triple("Out", spent, c.brand)).forEach { (label, amount, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.width(36.dp))
                Box(Modifier.weight(1f).height(12.dp).clip(Radius.Pill).background(c.line)) {
                    Box(Modifier.fillMaxWidth(amount.value / max.toFloat()).height(12.dp).clip(Radius.Pill).background(color))
                }
                Box(Modifier.padding(start = Space.sm).width(104.dp), contentAlignment = Alignment.CenterEnd) {
                    AmountText(amount, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun CategoryBar(name: String, amount: Paise, share: Float, index: Int, onClick: () -> Unit) {
    val c = Cashflow.colors
    val tint = c.brand.copy(alpha = (1f - index * 0.14f).coerceAtLeast(0.35f))
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Space.md, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(tint))
            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = Space.xs))
            Text("${Math.round(share * 100)}%", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.padding(end = Space.sm))
            AmountText(amount, style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(Radius.Pill).background(c.line)) {
            Box(Modifier.fillMaxWidth(share.coerceIn(0.02f, 1f)).height(6.dp).clip(Radius.Pill).background(tint))
        }
    }
}
