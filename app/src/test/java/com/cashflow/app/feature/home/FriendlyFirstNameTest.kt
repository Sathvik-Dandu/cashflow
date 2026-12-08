package com.cashflow.app.feature.home

import org.junit.Assert.assertEquals
import org.junit.Test

class FriendlyFirstNameTest {
    @Test fun `skips initials`() {
        assertEquals("Sathvik", friendlyFirstName("D. Sathvik"))
        assertEquals("Sathvik", friendlyFirstName("D Sathvik"))
        assertEquals("Priya", friendlyFirstName("Priya Sharma"))
        assertEquals("A", friendlyFirstName("A"))
        assertEquals("there", friendlyFirstName("   "))
    }
}
