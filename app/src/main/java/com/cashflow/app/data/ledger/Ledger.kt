package com.cashflow.app.data.ledger

import com.cashflow.app.core.money.Paise

enum class TxType(val wire: String) {
    INCOME("income"), EXPENSE("expense");

    companion object {
        fun fromWire(value: String?) = entries.firstOrNull { it.wire == value }
    }
}

/** Where a transaction came from. */
object TxSource {
    const val MANUAL = "manual"

    /** Moved from a paid-on-behalf record (Transfer to Expense); [Transaction.linkedRecordId] names it. */
    const val TRANSFER = "transfer"
}

data class Transaction(
    val id: String,
    val type: TxType,
    val amount: Paise,
    val description: String,
    /** Null means Uncategorized. Never filled in automatically. */
    val categoryId: String?,
    val occurredAtMillis: Long,
    val createdAtMillis: Long,
    val source: String = TxSource.MANUAL,
    /** For a moved expense, the paid-on-behalf record it came from. */
    val linkedRecordId: String? = null,
    /** Saved on this phone, not yet confirmed by the cloud. */
    val pending: Boolean = false,
) {
    val isTransfer get() = source == TxSource.TRANSFER
}

data class Category(
    val id: String,
    val name: String,
    val type: TxType,
    val pending: Boolean = false,
)

const val MAX_DESCRIPTION = 120
const val MAX_CATEGORY_NAME = 30
