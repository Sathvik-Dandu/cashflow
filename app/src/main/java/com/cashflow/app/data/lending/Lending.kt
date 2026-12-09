package com.cashflow.app.data.lending

import com.cashflow.app.core.money.Paise
import com.cashflow.app.data.workplace.WorkplacePaths

const val MAX_PERSON = 60
const val MAX_LENDING_DESCRIPTION = 120
const val MAX_NOTES = 500
const val MAX_REPAYMENT_NOTE = 120

/**
 * The two kinds of money owed back to you. They behave identically (a record, payments back
 * against it, a running total) and differ only in where they live and what they're called.
 */
enum class OwedKind(
    val collection: String,
    val payments: String,
    /** Field holding when the money went out. */
    val dateField: String,
    /** Field holding the running total paid back. */
    val backField: String,
) {
    /** Money lent to someone. */
    LENDING(WorkplacePaths.LENDINGS, WorkplacePaths.REPAYMENTS, "lentAt", "repaidPaise"),

    /** Money you paid for someone else, to be reimbursed. */
    ON_BEHALF(WorkplacePaths.REIMBURSEMENTS, WorkplacePaths.PAYMENTS, "paidAt", "reimbursedPaise"),
}

enum class LendingStatus {
    PENDING,
    PARTIAL,
    REPAID,

    /** Paid on behalf only: the rest was moved to expenses (Transfer to Expense). */
    CONVERTED,
}

/**
 * A lending or a paid-on-behalf record (see [OwedKind]). [repaid] is the running total paid back,
 * kept on the record itself (updated atomically with every payment write) so totals never need
 * every payment. A paid-on-behalf record can also have its remainder moved to expenses:
 * [converted] is that amount and [linkedExpenseId] the expense it became.
 */
data class Lending(
    val id: String,
    val person: String,
    val description: String,
    val amount: Paise,
    val repaid: Paise,
    val lentAtMillis: Long,
    val notes: String = "",
    val dueAtMillis: Long? = null,
    val createdAtMillis: Long = 0L,
    val converted: Paise = Paise.ZERO,
    val linkedExpenseId: String? = null,
    val pending: Boolean = false,
) {
    val outstanding: Paise get() = amount - repaid - converted

    /** Nothing left to come back: fully repaid, or the rest moved to expenses. */
    val isSettled: Boolean get() = !outstanding.isPositive

    val status: LendingStatus
        get() = when {
            converted.isPositive -> LendingStatus.CONVERTED
            repaid.isZero -> LendingStatus.PENDING
            repaid < amount -> LendingStatus.PARTIAL
            else -> LendingStatus.REPAID
        }
}

/** A payment back against a record: a repayment of a lending, or a reimbursement. */
data class Repayment(
    val id: String,
    val amount: Paise,
    val paidAtMillis: Long,
    val note: String = "",
    val createdAtMillis: Long = 0L,
    val pending: Boolean = false,
)
