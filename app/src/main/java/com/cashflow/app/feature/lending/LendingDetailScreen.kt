package com.cashflow.app.feature.lending

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cashflow.app.core.ui.components.AmountSign
import com.cashflow.app.core.ui.components.AmountText
import com.cashflow.app.core.ui.components.Group
import com.cashflow.app.core.ui.components.GroupDivider
import com.cashflow.app.core.ui.components.GroupHeading
import com.cashflow.app.core.ui.components.GroupRow
import com.cashflow.app.core.ui.components.PrimaryButton
import com.cashflow.app.core.ui.components.QuietButton
import com.cashflow.app.core.ui.components.SecondaryButton
import com.cashflow.app.core.ui.components.StatusPill
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.NumeralFont
import com.cashflow.app.core.ui.theme.Space
import com.cashflow.app.data.lending.Lending
import com.cashflow.app.data.lending.LendingStatus
import com.cashflow.app.data.lending.Repayment
import com.cashflow.app.feature.ledger.SyncingMark
import com.cashflow.app.feature.ledger.whenLabel

@Composable
fun LendingDetailScreen(vm: OwedViewModel, id: String, onBack: () -> Unit, onOpenExpense: (String) -> Unit = {}) {
    val data by vm.data.collectAsStateWithLifecycle()
    val repayments by vm.repayments.collectAsStateWithLifecycle()
    val lending = data.byId[id]
    val c = Cashflow.colors
    val t = vm.terms
    var confirmUndo by remember { mutableStateOf(false) }

    LaunchedEffect(id) { vm.open(id) }
    // Deleted (here or on another phone): nothing left to show.
    // Gone (deleted here or elsewhere): leave. A failed read is not "gone".
    LaunchedEffect(data.loaded, lending == null) { if (data.loaded && data.error == null && lending == null) onBack() }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = Space.gutter - 12.dp, end = Space.gutter - 12.dp, top = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Spacer(Modifier.weight(1f))
                if (lending != null) IconButton(onClick = { vm.startEdit(lending) }) { Icon(Icons.Rounded.Edit, contentDescription = t.editTitle) }
            }
            if (lending == null) return@Column
            LazyColumn(contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, bottom = Space.xl)) {
                item(key = "head") { Header(lending, t) }
                if (!lending.isSettled) {
                    item(key = "action") {
                        Column(Modifier.animateItem()) {
                            PrimaryButton(
                                "Record ${t.paymentNoun}", onClick = { vm.startRepayment(lending) }, icon = Icons.Rounded.Add,
                                modifier = Modifier.fillMaxWidth().padding(top = Space.lg),
                            )
                            if (vm is OnBehalfViewModel) {
                                SecondaryButton(
                                    "Move to expenses", onClick = { vm.startConvert(lending) },
                                    modifier = Modifier.fillMaxWidth().padding(top = Space.sm),
                                )
                            }
                        }
                    }
                }
                item(key = "info") {
                    Info(lending, t, onOpenExpense = { lending.linkedExpenseId?.let(onOpenExpense) }, onUndoMove = { confirmUndo = true })
                }
                item(key = "repayments-head") {
                    Column(Modifier.animateItem()) {
                        Spacer(Modifier.height(Space.lg))
                        GroupHeading(if (repayments.isEmpty()) "${t.payment}s" else "${t.payment}s (${repayments.size})")
                    }
                }
                item(key = "repayments") {
                    Group(Modifier.animateContentSize().animateItem()) {
                        if (repayments.isEmpty()) {
                            Text(
                                t.nothingBackYet,
                                style = MaterialTheme.typography.bodyMedium, color = c.textSecondary,
                                modifier = Modifier.padding(Space.md),
                            )
                        }
                        repayments.forEachIndexed { i, p ->
                            if (i > 0) GroupDivider()
                            RepaymentRow(p, t, onClick = { vm.startEditRepayment(lending, p) })
                        }
                    }
                }
            }
        }
    }

    if (confirmUndo && lending != null && vm is OnBehalfViewModel) {
        UndoConversionDialog(lending, onConfirm = { confirmUndo = false; vm.undoConversion(lending) }, onDismiss = { confirmUndo = false })
    }
}

