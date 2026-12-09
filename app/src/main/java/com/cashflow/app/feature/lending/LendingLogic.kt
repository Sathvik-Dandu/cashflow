package com.cashflow.app.feature.lending

import com.cashflow.app.core.money.Inr
import com.cashflow.app.core.money.Paise
import com.cashflow.app.core.money.sumOfPaise
import com.cashflow.app.data.lending.Lending
import com.cashflow.app.data.lending.LendingStatus
import com.cashflow.app.feature.ledger.localDate
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Totals across records: the original [amount] (lent / paid for), what's come back, what was moved
 * to expenses, and how many are still open.
 */
data class LendingTotals(val amount: Paise, val repaid: Paise, val converted: Paise, val open: Int) {
    val outstanding get() = amount - repaid - converted
}

fun lendingTotals(list: List<Lending>) = LendingTotals(
    amount = list.sumOfPaise { it.amount },
    repaid = list.sumOfPaise { it.repaid },
    converted = list.sumOfPaise { it.converted },
    open = list.count { !it.isSettled },
)

/** Labels come from [OwedTerms.filterLabel], since they differ by kind. */
enum class StatusFilter {
    OPEN, ALL, PENDING, PARTIAL, REPAID;

    fun matches(s: LendingStatus) = when (this) {
        OPEN -> s == LendingStatus.PENDING || s == LendingStatus.PARTIAL
        ALL -> true
        PENDING -> s == LendingStatus.PENDING
        PARTIAL -> s == LendingStatus.PARTIAL
        REPAID -> s == LendingStatus.REPAID || s == LendingStatus.CONVERTED
    }
}

enum class LendingSort(val label: String) {
    NEWEST("Newest first"),
    OLDEST("Oldest first"),
    OUTSTANDING("Most outstanding"),
    AMOUNT("Largest amount"),
    DUE("Due soonest"),
}

data class LendingFilter(
    val query: String = "",
    val status: StatusFilter = StatusFilter.OPEN,
    val sort: LendingSort = LendingSort.NEWEST,
    /** Person key (see [personKey]); null for everyone. */
    val person: String? = null,
)

/** People are matched by name ignoring case and extra spaces, so "Ravi" and "ravi " are one person. */
fun personKey(name: String) = name.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)

private val newest = compareByDescending<Lending> { it.lentAtMillis }.thenByDescending { it.createdAtMillis }

fun applyLendingFilter(list: List<Lending>, f: LendingFilter): List<Lending> {
    val q = f.query.trim().lowercase(Locale.ROOT)
    val amountQuery = q.replace(",", "").replace(Inr.SYMBOL, "").replace(" ", "")
    val filtered = list.filter { l ->
        f.status.matches(l.status) &&
            (f.person == null || personKey(l.person) == f.person) &&
            (q.isEmpty() || l.person.lowercase(Locale.ROOT).contains(q) || l.description.lowercase(Locale.ROOT).contains(q) ||
                l.notes.lowercase(Locale.ROOT).contains(q) ||
                (amountQuery.isNotEmpty() && amountQuery.all { it.isDigit() || it == '.' } &&
                    (rupeesText(l.amount).contains(amountQuery) || rupeesText(l.outstanding).contains(amountQuery))))
    }
    return when (f.sort) {
        LendingSort.NEWEST -> filtered.sortedWith(newest)
        LendingSort.OLDEST -> filtered.sortedWith(newest.reversed())
        LendingSort.OUTSTANDING -> filtered.sortedWith(compareByDescending<Lending> { it.outstanding }.then(newest))
        LendingSort.AMOUNT -> filtered.sortedWith(compareByDescending<Lending> { it.amount }.then(newest))
        // Open records with a due date first (soonest first), then open without one, then repaid.
        LendingSort.DUE -> filtered.sortedWith(
            compareBy<Lending> { if (it.isSettled) 2 else if (it.dueAtMillis == null) 1 else 0 }
                .thenBy { it.dueAtMillis ?: Long.MAX_VALUE }.then(newest),
        )
    }
}

private fun rupeesText(p: Paise) = if (p.paiseAbs == 0) p.rupeesAbs.toString() else "%d.%02d".format(p.rupeesAbs, p.paiseAbs)

data class PersonSummary(
    val key: String,
    /** The spelling used on their most recent record. */
    val name: String,
    val lent: Paise,
    val repaid: Paise,
    val converted: Paise,
    val records: Int,
    val open: Int,
) {
    val outstanding get() = lent - repaid - converted
}

/** One line per person: most still owed first, then by name. */
fun personSummaries(list: List<Lending>): List<PersonSummary> =
    list.groupBy { personKey(it.person) }.map { (key, ls) ->
        PersonSummary(
            key = key,
            name = ls.sortedWith(newest).first().person.trim(),
            lent = ls.sumOfPaise { it.amount },
            repaid = ls.sumOfPaise { it.repaid },
            converted = ls.sumOfPaise { it.converted },
            records = ls.size,
            open = ls.count { !it.isSettled },
        )
    }.sortedWith(compareByDescending<PersonSummary> { it.outstanding }.thenBy { it.name.lowercase(Locale.ROOT) })

/** Distinct names already used, most recent first, for suggestions while typing. */
fun knownPeople(list: List<Lending>): List<String> =
    list.sortedWith(newest).map { it.person.trim() }.distinctBy { personKey(it) }

fun isOverdue(l: Lending, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Boolean =
    !l.isSettled && l.dueAtMillis != null && localDate(l.dueAtMillis, zone) < today

private val shortDate = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val longDate = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

/** "Due today", "Due tomorrow", "Due in 5 days", "Overdue by 3 days", "Due 12 Jan". Null when repaid or no due date. */
fun dueLabel(l: Lending, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): String? {
    if (l.isSettled || l.dueAtMillis == null) return null
    val due = localDate(l.dueAtMillis, zone)
    val days = ChronoUnit.DAYS.between(today, due)
    return when {
        days < -1 -> "Overdue by ${-days} days"
        days == -1L -> "Overdue by 1 day"
        days == 0L -> "Due today"
        days == 1L -> "Due tomorrow"
        days <= 7 -> "Due in $days days"
        due.year == today.year -> "Due ${due.format(shortDate)}"
        else -> "Due ${due.format(longDate)}"
    }
}

fun dateLabel(millis: Long, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): String {
    val d = localDate(millis, zone)
    return if (d.year == today.year) d.format(shortDate) else d.format(longDate)
}
