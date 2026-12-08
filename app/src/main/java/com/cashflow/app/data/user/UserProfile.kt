package com.cashflow.app.data.user

data class UserProfile(
    val uid: String,
    val name: String,
    val email: String,
    val selectedWorkplaceId: String? = null,
    val workplacesInitialized: Boolean = false,
)
