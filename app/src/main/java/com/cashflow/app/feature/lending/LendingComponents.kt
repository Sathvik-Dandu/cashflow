package com.cashflow.app.feature.lending

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cashflow.app.core.ui.components.AmountText
import com.cashflow.app.core.ui.components.InitialsBadge
import com.cashflow.app.core.ui.components.StatusPill
import com.cashflow.app.core.ui.components.StatusTone
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Radius
import com.cashflow.app.core.ui.theme.Space
import com.cashflow.app.data.lending.Lending
import com.cashflow.app.data.lending.LendingStatus
import com.cashflow.app.feature.ledger.SyncingMark

fun LendingStatus.tone() = when (this) {
    LendingStatus.PENDING -> StatusTone.PENDING
    LendingStatus.PARTIAL -> StatusTone.PARTIAL
    LendingStatus.REPAID -> StatusTone.SETTLED
}

/** One lending in a list: who, what for / when due, and what's still owed. */
@Composable
fun LendingRow(l: Lending, onClick: () -> Unit, showPerson: Boolean = true) {
    val c = Cashflow.colors
    val repaid = l.status == LendingStatus.REPAID
    val due = dueLabel(l)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Space.md, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        InitialsBadge(
            l.person,
            background = if (repaid) c.incomeTint else c.pendingTint,
            color = if (repaid) c.income else c.pending,
        )
        Column(Modifier.weight(1f)) {
            Text(
                if (showPerson) l.person else l.description.ifBlank { "Lent ${dateLabel(l.lentAtMillis)}" },
                style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (l.pending) SyncingMark()
                val sub = when {
                    due != null -> due
                    showPerson && l.description.isNotBlank() -> l.description
                    else -> "Lent ${dateLabel(l.lentAtMillis)}"
                }
                Text(
                    sub,
                    style = MaterialTheme.typography.bodySmall,
                    // Overdue reads in the brand colour: a nudge, not an error.
                    color = if (isOverdue(l)) c.brand else c.textSecondary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            AmountText(
                if (repaid) l.amount else l.outstanding,
                style = MaterialTheme.typography.titleMedium,
                color = if (repaid) c.textSecondary else Color.Unspecified,
            )
            StatusPill(
                when (l.status) {
                    LendingStatus.PENDING -> "Pending"
                    LendingStatus.PARTIAL -> "Part repaid"
                    LendingStatus.REPAID -> "Repaid"
                },
                l.status.tone(), Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** A thin bar showing how much has come back. */
@Composable
fun RepaidBar(fraction: Float, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    val c = Cashflow.colors
    val fill by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(500), label = "repaid")
    Box(modifier.fillMaxWidth().height(height).clip(Radius.Pill).background(c.line)) {
        if (fill > 0f) Box(Modifier.fillMaxWidth(fill).fillMaxHeight().clip(Radius.Pill).background(c.income))
    }
}

/** Two-option segmented switch with a sliding thumb (Records | People). */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Cashflow.colors
    BoxWithConstraints(modifier.fillMaxWidth().height(44.dp).clip(Radius.Pill).background(c.group).padding(4.dp)) {
        val each = maxWidth / options.size
        val offset by animateDpAsState(each * selected, spring(dampingRatio = 0.85f, stiffness = 600f), label = "thumb")
        Box(Modifier.offset(x = offset).width(each).fillMaxHeight().clip(Radius.Pill).background(MaterialTheme.colorScheme.background))
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEachIndexed { i, label ->
                val color by animateColorAsState(if (i == selected) MaterialTheme.colorScheme.onBackground else c.textSecondary, label = "seg")
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(Radius.Pill)
                        .clickable(role = Role.Tab) { onSelect(i) }
                        .semantics { this.selected = i == selected },
                    contentAlignment = Alignment.Center,
                ) { Text(label, style = MaterialTheme.typography.labelLarge, color = color) }
            }
        }
    }
}
