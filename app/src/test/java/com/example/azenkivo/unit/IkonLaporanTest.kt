package com.example.azenkivo.unit

import com.example.azenkivo.R
import com.example.azenkivo.ui.PetaHelper
import org.junit.Assert.assertEquals
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runners.MethodSorters

/**
 * Unit test pemilihan ikon pin peta dari judul laporan (PetaHelper.ikonLaporan).
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class IkonLaporanTest {

    @Test
    fun UT09_judulBanjirAtauGenangan_ikonBanjir() {
        assertEquals(R.drawable.ic_banjir, PetaHelper.ikonLaporan("Banjir Genangan Jl. Sudirman"))
        assertEquals(R.drawable.ic_banjir, PetaHelper.ikonLaporan("genangan air di underpass"))
    }

    @Test
    fun UT10_judulKebakaran_ikonKebakaran() {
        assertEquals(R.drawable.ic_kebakaran, PetaHelper.ikonLaporan("Kebakaran Gudang Pasar"))
        assertEquals(R.drawable.ic_kebakaran, PetaHelper.ikonLaporan("Ada API di dapur warga"))
    }

    @Test
    fun UT11_kataApiHarusUtuh_bukanBagianKataLain() {
        // "Sapi" mengandung huruf "api", tapi bukan kebakaran
        assertEquals(R.drawable.ic_warning_mark, PetaHelper.ikonLaporan("Sapi lepas di jalan raya"))
    }

    @Test
    fun UT12_judulGempaRetakRuntuh_ikonGempa() {
        assertEquals(R.drawable.ic_gempa, PetaHelper.ikonLaporan("Simulasi Evakuasi Gempa Gedung Utama"))
        assertEquals(R.drawable.ic_gempa, PetaHelper.ikonLaporan("Dinding sekolah retak"))
        assertEquals(R.drawable.ic_gempa, PetaHelper.ikonLaporan("Atap ruko runtuh"))
    }

    @Test
    fun UT13_judulLain_ikonPeringatanUmum() {
        assertEquals(R.drawable.ic_warning_mark, PetaHelper.ikonLaporan("Pohon Tumbang Menutup Jalan"))
        assertEquals(R.drawable.ic_warning_mark, PetaHelper.ikonLaporan(""))
    }

    @Test
    fun UT14_banjirDidahulukan_saatJudulMemuatDuaKejadian() {
        assertEquals(R.drawable.ic_banjir, PetaHelper.ikonLaporan("Banjir lalu kebakaran gardu listrik"))
    }
}
