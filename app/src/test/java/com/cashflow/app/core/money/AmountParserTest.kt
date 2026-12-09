package com.cashflow.app.core.money

import com.cashflow.app.core.money.AmountParser.Reason
import com.cashflow.app.core.money.AmountParser.Result
import org.junit.Assert.assertEquals
import org.junit.Test

class AmountParserTest {
    private fun ok(input: String) = (AmountParser.parse(input) as Result.Ok).amount.value
    private fun bad(input: String) = (AmountParser.parse(input) as Result.Invalid).reason

    @Test fun `parses valid input`() {
        assertEquals(1_500_00L, ok("1500"))
        assertEquals(1_500_00L, ok("1,500"))
        assertEquals(1_50_000_50L, ok("1,50,000.5"))
        assertEquals(1_500_75L, ok("₹ 1,500.75"))
        assertEquals(50L, ok(".5"))
        assertEquals(1_00L, ok("1."))
        assertEquals(7_00L, ok("007"))
    }

    @Test fun `rejects invalid input`() {
        assertEquals(Reason.EMPTY, bad("  "))
        assertEquals(Reason.NOT_A_NUMBER, bad("-100"))
        assertEquals(Reason.NOT_A_NUMBER, bad("12a"))
        assertEquals(Reason.NOT_A_NUMBER, bad("."))
        assertEquals(Reason.NOT_A_NUMBER, bad("1.2.3"))
        assertEquals(Reason.TOO_MANY_DECIMALS, bad("1.234"))
        assertEquals(Reason.ZERO, bad("0.00"))
        assertEquals(Reason.TOO_LARGE, bad("1000000000000"))
    }

    @Test fun `zero allowed when asked`() {
        assertEquals(Result.Ok(Paise.ZERO), AmountParser.parse("0", allowZero = true))
    }

    @Test fun `editable text round-trips`() {
        assertEquals("1500.50", AmountParser.toEditableText(Paise(1_500_50)))
        assertEquals("1500", AmountParser.toEditableText(Paise(1_500_00)))
        assertEquals("0.05", AmountParser.toEditableText(Paise(5)))
    }

    @Test fun `sums add and subtract exactly`() {
        assertEquals(1_500_00L, ok("1200+350-50"))
        assertEquals(380_00L, ok("500 − 120"))
        assertEquals(30L, ok("0.10+0.20"))
        assertEquals(1_000_50L, ok("₹ 1,000 + 0.50"))
    }

    @Test fun `bad sums are refused`() {
        assertEquals(Reason.NOT_A_NUMBER, bad("100+"))
        assertEquals(Reason.NOT_A_NUMBER, bad("-100"))
        assertEquals(Reason.NOT_A_NUMBER, bad("100++5"))
        assertEquals(Reason.ZERO, bad("100-100"))
        assertEquals(Reason.ZERO, bad("100-200"))
        assertEquals(Reason.TOO_MANY_DECIMALS, bad("10+1.555"))
    }

    @Test fun `multiply and divide come before add and subtract`() {
        assertEquals(1_000_00L, ok("250*4"))
        assertEquals(1_000_00L, ok("250×4"))
        assertEquals(250_00L, ok("1000÷4"))
        assertEquals(1_100_00L, ok("100+250*4"))
        assertEquals(400_00L, ok("500-200/2"))
        assertEquals(333_33L, ok("1000/3"))
        assertEquals(666_67L, ok("2000/3"))
        assertEquals(1_50L, ok("0.5*3"))
    }

    @Test fun `bad calculations are refused`() {
        assertEquals(Reason.NOT_A_NUMBER, bad("100/0"))
        assertEquals(Reason.NOT_A_NUMBER, bad("*5"))
        assertEquals(Reason.NOT_A_NUMBER, bad("5*"))
        assertEquals(Reason.TOO_LARGE, bad("999999999999*999999999999"))
        assertEquals(Reason.ZERO, bad("5-10/2"))
    }
}
