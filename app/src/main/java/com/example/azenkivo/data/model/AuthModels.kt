package com.example.azenkivo.data.model

data class UserRecord(
    val id: String = "",
    val email: String = "",
    val name: String = ""
)

data class AuthResponse(
    val token: String = "",
    val record: UserRecord = UserRecord()
)
