package com.example.azenkivo.Tracking

// Wadah data satu unit responder (mendukung koordinat live dari VPS)
data class ResponderModel(
    val namaUnit: String,
    val instansi: String,
    val status: String,
    val jarak: String,
    val eta: String,
    val nomor: String,
    val fotoUrl: String,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0
)
