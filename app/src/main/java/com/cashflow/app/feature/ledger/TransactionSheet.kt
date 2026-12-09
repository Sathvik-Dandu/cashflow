package com.cashflow.app.feature.ledger

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.cashflow.app.core.money.AmountKeys
import com.cashflow.app.core.ui.components.CalcKeypad

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cashflow.app.core.money.AmountParser
import com.cashflow.app.core.money.Inr
import com.cashflow.app.core.ui.components.AmountText
import com.cashflow.app.core.ui.components.QuietButton
import com.cashflow.app.core.ui.components.BannerTone
import com.cashflow.app.core.ui.components.CashflowTextField
import com.cashflow.app.core.ui.components.MessageBanner
import com.cashflow.app.core.ui.components.PrimaryButton
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.NumeralFont
import com.cashflow.app.core.ui.theme.Space
import com.cashflow.app.data.ledger.Category
import com.cashflow.app.data.ledger.MAX_DESCRIPTION
import com.cashflow.app.data.ledger.TxType
import com.cashflow.app.feature.main.CashflowSheet
import com.cashflow.app.feature.main.SheetTitle
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

@Composable
fun TransactionSheet(
    state: TxEditorState,
    categories: List<Category>,
    onType: (TxType) -> Unit,
    onAmount: (String) -> Unit,
    onDescription: (String) -> Unit,
    onCategory: (String?) -> Unit,
    onNewCategory: () -> Unit,
    onWhen: (Long) -> Unit,
    onSave: () -> Boolean,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    /** For a moved expense: opens the paid-on-behalf record it came from. */
    onOpenRecord: () -> Unit = {},
) {
    val c = Cashflow.colors
    val haptics = LocalHapticFeedback.current
    val amountFocus = remember { FocusRequester() }
    var picking by rememberSaveable { mutableStateOf<String?>(null) } // "date" | "time"
    val income = state.type == TxType.INCOME
    val save = { if (onSave()) haptics.performHapticFeedback(HapticFeedbackType.Confirm) else haptics.performHapticFeedback(HapticFeedbackType.Reject) }

    LaunchedEffect(state.id) { if (state.isNew) amountFocus.requestFocus() }

    CashflowSheet(onDismiss) {
        SheetTitle(if (state.isNew) (if (income) "Add income" else "Add expense") else if (state.isTransfer) "Edit expense" else "Edit transaction")
        if (state.isTransfer) {
            // Moved from paid on behalf: the amount belongs to that record, so it can't change here.
            AmountParser.parse(state.amount).let { r ->
                if (r is AmountParser.Result.Ok) AmountText(r.amount, style = MaterialTheme.typography.displayMedium.copy(fontFamily = NumeralFont))
            }
            Spacer(Modifier.height(Space.xs))
            Text(
                "Moved from paid on behalf. To change the amount or remove it, undo the move on that record.",
                style = MaterialTheme.typography.bodyMedium, color = c.textSecondary,
            )
            QuietButton("Open the record", onClick = onOpenRecord)
        } else {
            TypeToggle(state.type, onType)
            Spacer(Modifier.height(Space.md))

            // The amount: same treatment as the balance, small raised ₹ and large rupees.
            BigAmountInput(
                amount = state.amount,
                onAmount = onAmount,
                color = if (income) c.income else MaterialTheme.colorScheme.onBackground,
                error = state.amountError,
                focusRequester = amountFocus,
            )
        }
        Spacer(Modifier.height(Space.md))

        CashflowTextField(
            value = state.description,
            onValueChange = { onDescription(it.take(MAX_DESCRIPTION)) },
            label = if (income) "From where? (optional)" else "What for? (optional)",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Space.sm))

        // Category and date, compact: one scrolling row of categories, then the date and time.
        val forType = categories.filter { it.type == state.type }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(Space.xs),
            verticalAlignment = Alignment.CenterVertically,
            contentPadding = PaddingValues(end = Space.md),
            modifier = Modifier.semantics { contentDescription = "Category" },
        ) {
            item(key = "label") { Icon(Icons.Rounded.Sell, contentDescription = null, tint = c.textFaint, modifier = Modifier.size(18.dp)) }
            item(key = "none") { Pill(UNCATEGORIZED, selected = state.categoryId == null, onClick = { onCategory(null) }) }
            items(forType, key = { it.id }) { cat ->
                Pill(cat.name, selected = state.categoryId == cat.id, onClick = { onCategory(cat.id) }, modifier = Modifier.animateItem())
            }
            item(key = "new") {
                Pill("New", selected = false, onClick = onNewCategory, leading = { Icon(Icons.Rounded.Add, null, Modifier.size(16.dp)) })
            }
        }
        Spacer(Modifier.height(Space.xs))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalAlignment = Alignment.CenterVertically) {
            Pill(
                dayLabel(localDate(state.occurredAtMillis)), selected = false, onClick = { picking = "date" },
                leading = { Icon(Icons.Rounded.CalendarToday, null, Modifier.size(16.dp)) },
            )
            Pill(
                timeLabel(state.occurredAtMillis), selected = false, onClick = { picking = "time" },
                leading = { Icon(Icons.Rounded.Schedule, null, Modifier.size(16.dp)) },
            )
        }

        state.error?.let {
            Spacer(Modifier.height(Space.md))
            MessageBanner(it, BannerTone.ERROR)
        }
        Spacer(Modifier.height(Space.lg))
        PrimaryButton(
            when {
                !state.isNew -> "Save changes"
                income -> "Save income"
                else -> "Save expense"
            },
            onClick = { save() },
            modifier = Modifier.fillMaxWidth(),
        )
        if (!state.isNew && !state.isTransfer) {
            Spacer(Modifier.height(Space.xs))
            TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.size(Space.xs))
                Text("Delete", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
            }
        }
    }

    when (picking) {
        "date" -> DateDialog(state.occurredAtMillis, onPick = { onWhen(it); picking = null }, onDismiss = { picking = null })
        "time" -> TimeDialog(state.occurredAtMillis, onPick = { onWhen(it); picking = null }, onDismiss = { picking = null })
    }
}