@Composable
private fun Header(l: Lending, t: OwedTerms) {
    val c = Cashflow.colors
    val repaid = l.status == LendingStatus.REPAID
    val moved = l.status == LendingStatus.CONVERTED
    Column(Modifier.padding(top = Space.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(l.person, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (l.pending) SyncingMark()
        }
        if (l.description.isNotBlank()) {
            Text(l.description, style = MaterialTheme.typography.bodyLarge, color = c.textSecondary)
        }
        Spacer(Modifier.height(Space.lg))
        AnimatedContent(
            when {
                repaid -> l.amount
                moved -> l.converted
                else -> l.outstanding
            },
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "owed",
        ) { amount ->
            AmountText(amount, style = MaterialTheme.typography.displayMedium.copy(fontFamily = NumeralFont), color = if (repaid) c.income else Color.Unspecified)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(
                when {
                    repaid -> t.backInFull
                    moved -> "Counted as your expense"
                    else -> "Still to come back"
                },
                style = MaterialTheme.typography.bodyLarge, color = c.textSecondary,
            )
            StatusPill(t.statusLabel(l.status), l.status.tone())
        }
        Spacer(Modifier.height(Space.md))
        RepaidBar(if (l.amount.isZero) 0f else l.repaid.value.toFloat() / l.amount.value)
        Spacer(Modifier.height(Space.xs))
        Row {
            Text("${t.backLabel} ", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            AmountText(l.repaid, style = MaterialTheme.typography.bodySmall, color = if (l.repaid.isZero) c.textSecondary else c.income)
            Spacer(Modifier.weight(1f))
            Text("${t.amountLabel} ", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            AmountText(l.amount, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Info(l: Lending, t: OwedTerms, onOpenExpense: () -> Unit, onUndoMove: () -> Unit) {
    val c = Cashflow.colors
    Column {
        Spacer(Modifier.height(Space.lg))
        if (l.converted.isPositive) {
            Group {
                GroupRow("Moved to expenses", subtitle = "Tap to see the expense", onClick = onOpenExpense) {
                    AmountText(l.converted, style = MaterialTheme.typography.bodyLarge)
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.textFaint)
                }
            }
            QuietButton("Undo move", onClick = onUndoMove, modifier = Modifier.padding(top = 2.dp))
            Spacer(Modifier.height(Space.sm))
        }
        Group {
            GroupRow(t.dateLabel) { Text(whenLabel(l.lentAtMillis), style = MaterialTheme.typography.bodyMedium, color = c.textSecondary) }
            GroupDivider()
            GroupRow("Due back") {
                val due = dueLabel(l)
                Text(
                    when {
                        l.dueAtMillis == null -> "No due date"
                        due != null -> due
                        else -> dateLabel(l.dueAtMillis)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isOverdue(l)) c.brand else c.textSecondary,
                )
            }
            if (l.notes.isNotBlank()) {
                GroupDivider()
                Column(Modifier.fillMaxWidth().padding(horizontal = Space.md, vertical = 14.dp)) {
                    Text("Notes", style = MaterialTheme.typography.bodyLarge)
                    Text(l.notes, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun RepaymentRow(p: Repayment, t: OwedTerms, onClick: () -> Unit) {
    val c = Cashflow.colors
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Space.md, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(c.incomeTint), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Rounded.CallReceived, contentDescription = null, tint = c.income, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(p.note.ifBlank { t.payment }, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (p.pending) SyncingMark()
                Text(whenLabel(p.paidAtMillis), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
        }
        AmountText(p.amount, style = MaterialTheme.typography.titleMedium, color = c.income, sign = AmountSign.PLUS)
    }
}
