package com.cashflow.app.feature.main

import com.cashflow.app.core.validation.Validators
import com.cashflow.app.data.workplace.WorkplaceContents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkplaceTextTest {
    @Test fun workplaceNameRules() {
        assertNotNull(Validators.workplaceName("   "))
        assertNull(Validators.workplaceName("Business"))
        assertNull(Validators.workplaceName("a".repeat(40)))
        assertNotNull(Validators.workplaceName("a".repeat(41)))
    }

    @Test fun emptyWorkplaceSummary() {
        assertTrue(deleteSummary(WorkplaceContents(0, 0, 0)).startsWith("This workplace has no records"))
    }

    @Test fun summaryListsWhatIsLost() {
        assertEquals(
            "This permanently deletes 1 transaction and 2 lent records, with their repayments and payments. This can't be undone.",
            deleteSummary(WorkplaceContents(1, 2, 0)),
        )
        assertEquals(
            "This permanently deletes 3 transactions, 1 lent record and 1 paid-on-behalf record, with their repayments and payments. This can't be undone.",
            deleteSummary(WorkplaceContents(3, 1, 1)),
        )
    }
}
