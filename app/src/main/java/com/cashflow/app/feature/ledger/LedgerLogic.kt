package com.cashflow.app.feature.ledger

import com.cashflow.app.core.money.Inr
import com.cashflow.app.core.money.Paise
import com.cashflow.app.data.ledger.Category
import com.cashflow.app.data.ledger.Transaction
import com.cashflow.app.data.ledger.TxType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class TypeFilter { ALL, INCOME, EXPENSE }

sealed interface CategoryFilter {
    data object Any : CategoryFilter
    data object Uncategorized : CategoryFilter
    data class Only(val id: String) : CategoryFilter
}

enum class SortOrder(val label: String) {
    NEWEST("Newest first"), OLDEST("Oldest first"), HIGHEST("Highest amount"), LOWEST("Lowest amount")
}

/** Inclusive range of calendar days in the phone's time zone. */
data class DayRange(val from: LocalDate, val to: LocalDate)

data class HistoryFilter(
    val query: String = "",
    val type: TypeFilter = TypeFilter.ALL,
    val category: CategoryFilter = CategoryFilter.Any,
    val range: DayRange? = null,
    val sort: SortOrder = SortOrder.NEWEST,
) {
    val isNarrowed get() = query.isNotBlank() || type != TypeFilter.ALL || category != CategoryFilter.Any || range != null
}

data class LedgerTotals(val income: Paise, val expenses: Paise) {
    val net get() = income - expenses
}

fun totals(txs: List<Transaction>): LedgerTotals {
    var income = 0L
    var expenses = 0L
    for (t in txs) when (t.type) {
        TxType.INCOME -> income = Math.addExact(income, t.amount.value)
        TxType.EXPENSE -> expenses = Math.addExact(expenses, t.amount.value)
    }
    return LedgerTotals(Paise(income), Paise(expenses))
}

/** Newest first by when it happened; ties broken by when it was entered. */
val byNewest: Comparator<Transaction> =
    compareByDescending<Transaction> { it.occurredAtMillis }.thenByDescending { it.createdAtMillis }.thenBy { it.id }

fun applyFilter(
    txs: List<Transaction>,
    filter: HistoryFilter,
    categories: Map<String, Category>,
    zone: ZoneId = ZoneId.systemDefault(),
): List<Transaction> {
    val q = filter.query.trim().lowercase()
    // "1,500" or "₹1500" searches amounts as well as text.
    val amountQuery = q.replace(",", "").replace(Inr.SYMBOL, "").replace(" ", "").takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
    val fromMillis = filter.range?.from?.atStartOfDay(zone)?.toInstant()?.toEpochMilli()
    val toMillis = filter.range?.to?.plusDays(1)?.atStartOfDay(zone)?.toInstant()?.toEpochMilli()

    val filtered = txs.filter { t ->
        val typeOk = when (filter.type) {
            TypeFilter.ALL -> true
            TypeFilter.INCOME -> t.type == TxType.INCOME
            TypeFilter.EXPENSE -> t.type == TxType.EXPENSE
        }
        // A category that no longer exists counts as Uncategorized.
        val category = t.categoryId?.let { categories[it] }
        val categoryOk = when (val c = filter.category) {
            CategoryFilter.Any -> true
            CategoryFilter.Uncategorized -> category == null
            is CategoryFilter.Only -> category?.id == c.id
        }
        val rangeOk = (fromMillis == null || t.occurredAtMillis >= fromMillis) && (toMillis == null || t.occurredAtMillis < toMillis)
        val queryOk = q.isEmpty() ||
            t.description.lowercase().contains(q) ||
            (category?.name ?: UNCATEGORIZED).lowercase().contains(q) ||
            (amountQuery != null && t.amount.rupeesAbs.toString().contains(amountQuery))
        typeOk && categoryOk && rangeOk && queryOk
    }
    return when (filter.sort) {
        SortOrder.NEWEST -> filtered.sortedWith(byNewest)
        SortOrder.OLDEST -> filtered.sortedWith(byNewest.reversed())
        SortOrder.HIGHEST -> filtered.sortedWith(compareByDescending<Transaction> { it.amount.value }.then(byNewest))
        SortOrder.LOWEST -> filtered.sortedWith(compareBy<Transaction> { it.amount.value }.then(byNewest))
    }
}

const val UNCATEGORIZED = "Uncategorized"

fun Transaction.title(): String = description.ifBlank { if (type == TxType.INCOME) "Income" else "Expense" }

private val timeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val dayFormat = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)
private val dayYearFormat = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)
private val shortDay = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val shortDayYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

fun localDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

/** "9:41 pm" */
fun timeLabel(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(millis).atZone(zone).format(timeFormat).lowercase()

/** "Today", "Yesterday", "Mon, 7 Dec", or with the year when it isn't this year. */
fun dayLabel(day: LocalDate, today: LocalDate = LocalDate.now()): String = when (day) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> day.format(if (day.year == today.year) dayFormat else dayYearFormat)
}

/** "Today, 9:41 pm" / "7 Dec, 9:41 pm" */
fun whenLabel(millis: Long, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): String {
    val day = localDate(millis, zone)
    val d = when (day) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> day.format(if (day.year == today.year) shortDay else shortDayYear)
    }
    return "$d, ${timeLabel(millis, zone)}"
}

fun rangeLabel(range: DayRange, today: LocalDate = LocalDate.now()): String {
    fun f(d: LocalDate) = d.format(if (d.year == today.year) shortDay else shortDayYear)
    return if (range.from == range.to) f(range.from) else "${f(range.from)} – ${f(range.to)}"
}

/** Groups an already-sorted list into days, keeping the order. */
fun groupByDay(txs: List<Transaction>, zone: ZoneId = ZoneId.systemDefault()): List<Pair<LocalDate, List<Transaction>>> {
    val out = mutableListOf<Pair<LocalDate, MutableList<Transaction>>>()
    for (t in txs) {
        val d = localDate(t.occurredAtMillis, zone)
        if (out.isNotEmpty() && out.last().first == d) out.last().second.add(t) else out.add(d to mutableListOf(t))
    }
    return out
}
