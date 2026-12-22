package com.example.azenkivo.unit

import com.example.azenkivo.data.api.RetrofitClient
import com.example.azenkivo.data.model.Tenant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runners.MethodSorters

/**
 * Unit test logika wilayah (multi-tenant) di RetrofitClient.
 * Berjalan di JVM laptop, tanpa HP dan tanpa internet.
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class WilayahTenantTest {

    private lateinit var context: ContextTiruan

    @Before
    fun siapkan() {
        context = ContextTiruan()
    }

    private fun simpanMentah(kode: String, nama: String = "", paket: String = "") {
        context.penyimpanan.isi["tenant_code"] = kode
        context.penyimpanan.isi["tenant_name"] = nama
        context.penyimpanan.isi["tenant_plan"] = paket
    }

    @Test
    fun UT01_tanpaPilihanWilayah_memakaiBpbdPekanbaru() {
        assertEquals("bpbd-pku", RetrofitClient.getTenantCode(context))
        assertEquals("BPBD Kota Pekanbaru", RetrofitClient.getTenantName(context))
        assertEquals("Pusdalops Kota", RetrofitClient.getTenantPlan(context))
    }

    @Test
    fun UT02_kodeWilayahKosong_kembaliKeDefault() {
        simpanMentah(kode = "   ")
        assertEquals("bpbd-pku", RetrofitClient.getTenantCode(context))
        assertEquals("BPBD Kota Pekanbaru", RetrofitClient.getTenantName(context))
    }

    @Test
    fun UT03_simpanWilayah_terbacaKembali() {
        RetrofitClient.saveTenant(
            context,
            Tenant(code = "pcr-siaga", name = "Satgas Kampus PCR", plan = "Unit Relawan Kampus")
        )
        assertEquals("pcr-siaga", RetrofitClient.getTenantCode(context))
        assertEquals("Satgas Kampus PCR", RetrofitClient.getTenantName(context))
        assertEquals("Unit Relawan Kampus", RetrofitClient.getTenantPlan(context))
    }

    @Test
    fun UT04_namaWilayahLama_diubahKeNamaBaru() {
        simpanMentah(kode = "pcr-siaga", nama = "Relawan Kampus PCR")
        assertEquals("Satgas Kampus PCR", RetrofitClient.getTenantName(context))

        simpanMentah(kode = "all", nama = "Semua Instansi (Mode Admin)")
        assertEquals("Semua Wilayah", RetrofitClient.getTenantName(context))
    }

    @Test
    fun UT05_paketLama_diubahKeNamaPaketBaru() {
        simpanMentah(kode = "bpbd-pku", paket = "Pro")
        assertEquals("Pusdalops Kota", RetrofitClient.getTenantPlan(context))

        simpanMentah(kode = "bpbd-pku", paket = "Free")
        assertEquals("Unit Relawan Kampus", RetrofitClient.getTenantPlan(context))

        simpanMentah(kode = "bpbd-pku", paket = "Multi-Tenant")
        assertEquals("Koordinasi Gabungan", RetrofitClient.getTenantPlan(context))
    }

    @Test
    fun UT06_filterData_hanyaWilayahYangDipilih() {
        simpanMentah(kode = "pcr-siaga")
        assertEquals("tenant_code='pcr-siaga'", RetrofitClient.tenantFilter(context))
    }

    @Test
    fun UT07_modeSemuaWilayah_tanpaFilter() {
        simpanMentah(kode = "all")
        assertNull(RetrofitClient.tenantFilter(context))
    }

    @Test
    fun UT08_kirimData_tidakPernahMemakaiKodeAll() {
        simpanMentah(kode = "all")
        assertEquals("bpbd-pku", RetrofitClient.writableTenantCode(context))

        simpanMentah(kode = "pcr-siaga")
        assertEquals("pcr-siaga", RetrofitClient.writableTenantCode(context))
    }

    @Test
    fun UT09_filterData_escapeTandaKutipDanBackslash() {
        simpanMentah(kode = "bpbd' || '1'='1")
        assertEquals("tenant_code='bpbd\\' || \\'1\\'=\\'1'", RetrofitClient.tenantFilter(context))

        simpanMentah(kode = "a\\b'c")
        assertEquals("tenant_code='a\\\\b\\'c'", RetrofitClient.tenantFilter(context))
    }
}
