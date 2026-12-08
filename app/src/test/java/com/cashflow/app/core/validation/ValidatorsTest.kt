package com.cashflow.app.core.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidatorsTest {
    @Test fun `email`() {
        assertNull(Validators.email("a.b+c@mail.co.in"))
        assertNull(Validators.email("  user@example.com  "))
        assertEquals("Enter your email.", Validators.email(" "))
        assertNotNull(Validators.email("user@"))
        assertNotNull(Validators.email("user@example"))
        assertNotNull(Validators.email("user example@x.com"))
    }

    @Test fun `new password needs 8 characters`() {
        assertNotNull(Validators.newPassword(""))
        assertNotNull(Validators.newPassword("1234567"))
        assertNull(Validators.newPassword("12345678"))
    }

    @Test fun `name`() {
        assertNotNull(Validators.name("   "))
        assertNull(Validators.name("Sathvik"))
        assertNotNull(Validators.name("x".repeat(81)))
    }
}
