package com.cashflow.app.feature.dashboard

import com.cashflow.app.core.money.Paise
import com.cashflow.app.data.ledger.Category
import com.cashflow.app.data.ledger.Transaction
import com.cashflow.app.data.ledger.TxType
import com.cashflow.app.feature.ledger.UNCATEGORIZED
import com.cashflow.app.feature.ledger.localDate
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class CategoryShare(val categoryId: String?, val name: String, val amount: Paise, val share: Float)

data class MonthSummary(
    val month: YearMonth,
    val spent: Paise,
    val earned: Paise,
    val spentLastMonth: Paise,
    /** Biggest expense categories this month, largest first (Uncategorized counts as one). */
    val topCategories: List<CategoryShare>,
    val otherSpent: Paise,
) {
    /** Positive when this month is above last month so far. */
    val changeVsLastMonth get() = spent - spentLastMonth
}

fun monthSummary(
    txs: List<Transaction>,
    categories: Map<String, Category>,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault(),
    top: Int = 3,
): MonthSummary {
    val month = YearMonth.from(today)
    val last = month.minusMonths(1)
    var spent = 0L
    var earned = 0L
    var spentLast = 0L
    val byCategory = LinkedHashMap<String?, Long>()
    for (t in txs) {
        val m = YearMonth.from(localDate(t.occurredAtMillis, zone))
        when {
            m == month && t.type == TxType.EXPENSE -> {
                spent = Math.addExact(spent, t.amount.value)
                // A category that no longer exists counts as Uncategorized.
                val key = t.categoryId?.takeIf { categories.containsKey(it) }
                byCategory[key] = Math.addExact(byCategory[key] ?: 0L, t.amount.value)
            }
            m == month && t.type == TxType.INCOME -> earned = Math.addExact(earned, t.amount.value)
            m == last && t.type == TxType.EXPENSE -> spentLast = Math.addExact(spentLast, t.amount.value)
        }
    }
    val sorted = byCategory.entries.sortedByDescending { it.value }
    val shown = sorted.take(top).map { (id, amount) ->
        CategoryShare(id, id?.let { categories[it]?.name } ?: UNCATEGORIZED, Paise(amount), if (spent == 0L) 0f else amount.toFloat() / spent)
    }
    val other = sorted.drop(top).sumOf { it.value }
    return MonthSummary(month, Paise(spent), Paise(earned), Paise(spentLast), shown, Paise(other))
}
