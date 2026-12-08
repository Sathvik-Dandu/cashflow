package com.cashflow.app.core.money

/** Turns what the user typed in an amount field into exact paise. */
object AmountParser {

    /** ₹99,99,99,999.99 — generous for personal finance, far below Long overflow. */
    val MAX = Paise(99_99_99_999_99L)

    sealed interface Result {
        data class Ok(val amount: Paise) : Result
        data class Invalid(val reason: Reason) : Result
    }

    enum class Reason { EMPTY, NOT_A_NUMBER, TOO_MANY_DECIMALS, ZERO, TOO_LARGE }

    /**
     * Accepts "1500", "1,500", "1,50,000.5", "₹ 1,500.75". Rejects negatives,
     * more than two decimal places, zero (unless [allowZero]) and anything above [MAX].
     */
    fun parse(input: String, allowZero: Boolean = false): Result {
        val cleaned = input.trim().removePrefix(Inr.SYMBOL).replace(",", "").replace(" ", "")
        if (cleaned.isEmpty()) return Result.Invalid(Reason.EMPTY)
        if (!cleaned.matches(Regex("""\d*(\.\d*)?""")) || cleaned == ".") {
            return Result.Invalid(Reason.NOT_A_NUMBER)
        }
        val parts = cleaned.split('.')
        val whole = parts[0].ifEmpty { "0" }.trimStart('0').ifEmpty { "0" }
        val frac = parts.getOrNull(1).orEmpty()
        if (frac.length > 2) return Result.Invalid(Reason.TOO_MANY_DECIMALS)
        if (whole.length > 12) return Result.Invalid(Reason.TOO_LARGE)

        val paise = whole.toLong() * 100 + frac.padEnd(2, '0').toLong()
        return when {
            paise > MAX.value -> Result.Invalid(Reason.TOO_LARGE)
            paise == 0L && !allowZero -> Result.Invalid(Reason.ZERO)
            else -> Result.Ok(Paise(paise))
        }
    }

    /** Value to pre-fill an edit field with, e.g. Paise(150050) -> "1500.50", Paise(150000) -> "1500". */
    fun toEditableText(amount: Paise): String {
        val r = amount.rupeesAbs.toString()
        return if (amount.paiseAbs == 0) r else r + "." + amount.paiseAbs.toString().padStart(2, '0')
    }
}
