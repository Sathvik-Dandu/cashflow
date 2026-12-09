package com.cashflow.app.feature.lending

import com.cashflow.app.data.lending.LendingStatus
import com.cashflow.app.data.lending.OwedKind
import org.junit.Assert.assertEquals
import org.junit.Test

class OwedTermsTest {
    @Test
    fun `each kind words its statuses and filters`() {
        val lent = OwedKind.LENDING.terms()
        assertEquals("Partially repaid", lent.statusLabel(LendingStatus.PARTIAL))
        assertEquals("Part repaid", lent.statusShort(LendingStatus.PARTIAL))
        assertEquals("Partly repaid", lent.filterLabel(StatusFilter.PARTIAL))
        assertEquals("Repaid", lent.filterLabel(StatusFilter.REPAID))
        assertEquals("Lending for Ravi deleted", lent.deleted("Ravi"))

        val paid = OwedKind.ON_BEHALF.terms()
        assertEquals("Fully reimbursed", paid.statusLabel(LendingStatus.REPAID))
        assertEquals("Partly reimbursed", paid.filterLabel(StatusFilter.PARTIAL))
        assertEquals("Reimbursed", paid.filterLabel(StatusFilter.REPAID))
        assertEquals("Reimbursement from Asha", paid.paymentFrom("Asha"))
        assertEquals("Paid 3 Dec", paid.recordedOn("3 Dec"))
    }
}
