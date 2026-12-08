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
}
