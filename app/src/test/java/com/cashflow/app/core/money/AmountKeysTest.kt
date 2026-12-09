package com.cashflow.app.core.money

import org.junit.Assert.assertEquals
import org.junit.Test

class AmountKeysTest {
    private fun type(keys: String) = keys.fold("") { acc, k -> AmountKeys.press(acc, k) }

    @Test fun `digits, point and operators build a calculation`() {
        assertEquals("1200+350", type("1200+350"))
        assertEquals("0.5", type(".5"))
        assertEquals("12.34", type("12.345"))
        assertEquals("5", type("05"))
        assertEquals("1.5", type("1..5"))
    }

    @Test fun `operators replace each other and never lead`() {
        assertEquals("", type("+"))
        assertEquals("10*", type("10+*"))
        assertEquals("10-", type("10.-"))
    }

    @Test fun `backspace removes the last key`() {
        assertEquals("12", AmountKeys.press("12+", AmountKeys.BACKSPACE))
        assertEquals("", AmountKeys.press("", AmountKeys.BACKSPACE))
    }

    @Test fun `display groups digits the Indian way and spaces operators`() {
        assertEquals("1,25,000 + 50.5 × 2", AmountKeys.display("125000+50.5*2"))
        assertEquals("1,000 − 200 ÷ 4", AmountKeys.display("1000-200/4"))
        assertEquals("999", AmountKeys.display("999"))
    }
}
