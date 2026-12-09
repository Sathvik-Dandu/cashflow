package com.cashflow.app.data.lending

import com.cashflow.app.core.money.Paise

const val MAX_PERSON = 60
const val MAX_LENDING_DESCRIPTION = 120
const val MAX_NOTES = 500
const val MAX_REPAYMENT_NOTE = 120

enum class LendingStatus(val label: String) {
    PENDING("Pending"),
    PARTIAL("Partially repaid"),
    REPAID("Fully repaid"),
}

/**
 * Money lent to someone. [repaid] is the running total of its repayments, kept on the record
 * itself (updated atomically with every repayment write) so totals never need every repayment.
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
    val pending: Boolean = false,
) {
    val outstanding: Paise get() = amount - repaid
    val status: LendingStatus
        get() = when {
            repaid.isZero -> LendingStatus.PENDING
            repaid < amount -> LendingStatus.PARTIAL
            else -> LendingStatus.REPAID
        }
}

data class Repayment(
    val id: String,
    val amount: Paise,
    val paidAtMillis: Long,
    val note: String = "",
    val createdAtMillis: Long = 0L,
    val pending: Boolean = false,
)
