package com.example.azenkivo.data.model

import com.google.gson.annotations.SerializedName

// Model posisi live unit responder dari server VPS (PocketBase)
data class LiveResponder(
    val id: String = "",
    @SerializedName("tenant_code")
    val tenantCode: String = "bpbd-pku",
    @SerializedName("nama_unit")
    val namaUnit: String = "",
    val instansi: String = "",
    val status: String = "",
    val nomor: String = "112",
    @SerializedName("foto_url")
    val fotoUrl: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    @SerializedName("is_active")
    val isActive: Boolean = true,
    val updated: String? = null
)
