package com.cashflow.app.feature.lending

import com.cashflow.app.data.lending.LendingStatus
import com.cashflow.app.data.lending.OwedKind

/**
 * Every word that differs between lent money and paid on behalf. The screens, sheets and view
 * model are shared; only these strings change.
 */
data class OwedTerms(
    val title: String,
    /** The add action: header button, empty-state button and new-record sheet title. */
    val add: String,
    val editTitle: String,
    val saveNew: String,
    /** Lower-case noun used in messages: "save this lending". */
    val recordNoun: String,
    val personLabel: String,
    val personMissing: String,
    /** "Lent" / "Paid": the original amount. */
    val amountLabel: String,
    /** "Lent on" / "Paid on". */
    val dateLabel: String,
    /** "Paid back" / "Reimbursed": the running total. */
    val backLabel: String,
    val backInFull: String,
    val nothingBackYet: String,
    /** "Repayment" / "Reimbursement". */
    val payment: String,
    val emptyTitle: String,
    val emptyBody: String,
    val personAllBack: String,
    private val partialStatus: String,
    private val fullStatus: String,
    private val partialShort: String,
    private val fullShort: String,
) {
    /** For the details screen: "Partially repaid". */
    fun statusLabel(s: LendingStatus) = when (s) {
        LendingStatus.PENDING -> "Pending"
        LendingStatus.PARTIAL -> partialStatus
        LendingStatus.REPAID -> fullStatus
        LendingStatus.CONVERTED -> "Moved to expenses"
    }

    /** For list rows and filters, where space is tight: "Part repaid". */
    fun statusShort(s: LendingStatus) = when (s) {
        LendingStatus.PENDING -> "Pending"
        LendingStatus.PARTIAL -> partialShort
        LendingStatus.REPAID -> fullShort
        LendingStatus.CONVERTED -> "Moved"
    }

    fun filterLabel(f: StatusFilter) = when (f) {
        StatusFilter.OPEN -> "Open"
        StatusFilter.ALL -> "All"
        StatusFilter.PENDING -> "Pending"
        StatusFilter.PARTIAL -> "Partly ${partialStatus.substringAfter(' ')}"
        StatusFilter.REPAID -> fullShort
    }

    val paymentNoun get() = payment.lowercase()
    fun paymentFrom(person: String) = "$payment from $person"
    fun deleted(person: String) = "${recordNoun.replaceFirstChar { it.uppercase() }} for $person deleted"
    fun recordedOn(date: String) = "$amountLabel $date"
}

fun OwedKind.terms(): OwedTerms = when (this) {
    OwedKind.LENDING -> OwedTerms(
        title = "Lent money",
        add = "Lend money",
        editTitle = "Edit lending",
        saveNew = "Save lending",
        recordNoun = "lending",
        personLabel = "To whom",
        personMissing = "Who did you lend to?",
        amountLabel = "Lent",
        dateLabel = "Lent on",
        backLabel = "Paid back",
        backInFull = "Paid back in full",
        nothingBackYet = "Nothing paid back yet.",
        payment = "Repayment",
        emptyTitle = "Nobody owes you",
        emptyBody = "When you lend money, note it here. Record repayments as they come in and Cashflow keeps track of what's still owed.",
        personAllBack = "All paid back",
        partialStatus = "Partially repaid",
        fullStatus = "Fully repaid",
        partialShort = "Part repaid",
        fullShort = "Repaid",
    )
    OwedKind.ON_BEHALF -> OwedTerms(
        title = "Paid on behalf",
        add = "Pay for someone",
        editTitle = "Edit payment",
        saveNew = "Save payment",
        recordNoun = "payment",
        personLabel = "For whom",
        personMissing = "Who did you pay for?",
        amountLabel = "Paid",
        dateLabel = "Paid on",
        backLabel = "Reimbursed",
        backInFull = "Reimbursed in full",
        nothingBackYet = "Nothing reimbursed yet.",
        payment = "Reimbursement",
        emptyTitle = "Nothing to get back",
        emptyBody = "When you pay for someone else, like a bill, tickets or a meal, note it here. Record what they send back and Cashflow keeps track of what's still due.",
        personAllBack = "All reimbursed",
        partialStatus = "Partially reimbursed",
        fullStatus = "Fully reimbursed",
        partialShort = "Part paid",
        fullShort = "Reimbursed",
    )
}
