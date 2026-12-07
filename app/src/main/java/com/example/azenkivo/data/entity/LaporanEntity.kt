package com.example.azenkivo.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "laporan_darurat")
data class LaporanEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val judul: String,
    val lokasi: String,
    val tingkatDarurat: String,
    val deskripsi: String,
    val createdAt: Long = System.currentTimeMillis()
)
