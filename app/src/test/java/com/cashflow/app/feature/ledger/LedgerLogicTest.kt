package com.cashflow.app.feature.ledger

import androidx.compose.ui.text.AnnotatedString
import com.cashflow.app.core.money.Paise
import com.cashflow.app.data.ledger.Category
import com.cashflow.app.data.ledger.Transaction
import com.cashflow.app.data.ledger.TxType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class LedgerLogicTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(y: Int, m: Int, d: Int, h: Int = 12) = LocalDate.of(y, m, d).atTime(h, 0).atZone(zone).toInstant().toEpochMilli()

    private val food = Category("food", "Food", TxType.EXPENSE)
    private val salary = Category("sal", "Salary", TxType.INCOME)
    private val cats = mapOf(food.id to food, salary.id to salary)

    private val txs = listOf(
        Transaction("1", TxType.EXPENSE, Paise(48_600), "Swiggy dinner", "food", at(2026, 12, 8, 21), 1),
        Transaction("2", TxType.INCOME, Paise(6_200_000), "December pay", "sal", at(2026, 12, 1), 2),
        Transaction("3", TxType.EXPENSE, Paise(150_000), "Electricity", null, at(2026, 11, 28), 3),
        Transaction("4", TxType.EXPENSE, Paise(20_000), "Auto", "deleted-category", at(2026, 12, 8, 9), 4),
    )

    @Test fun totalsUseExactPaise() {
        val t = totals(txs)
        assertEquals(Paise(6_200_000), t.income)
        assertEquals(Paise(48_600 + 150_000 + 20_000), t.expenses)
        assertEquals(Paise(6_200_000 - 218_600), t.net)
    }

    @Test fun newestFirstByDefault() {
        assertEquals(listOf("1", "4", "2", "3"), applyFilter(txs, HistoryFilter(), cats, zone).map { it.id })
    }

    @Test fun typeAndSort() {
        val r = applyFilter(txs, HistoryFilter(type = TypeFilter.EXPENSE, sort = SortOrder.HIGHEST), cats, zone)
        assertEquals(listOf("3", "1", "4"), r.map { it.id })
    }

    @Test fun missingCategoryCountsAsUncategorized() {
        val r = applyFilter(txs, HistoryFilter(category = CategoryFilter.Uncategorized), cats, zone)
        assertEquals(setOf("3", "4"), r.map { it.id }.toSet())
    }

    @Test fun searchMatchesTextCategoryAndAmount() {
        assertEquals(listOf("1"), applyFilter(txs, HistoryFilter(query = "swig"), cats, zone).map { it.id })
        assertEquals(listOf("2"), applyFilter(txs, HistoryFilter(query = "salary"), cats, zone).map { it.id })
        assertEquals(listOf("3"), applyFilter(txs, HistoryFilter(query = "1,500"), cats, zone).map { it.id })
    }

    @Test fun dateRangeIsInclusiveOfWholeDays() {
        val r = applyFilter(txs, HistoryFilter(range = DayRange(LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 8))), cats, zone)
        assertEquals(listOf("1", "4"), r.map { it.id })
    }

    @Test fun groupsByDayInOrder() {
        val g = groupByDay(applyFilter(txs, HistoryFilter(), cats, zone), zone)
        assertEquals(listOf(LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 1), LocalDate.of(2026, 11, 28)), g.map { it.first })
        assertEquals(2, g[0].second.size)
    }

    @Test fun dayLabels() {
        val today = LocalDate.of(2026, 12, 9)
        assertEquals("Today", dayLabel(today, today))
        assertEquals("Yesterday", dayLabel(today.minusDays(1), today))
        assertEquals("Mon, 7 Dec", dayLabel(LocalDate.of(2026, 12, 7), today))
        assertEquals("Thu, 25 Dec 2025", dayLabel(LocalDate.of(2025, 12, 25), today))
    }

    @Test fun indianGroupingWhileTyping() {
        val t = IndianGroupingTransformation.filter(AnnotatedString("125000.5"))
        assertEquals("1,25,000.5", t.text.text)
        assertEquals(10, t.offsetMapping.originalToTransformed(8))
        assertEquals(8, t.offsetMapping.transformedToOriginal(10))
        assertEquals(3, t.offsetMapping.originalToTransformed(2))
        assertEquals("", IndianGroupingTransformation.filter(AnnotatedString("")).text.text)
    }
}
