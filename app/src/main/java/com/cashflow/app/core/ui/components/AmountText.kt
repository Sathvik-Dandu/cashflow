package com.cashflow.app.core.ui.components

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import com.cashflow.app.core.money.Inr
import com.cashflow.app.core.money.Paise
import com.cashflow.app.core.ui.theme.NumeralFont
import com.cashflow.app.core.ui.theme.TabularFigures

enum class AmountSign { NONE, AUTO, PLUS, MINUS }

/**
 * Cashflow's signature amount: a small raised ₹, large rupees, small dimmed paise.
 * ₹1,24,560.50 → "₹" small + "1,24,560" + ".50" dim. Use for every amount on screen.
 *
 * @param sign PLUS / MINUS force a sign (e.g. income/expense rows that store positive amounts).
 * @param showZeroPaise show ".00" when paise are zero.
 */
@Composable
fun AmountText(
    amount: Paise,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = Color.Unspecified,
    sign: AmountSign = AmountSign.AUTO,
    showZeroPaise: Boolean = false,
) {
    val resolvedColor = if (color != Color.Unspecified) color else LocalContentColor.current
    val display = style.fontSize.isSp && style.fontSize.value >= 32f
    val text = remember(amount, sign, showZeroPaise, resolvedColor, display) {
        val prefix = when {
            sign == AmountSign.PLUS -> "+"
            sign == AmountSign.MINUS -> "−"
            sign == AmountSign.AUTO && amount.isNegative -> "−"
            else -> ""
        }
        val paise = amount.paiseAbs
        buildAnnotatedString {
            // Display sizes: small raised ₹ (the signature). Row sizes: ₹ on the baseline, a touch
            // smaller, because a raised glyph at 16sp reads as a stray tick.
            val symbolStyle = if (display) SpanStyle(fontSize = 0.5.em, baselineShift = BaselineShift(0.62f))
            else SpanStyle(fontSize = 0.9.em)
            // At display size the sign sits with the raised ₹ ("−₹") instead of floating far left.
            if (prefix.isNotEmpty()) {
                if (display) withStyle(symbolStyle) { append(prefix) } else append(prefix)
            }
            withStyle(symbolStyle) { append(Inr.SYMBOL) }
            if (display) append(" ") // hair space
            append(Inr.groupIndian(amount.rupeesAbs))
            if (paise != 0 || showZeroPaise) {
                withStyle(SpanStyle(fontSize = if (display) 0.45.em else 0.75.em, color = resolvedColor.copy(alpha = 0.55f))) {
                    append("." + paise.toString().padStart(2, '0'))
                }
            }
        }
    }
    Text(
        text = text,
        modifier = modifier,
        color = resolvedColor,
        style = style.copy(
            fontFeatureSettings = TabularFigures,
            fontFamily = if (display) NumeralFont else style.fontFamily,
        ),
        maxLines = 1,
    )
}
