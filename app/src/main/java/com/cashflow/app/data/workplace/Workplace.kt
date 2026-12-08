package com.cashflow.app.data.workplace

import com.cashflow.app.core.money.Paise

/** A separate book of accounts: its own opening balance and its own records. */
data class Workplace(
    val id: String,
    val name: String,
    val openingBalance: Paise,
    val createdAtMillis: Long,
)

/** How many records a workplace holds, shown before deleting it. */
data class WorkplaceContents(
    val transactions: Long,
    val lendings: Long,
    val paidOnBehalf: Long,
) {
    val isEmpty get() = transactions == 0L && lendings == 0L && paidOnBehalf == 0L
}
