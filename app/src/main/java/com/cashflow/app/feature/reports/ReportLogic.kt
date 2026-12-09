package com.cashflow.app.feature.reports

import com.cashflow.app.core.money.Paise
import com.cashflow.app.data.ledger.Category
import com.cashflow.app.data.ledger.Transaction
import com.cashflow.app.data.ledger.TxType
import com.cashflow.app.feature.dashboard.CategoryShare
import com.cashflow.app.feature.ledger.UNCATEGORIZED
import com.cashflow.app.feature.ledger.localDate
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class PeriodKind(val label: String) { MONTH("Month"), QUARTER("Quarter"), YEAR("Year") }

/** A calendar month, quarter or year: [start] inclusive to [end] exclusive. */
data class ReportPeriod(val kind: PeriodKind, val start: LocalDate) {
    val end: LocalDate
        get() = when (kind) {
            PeriodKind.MONTH -> start.plusMonths(1)
            PeriodKind.QUARTER -> start.plusMonths(3)
            PeriodKind.YEAR -> start.plusYears(1)
        }

    fun shift(by: Long): ReportPeriod = when (kind) {
        PeriodKind.MONTH -> copy(start = start.plusMonths(by))
        PeriodKind.QUARTER -> copy(start = start.plusMonths(3 * by))
        PeriodKind.YEAR -> copy(start = start.plusYears(by))
    }

    fun contains(date: LocalDate) = !date.isBefore(start) && date.isBefore(end)

    /** "December 2026", "Oct – Dec 2026", "2026". */
    val label: String
        get() = when (kind) {
            PeriodKind.MONTH -> "${monthName(start.month, TextStyle.FULL)} ${start.year}"
            PeriodKind.QUARTER -> "${monthName(start.month)} – ${monthName(start.plusMonths(2).month)} ${start.year}"
            PeriodKind.YEAR -> start.year.toString()
        }

    /** What the previous period is called in comparisons: "November", "last quarter", "2025". */
    val previousName: String
        get() = when (kind) {
            PeriodKind.MONTH -> monthName(start.minusMonths(1).month, TextStyle.FULL)
            PeriodKind.QUARTER -> "last quarter"
            PeriodKind.YEAR -> (start.year - 1).toString()
        }

    companion object {
        fun containing(kind: PeriodKind, date: LocalDate): ReportPeriod = when (kind) {
            PeriodKind.MONTH -> ReportPeriod(kind, date.withDayOfMonth(1))
            PeriodKind.QUARTER -> ReportPeriod(kind, LocalDate.of(date.year, ((date.monthValue - 1) / 3) * 3 + 1, 1))
            PeriodKind.YEAR -> ReportPeriod(kind, LocalDate.of(date.year, 1, 1))
        }
    }
}

/** One bar in the trend chart. */
data class Bucket(val label: String, val spent: Paise, val earned: Paise, val start: LocalDate)

/** One row of the month-by-month table in a year report. */
data class MonthRow(val month: YearMonth, val spent: Paise, val earned: Paise) {
    val net get() = earned - spent
}

data class Report(
    val period: ReportPeriod,
    val spent: Paise,
    val earned: Paise,
    val spentBefore: Paise,
    val earnedBefore: Paise,
    val count: Int,
    val buckets: List<Bucket>,
    /** Every expense category in the period, largest first; Uncategorized counts as one. */
    val categories: List<CategoryShare>,
    val biggest: List<Transaction>,
    /** Filled for a year report only. */
    val months: List<MonthRow>,
) {
    val net get() = earned - spent
    val spentChange get() = spent - spentBefore
    val isEmpty get() = count == 0
}

fun buildReport(
    txs: List<Transaction>,
    categories: Map<String, Category>,
    period: ReportPeriod,
    zone: ZoneId = ZoneId.systemDefault(),
): Report {
    val before = period.shift(-1)
    val buckets = bucketsFor(period)
    val bucketSpent = LongArray(buckets.size)
    val bucketEarned = LongArray(buckets.size)
    val byCategory = LinkedHashMap<String?, Long>()
    val inPeriod = ArrayList<Transaction>()
    var spent = 0L
    var earned = 0L
    var spentBefore = 0L
    var earnedBefore = 0L

    for (t in txs) {
        val d = localDate(t.occurredAtMillis, zone)
        if (period.contains(d)) {
            inPeriod += t
            val i = bucketIndex(period, d)
            if (t.type == TxType.EXPENSE) {
                spent = Math.addExact(spent, t.amount.value)
                bucketSpent[i] = Math.addExact(bucketSpent[i], t.amount.value)
                val key = t.categoryId?.takeIf { categories.containsKey(it) }
                byCategory[key] = Math.addExact(byCategory[key] ?: 0L, t.amount.value)
            } else {
                earned = Math.addExact(earned, t.amount.value)
                bucketEarned[i] = Math.addExact(bucketEarned[i], t.amount.value)
            }
        } else if (before.contains(d)) {
            if (t.type == TxType.EXPENSE) spentBefore = Math.addExact(spentBefore, t.amount.value)
            else earnedBefore = Math.addExact(earnedBefore, t.amount.value)
        }
    }

    val shares = byCategory.entries.sortedByDescending { it.value }.map { (id, amount) ->
        CategoryShare(id, id?.let { categories[it]?.name } ?: UNCATEGORIZED, Paise(amount), if (spent == 0L) 0f else amount.toFloat() / spent)
    }
    val filled = buckets.mapIndexed { i, b -> b.copy(spent = Paise(bucketSpent[i]), earned = Paise(bucketEarned[i])) }
    val months = if (period.kind == PeriodKind.YEAR) {
        filled.map { MonthRow(YearMonth.from(it.start), it.spent, it.earned) }
    } else emptyList()

    return Report(
        period = period,
        spent = Paise(spent),
        earned = Paise(earned),
        spentBefore = Paise(spentBefore),
        earnedBefore = Paise(earnedBefore),
        count = inPeriod.size,
        buckets = filled,
        categories = shares,
        biggest = inPeriod.filter { it.type == TxType.EXPENSE }.sortedByDescending { it.amount }.take(3),
        months = months,
    )
}

/** Month: one bar per day. Quarter: one per week from the quarter's first day. Year: one per month. */
private fun bucketsFor(period: ReportPeriod): List<Bucket> = when (period.kind) {
    PeriodKind.MONTH -> (0 until period.start.lengthOfMonth()).map { i ->
        val d = period.start.plusDays(i.toLong())
        Bucket(d.dayOfMonth.toString(), Paise.ZERO, Paise.ZERO, d)
    }
    PeriodKind.QUARTER -> {
        val days = ChronoUnit.DAYS.between(period.start, period.end).toInt()
        (0 until (days + 6) / 7).map { w ->
            val d = period.start.plusDays(7L * w)
            Bucket("${d.dayOfMonth} ${monthName(d.month)}", Paise.ZERO, Paise.ZERO, d)
        }
    }
    PeriodKind.YEAR -> (0 until 12).map { m ->
        val d = period.start.plusMonths(m.toLong())
        Bucket(monthName(d.month).take(1), Paise.ZERO, Paise.ZERO, d)
    }
}

private fun bucketIndex(period: ReportPeriod, d: LocalDate): Int = when (period.kind) {
    PeriodKind.MONTH -> d.dayOfMonth - 1
    PeriodKind.QUARTER -> (ChronoUnit.DAYS.between(period.start, d) / 7).toInt()
    PeriodKind.YEAR -> d.monthValue - 1
}

internal fun monthName(m: Month, style: TextStyle = TextStyle.SHORT): String = m.getDisplayName(style, Locale.ENGLISH)
