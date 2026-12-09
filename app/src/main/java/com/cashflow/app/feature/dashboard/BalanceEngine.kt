package com.cashflow.app.feature.dashboard

import com.cashflow.app.core.money.Paise

/**
 * Every figure the dashboard shows for one workplace, from exact paise totals.
 *
 * Accounting convention (confirmed for Cashflow):
 *
 *   Available = Opening + Income + Lending repaid − Expenses − Lent − Outstanding paid-on-behalf
 *
 * - Outstanding lending        = Lent − Lending repaid
 * - Outstanding paid-on-behalf = Paid on behalf − Reimbursed − Converted to expense
 *
 * Paying for someone lowers Available through the outstanding figure, not as an expense. When
 * they pay you back, the outstanding figure drops and Available recovers. When the remainder is
 * converted to an expense, a normal expense transaction carries it (so it is already inside
 * [expenses]) and the outstanding figure drops by the same amount, so Available does not fall a
 * second time.
 */
data class BalanceInputs(
    val opening: Paise = Paise.ZERO,
    val income: Paise = Paise.ZERO,
    /** All expense transactions, including ones created by converting paid-on-behalf. */
    val expenses: Paise = Paise.ZERO,
    val lent: Paise = Paise.ZERO,
    val lendingRepaid: Paise = Paise.ZERO,
    val paidOnBehalf: Paise = Paise.ZERO,
    val reimbursed: Paise = Paise.ZERO,
    val convertedToExpense: Paise = Paise.ZERO,
)

data class BalanceSheet(
    val inputs: BalanceInputs,
    val outstandingLending: Paise,
    val outstandingReimbursements: Paise,
    val available: Paise,
) {
    /** Lent money and paid-on-behalf still to come back to you. */
    val owedToYou get() = outstandingLending + outstandingReimbursements
}

object BalanceEngine {
    fun compute(i: BalanceInputs): BalanceSheet {
        val outstandingLending = i.lent - i.lendingRepaid
        val outstandingReimbursements = i.paidOnBehalf - i.reimbursed - i.convertedToExpense
        val available = i.opening + i.income + i.lendingRepaid - i.expenses - i.lent - outstandingReimbursements
        return BalanceSheet(i, outstandingLending, outstandingReimbursements, available)
    }
}
