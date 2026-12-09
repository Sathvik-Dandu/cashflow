package com.cashflow.app.feature.reports

import com.cashflow.app.core.money.Paise
import com.cashflow.app.data.ledger.Category
import com.cashflow.app.data.ledger.Transaction
import com.cashflow.app.data.ledger.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ReportLogicTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    private fun tx(id: String, type: TxType, rupees: Long, date: Long, cat: String? = null) =
        Transaction(id, type, Paise.ofRupees(rupees), id, cat, date, 0)
    private val cats = mapOf("food" to Category("food", "Food", TxType.EXPENSE))

    @Test fun `periods line up with the calendar`() {
        val q = ReportPeriod.containing(PeriodKind.QUARTER, LocalDate.of(2026, 12, 9))
        assertEquals(LocalDate.of(2026, 10, 1), q.start)
        assertEquals(LocalDate.of(2027, 1, 1), q.end)
        assertEquals("Oct – Dec 2026", q.label)
        assertEquals("December 2026", ReportPeriod.containing(PeriodKind.MONTH, LocalDate.of(2026, 12, 9)).label)
        assertEquals(LocalDate.of(2026, 7, 1), q.shift(-1).start)
    }

    @Test fun `a month report sums, compares and splits by category`() {
        val txs = listOf(
            tx("a", TxType.EXPENSE, 300, at(2026, 12, 2), "food"),
            tx("b", TxType.EXPENSE, 100, at(2026, 12, 2)),
            tx("c", TxType.INCOME, 1000, at(2026, 12, 5)),
            tx("d", TxType.EXPENSE, 250, at(2026, 11, 20)),
            tx("e", TxType.EXPENSE, 999, at(2027, 1, 1)),
        )
        val r = buildReport(txs, cats, ReportPeriod.containing(PeriodKind.MONTH, LocalDate.of(2026, 12, 9)), zone)
        assertEquals(Paise.ofRupees(400), r.spent)
        assertEquals(Paise.ofRupees(1000), r.earned)
        assertEquals(Paise.ofRupees(250), r.spentBefore)
        assertEquals(Paise.ofRupees(150), r.spentChange)
        assertEquals(3, r.count)
        assertEquals(31, r.buckets.size)
        assertEquals(Paise.ofRupees(400), r.buckets[1].spent)
        assertEquals(listOf("Food", "Uncategorized"), r.categories.map { it.name })
        assertEquals(0.75f, r.categories[0].share, 0.001f)
        assertEquals("a", r.biggest.first().id)
        assertTrue(r.months.isEmpty())
    }

    @Test fun `a year report has a row per month`() {
        val txs = listOf(
            tx("a", TxType.EXPENSE, 300, at(2026, 3, 2)),
            tx("b", TxType.INCOME, 500, at(2026, 3, 9)),
            tx("c", TxType.EXPENSE, 100, at(2026, 12, 31)),
        )
        val r = buildReport(txs, cats, ReportPeriod.containing(PeriodKind.YEAR, LocalDate.of(2026, 6, 1)), zone)
        assertEquals(12, r.months.size)
        assertEquals(Paise.ofRupees(200), r.months[2].net)
        assertEquals(Paise.ofRupees(100), r.months[11].spent)
    }

    @Test fun `a quarter is split into weeks`() {
        val r = buildReport(emptyList(), cats, ReportPeriod.containing(PeriodKind.QUARTER, LocalDate.of(2026, 12, 9)), zone)
        assertEquals(14, r.buckets.size)
        assertTrue(r.isEmpty)
    }
}
