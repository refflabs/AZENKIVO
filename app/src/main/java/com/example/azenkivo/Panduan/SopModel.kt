package com.example.azenkivo.Panduan

// Model data satu SOP Tanggap Darurat (Modul P10 4.2)
data class SopModel(
    val title: String,
    val desc: String,
    val kategori: String,
    val badge: String,
    val nomor: String,
    val langkahJudul: Array<String>,
    val langkahIsi: Array<String>
)