/** Large amount entry with a small raised ₹ and live Indian digit grouping. */
@Composable
internal fun BigAmountInput(
    amount: String,
    onAmount: (String) -> Unit,
    color: androidx.compose.ui.graphics.Color,
    error: String?,
    focusRequester: FocusRequester,
) {
    val c = Cashflow.colors
    val keyboard = LocalSoftwareKeyboardController.current
    var active by remember { mutableStateOf(false) }
    val calc = AmountParser.isExpression(amount)
    // As on Slice: the big number is always the live result; the sum itself sits underneath.
    val big = when {
        amount.isEmpty() -> null
        !calc -> AmountKeys.display(amount)
        else -> when (val r = AmountParser.parse(amount.trimEnd('+', '-', '*', '/'), allowZero = true)) {
            is AmountParser.Result.Ok -> AmountKeys.display(AmountParser.toEditableText(r.amount))
            else -> null
        }
    }
    val bigStyle = (if ((big?.length ?: 1) > 11) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayMedium).copy(fontFamily = NumeralFont)
    // Keep the system keyboard away while the number pad is showing.
    LaunchedEffect(active) { if (active) keyboard?.hide() }

    Column(
        Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onFocusChanged { active = it.isFocused }
            .focusable()
            .clickable(interactionSource = null, indication = null, onClickLabel = "Enter amount") { focusRequester.requestFocus() }
            .semantics { contentDescription = "Amount: ${big ?: "empty"}" + if (calc) ", from ${AmountKeys.display(amount)}" else "" },
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                Inr.SYMBOL,
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = NumeralFont),
                color = if (big == null) c.textFaint else color,
                modifier = Modifier.padding(top = 6.dp, end = 6.dp),
            )
            AnimatedContent(
                targetState = big ?: "0",
                transitionSpec = { (fadeIn(tween(120)) togetherWith fadeOut(tween(90))) },
                label = "amount",
            ) { text ->
                Text(text, style = bigStyle, color = if (big == null) c.textFaint else color, maxLines = 1)
            }
        }
        when {
            error != null -> Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = Space.xxs))
            calc -> Text(AmountKeys.display(amount), style = MaterialTheme.typography.titleMedium.copy(fontFamily = NumeralFont), color = c.textSecondary, modifier = Modifier.padding(top = Space.xxs))
            active && amount.isEmpty() -> Text("Tap +/. for + \u2212 \u00D7 \u00F7 and the point", style = MaterialTheme.typography.bodySmall, color = c.textFaint, modifier = Modifier.padding(top = Space.xxs))
        }
    }
    AnimatedVisibility(visible = active, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        CalcKeypad(
            onKey = { k -> onAmount(AmountKeys.press(amount, k)) },
            onClear = { onAmount("") },
            modifier = Modifier.padding(top = Space.sm),
        )
    }
}

