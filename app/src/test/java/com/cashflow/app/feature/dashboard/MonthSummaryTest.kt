package com.cashflow.app.feature.dashboard

import com.cashflow.app.core.money.Paise
import com.cashflow.app.data.ledger.Category
import com.cashflow.app.data.ledger.Transaction
import com.cashflow.app.data.ledger.TxType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class MonthSummaryTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(m: Int, d: Int) = LocalDate.of(2026, m, d).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
    private fun exp(id: String, rupees: Long, cat: String?, m: Int, d: Int) = Transaction(id, TxType.EXPENSE, Paise.ofRupees(rupees), "", cat, at(m, d), 0)

    private val cats = listOf(Category("food", "Food", TxType.EXPENSE), Category("rent", "Rent", TxType.EXPENSE), Category("fun", "Fun", TxType.EXPENSE))
        .associateBy { it.id }

    @Test fun summarisesThisMonthOnly() {
        val txs = listOf(
            exp("1", 15_000, "rent", 12, 1),
            exp("2", 500, "food", 12, 3),
            exp("3", 300, null, 12, 4),
            exp("4", 200, "gone", 12, 5), // deleted category -> Uncategorized
            exp("5", 100, "fun", 12, 6),
            exp("6", 9_000, "rent", 11, 2),
            Transaction("7", TxType.INCOME, Paise.ofRupees(62_000), "", null, at(12, 1), 0),
        )
        val s = monthSummary(txs, cats, today = LocalDate.of(2026, 12, 9), zone = zone)
        assertEquals(Paise.ofRupees(16_100), s.spent)
        assertEquals(Paise.ofRupees(62_000), s.earned)
        assertEquals(Paise.ofRupees(9_000), s.spentLastMonth)
        assertEquals(listOf("Rent", "Food", "Uncategorized"), s.topCategories.map { it.name })
        assertEquals(Paise.ofRupees(500), s.topCategories[2].amount)
        assertEquals(Paise.ofRupees(100), s.otherSpent)
    }

    @Test fun emptyMonth() {
        val s = monthSummary(emptyList(), cats, today = LocalDate.of(2026, 12, 9), zone = zone)
        assertEquals(Paise.ZERO, s.spent)
        assertEquals(0, s.topCategories.size)
    }
}
