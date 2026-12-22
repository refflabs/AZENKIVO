package com.example.azenkivo.data.model

import com.google.gson.annotations.SerializedName

data class Laporan(
    val id: String = "",
    @SerializedName("tenant_code")
    val tenantCode: String = "bpbd-pku",
    val judul: String = "",
    val lokasi: String = "",
    @SerializedName("tingkat_darurat")
    val tingkatDarurat: String = "",
    val deskripsi: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val pelapor: String = "",
    val pembuat: String = "",
    val created: String? = null
)
