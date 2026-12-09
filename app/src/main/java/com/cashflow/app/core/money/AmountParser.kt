package com.cashflow.app.core.money

import java.math.BigDecimal
import java.math.RoundingMode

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
     * Accepts plain amounts ("1500", "1,50,000.5", "₹ 1,500.75") and calculations with
     * + − × ÷, e.g. "1200+350-50", "250×4", "1000÷3". × and ÷ go before + and −, as on a
     * calculator. Each number may have at most two decimal places; the result is rounded to
     * the nearest paisa. The result must be above zero (or zero when [allowZero]) and at most
     * [MAX]. A leading operator, two operators in a row, a trailing operator or ÷ 0 is refused.
     */
    fun parse(input: String, allowZero: Boolean = false): Result {
        val cleaned = normalize(input)
        if (cleaned.isEmpty()) return Result.Invalid(Reason.EMPTY)
        if (!cleaned.matches(Regex("""[\d.+\-*/]*"""))) return Result.Invalid(Reason.NOT_A_NUMBER)

        // Split into numbers and operators: n (op n)*
        val numbers = ArrayList<BigDecimal>()
        val ops = ArrayList<Char>()
        var start = 0
        for (i in 0..cleaned.length) {
            if (i < cleaned.length && cleaned[i] !in OPERATORS) continue
            when (val r = parseTerm(cleaned.substring(start, i))) {
                is TermResult.Bad -> return Result.Invalid(r.reason)
                is TermResult.Good -> numbers += BigDecimal.valueOf(r.paise, 2)
            }
            if (i < cleaned.length) ops += cleaned[i]
            start = i + 1
        }

        // × and ÷ first, left to right; then + and −.
        val terms = ArrayList<BigDecimal>().apply { add(numbers[0]) }
        val addOps = ArrayList<Char>()
        for ((k, op) in ops.withIndex()) {
            val next = numbers[k + 1]
            when (op) {
                '*' -> terms[terms.lastIndex] = terms.last().multiply(next)
                '/' -> {
                    if (next.signum() == 0) return Result.Invalid(Reason.NOT_A_NUMBER)
                    terms[terms.lastIndex] = terms.last().divide(next, 10, RoundingMode.HALF_UP)
                }
                else -> { addOps += op; terms += next }
            }
            if (terms.last().abs() > LIMIT) return Result.Invalid(Reason.TOO_LARGE)
        }
        var total = terms[0]
        for ((k, op) in addOps.withIndex()) total = if (op == '+') total.add(terms[k + 1]) else total.subtract(terms[k + 1])

        val paise = total.setScale(2, RoundingMode.HALF_UP)
        if (paise.abs() > LIMIT) return Result.Invalid(Reason.TOO_LARGE)
        val value = paise.movePointRight(2).longValueExact()
        return when {
            value > MAX.value -> Result.Invalid(Reason.TOO_LARGE)
            value < 0L -> Result.Invalid(Reason.ZERO)
            value == 0L && !allowZero -> Result.Invalid(Reason.ZERO)
            else -> Result.Ok(Paise(value))
        }
    }

    /** True when [input] is a calculation such as "1200+350" or "250×4", so the UI can show its result. */
    fun isExpression(input: String): Boolean = normalize(input).drop(1).any { it in OPERATORS }

    /** Canonical form: no ₹, commas or spaces; −, ×, ÷ written as -, *, /. */
    fun normalize(input: String): String = input.trim().removePrefix(Inr.SYMBOL)
        .replace(",", "").replace(" ", "")
        .replace('−', '-').replace('–', '-')
        .replace('×', '*').replace('x', '*').replace('X', '*')
        .replace('÷', '/')

    private const val OPERATORS = "+-*/"
    private val LIMIT = BigDecimal("1000000000000000")

    private sealed interface TermResult {
        data class Good(val paise: Long) : TermResult
        data class Bad(val reason: Reason) : TermResult
    }

    /** One number of a calculation, as whole paise. */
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
