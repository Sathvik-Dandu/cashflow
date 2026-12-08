package com.cashflow.app.core.money

/**
 * An exact amount of Indian money in paise (1 rupee = 100 paise).
 * Every amount in the app is stored and calculated as whole paise, never as Float/Double.
 */
@JvmInline
value class Paise(val value: Long) : Comparable<Paise> {

    operator fun plus(other: Paise) = Paise(Math.addExact(value, other.value))
    operator fun minus(other: Paise) = Paise(Math.subtractExact(value, other.value))
    operator fun unaryMinus() = Paise(Math.negateExact(value))
    override fun compareTo(other: Paise) = value.compareTo(other.value)

    val isZero get() = value == 0L
    val isNegative get() = value < 0L
    val isPositive get() = value > 0L

    /** Whole-rupee part, ignoring sign. */
    val rupeesAbs get() = Math.abs(value) / 100
    /** Paise part (0..99), ignoring sign. */
    val paiseAbs get() = (Math.abs(value) % 100).toInt()

    companion object {
        val ZERO = Paise(0)
        fun ofRupees(rupees: Long) = Paise(Math.multiplyExact(rupees, 100L))
    }
}

fun Iterable<Paise>.sum(): Paise = fold(Paise.ZERO) { acc, p -> acc + p }
inline fun <T> Iterable<T>.sumOfPaise(selector: (T) -> Paise): Paise =
    fold(Paise.ZERO) { acc, item -> acc + selector(item) }
