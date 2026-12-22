package com.example.azenkivo.Panduan

import androidx.annotation.DrawableRes

data class FasilitasModel(
    val nama: String,
    val jenis: String,
    val kategori: String,
    val alamat: String,
    val layanan: String,
    val nomor: String,
    val latitude: Double,
    val longitude: Double,
    @param:DrawableRes val iconRes: Int
)
