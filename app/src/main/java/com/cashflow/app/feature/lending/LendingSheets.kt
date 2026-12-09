package com.cashflow.app.feature.lending

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cashflow.app.core.money.AmountParser
import com.cashflow.app.core.money.toInr
import com.cashflow.app.core.ui.components.BannerTone
import com.cashflow.app.core.ui.components.CashflowTextField
import com.cashflow.app.core.ui.components.MessageBanner
import com.cashflow.app.core.ui.components.PrimaryButton
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Space
import com.cashflow.app.data.lending.MAX_LENDING_DESCRIPTION
import com.cashflow.app.data.lending.MAX_NOTES
import com.cashflow.app.data.lending.MAX_PERSON
import com.cashflow.app.data.lending.MAX_REPAYMENT_NOTE
import com.cashflow.app.feature.ledger.BigAmountInput
import com.cashflow.app.feature.ledger.DateDialog
import com.cashflow.app.feature.ledger.Pill
import com.cashflow.app.feature.ledger.TimeDialog
import com.cashflow.app.feature.ledger.dayLabel
import com.cashflow.app.feature.ledger.localDate
import com.cashflow.app.feature.ledger.timeLabel
import com.cashflow.app.feature.main.CashflowSheet
import com.cashflow.app.feature.main.SheetTitle
import java.time.ZoneId

/**
 * The record and payment sheets for one kind, shown over whatever screen is open, plus the
 * Transfer to Expense sheet for paid on behalf. [categories] are the workplace's categories.
 */
@Composable
fun OwedSheets(vm: OwedViewModel, categories: List<com.cashflow.app.data.ledger.Category>) {
    val editor by vm.editor.collectAsStateWithLifecycle()
    val paymentEditor by vm.repaymentEditor.collectAsStateWithLifecycle()
    val data by vm.data.collectAsStateWithLifecycle()
    val payments by vm.repayments.collectAsStateWithLifecycle()
    editor?.let { e ->
        LendingSheet(
            state = e,
            terms = vm.terms,
            knownPeople = data.knownPeople,
            onChange = vm::edit,
            onSave = vm::save,
            onDelete = { data.byId[e.id]?.let { vm.delete(it) } },
            onDismiss = vm::closeEditor,
        )
    }
    paymentEditor?.let { e ->
        RepaymentSheet(
            state = e,
            terms = vm.terms,
            person = data.byId[e.lendingId]?.person.orEmpty(),
            onChange = vm::editRepayment,
            onSave = vm::saveRepayment,
            onDelete = { payments.firstOrNull { it.id == e.id }?.let { vm.deleteRepayment(e.lendingId, it) } },
            onDismiss = vm::closeRepaymentEditor,
        )
    }
    if (vm is OnBehalfViewModel) {
        val convert by vm.convert.collectAsStateWithLifecycle()
        convert?.let { e ->
            val record = data.byId[e.recordId]
            if (record == null) vm.closeConvert()
            else ConvertSheet(
                state = e,
                record = record,
                categories = categories,
                onChange = vm::editConvert,
                onRequest = vm::requestConvert,
                onConfirm = { vm.confirmConvert(categories.mapTo(HashSet()) { it.id }) },
                onCancelConfirm = vm::cancelConfirm,
                onDismiss = vm::closeConvert,
            )
        }
    }
}

