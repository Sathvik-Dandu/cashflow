package com.cashflow.app.core.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cashflow.app.core.money.AmountKeys
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.NumeralFont
import com.cashflow.app.core.ui.theme.Radius

/**
 * Calculator keypad for amounts: digits, point, backspace (hold to clear) and + − × ÷.
 * The wide key at the bottom works out a calculation ("="), or finishes ("Done") when there's
 * nothing to work out.
 */
@Composable
fun CalcKeypad(
    hasCalculation: Boolean,
    onKey: (Char) -> Unit,
    onClear: () -> Unit,
    onEquals: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = listOf(
        listOf('7', '8', '9', '/'),
        listOf('4', '5', '6', '*'),
        listOf('1', '2', '3', '-'),
        listOf('.', '0', AmountKeys.BACKSPACE, '+'),
    )
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key -> Key(key, onKey, onClear, Modifier.weight(1f)) }
            }
        }
        EqualsKey(hasCalculation, onClick = if (hasCalculation) onEquals else onDone)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Key(key: Char, onKey: (Char) -> Unit, onClear: () -> Unit, modifier: Modifier) {
    val c = Cashflow.colors
    val haptics = LocalHapticFeedback.current
    val isOperator = key in "+-*/"
    val label = when (key) {
        '+' -> "+"
        '-' -> "−"
        '*' -> "×"
        '/' -> "÷"
        else -> key.toString()
    }
    val spoken = when (key) {
        '+' -> "Plus"; '-' -> "Minus"; '*' -> "Times"; '/' -> "Divide by"
        '.' -> "Point"; AmountKeys.BACKSPACE -> "Delete. Hold to clear"
        else -> key.toString()
    }
    Box(
        modifier.height(54.dp).clip(Radius.Input)
            .background(if (isOperator) c.brand.copy(alpha = if (c.isDark) 0.22f else 0.10f) else c.group)
            .combinedClickable(
                role = Role.Button,
                onLongClick = if (key == AmountKeys.BACKSPACE) ({ haptics.performHapticFeedback(HapticFeedbackType.LongPress); onClear() }) else null,
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onKey(key)
            }
            .semantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        if (key == AmountKeys.BACKSPACE) {
            Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(22.dp))
        } else {
            Text(
                label,
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = if (isOperator) MaterialTheme.typography.headlineSmall.fontFamily else NumeralFont),
                color = if (isOperator) c.brand else MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
private fun EqualsKey(hasCalculation: Boolean, onClick: () -> Unit) {
    val c = Cashflow.colors
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth().height(52.dp).clip(Radius.Input)
            .background(Brush.linearGradient(c.gradient))
            .combinedClickable(role = Role.Button) { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasCalculation) {
            Text("=", style = MaterialTheme.typography.headlineSmall, color = c.onGradient)
        } else {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = c.onGradient, modifier = Modifier.size(20.dp))
            Text("  Done", style = MaterialTheme.typography.titleMedium, color = c.onGradient)
        }
    }
}
