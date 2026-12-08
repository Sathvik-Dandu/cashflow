package com.cashflow.app.core.money

import org.junit.Assert.assertEquals
import org.junit.Test

class InrTest {
    private fun r(rupees: Long) = Paise.ofRupees(rupees)

    @Test fun `groups the Indian way`() {
        assertEquals("₹0", r(0).toInr())
        assertEquals("₹999", r(999).toInr())
        assertEquals("₹1,000", r(1_000).toInr())
        assertEquals("₹10,000", r(10_000).toInr())
        assertEquals("₹1,00,000", r(1_00_000).toInr())
        assertEquals("₹10,00,000", r(10_00_000).toInr())
        assertEquals("₹1,00,00,000", r(1_00_00_000).toInr())
        assertEquals("₹12,34,56,789", r(12_34_56_789).toInr())
    }

    @Test fun `paise shown only when present in AUTO mode`() {
        assertEquals("₹1,234.50", Paise(1_234_50).toInr())
        assertEquals("₹0.05", Paise(5).toInr())
        assertEquals("₹1,234", Paise(1_234_00).toInr())
        assertEquals("₹1,234.00", Paise(1_234_00).toInr(Inr.Decimals.ALWAYS))
        assertEquals("₹1,234", Paise(1_234_99).toInr(Inr.Decimals.NEVER))
    }

    @Test fun `signs`() {
        assertEquals("−₹2,500", r(-2_500).toInr())
        assertEquals("+₹2,500", r(2_500).toInr(signed = true))
        assertEquals("₹0", r(0).toInr(signed = true))
    }

    @Test fun `arithmetic is exact`() {
        // 0.1 + 0.2 style cases that break with Double
        assertEquals(Paise(30), Paise(10) + Paise(20))
        assertEquals(Paise(1_000_00), listOf(Paise(333_33), Paise(333_33), Paise(333_34)).sum())
    }
}
