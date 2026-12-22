package com.example.azenkivo.sit

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.azenkivo.data.AppDatabase
import com.example.azenkivo.data.api.RetrofitClient
import com.example.azenkivo.data.dao.LaporanDao
import com.example.azenkivo.data.entity.LaporanEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * System Integration Test di HP: database Room (cache offline laporan)
 * dan alur server -> Room seperti di FragmentLaporan.
 * Memakai database di memori, jadi data asli aplikasi tidak tersentuh.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class RoomCacheSitTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: LaporanDao

    @Before
    fun bukaDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        dao = db.laporanDao()
    }

    @After
    fun tutupDatabase() {
        db.close()
    }

    private fun entitas(judul: String, waktu: Long) = LaporanEntity(
        judul = judul,
        lokasi = "Pekanbaru",
        tingkatDarurat = "Siaga",
        deskripsi = "Data uji",
        createdAt = waktu
    )

    @Test
    fun SIT13_simpanLaporan_terbacaUrutTerbaruDulu() = runBlocking<Unit> {
        dao.insert(entitas("Lama", 1_000L))
        dao.insert(entitas("Terbaru", 3_000L))
        dao.insert(entitas("Tengah", 2_000L))

        val semua = dao.getAll()
        assertEquals(listOf("Terbaru", "Tengah", "Lama"), semua.map { it.judul })
        assertEquals("ID otomatis harus unik", 3, semua.map { it.id }.toSet().size)
        assertTrue(semua.all { it.id > 0 })
    }

    @Test
    fun SIT14_hapusSatuLaporan_lainnyaTetapAda() = runBlocking<Unit> {
        dao.insert(entitas("A", 1L))
        dao.insert(entitas("B", 2L))
        val b = dao.getAll().first { it.judul == "B" }

        dao.delete(b)

        assertEquals(listOf("A"), dao.getAll().map { it.judul })
    }

    @Test
    fun SIT15_kosongkanCache_semuaTerhapus() = runBlocking<Unit> {
        repeat(5) { dao.insert(entitas("L$it", it.toLong())) }
        dao.clearAll()
        assertTrue(dao.getAll().isEmpty())
    }

    @Test
    fun SIT16_dataServer_disalinKeCacheRoom() = runBlocking<Unit> {
        // Alur sama dengan FragmentLaporan.simpanCacheRoom(): ambil dari VPS lalu simpan ke Room
        val dariServer = RetrofitClient.service.getLaporan(filter = "tenant_code='bpbd-pku'").items
        dao.clearAll()
        dariServer.forEach {
            dao.insert(
                LaporanEntity(
                    judul = it.judul,
                    lokasi = it.lokasi,
                    tingkatDarurat = it.tingkatDarurat,
                    deskripsi = it.deskripsi
                )
            )
        }

        val cache = dao.getAll()
        assertEquals(dariServer.size, cache.size)
        assertEquals(dariServer.map { it.judul }.toSet(), cache.map { it.judul }.toSet())
    }
}
