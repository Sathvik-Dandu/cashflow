package com.cashflow.app.core.validation

/** Form checks shared by screens. Return a message to show, or null when valid. */
object Validators {
    private val EMAIL = Regex("""^[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}$""")
    const val MIN_PASSWORD = 8
    const val MAX_NAME = 80

    fun email(value: String): String? = when {
        value.isBlank() -> "Enter your email."
        !EMAIL.matches(value.trim()) -> "Enter a valid email address."
        else -> null
    }

    fun newPassword(value: String): String? = when {
        value.isEmpty() -> "Choose a password."
        value.length < MIN_PASSWORD -> "Use at least $MIN_PASSWORD characters."
        else -> null
    }

    fun existingPassword(value: String): String? = if (value.isEmpty()) "Enter your password." else null

    const val MAX_WORKPLACE_NAME = 40

    fun workplaceName(value: String): String? = when {
        value.isBlank() -> "Give the workplace a name."
        value.trim().length > MAX_WORKPLACE_NAME -> "Keep it under $MAX_WORKPLACE_NAME characters."
        else -> null
    }

    fun name(value: String): String? = when {
        value.isBlank() -> "Enter your name."
        value.trim().length > MAX_NAME -> "Keep it under $MAX_NAME characters."
        else -> null
    }
}
