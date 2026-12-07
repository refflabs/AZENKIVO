package com.example.azenkivo.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.example.azenkivo.data.entity.LaporanEntity

@Dao
interface LaporanDao {
    @Query("SELECT * FROM laporan_darurat ORDER BY createdAt DESC")
    suspend fun getAll(): List<LaporanEntity>

    @Insert
    suspend fun insert(laporan: LaporanEntity)

    @Delete
    suspend fun delete(laporan: LaporanEntity)

    @Query("DELETE FROM laporan_darurat")
    suspend fun clearAll()
}
