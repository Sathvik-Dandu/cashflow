package com.cashflow.app.feature.dashboard

import com.cashflow.app.core.money.Paise
import org.junit.Assert.assertEquals
import org.junit.Test

class BalanceEngineTest {
    private fun r(rupees: Long) = Paise.ofRupees(rupees)

    @Test fun emptyWorkplaceIsOpeningBalance() {
        assertEquals(r(5_000), BalanceEngine.compute(BalanceInputs(opening = r(5_000))).available)
    }

    @Test fun incomeAndExpenses() {
        val s = BalanceEngine.compute(BalanceInputs(opening = r(1_000), income = r(62_000), expenses = Paise(48_650)))
        assertEquals(Paise(6_300_000 - 48_650), s.available)
    }

    @Test fun lendingThenPartialRepayment() {
        val lent = BalanceEngine.compute(BalanceInputs(opening = r(10_000), lent = r(3_000)))
        assertEquals(r(7_000), lent.available)
        assertEquals(r(3_000), lent.outstandingLending)
        val repaid = BalanceEngine.compute(BalanceInputs(opening = r(10_000), lent = r(3_000), lendingRepaid = r(1_000)))
        assertEquals(r(8_000), repaid.available)
        assertEquals(r(2_000), repaid.outstandingLending)
    }

    @Test fun paidOnBehalfIsReservedUntilReimbursed() {
        val paid = BalanceEngine.compute(BalanceInputs(opening = r(10_000), paidOnBehalf = r(2_000)))
        assertEquals(r(8_000), paid.available)
        assertEquals(r(2_000), paid.outstandingReimbursements)
        val back = BalanceEngine.compute(BalanceInputs(opening = r(10_000), paidOnBehalf = r(2_000), reimbursed = r(2_000)))
        assertEquals(r(10_000), back.available)
        assertEquals(Paise.ZERO, back.outstandingReimbursements)
    }

    @Test fun convertingToExpenseDoesNotLowerAvailableTwice() {
        // Paid ₹5,000 for a friend, got ₹3,000 back, wrote off the rest as an expense.
        val before = BalanceEngine.compute(BalanceInputs(opening = r(10_000), paidOnBehalf = r(5_000), reimbursed = r(3_000)))
        val after = BalanceEngine.compute(
            BalanceInputs(opening = r(10_000), paidOnBehalf = r(5_000), reimbursed = r(3_000), convertedToExpense = r(2_000), expenses = r(2_000)),
        )
        assertEquals(r(8_000), before.available)
        assertEquals(before.available, after.available)
        assertEquals(Paise.ZERO, after.outstandingReimbursements)
    }

    @Test fun owedToYouAddsBothOutstandings() {
        val s = BalanceEngine.compute(BalanceInputs(lent = r(500), lendingRepaid = r(100), paidOnBehalf = r(300)))
        assertEquals(r(700), s.owedToYou)
        assertEquals(r(-700), s.available)
    }

    @Test fun paiseStayExact() {
        val s = BalanceEngine.compute(BalanceInputs(income = Paise(10), expenses = Paise(20), opening = Paise(10)))
        assertEquals(Paise.ZERO, s.available)
    }
}
