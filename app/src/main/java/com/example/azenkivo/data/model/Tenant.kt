package com.example.azenkivo.data.model

// Model workspace / instansi untuk arsitektur SaaS Multi-Tenant AZENKIVO
data class Tenant(
    val id: String = "",
    val code: String = "bpbd-pku",
    val name: String = "BPBD Kota Pekanbaru",
    val plan: String = "Pusdalops Kota",
    val region: String = "Pekanbaru, Riau"
)
