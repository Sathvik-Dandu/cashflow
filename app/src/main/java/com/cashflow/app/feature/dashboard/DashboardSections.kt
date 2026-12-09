package com.cashflow.app.feature.dashboard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cashflow.app.core.money.Paise
import com.cashflow.app.core.money.toInr
import com.cashflow.app.core.ui.components.AmountSign
import com.cashflow.app.core.ui.components.AmountText
import com.cashflow.app.core.ui.components.Group
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Radius
import com.cashflow.app.core.ui.theme.Space
import com.cashflow.app.feature.main.CashflowSheet
import com.cashflow.app.feature.main.SheetTitle
import java.time.format.TextStyle
import java.util.Locale

/**
 * "December": what went out and came in this month, how it compares with last month, and where
 * the money went. Bars are drawn in Haldi, the thread colour, so they read as a ledger mark
 * rather than as good or bad.
 */
@Composable
fun MonthCard(summary: MonthSummary, onCategoryClick: (String?) -> Unit, modifier: Modifier = Modifier) {
    val c = Cashflow.colors
    val monthName = summary.month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    val lastName = summary.month.minusMonths(1).month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    Group(modifier) {
        Column(Modifier.padding(Space.md)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("Spent in $monthName", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    AmountText(summary.spent, style = MaterialTheme.typography.headlineMedium)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Earned", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    AmountText(
                        summary.earned,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (summary.earned.isZero) MaterialTheme.colorScheme.onBackground else c.income,
                        sign = if (summary.earned.isZero) AmountSign.AUTO else AmountSign.PLUS,
                    )
                }
            }
            comparison(summary, lastName)?.let {
                Spacer(Modifier.height(Space.xxs))
                Text(it, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
            if (summary.topCategories.isNotEmpty()) {
                Spacer(Modifier.height(Space.md))
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    summary.topCategories.forEach { share -> CategoryBar(share, onClick = { onCategoryClick(share.categoryId) }) }
                    if (summary.otherSpent.isPositive) {
                        val share = summary.otherSpent.value.toFloat() / summary.spent.value
                        CategoryBar(CategoryShare(OTHER_KEY, "Everything else", summary.otherSpent, share), onClick = null)
                    }
                }
            } else if (summary.spent.isZero) {
                Spacer(Modifier.height(Space.xs))
                Text("Nothing spent this month yet.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
        }
    }
}

private const val OTHER_KEY = "\u0000other"

private fun comparison(s: MonthSummary, lastName: String): String? {
    if (s.spentLastMonth.isZero) return null
    val diff = s.changeVsLastMonth
    return when {
        diff.isZero -> "Same as $lastName so far"
        diff.isPositive -> "${diff.toInr()} more than all of $lastName"
        else -> "${(-diff).toInr()} less than all of $lastName so far"
    }
}

@Composable
private fun CategoryBar(share: CategoryShare, onClick: (() -> Unit)?) {
    val c = Cashflow.colors
    val fill by animateFloatAsState(share.share.coerceIn(0.02f, 1f), tween(500), label = "bar")
    Column(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(interactionSource = null, indication = null, onClick = onClick) else Modifier),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                share.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (share.categoryId == null) c.textSecondary else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            Text("${Math.round(share.share * 100).coerceAtLeast(if (share.amount.isPositive) 1 else 0)}%", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            Spacer(Modifier.padding(start = Space.sm))
            AmountText(share.amount, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(Radius.Pill).background(MaterialTheme.colorScheme.background)) {
            Box(Modifier.fillMaxWidth(fill).fillMaxHeight().clip(Radius.Pill).background(if (share.categoryId == OTHER_KEY) c.line else c.thread))
        }
    }
}


/** Shows how the available balance is worked out, line by line. */
@Composable
fun BalanceBreakdownSheet(sheet: BalanceSheet, onDismiss: () -> Unit) {
    val c = Cashflow.colors
    val i = sheet.inputs
    CashflowSheet(onDismiss) {
        SheetTitle("How Available is worked out")
        Group {
            Column(Modifier.padding(horizontal = Space.md, vertical = Space.xs)) {
                Line("Opening balance", i.opening, AmountSign.AUTO)
                Line("Income", i.income, AmountSign.PLUS, c.income)
                Line("Lent money paid back", i.lendingRepaid, AmountSign.PLUS, c.income)
                Line("Expenses", i.expenses, AmountSign.MINUS)
                Line("Money lent", i.lent, AmountSign.MINUS)
                Line("Paid on behalf, not yet paid back", sheet.outstandingReimbursements, AmountSign.MINUS)
                HorizontalDivider(color = c.line, modifier = Modifier.padding(vertical = Space.xs))
                Row(Modifier.fillMaxWidth().padding(vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                    Text("Available", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    AmountText(sheet.available, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
        Spacer(Modifier.height(Space.md))
        Text(
            "Money you pay for someone else is held back until they pay you, or until you move it to expenses. Moving it never counts it twice.",
            style = MaterialTheme.typography.bodyMedium,
            color = c.textSecondary,
        )
    }
}

@Composable
private fun Line(label: String, amount: Paise, sign: AmountSign, color: Color = Color.Unspecified) {
    val zero = amount.isZero
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = if (zero) Cashflow.colors.textSecondary else Color.Unspecified, modifier = Modifier.weight(1f))
        AmountText(
            amount,
            style = MaterialTheme.typography.bodyLarge,
            color = if (zero) Cashflow.colors.textSecondary else color,
            sign = if (zero) AmountSign.AUTO else sign,
        )
    }
}
