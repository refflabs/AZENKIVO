package com.example.azenkivo.sit

import com.example.azenkivo.data.api.RetrofitClient
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runners.MethodSorters
import java.util.concurrent.TimeUnit

/**
 * System Integration Test: lapisan data aplikasi (RetrofitClient.service + model Gson)
 * langsung ke server PocketBase AZENKIVO di VPS.
 *
 * Data uji diberi penanda "UJI-SIT" dan dihapus lagi di akhir pengujian.
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class ApiServerSitTest {

    companion object {
        private val api = RetrofitClient.service
        private val cap = System.currentTimeMillis()
        private val emailUji = "uji.sit.$cap@example.com"
        private const val SANDI_UJI = "UjiOtomatis#2026"

        private var idAkun = ""
        private var tokenAkun = ""
        private var idLaporan = ""
        private var idPosko = ""

        private val laporanDibuat = mutableListOf<String>()
        private val poskoDibuat = mutableListOf<String>()

        private fun dataLaporan(tingkat: String, pembuat: String = idAkun): Map<String, Any> {
            val map = mutableMapOf<String, Any>(
                "judul" to "UJI-SIT Banjir $cap",
                "lokasi" to "Jl. Uji Integrasi, Pekanbaru",
                "tingkat_darurat" to tingkat,
                "deskripsi" to "Data uji otomatis, akan dihapus.",
                "tenant_code" to "bpbd-pku",
                "latitude" to 0.5071,
                "longitude" to 101.4478,
                "pelapor" to "Pengujian Otomatis"
            )
            if (pembuat.isNotBlank()) map["pembuat"] = pembuat
            return map
        }

        @JvmStatic
        @AfterClass
        fun bersihkanDataUji() = runBlocking<Unit> {
            try {
                RetrofitClient.cancelCodeOverride = null
                if (tokenAkun.isNotBlank()) {
                    RetrofitClient.authTokenOverride = tokenAkun
                }
                laporanDibuat.forEach { runCatching { api.deleteLaporan(it) } }
                poskoDibuat.forEach { runCatching { api.deletePosko(it) } }
                // Sisa data UJI-SIT milik akun uji ini
                runCatching {
                    api.getLaporan(filter = "judul~'UJI-SIT'").items
                        .filter { it.pembuat == idAkun }
                        .forEach { api.deleteLaporan(it.id) }
                    api.getPosko(filter = "nama_posko~'UJI-SIT'").items.forEach { api.deletePosko(it.id) }
                }
                // Akun uji dihapus memakai token akun itu sendiri
                if (idAkun.isNotBlank() && tokenAkun.isNotBlank()) {
                    runCatching {
                        val klien = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()
                        val req = Request.Builder()
                            .url(RetrofitClient.BASE_URL + "collections/users/records/$idAkun")
                            .header("Authorization", tokenAkun)
                            .delete()
                            .build()
                        klien.newCall(req).execute().close()
                    }
                }
            } finally {
                RetrofitClient.authTokenOverride = null
                RetrofitClient.cancelCodeOverride = null
            }
        }
    }

    @Test
    fun SIT01_daftarWilayah_tersediaDariServer() = runBlocking<Unit> {
        val hasil = api.getTenants()
        val kode = hasil.items.map { it.code }
        assertTrue("Wilayah bpbd-pku harus ada, didapat $kode", "bpbd-pku" in kode)
        assertTrue("Wilayah pcr-siaga harus ada, didapat $kode", "pcr-siaga" in kode)
        assertTrue(hasil.items.all { it.name.isNotBlank() })
    }

    @Test
    fun SIT02_registrasiAkunBaru_berhasil() = runBlocking<Unit> {
        val res = api.registerUser(
            mapOf(
                "name" to "Uji SIT",
                "email" to emailUji,
                "password" to SANDI_UJI,
                "passwordConfirm" to SANDI_UJI,
                "emailVisibility" to true
            )
        )
        assertTrue("Registrasi gagal: HTTP ${res.code()} ${res.errorBody()?.string()}", res.isSuccessful)
        val akun = res.body()
        assertNotNull(akun)
        assertEquals(emailUji, akun!!.email)
        idAkun = akun.id
    }

    @Test
    fun SIT03_registrasiEmailSama_ditolakServer() = runBlocking<Unit> {
        val res = api.registerUser(
            mapOf(
                "name" to "Uji SIT",
                "email" to emailUji,
                "password" to SANDI_UJI,
                "passwordConfirm" to SANDI_UJI
            )
        )
        assertFalse("Email ganda seharusnya ditolak", res.isSuccessful)
        assertEquals(400, res.code())
        val pesan = res.errorBody()?.string().orEmpty()
        // RegisterActivity menampilkan "Email sudah terdaftar" bila pesan memuat kata ini
        assertTrue("Pesan server: $pesan", pesan.contains("unique", true) || pesan.contains("email", true))
    }

    @Test
    fun SIT04_loginBenar_mendapatTokenDanAkun() = runBlocking<Unit> {
        val res = api.loginUser(mapOf("identity" to emailUji, "password" to SANDI_UJI))
        assertTrue("Login gagal: HTTP ${res.code()}", res.isSuccessful)
        val auth = res.body()!!
        assertTrue(auth.token.isNotBlank())
        assertEquals(emailUji, auth.record.email)
        assertEquals("Uji SIT", auth.record.name)
        tokenAkun = auth.token
        if (idAkun.isBlank()) idAkun = auth.record.id
        RetrofitClient.authTokenOverride = tokenAkun
    }

    @Test
    fun SIT05_loginSandiSalah_ditolak() = runBlocking<Unit> {
        val res = api.loginUser(mapOf("identity" to emailUji, "password" to "SandiSalah123"))
        assertFalse(res.isSuccessful)
        assertEquals(400, res.code())
    }

    @Test
    fun SIT06_kirimLaporanDarurat_tersimpanDiServer() = runBlocking<Unit> {
        val res = api.addLaporan(dataLaporan("Siaga"))
        assertTrue("Kirim laporan gagal: HTTP ${res.code()} ${res.errorBody()?.string()}", res.isSuccessful)
        val lap = res.body()!!
        assertTrue(lap.id.isNotBlank())
        assertEquals("UJI-SIT Banjir $cap", lap.judul)
        assertEquals("Siaga", lap.tingkatDarurat)
        assertEquals("bpbd-pku", lap.tenantCode)
        assertEquals(0.5071, lap.latitude, 0.00001)
        idLaporan = lap.id
        laporanDibuat.add(lap.id)
    }

    @Test
    fun SIT07_laporanBaru_hanyaMunculDiWilayahnya() = runBlocking<Unit> {
        assertTrue("SIT06 harus lulus dulu", idLaporan.isNotBlank())
        val pku = api.getLaporan(filter = "tenant_code='bpbd-pku'").items
        val pcr = api.getLaporan(filter = "tenant_code='pcr-siaga'").items
        assertTrue("Laporan baru harus ada di bpbd-pku", pku.any { it.id == idLaporan })
        assertFalse("Laporan bpbd-pku tidak boleh muncul di pcr-siaga", pcr.any { it.id == idLaporan })
        assertTrue(pcr.all { it.tenantCode == "pcr-siaga" })
        // Urutan -created: laporan terbaru ada di paling atas
        assertEquals(idLaporan, pku.first().id)
    }

    @Test
    fun SIT08_ubahLaporan_perubahanTersimpan() = runBlocking<Unit> {
        assertTrue("SIT06 harus lulus dulu", idLaporan.isNotBlank())
        val res = api.editLaporan(
            idLaporan,
            mapOf("tingkat_darurat" to "Darurat", "deskripsi" to "Air naik menjadi 80 cm.")
        )
        assertTrue("Ubah laporan gagal: HTTP ${res.code()}", res.isSuccessful)
        assertEquals("Darurat", res.body()!!.tingkatDarurat)
        assertEquals("Air naik menjadi 80 cm.", res.body()!!.deskripsi)
        assertEquals("UJI-SIT Banjir $cap", res.body()!!.judul)
    }

    @Test
    fun SIT08b_keamanan_tanpaTokenDitolakDanSosTamuBatalDenganKode() = runBlocking<Unit> {
        assertTrue("SIT06 harus lulus dulu", idLaporan.isNotBlank())
        try {
            RetrofitClient.authTokenOverride = null
            RetrofitClient.cancelCodeOverride = null

            val editAnon = api.editLaporan(idLaporan, mapOf("deskripsi" to "Tidak boleh berubah"))
            assertFalse("Edit laporan tanpa token harus ditolak", editAnon.isSuccessful)
            assertTrue("Harus 403/404, didapat ${editAnon.code()}", editAnon.code() in listOf(403, 404))

            val hapusAnon = api.deleteLaporan(idLaporan)
            assertFalse("Hapus laporan tanpa token harus ditolak", hapusAnon.isSuccessful)
            assertTrue("Harus 403/404, didapat ${hapusAnon.code()}", hapusAnon.code() in listOf(403, 404))

            val poskoAnon = api.addPosko(
                mapOf(
                    "nama_posko" to "UJI-SIT Posko Anonim $cap",
                    "alamat" to "Jl. Uji",
                    "kapasitas" to "10 Orang",
                    "kontak_pj" to "Anonim",
                    "tenant_code" to "bpbd-pku"
                )
            )
            assertFalse("Tambah posko tanpa token harus ditolak", poskoAnon.isSuccessful)
            assertTrue("Harus 400/403/404, didapat ${poskoAnon.code()}", poskoAnon.code() in listOf(400, 403, 404))

            // Mode Tamu: SOS dibuat tanpa login dengan X-Kode-Batal, hanya bisa dibatalkan dengan kode cocok
            val kodeBatal = "sit-sos-batal-$cap"
            RetrofitClient.cancelCodeOverride = kodeBatal
            val sosRes = api.addLaporan(dataLaporan("Darurat", pembuat = ""))
            assertTrue("SOS tamu harus bisa dibuat: HTTP ${sosRes.code()}", sosRes.isSuccessful)
            val sosId = sosRes.body()!!.id

            RetrofitClient.cancelCodeOverride = "kode-salah"
            val batalSalah = api.deleteLaporan(sosId)
            assertFalse("Batal SOS dengan kode salah harus ditolak", batalSalah.isSuccessful)
            assertTrue("Harus 403/404, didapat ${batalSalah.code()}", batalSalah.code() in listOf(403, 404))

            RetrofitClient.cancelCodeOverride = kodeBatal
            val batalBenar = api.deleteLaporan(sosId)
            assertEquals("Batal SOS dengan kode cocok harus 204", 204, batalBenar.code())
        } finally {
            RetrofitClient.cancelCodeOverride = null
            RetrofitClient.authTokenOverride = tokenAkun
        }
    }

    @Test
    fun SIT09_hapusLaporan_hilangDariDaftar() = runBlocking<Unit> {
        assertTrue("SIT06 harus lulus dulu", idLaporan.isNotBlank())
        val res = api.deleteLaporan(idLaporan)
        assertEquals(204, res.code())
        val daftar = api.getLaporan(filter = "tenant_code='bpbd-pku'").items
        assertFalse(daftar.any { it.id == idLaporan })
        laporanDibuat.remove(idLaporan)
    }

    @Test
    fun SIT10_hapusLaporanYangSudahTidakAda_404() = runBlocking<Unit> {
        assertTrue("SIT06 harus lulus dulu", idLaporan.isNotBlank())
        // Tombol Batal SOS menganggap 404 sebagai "sudah terhapus"
        val res = api.deleteLaporan(idLaporan)
        assertEquals(404, res.code())
    }

    @Test
    fun SIT11_tambahUbahHapusPosko() = runBlocking<Unit> {
        val tambah = api.addPosko(
            mapOf(
                "nama_posko" to "UJI-SIT Posko $cap",
                "alamat" to "Jl. Uji Integrasi",
                "kapasitas" to "100 Orang",
                "kontak_pj" to "Penguji 0800",
                "tenant_code" to "bpbd-pku",
                "latitude" to 0.51,
                "longitude" to 101.44
            )
        )
        assertTrue("Tambah posko gagal: HTTP ${tambah.code()} ${tambah.errorBody()?.string()}", tambah.isSuccessful)
        idPosko = tambah.body()!!.id
        poskoDibuat.add(idPosko)

        val ubah = api.editPosko(idPosko, mapOf("kapasitas" to "150 Orang"))
        assertTrue(ubah.isSuccessful)
        assertEquals("150 Orang", ubah.body()!!.kapasitas)

        val daftar = api.getPosko(filter = "tenant_code='bpbd-pku'").items
        assertTrue(daftar.any { it.id == idPosko && it.namaPosko == "UJI-SIT Posko $cap" })

        val hapus = api.deletePosko(idPosko)
        assertEquals(204, hapus.code())
        poskoDibuat.remove(idPosko)
    }

    @Test
    fun SIT12_petugasLive_terbacaSesuaiWilayah() = runBlocking<Unit> {
        val daftar = api.getResponders(filter = "tenant_code='bpbd-pku'").items
        assertTrue(daftar.all { it.tenantCode == "bpbd-pku" })
        assertTrue(daftar.all { it.namaUnit.isNotBlank() })
    }
}
