package com.example.azenkivo.data.model

// Wrapper standar respons daftar record PocketBase (/api/collections/.../records)
data class PbListResponse<T>(
    val items: List<T> = emptyList(),
    val totalItems: Int = 0
)
