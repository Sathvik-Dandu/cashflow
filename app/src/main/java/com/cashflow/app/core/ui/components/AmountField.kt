package com.cashflow.app.core.ui.components

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import com.cashflow.app.core.money.AmountParser
import com.cashflow.app.core.money.Inr
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Radius

/** Standard text field: filled Slate, no outline until focused. */
@Composable
fun CashflowTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    prefix: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    enabled: Boolean = true,
    hint: String? = null,
) {
    val c = Cashflow.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier,
        isError = error != null,
        supportingText = (error ?: hint)?.let { { Text(it) } },
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        prefix = prefix,
        trailingIcon = trailingIcon,
        visualTransformation = visualTransformation,
        enabled = enabled,
        shape = Radius.Input,
        textStyle = MaterialTheme.typography.bodyLarge,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = c.group,
            unfocusedContainerColor = c.group,
            unfocusedBorderColor = Color.Transparent,
            focusedBorderColor = c.brand,
            focusedLabelColor = c.brand,
            cursorColor = c.brand,
        ),
    )
}

/**
 * Amount entry with a ₹ prefix and a decimal keypad. Accepts sums like 1200+350-50 and shows
 * the result under the field while typing. Parse with AmountParser.
 */
@Composable
fun AmountField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Amount",
    error: String? = null,
) {
    CashflowTextField(
        value = value,
        onValueChange = { new ->
            if (new.all { it.isDigit() || it == '.' || it == ',' || it == '+' || it == '-' || it == '−' || it == ' ' }) onValueChange(new)
        },
        label = label,
        modifier = modifier,
        error = error,
        hint = sumPreview(value),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
        prefix = { Text(Inr.SYMBOL + " ") },
    )
}

/** "= ₹1,500" under a sum, so the result is visible before saving. Null for a plain number. */
private fun sumPreview(value: String): String? {
    if (!AmountParser.isExpression(value)) return null
    return when (val r = AmountParser.parse(value, allowZero = true)) {
        is AmountParser.Result.Ok -> "= " + Inr.format(r.amount)
        is AmountParser.Result.Invalid -> null
    }
}
