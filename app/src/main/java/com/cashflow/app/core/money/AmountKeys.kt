package com.cashflow.app.core.money

/**
 * What each calculator key does to the amount being typed. The text uses the canonical
 * operators + - * / (see [AmountParser.normalize]); [display] makes it pretty.
 */
object AmountKeys {
    const val BACKSPACE = '<'
    private const val OPERATORS = "+-*/"
    private const val MAX_LENGTH = 40

    fun press(expr: String, key: Char): String {
        if (key == BACKSPACE) return expr.dropLast(1)
        if (expr.length >= MAX_LENGTH) return expr
        val current = expr.takeLastWhile { it.isDigit() || it == '.' }
        return when {
            key in OPERATORS -> when {
                expr.isEmpty() -> expr
                expr.last() in OPERATORS -> expr.dropLast(1) + key
                expr.last() == '.' -> expr.dropLast(1) + key
                else -> expr + key
            }
            key == '.' -> when {
                '.' in current -> expr
                current.isEmpty() -> expr + "0."
                else -> "$expr."
            }
            key.isDigit() -> when {
                '.' in current && current.substringAfter('.').length >= 2 -> expr
                current == "0" -> expr.dropLast(1) + key
                '.' !in current && current.length >= 12 -> expr
                else -> expr + key
            }
            else -> expr
        }
    }

    /** "125000+50.5*2" -> "1,25,000 + 50.5 × 2" with Indian grouping and spaced operators. */
    fun display(expr: String): String {
        val out = StringBuilder()
        var number = StringBuilder()
        fun flush() {
            if (number.isNotEmpty()) out.append(groupIndian(number.toString()))
            number = StringBuilder()
        }
        for (ch in AmountParser.normalize(expr)) {
            if (ch in OPERATORS) {
                flush()
                out.append(
                    when (ch) {
                        '+' -> " + "
                        '-' -> " − "
                        '*' -> " × "
                        else -> " ÷ "
                    },
                )
            } else number.append(ch)
        }
        flush()
        return out.toString()
    }

    private fun groupIndian(number: String): String {
        val whole = number.substringBefore('.')
        val rest = if ('.' in number) "." + number.substringAfter('.') else ""
        if (whole.length <= 3) return whole + rest
        val last3 = whole.takeLast(3)
        val head = whole.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
        return "$head,$last3$rest"
    }
}
