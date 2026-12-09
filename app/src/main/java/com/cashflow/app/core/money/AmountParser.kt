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
     * Accepts "1500", "1,500", "1,50,000.5", "₹ 1,500.75", and sums like "1200+350-50" or
     * "500 − 120". Each term may have at most two decimal places. The result must be above zero
     * (or zero when [allowZero]) and at most [MAX]; a leading minus is not allowed.
     */
    fun parse(input: String, allowZero: Boolean = false): Result {
        val cleaned = input.trim().removePrefix(Inr.SYMBOL).replace(",", "").replace(" ", "")
            .replace('−', '-').replace('–', '-')
        if (cleaned.isEmpty()) return Result.Invalid(Reason.EMPTY)
        if (!cleaned.matches(Regex("""[\d.+-]*""")) || cleaned.first() == '-' || cleaned.first() == '+') {
            return Result.Invalid(Reason.NOT_A_NUMBER)
        }
        var total = 0L
        var sign = 1L
        var start = 0
        for (i in 0..cleaned.length) {
            if (i < cleaned.length && cleaned[i] != '+' && cleaned[i] != '-') continue
            val term = when (val r = parseTerm(cleaned.substring(start, i))) {
                is TermResult.Bad -> return Result.Invalid(r.reason)
                is TermResult.Good -> r.paise
            }
            total += sign * term
            if (total > MAX.value * 10 || total < -MAX.value * 10) return Result.Invalid(Reason.TOO_LARGE)
            if (i < cleaned.length) sign = if (cleaned[i] == '+') 1L else -1L
            start = i + 1
        }
        return when {
            total > MAX.value -> Result.Invalid(Reason.TOO_LARGE)
            total < 0L -> Result.Invalid(Reason.ZERO)
            total == 0L && !allowZero -> Result.Invalid(Reason.ZERO)
            else -> Result.Ok(Paise(total))
        }
    }

    /** True when [input] is a sum such as "1200+350", so a field can show its result. */
    fun isExpression(input: String): Boolean {
        val t = input.trim()
        return t.drop(1).any { it == '+' || it == '-' || it == '−' }
    }

    private sealed interface TermResult {
        data class Good(val paise: Long) : TermResult
        data class Bad(val reason: Reason) : TermResult
    }

    private fun parseTerm(term: String): TermResult {
        if (term.isEmpty() || term == "." || !term.matches(Regex("""\d*(\.\d*)?"""))) return TermResult.Bad(Reason.NOT_A_NUMBER)
        val parts = term.split('.')
        val whole = parts[0].ifEmpty { "0" }.trimStart('0').ifEmpty { "0" }
        val frac = parts.getOrNull(1).orEmpty()
        if (frac.length > 2) return TermResult.Bad(Reason.TOO_MANY_DECIMALS)
        if (whole.length > 12) return TermResult.Bad(Reason.TOO_LARGE)
        return TermResult.Good(whole.toLong() * 100 + frac.padEnd(2, '0').toLong())
    }

    /** Value to pre-fill an edit field with, e.g. Paise(150050) -> "1500.50", Paise(150000) -> "1500". */
    fun toEditableText(amount: Paise): String {
        val r = amount.rupeesAbs.toString()
        return if (amount.paiseAbs == 0) r else r + "." + amount.paiseAbs.toString().padStart(2, '0')
    }
}