@Composable
fun LendingSheet(
    state: LendingEditorState,
    terms: OwedTerms,
    knownPeople: List<String>,
    onChange: ((LendingEditorState) -> LendingEditorState) -> Unit,
    onSave: () -> Boolean,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Cashflow.colors
    val haptics = LocalHapticFeedback.current
    val personFocus = remember { FocusRequester() }
    val amountFocus = remember { FocusRequester() }
    val descriptionFocus = remember { FocusRequester() }
    var picking by rememberSaveable { mutableStateOf<String?>(null) } // "date" | "time" | "due"
    val save = { haptics.performHapticFeedback(if (onSave()) HapticFeedbackType.Confirm else HapticFeedbackType.Reject) }

    LaunchedEffect(state.id) {
        if (state.isNew) (if (state.person.isEmpty()) personFocus else amountFocus).requestFocus()
    }

    CashflowSheet(onDismiss) {
        SheetTitle(if (state.isNew) terms.add else terms.editTitle)

        CashflowTextField(
            value = state.person,
            onValueChange = { v -> onChange { it.copy(person = v.take(MAX_PERSON), personError = null) } },
            label = terms.personLabel,
            error = state.personError,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { amountFocus.requestFocus() }),
            modifier = Modifier.fillMaxWidth().focusRequester(personFocus),
        )
        // People already in this list, narrowed as you type. One tap fills the name.
        val typed = personKey(state.person)
        val suggestions = knownPeople.filter { val k = personKey(it); k != typed && (typed.isEmpty() || k.contains(typed)) }.take(8)
        AnimatedVisibility(suggestions.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
                contentPadding = PaddingValues(top = Space.xs, end = Space.md),
            ) {
                items(suggestions, key = { it }) { name ->
                    Pill(name, selected = false, onClick = { onChange { it.copy(person = name, personError = null) }; amountFocus.requestFocus() })
                }
            }
        }
        Spacer(Modifier.height(Space.lg))

        BigAmountInput(
            amount = state.amount,
            onAmount = { a -> onChange { it.copy(amount = a, amountError = null) } },
            color = MaterialTheme.colorScheme.onBackground,
            error = state.amountError,
            focusRequester = amountFocus,
            keyboardActions = KeyboardActions(onNext = { descriptionFocus.requestFocus() }),
        )
        Spacer(Modifier.height(Space.lg))

        CashflowTextField(
            value = state.description,
            onValueChange = { v -> onChange { it.copy(description = v.take(MAX_LENDING_DESCRIPTION)) } },
            label = "What for? (optional)",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
            modifier = Modifier.fillMaxWidth().focusRequester(descriptionFocus),
        )
        Spacer(Modifier.height(Space.md))

        Text("When", style = MaterialTheme.typography.titleSmall, color = c.textSecondary)
        Spacer(Modifier.height(Space.xs))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            Pill(dayLabel(localDate(state.lentAtMillis)), selected = false, onClick = { picking = "date" }, leading = { Icon(Icons.Rounded.CalendarToday, null, Modifier.size(16.dp)) })
            Pill(timeLabel(state.lentAtMillis), selected = false, onClick = { picking = "time" }, leading = { Icon(Icons.Rounded.Schedule, null, Modifier.size(16.dp)) })
        }
        Spacer(Modifier.height(Space.md))

        Text("Due back", style = MaterialTheme.typography.titleSmall, color = c.textSecondary)
        Spacer(Modifier.height(Space.xs))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            val due = state.dueAtMillis
            Pill(
                if (due == null) "No due date" else dateLabel(due),
                selected = due != null,
                onClick = { picking = "due" },
                leading = { Icon(Icons.Rounded.EventAvailable, null, Modifier.size(16.dp)) },
            )
        }
        Spacer(Modifier.height(Space.md))

        CashflowTextField(
            value = state.notes,
            onValueChange = { v -> onChange { it.copy(notes = v.take(MAX_NOTES)) } },
            label = "Notes (optional)",
            singleLine = false,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Default),
            modifier = Modifier.fillMaxWidth(),
        )

        state.error?.let {
            Spacer(Modifier.height(Space.md))
            MessageBanner(it, BannerTone.ERROR)
        }
        Spacer(Modifier.height(Space.lg))
        PrimaryButton(if (state.isNew) terms.saveNew else "Save changes", onClick = { save() }, modifier = Modifier.fillMaxWidth())
        if (!state.isNew) DeleteTextButton(onDelete)
    }

    when (picking) {
        "date" -> DateDialog(state.lentAtMillis, onPick = { t -> onChange { it.copy(lentAtMillis = t) }; picking = null }, onDismiss = { picking = null })
        "time" -> TimeDialog(state.lentAtMillis, onPick = { t -> onChange { it.copy(lentAtMillis = t) }; picking = null }, onDismiss = { picking = null })
        "due" -> DateDialog(
            millis = state.dueAtMillis ?: System.currentTimeMillis(),
            futureOnly = true,
            onPick = { t ->
                // A due date is a day, not a moment: keep it at the end of that day.
                val day = localDate(t)
                val end = day.atTime(23, 59).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                onChange { it.copy(dueAtMillis = end) }
                picking = null
            },
            onDismiss = { picking = null },
            extraButton = if (state.dueAtMillis != null) {
                { TextButton(onClick = { onChange { it.copy(dueAtMillis = null) }; picking = null }) { Text("Remove") } }
            } else null,
        )
    }
}

