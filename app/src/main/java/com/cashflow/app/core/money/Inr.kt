package com.cashflow.app.core.money

/**
 * The single place where money is turned into text. Indian digit grouping (₹1,00,000)
 * is done by hand so the output never depends on the phone's locale or ICU version.
 */
object Inr {
    const val SYMBOL = "₹"
    private const val MINUS = "−" // typographic minus, reads better than a hyphen

    enum class Decimals { AUTO, ALWAYS, NEVER }

    /**
     * @param decimals AUTO shows paise only when they are non-zero (₹1,000 vs ₹1,000.50).
     * @param signed when true, positive amounts get a leading "+".
     */
    fun format(amount: Paise, decimals: Decimals = Decimals.AUTO, signed: Boolean = false): String {
        val sign = when {
            amount.isNegative -> MINUS
            signed && amount.isPositive -> "+"
            else -> ""
        }
        val rupees = groupIndian(amount.rupeesAbs)
        val fraction = when (decimals) {
            Decimals.NEVER -> ""
            Decimals.ALWAYS -> "." + amount.paiseAbs.toString().padStart(2, '0')
            Decimals.AUTO -> if (amount.paiseAbs == 0) "" else "." + amount.paiseAbs.toString().padStart(2, '0')
        }
        return "$sign$SYMBOL$rupees$fraction"
    }

    /** Groups digits Indian-style: last three, then pairs. 1234567 -> "12,34,567". */
    fun groupIndian(number: Long): String {
        require(number >= 0) { "groupIndian expects a non-negative number" }
        val digits = number.toString()
        if (digits.length <= 3) return digits
        val head = digits.dropLast(3)
        val tail = digits.takeLast(3)
        val sb = StringBuilder()
        val firstGroupLen = head.length % 2
        if (firstGroupLen > 0) sb.append(head, 0, firstGroupLen)
        var i = firstGroupLen
        while (i < head.length) {
            if (sb.isNotEmpty()) sb.append(',')
            sb.append(head, i, i + 2)
            i += 2
        }
        return sb.append(',').append(tail).toString()
    }
}

fun Paise.toInr(decimals: Inr.Decimals = Inr.Decimals.AUTO, signed: Boolean = false) =
    Inr.format(this, decimals, signed)
