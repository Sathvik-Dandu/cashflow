package com.cashflow.app.feature.lending

import com.cashflow.app.core.money.Paise
import com.cashflow.app.data.lending.Lending
import com.cashflow.app.data.lending.LendingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class LendingLogicTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 9)
    private fun at(d: LocalDate) = d.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
    private fun lend(id: String, person: String, amount: Long, repaid: Long = 0, daysAgo: Long = 0, due: LocalDate? = null, description: String = "") =
        Lending(id, person, description, Paise.ofRupees(amount), Paise.ofRupees(repaid), at(today.minusDays(daysAgo)), dueAtMillis = due?.let(::at))

    @Test fun statusFollowsRepaid() {
        assertEquals(LendingStatus.PENDING, lend("a", "Ravi", 1000).status)
        assertEquals(LendingStatus.PARTIAL, lend("a", "Ravi", 1000, 400).status)
        assertEquals(LendingStatus.REPAID, lend("a", "Ravi", 1000, 1000).status)
        assertEquals(Paise.ofRupees(600), lend("a", "Ravi", 1000, 400).outstanding)
    }

    @Test fun totals() {
        val t = lendingTotals(listOf(lend("a", "Ravi", 1000, 400), lend("b", "Asha", 500, 500), lend("c", "Ravi", 200)))
        assertEquals(Paise.ofRupees(1700), t.amount)
        assertEquals(Paise.ofRupees(900), t.repaid)
        assertEquals(Paise.ofRupees(800), t.outstanding)
        assertEquals(2, t.open)
    }

    @Test fun defaultFilterShowsOpenNewestFirst() {
        val list = listOf(lend("old", "Ravi", 100, daysAgo = 5), lend("done", "Asha", 100, 100, daysAgo = 1), lend("new", "Ravi", 100, daysAgo = 0))
        assertEquals(listOf("new", "old"), applyLendingFilter(list, LendingFilter()).map { it.id })
        assertEquals(listOf("new", "done", "old"), applyLendingFilter(list, LendingFilter(status = StatusFilter.ALL)).map { it.id })
    }

    @Test fun searchByPersonDescriptionAndAmount() {
        val list = listOf(lend("a", "Ravi Kumar", 1500, description = "Train tickets"), lend("b", "Asha", 250))
        assertEquals(listOf("a"), applyLendingFilter(list, LendingFilter(query = "ravi")).map { it.id })
        assertEquals(listOf("a"), applyLendingFilter(list, LendingFilter(query = "train")).map { it.id })
        assertEquals(listOf("a"), applyLendingFilter(list, LendingFilter(query = "1,500")).map { it.id })
        assertEquals(listOf("b"), applyLendingFilter(list, LendingFilter(query = "₹250")).map { it.id })
    }

    @Test fun personFilterIgnoresCaseAndSpaces() {
        val list = listOf(lend("a", "Ravi", 100), lend("b", " ravi  ", 100), lend("c", "Asha", 100))
        assertEquals(setOf("a", "b"), applyLendingFilter(list, LendingFilter(person = personKey("RAVI"))).map { it.id }.toSet())
    }

    @Test fun dueSortPutsSoonestOpenFirst() {
        val list = listOf(
            lend("none", "A", 100),
            lend("later", "B", 100, due = today.plusDays(10)),
            lend("soon", "C", 100, due = today.plusDays(1)),
            lend("paid", "D", 100, 100, due = today.minusDays(3)),
        )
        assertEquals(listOf("soon", "later", "none", "paid"), applyLendingFilter(list, LendingFilter(status = StatusFilter.ALL, sort = LendingSort.DUE)).map { it.id })
    }

    @Test fun personSummariesGroupAndSortByOutstanding() {
        val list = listOf(lend("a", "ravi", 1000, 200, daysAgo = 3), lend("b", "Ravi", 500, daysAgo = 1), lend("c", "Asha", 2000, 2000))
        val s = personSummaries(list)
        assertEquals(listOf("Ravi", "Asha"), s.map { it.name })
        assertEquals(Paise.ofRupees(1300), s[0].outstanding)
        assertEquals(2, s[0].records)
        assertEquals(0, s[1].open)
    }

    @Test fun dueLabels() {
        assertEquals("Due today", dueLabel(lend("a", "R", 1, due = today), today, zone))
        assertEquals("Due tomorrow", dueLabel(lend("a", "R", 1, due = today.plusDays(1)), today, zone))
        assertEquals("Due in 5 days", dueLabel(lend("a", "R", 1, due = today.plusDays(5)), today, zone))
        assertEquals("Overdue by 3 days", dueLabel(lend("a", "R", 1, due = today.minusDays(3)), today, zone))
        assertEquals("Due 1 Jan 2027", dueLabel(lend("a", "R", 1, due = LocalDate.of(2027, 1, 1)), today, zone))
        assertNull(dueLabel(lend("a", "R", 1, 1, due = today.minusDays(3)), today, zone))
        assertTrue(isOverdue(lend("a", "R", 1, due = today.minusDays(1)), today, zone))
        assertFalse(isOverdue(lend("a", "R", 1, due = today), today, zone))
    }

    @Test fun knownPeopleAreDistinctMostRecentFirst() {
        val list = listOf(lend("a", "Ravi", 1, daysAgo = 5), lend("b", "Asha", 1, daysAgo = 2), lend("c", "ravi", 1, daysAgo = 0))
        assertEquals(listOf("ravi", "Asha"), knownPeople(list))
    }

    @Test fun `moving the rest to expenses settles the record`() {
        val moved = lend("m", "Meera", 3000, 1000, due = today.minusDays(3)).copy(converted = Paise.ofRupees(2000), linkedExpenseId = "conv-m")
        assertEquals(LendingStatus.CONVERTED, moved.status)
        assertTrue(moved.isSettled)
        assertEquals(Paise.ZERO, moved.outstanding)
        // Settled records are never overdue and aren't "open".
        assertFalse(isOverdue(moved, today, zone))
        assertNull(dueLabel(moved, today, zone))
        assertTrue(applyLendingFilter(listOf(moved), LendingFilter(status = StatusFilter.OPEN)).isEmpty())
        assertEquals(1, applyLendingFilter(listOf(moved), LendingFilter(status = StatusFilter.REPAID)).size)

        val t = lendingTotals(listOf(moved, lend("o", "Ravi", 500)))
        assertEquals(Paise.ofRupees(2000), t.converted)
        assertEquals(Paise.ofRupees(500), t.outstanding)
        assertEquals(1, t.open)
        assertEquals(Paise.ZERO, personSummaries(listOf(moved)).single().outstanding)
    }
}
