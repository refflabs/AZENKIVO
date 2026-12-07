package com.example.azenkivo.data.model

import com.google.gson.annotations.SerializedName

data class Posko(
    val id: String = "",
    @SerializedName("tenant_code")
    val tenantCode: String = "bpbd-pku",
    @SerializedName("nama_posko")
    val namaPosko: String = "",
    val alamat: String = "",
    val kapasitas: String = "",
    @SerializedName("kontak_pj")
    val kontakPj: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val created: String? = null
)
