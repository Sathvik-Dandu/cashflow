package com.cashflow.app.feature.lending

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.cashflow.app.core.money.toInr
import com.cashflow.app.core.ui.components.AmountText
import com.cashflow.app.core.ui.components.BannerTone
import com.cashflow.app.core.ui.components.CashflowTextField
import com.cashflow.app.core.ui.components.Group
import com.cashflow.app.core.ui.components.GroupDivider
import com.cashflow.app.core.ui.components.GroupRow
import com.cashflow.app.core.ui.components.MessageBanner
import com.cashflow.app.core.ui.components.PrimaryButton
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Space
import com.cashflow.app.data.ledger.Category
import com.cashflow.app.data.ledger.MAX_DESCRIPTION
import com.cashflow.app.data.ledger.TxType
import com.cashflow.app.data.lending.Lending
import com.cashflow.app.feature.ledger.DateDialog
import com.cashflow.app.feature.ledger.Pill
import com.cashflow.app.feature.ledger.TimeDialog
import com.cashflow.app.feature.ledger.UNCATEGORIZED
import com.cashflow.app.feature.ledger.dayLabel
import com.cashflow.app.feature.ledger.localDate
import com.cashflow.app.feature.ledger.timeLabel
import com.cashflow.app.feature.main.CashflowSheet
import com.cashflow.app.feature.main.SheetTitle

/**
 * Transfer to Expense: what's still owed on a paid-on-behalf record becomes an expense. Shows the
 * three figures, lets you word and categorise the expense, then asks once more before moving it.
 */
@Composable
fun ConvertSheet(
    state: ConvertState,
    record: Lending,
    categories: List<Category>,
    onChange: ((ConvertState) -> ConvertState) -> Unit,
    onRequest: () -> Unit,
    onConfirm: () -> Unit,
    onCancelConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Cashflow.colors
    val haptics = LocalHapticFeedback.current
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    val amount = record.outstanding

    CashflowSheet(onDismiss) {
        SheetTitle("Move to expenses")
        Text(
            "If ${record.person} won't be paying back the rest, count it as your own spending. " +
                "It becomes an expense and this record is closed. Your Available balance stays the same.",
            style = MaterialTheme.typography.bodyMedium, color = c.textSecondary,
        )
        Spacer(Modifier.height(Space.md))

        Group {
            GroupRow("Paid") { AmountText(record.amount, style = MaterialTheme.typography.bodyLarge) }
            GroupDivider()
            GroupRow("Reimbursed") {
                AmountText(record.repaid, style = MaterialTheme.typography.bodyLarge, color = if (record.repaid.isZero) c.textSecondary else c.income)
            }
            GroupDivider()
            GroupRow("Becomes an expense") { AmountText(amount, style = MaterialTheme.typography.titleMedium) }
        }
        Spacer(Modifier.height(Space.lg))

        CashflowTextField(
            value = state.description,
            onValueChange = { v -> onChange { it.copy(description = v.take(MAX_DESCRIPTION)) } },
            label = "Description",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Space.md))

        Text("Category", style = MaterialTheme.typography.titleSmall, color = c.textSecondary)
        Spacer(Modifier.height(Space.xs))
        val expenseCategories = categories.filter { it.type == TxType.EXPENSE }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.xs), contentPadding = PaddingValues(end = Space.md)) {
            item(key = "none") { Pill(UNCATEGORIZED, selected = state.categoryId == null, onClick = { onChange { it.copy(categoryId = null) } }) }
            items(expenseCategories, key = { it.id }) { cat ->
                Pill(cat.name, selected = state.categoryId == cat.id, onClick = { onChange { it.copy(categoryId = cat.id) } })
            }
        }
        Spacer(Modifier.height(Space.md))

        Text("Expense date", style = MaterialTheme.typography.titleSmall, color = c.textSecondary)
        Spacer(Modifier.height(Space.xs))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            Pill(dayLabel(localDate(state.occurredAtMillis)), selected = false, onClick = { picking = "date" }, leading = { Icon(Icons.Rounded.CalendarToday, null, Modifier.size(16.dp)) })
            Pill(timeLabel(state.occurredAtMillis), selected = false, onClick = { picking = "time" }, leading = { Icon(Icons.Rounded.Schedule, null, Modifier.size(16.dp)) })
        }

        state.error?.let {
            Spacer(Modifier.height(Space.md))
            MessageBanner(it, BannerTone.ERROR)
        }
        Spacer(Modifier.height(Space.lg))
        PrimaryButton("Move ${amount.toInr()} to expenses", onClick = onRequest, modifier = Modifier.fillMaxWidth())
    }

    when (picking) {
        "date" -> DateDialog(state.occurredAtMillis, onPick = { t -> onChange { it.copy(occurredAtMillis = t) }; picking = null }, onDismiss = { picking = null })
        "time" -> TimeDialog(state.occurredAtMillis, onPick = { t -> onChange { it.copy(occurredAtMillis = t) }; picking = null }, onDismiss = { picking = null })
    }

    // The final confirmation, with the exact amount.
    if (state.confirming) {
        AlertDialog(
            onDismissRequest = onCancelConfirm,
            containerColor = MaterialTheme.colorScheme.background,
            title = { Text("Move ${amount.toInr()} to expenses?") },
            text = {
                Text(
                    "This adds a ${amount.toInr()} expense and closes the record for ${record.person}. " +
                        "You can undo it later from this record.",
                )
            },
            confirmButton = {
                TextButton(onClick = { haptics.performHapticFeedback(HapticFeedbackType.Confirm); onConfirm() }) {
                    Text("Move", color = c.brand)
                }
            },
            dismissButton = { TextButton(onClick = onCancelConfirm) { Text("Cancel") } },
        )
    }
}

/** Asks before taking a moved expense back out. */
@Composable
fun UndoConversionDialog(record: Lending, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val c = Cashflow.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        title = { Text("Undo the move?") },
        text = { Text("The ${record.converted.toInr()} expense is removed and ${record.person} owes ${record.converted.toInr()} again.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Undo move", color = c.brand) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Keep it") } },
    )
}