@Composable
fun RepaymentSheet(
    state: RepaymentEditorState,
    terms: OwedTerms,
    person: String,
    onChange: ((RepaymentEditorState) -> RepaymentEditorState) -> Unit,
    onSave: () -> Boolean,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Cashflow.colors
    val haptics = LocalHapticFeedback.current
    val amountFocus = remember { FocusRequester() }
    val noteFocus = remember { FocusRequester() }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    val save = { haptics.performHapticFeedback(if (onSave()) HapticFeedbackType.Confirm else HapticFeedbackType.Reject) }

    LaunchedEffect(state.id) { if (state.isNew) amountFocus.requestFocus() }

    CashflowSheet(onDismiss) {
        SheetTitle(if (state.isNew) terms.paymentFrom(person) else "Edit ${terms.paymentNoun}")
        Text(
            if (state.isNew) "${state.max.toInr()} still owed" else "Up to ${state.max.toInr()}",
            style = MaterialTheme.typography.bodyMedium,
            color = c.textSecondary,
        )
        Spacer(Modifier.height(Space.lg))

        BigAmountInput(
            amount = state.amount,
            onAmount = { a -> onChange { it.copy(amount = a, amountError = null) } },
            color = c.income,
            error = state.amountError,
            focusRequester = amountFocus,
            keyboardActions = KeyboardActions(onNext = { noteFocus.requestFocus() }),
        )
        Spacer(Modifier.height(Space.sm))
        // Quick fills: the whole remainder, or half of it.
        val full = AmountParser.toEditableText(state.max)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            Pill("All ${state.max.toInr()}", selected = state.amount == full, onClick = { onChange { it.copy(amount = full, amountError = null) } })
            if (state.max.value >= 200) {
                val half = AmountParser.toEditableText(com.cashflow.app.core.money.Paise(state.max.value / 2))
                Pill("Half", selected = state.amount == half, onClick = { onChange { it.copy(amount = half, amountError = null) } })
            }
        }
        Spacer(Modifier.height(Space.lg))

        CashflowTextField(
            value = state.note,
            onValueChange = { v -> onChange { it.copy(note = v.take(MAX_REPAYMENT_NOTE)) } },
            label = "Note (optional)",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
            modifier = Modifier.fillMaxWidth().focusRequester(noteFocus),
        )
        Spacer(Modifier.height(Space.md))

        Text("When", style = MaterialTheme.typography.titleSmall, color = c.textSecondary)
        Spacer(Modifier.height(Space.xs))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            Pill(dayLabel(localDate(state.paidAtMillis)), selected = false, onClick = { picking = "date" }, leading = { Icon(Icons.Rounded.CalendarToday, null, Modifier.size(16.dp)) })
            Pill(timeLabel(state.paidAtMillis), selected = false, onClick = { picking = "time" }, leading = { Icon(Icons.Rounded.Schedule, null, Modifier.size(16.dp)) })
        }

        state.error?.let {
            Spacer(Modifier.height(Space.md))
            MessageBanner(it, BannerTone.ERROR)
        }
        Spacer(Modifier.height(Space.lg))
        PrimaryButton(if (state.isNew) "Save ${terms.paymentNoun}" else "Save changes", onClick = { save() }, modifier = Modifier.fillMaxWidth())
        if (!state.isNew) DeleteTextButton(onDelete)
    }

    when (picking) {
        "date" -> DateDialog(state.paidAtMillis, onPick = { t -> onChange { it.copy(paidAtMillis = t) }; picking = null }, onDismiss = { picking = null })
        "time" -> TimeDialog(state.paidAtMillis, onPick = { t -> onChange { it.copy(paidAtMillis = t) }; picking = null }, onDismiss = { picking = null })
    }
}

@Composable
private fun DeleteTextButton(onDelete: () -> Unit) {
    Spacer(Modifier.height(Space.xs))
    TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        Spacer(Modifier.size(Space.xs))
        Text("Delete", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
    }
}