/** Date picker in the app's colours. Past dates only, unless [futureOnly] (for due dates). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateDialog(millis: Long, onPick: (Long) -> Unit, onDismiss: () -> Unit, futureOnly: Boolean = false, extraButton: (@Composable () -> Unit)? = null) {
    val zone = ZoneId.systemDefault()
    val current = Instant.ofEpochMilli(millis).atZone(zone)
    val todayUtc = LocalDate.now(zone).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = current.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            // Money already moved: no dates in the future. A due date is today or later.
            override fun isSelectableDate(utcTimeMillis: Long) = if (futureOnly) utcTimeMillis >= todayUtc else utcTimeMillis <= todayUtc
            override fun isSelectableYear(year: Int) = if (futureOnly) year >= LocalDate.now(zone).year else year <= LocalDate.now(zone).year
        },
    )
    val brand = Cashflow.colors.brand
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val picked = state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                if (picked != null) onPick(picked.atTime(current.toLocalTime()).atZone(zone).toInstant().toEpochMilli()) else onDismiss()
            }) { Text("Done", color = brand) }
        },
        dismissButton = {
            Row {
                extraButton?.invoke()
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
        colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
    ) {
        DatePicker(
            state = state,
            showModeToggle = false,
            colors = DatePickerDefaults.colors(
                containerColor = MaterialTheme.colorScheme.background,
                selectedDayContainerColor = brand,
                todayDateBorderColor = brand,
                todayContentColor = brand,
                selectedYearContainerColor = brand,
            ),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeDialog(millis: Long, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val current = Instant.ofEpochMilli(millis).atZone(zone)
    val state = rememberTimePickerState(initialHour = current.hour, initialMinute = current.minute, is24Hour = false)
    val c = Cashflow.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        confirmButton = {
            TextButton(onClick = {
                onPick(current.toLocalDate().atTime(LocalTime.of(state.hour, state.minute)).atZone(zone).toInstant().toEpochMilli())
            }) { Text("Done", color = c.brand) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                TimePicker(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = c.group,
                        selectorColor = c.brand,
                        timeSelectorSelectedContainerColor = c.brand.copy(alpha = 0.12f),
                        timeSelectorSelectedContentColor = c.brand,
                        periodSelectorSelectedContainerColor = c.brand.copy(alpha = 0.12f),
                        periodSelectorSelectedContentColor = c.brand,
                    ),
                )
            }
        },
    )
}

@Composable
fun CategorySheet(
    state: CategoryEditorState,
    onName: (String) -> Unit,
    onType: (TxType) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(state.id) { focus.requestFocus() }
    CashflowSheet(onDismiss) {
        SheetTitle(if (state.isNew) "New category" else "Edit category")
        if (!state.pickForTransaction) {
            TypeToggle(state.type, onType)
            Spacer(Modifier.height(Space.md))
        }
        CashflowTextField(
            value = state.name,
            onValueChange = onName,
            label = if (state.type == TxType.INCOME) "Income category, like Salary" else "Expense category, like Food",
            error = state.error,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSave() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
        Spacer(Modifier.height(Space.lg))
        PrimaryButton(if (state.isNew) "Add category" else "Save changes", onClick = onSave, modifier = Modifier.fillMaxWidth())
        if (!state.isNew) {
            Spacer(Modifier.height(Space.xs))
            TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                Text("Delete category", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun DeleteCategoryDialog(state: CategoryDeleteState, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val error = MaterialTheme.colorScheme.error
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete ${state.category.name}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text(
                    when (state.usedBy) {
                        0 -> "No transactions use this category."
                        1 -> "1 transaction uses it. It will show as Uncategorized; the transaction itself is kept."
                        else -> "${state.usedBy} transactions use it. They will show as Uncategorized; the transactions themselves are kept."
                    },
                )
                state.error?.let { Text(it, color = error) }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !state.deleting) { Text(if (state.deleting) "Deleting…" else "Delete", color = error) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !state.deleting) { Text("Cancel") } },
    )
}

