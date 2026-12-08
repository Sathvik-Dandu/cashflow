package com.cashflow.app.data.workplace

/**
 * Firestore layout for one person. Everything a workplace owns lives under it, so isolation
 * between workplaces is structural: a query in one workplace cannot see another's records.
 *
 * users/{uid}/workplaces/{wpId}
 *   transactions/{id}
 *   categories/{id}
 *   lendings/{id}/repayments/{id}
 *   reimbursements/{id}/payments/{id}
 */
object WorkplacePaths {
    const val WORKPLACES = "workplaces"
    const val TRANSACTIONS = "transactions"
    const val CATEGORIES = "categories"
    const val LENDINGS = "lendings"
    const val REPAYMENTS = "repayments"
    const val REIMBURSEMENTS = "reimbursements"
    const val PAYMENTS = "payments"

    /** Child collections and their own nested collections, deepest first when deleting. */
    val CHILDREN: Map<String, List<String>> = mapOf(
        TRANSACTIONS to emptyList(),
        CATEGORIES to emptyList(),
        LENDINGS to listOf(REPAYMENTS),
        REIMBURSEMENTS to listOf(PAYMENTS),
    )

    /** ID of the workplace created automatically on first sign-in. Deterministic so two phones can't both create one. */
    const val DEFAULT_ID = "personal"
    const val DEFAULT_NAME = "Personal"
}
