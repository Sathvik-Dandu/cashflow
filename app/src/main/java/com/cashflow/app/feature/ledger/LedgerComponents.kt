package com.cashflow.app.feature.ledger

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cashflow.app.core.money.Inr
import com.cashflow.app.core.ui.components.AmountSign
import com.cashflow.app.core.ui.components.AmountText
import com.cashflow.app.core.ui.components.StatusPill
import com.cashflow.app.core.ui.components.StatusTone
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Radius
import com.cashflow.app.core.ui.theme.Space
import com.cashflow.app.data.ledger.Transaction
import com.cashflow.app.data.ledger.TxType

/**
 * One ledger line: direction badge, description over category, amount over time.
 * Income is leaf green with a plus; expenses are ink with a minus (never red).
 */
@Composable
fun TransactionRow(tx: Transaction, categoryName: String, onClick: () -> Unit, modifier: Modifier = Modifier, showDate: Boolean = false) {
    val c = Cashflow.colors
    val income = tx.type == TxType.INCOME
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Space.md, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(if (income) c.incomeTint else MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (income) Icons.AutoMirrored.Rounded.CallReceived else Icons.AutoMirrored.Rounded.CallMade,
                contentDescription = if (income) "Income" else "Expense",
                tint = if (income) c.income else c.expense,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(tx.title(), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (tx.pending) SyncingMark()
                Text(
                    categoryName,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (tx.categoryId == null) c.textFaint else c.textSecondary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (tx.isTransfer) StatusPill("From paid on behalf", StatusTone.NEUTRAL)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            AmountText(
                tx.amount,
                style = MaterialTheme.typography.titleMedium,
                color = if (income) c.income else c.expense,
                sign = if (income) AmountSign.PLUS else AmountSign.MINUS,
            )
            Text(
                if (showDate) whenLabel(tx.occurredAtMillis) else timeLabel(tx.occurredAtMillis),
                style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
            )
        }
    }
}

/** Small cloud-arrow shown while a record waits for the cloud to confirm it. */
@Composable
fun SyncingMark() {
    Icon(
        Icons.Rounded.CloudUpload,
        contentDescription = "Syncing",
        tint = Cashflow.colors.pending,
        modifier = Modifier.size(14.dp),
    )
}

/** Expense | Income segmented switch with a sliding thumb. */
@Composable
fun TypeToggle(type: TxType, onChange: (TxType) -> Unit, modifier: Modifier = Modifier) {
    val c = Cashflow.colors
    BoxWithConstraints(modifier.fillMaxWidth().height(48.dp).clip(Radius.Pill).background(c.group).padding(4.dp)) {
        val half = maxWidth / 2
        val offset by animateDpAsState(if (type == TxType.EXPENSE) 0.dp else half, spring(dampingRatio = 0.85f, stiffness = 600f), label = "thumb")
        Box(
            Modifier.offset(x = offset).width(half).fillMaxHeight().clip(Radius.Pill)
                .background(MaterialTheme.colorScheme.background),
        )
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            listOf(TxType.EXPENSE to "Expense", TxType.INCOME to "Income").forEach { (t, label) ->
                val active = t == type
                val color by animateColorAsState(
                    when {
                        !active -> c.textSecondary
                        t == TxType.INCOME -> c.income
                        else -> MaterialTheme.colorScheme.onBackground
                    },
                    label = "label",
                )
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(Radius.Pill)
                        .clickable(role = Role.Tab) { onChange(t) }
                        .semantics { selected = active },
                    contentAlignment = Alignment.Center,
                ) { Text(label, style = MaterialTheme.typography.labelLarge, color = color) }
            }
        }
    }
}

/** Rounded filter / choice pill. Filled ink when selected, Slate otherwise. */
@Composable
fun Pill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = Cashflow.colors
    val bg by animateColorAsState(if (selected) MaterialTheme.colorScheme.onBackground else c.group, label = "pill")
    val fg by animateColorAsState(if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground, label = "pillText")
    Row(
        modifier.clip(Radius.Pill).background(bg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
            .semantics { this.selected = selected; contentDescription = text },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Icons follow the text colour, so they stay visible on a selected (ink) pill.
        CompositionLocalProvider(LocalContentColor provides fg) {
            leading?.invoke()
            Text(text, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1)
            trailing?.invoke()
        }
    }
}

/** Small section label above a list, e.g. "Today" with the day's net on the right. */
@Composable
fun DayHeader(label: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = Space.md, bottom = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = Cashflow.colors.textSecondary, modifier = Modifier.weight(1f))
        trailing()
    }
}

/**
 * Shows "125000.5" as "1,25,000.5" while typing. The stored text keeps no commas,
 * so parsing and the cursor stay simple.
 */
object IndianGroupingTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val dot = raw.indexOf('.')
        val intPart = if (dot >= 0) raw.substring(0, dot) else raw
        val rest = if (dot >= 0) raw.substring(dot) else ""
        val grouped = if (intPart.isNotEmpty() && intPart.all(Char::isDigit) && intPart.length <= 15) groupDigits(intPart) else intPart
        val out = grouped + rest
        // commaBefore[i] = commas inserted before original index i (within the integer part).
        val commasBefore = IntArray(raw.length + 1)
        var origIdx = 0
        var commas = 0
        for (ch in grouped) {
            if (ch == ',') commas++ else { commasBefore[origIdx] = commas; origIdx++ }
        }
        for (i in origIdx..raw.length) commasBefore[i] = commas
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = offset + commasBefore[offset.coerceIn(0, raw.length)]
            override fun transformedToOriginal(offset: Int): Int {
                var o = 0
                while (o < raw.length && (o + 1) + commasBefore[o + 1] <= offset) o++
                return o.coerceIn(0, raw.length)
            }
        }
        return TransformedText(AnnotatedString(out), mapping)
    }

    internal fun groupDigits(digits: String): String {
        val trimmed = digits.trimStart('0').ifEmpty { if (digits.isEmpty()) "" else "0" }
        // Keep leading zeros the person typed (rare) rather than rewriting their input.
        if (trimmed.length != digits.length) return digits
        return Inr.groupIndian(digits.toLong())
    }
}

