package com.example.azenkivo.unit

import com.example.azenkivo.data.model.AuthResponse
import com.example.azenkivo.data.model.Laporan
import com.example.azenkivo.data.model.LiveResponder
import com.example.azenkivo.data.model.PbListResponse
import com.example.azenkivo.data.model.Posko
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runners.MethodSorters

/**
 * Unit test pembacaan JSON PocketBase ke model Kotlin (Gson, sama seperti Retrofit di aplikasi).
 * Contoh JSON diambil dari bentuk respons server AZENKIVO.
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class ParsingDataServerTest {

    private val gson = Gson()

    private val jsonDaftarLaporan = """
        {
          "page": 1, "perPage": 100, "totalItems": 2, "totalPages": 1,
          "items": [
            {
              "collectionId": "pbc_3491878917", "collectionName": "laporan_darurat",
              "id": "rj35hkkjbbzgmpa", "tenant_code": "bpbd-pku",
              "judul": "Banjir Genangan Jl. Sudirman",
              "lokasi": "Jl. Jend. Sudirman, Simpang Tiga, Pekanbaru",
              "tingkat_darurat": "Darurat",
              "deskripsi": "Ketinggian air 60 cm.",
              "latitude": 0.5071, "longitude": 101.4478,
              "pelapor": "Tim_Siaga_01",
              "created": "2026-12-02 07:19:00.879Z", "updated": "2026-12-02 07:19:00.879Z"
            },
            {
              "id": "2klh5uudaozj4l7", "tenant_code": "pcr-siaga",
              "judul": "Simulasi Evakuasi Gempa Gedung Utama",
              "tingkat_darurat": "Siaga", "latitude": 0.5709, "longitude": 101.4255
            }
          ]
        }
    """.trimIndent()

    @Test
    fun UT15_daftarLaporan_terbacaLengkap() {
        val tipe = object : TypeToken<PbListResponse<Laporan>>() {}.type
        val hasil: PbListResponse<Laporan> = gson.fromJson(jsonDaftarLaporan, tipe)

        assertEquals(2, hasil.totalItems)
        assertEquals(2, hasil.items.size)
        val pertama = hasil.items[0]
        assertEquals("rj35hkkjbbzgmpa", pertama.id)
        assertEquals("Banjir Genangan Jl. Sudirman", pertama.judul)
        assertEquals("2026-12-02 07:19:00.879Z", pertama.created)
        assertEquals(0.5071, pertama.latitude, 0.00001)
        assertEquals(101.4478, pertama.longitude, 0.00001)
    }

    @Test
    fun UT16_namaKolomSnakeCase_masukKePropertiKotlin() {
        val tipe = object : TypeToken<PbListResponse<Laporan>>() {}.type
        val hasil: PbListResponse<Laporan> = gson.fromJson(jsonDaftarLaporan, tipe)

        assertEquals("bpbd-pku", hasil.items[0].tenantCode)
        assertEquals("Darurat", hasil.items[0].tingkatDarurat)
        assertEquals("pcr-siaga", hasil.items[1].tenantCode)
        assertEquals("Siaga", hasil.items[1].tingkatDarurat)
    }

    @Test
    fun UT17_kolomTidakDikirimServer_memakaiNilaiDefault() {
        val laporan = gson.fromJson("""{"id":"abc"}""", Laporan::class.java)
        assertEquals("abc", laporan.id)
        assertEquals("bpbd-pku", laporan.tenantCode)
        assertEquals("", laporan.judul)
        assertEquals(0.0, laporan.latitude, 0.0)
        assertNull(laporan.created)
    }

    @Test
    fun UT18_posko_terbacaDenganNamaKolomServer() {
        val json = """
            {"id":"p1","tenant_code":"bpbd-pku","nama_posko":"Posko GOR Pekanbaru",
             "alamat":"Jl. Sudirman","kapasitas":"150 Orang","kontak_pj":"Budi 0812",
             "latitude":0.51,"longitude":101.44}
        """.trimIndent()
        val posko = gson.fromJson(json, Posko::class.java)
        assertEquals("Posko GOR Pekanbaru", posko.namaPosko)
        assertEquals("Budi 0812", posko.kontakPj)
        assertEquals("150 Orang", posko.kapasitas)
    }

    @Test
    fun UT19_petugasLive_statusAktifDanFotoTerbaca() {
        val json = """
            {"id":"r1","nama_unit":"Ambulans 01","instansi":"Dinkes","status":"Menuju lokasi",
             "foto_url":"https://contoh.id/a.jpg","is_active":false,"latitude":0.52,"longitude":101.45}
        """.trimIndent()
        val unit = gson.fromJson(json, LiveResponder::class.java)
        assertEquals("Ambulans 01", unit.namaUnit)
        assertEquals("https://contoh.id/a.jpg", unit.fotoUrl)
        assertFalse(unit.isActive)
        assertEquals("112", unit.nomor) // tidak dikirim server -> default 112
    }

    @Test
    fun UT20_responsLogin_tokenDanAkunTerbaca() {
        val json = """
            {"token":"eyJhbGciOi.contoh.token",
             "record":{"id":"u123","email":"warga@contoh.id","name":"Warga Uji","verified":false}}
        """.trimIndent()
        val auth = gson.fromJson(json, AuthResponse::class.java)
        assertTrue(auth.token.isNotBlank())
        assertEquals("u123", auth.record.id)
        assertEquals("warga@contoh.id", auth.record.email)
        assertEquals("Warga Uji", auth.record.name)
    }

    @Test
    fun UT21_dataKirimLaporan_namaKolomSesuaiServer() {
        // Bentuk map yang dikirim LaporanFormActivity / tombol SOS ke server
        val data = mapOf<String, Any>(
            "tenant_code" to "bpbd-pku",
            "judul" to "Banjir",
            "tingkat_darurat" to "Siaga",
            "latitude" to 0.5071,
            "longitude" to 101.4478
        )
        val json = gson.toJson(data)
        assertTrue(json.contains("\"tenant_code\":\"bpbd-pku\""))
        assertTrue(json.contains("\"tingkat_darurat\":\"Siaga\""))
        assertTrue(json.contains("\"latitude\":0.5071"))
    }
}
