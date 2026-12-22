package com.example.azenkivo.e2e

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.hasData
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.hasDescendant
import androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility
import androidx.test.espresso.matcher.ViewMatchers.Visibility
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withParent
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.example.azenkivo.LoginActivity
import com.example.azenkivo.MainActivity
import com.example.azenkivo.R
import com.example.azenkivo.SplashActivity
import com.example.azenkivo.data.api.RetrofitClient
import com.example.azenkivo.e2e.BantuE2e.ketuk
import com.example.azenkivo.e2e.BantuE2e.ketukTombolDialogPositif
import com.example.azenkivo.e2e.BantuE2e.pref
import com.example.azenkivo.e2e.BantuE2e.punyaError
import com.example.azenkivo.e2e.BantuE2e.tunggu
import com.example.azenkivo.e2e.BantuE2e.tungguDialog
import com.example.azenkivo.e2e.BantuE2e.tungguHilang
import com.example.azenkivo.e2e.BantuE2e.tungguTampil
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.allOf
import org.junit.After
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Pengujian End-to-End AZENKIVO di HP: menekan tombol dan mengisi form seperti pengguna,
 * dengan server PocketBase VPS yang asli.
 * Data uji diberi penanda "UJI-E2E" dan dihapus lagi di akhir pengujian.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class AlurPenggunaE2eTest {

    @get:Rule
    val izinLokasi = BantuE2e.IzinLokasiOpsional()

    private var skenario: ActivityScenario<*>? = null

    companion object {
        private val cap = System.currentTimeMillis()
        private const val SANDI = "UjiOtomatis#2026"
        private val emailTerdaftar = "uji.e2e.login.$cap@example.com"
        private val emailDaftarBaru = "uji.e2e.daftar.$cap@example.com"
        private const val NAMA_TERDAFTAR = "Akun E2E"
        private const val NAMA_DAFTAR_BARU = "Uji E2E"

        /** Pasangan id akun & token untuk dihapus di akhir. */
        private val akunDibuat = mutableListOf<Pair<String, String>>()
        private var idAkunTerdaftar = ""
        private var tokenAkunTerdaftar = ""

        @JvmStatic
        @BeforeClass
        fun siapkanAkunUji() = runBlocking<Unit> {
            var regOk = false
            repeat(3) { attempt ->
                if (!regOk) {
                    val res = runCatching {
                        RetrofitClient.service.registerUser(
                            mapOf(
                                "name" to NAMA_TERDAFTAR,
                                "email" to emailTerdaftar,
                                "password" to SANDI,
                                "passwordConfirm" to SANDI
                            )
                        )
                    }.getOrNull()
                    if (res != null && (res.isSuccessful || res.code() == 400)) {
                        regOk = true
                    } else if (attempt < 2) {
                        kotlinx.coroutines.delay(5_000)
                    }
                }
            }
            repeat(3) { attempt ->
                if (tokenAkunTerdaftar.isBlank()) {
                    val login = runCatching {
                        RetrofitClient.service.loginUser(mapOf("identity" to emailTerdaftar, "password" to SANDI))
                    }.getOrNull()?.body()
                    if (login != null && login.token.isNotBlank()) {
                        idAkunTerdaftar = login.record.id
                        tokenAkunTerdaftar = login.token
                    } else if (attempt < 2) {
                        kotlinx.coroutines.delay(5_000)
                    }
                }
            }
        }

        @JvmStatic
        @AfterClass
        fun bersihkanDataUji() = runBlocking<Unit> {
            if (tokenAkunTerdaftar.isBlank()) {
                val login = runCatching {
                    RetrofitClient.service.loginUser(mapOf("identity" to emailTerdaftar, "password" to SANDI))
                }.getOrNull()?.body()
                if (login != null) {
                    idAkunTerdaftar = login.record.id
                    tokenAkunTerdaftar = login.token
                }
            }
            BantuE2e.hapusLaporanUji("UJI-E2E", token = tokenAkunTerdaftar)
            for (email in listOf(emailTerdaftar, emailDaftarBaru)) {
                val login = runCatching {
                    RetrofitClient.service.loginUser(mapOf("identity" to email, "password" to SANDI))
                }.getOrNull()
                val body = login?.body()
                if (body != null) akunDibuat.add(body.record.id to body.token)
            }
            akunDibuat.distinct().forEach { (id, token) -> BantuE2e.hapusAkun(id, token) }
        }
    }

    @After
    fun tutupSemuaLayar() {
        // Dialog izin sistem yang masih terbuka bila tes gagal di tengah jalan
        if (!BantuE2e.adaLayarAplikasiAktif()) runCatching { BantuE2e.jalankanShell("input keyevent KEYCODE_BACK") }
        // SOS yang tertinggal karena tes gagal di tengah jalan
        pref().getString("active_sos_id", null)?.let { sosId ->
            BantuE2e.hapusLaporan(
                id = sosId,
                token = pref().getString("auth_token", null),
                kodeBatal = pref().getString(RetrofitClient.KEY_SOS_CANCEL_CODE, null)
            )
        }
        skenario?.close()
        val instr = InstrumentationRegistry.getInstrumentation()
        instr.runOnMainSync {
            val monitor = ActivityLifecycleMonitorRegistry.getInstance()
            listOf(Stage.RESUMED, Stage.PAUSED, Stage.STARTED, Stage.STOPPED, Stage.CREATED).forEach { tahap ->
                monitor.getActivitiesInStage(tahap).forEach { it.finish() }
            }
        }
        instr.waitForIdleSync()
    }

    private fun bukaLogin() {
        skenario = ActivityScenario.launch(LoginActivity::class.java)
        tungguTampil(withId(R.id.btnLogin))
    }

    private fun bukaBerandaSebagaiTamu() {
        BantuE2e.sesiTamu()
        skenario = ActivityScenario.launch(MainActivity::class.java)
        tungguTampil(withId(R.id.tvGreeting))
    }

    private fun bukaBerandaDenganAkunTerdaftar() {
        if (tokenAkunTerdaftar.isBlank() || idAkunTerdaftar.isBlank()) {
            val auth = runBlocking {
                RetrofitClient.service.loginUser(mapOf("identity" to emailTerdaftar, "password" to SANDI))
            }.body()
            assertTrue("Akun uji E2E harus bisa login", auth != null && auth.token.isNotBlank())
            idAkunTerdaftar = auth!!.record.id
            tokenAkunTerdaftar = auth.token
        }
        BantuE2e.sesiLogin(NAMA_TERDAFTAR, emailTerdaftar, idAkunTerdaftar, tokenAkunTerdaftar)
        skenario = ActivityScenario.launch(MainActivity::class.java)
        tungguTampil(withId(R.id.tvGreeting))
    }

    private fun isi(id: Int, teks: String) {
        onView(withId(id)).perform(replaceText(teks))
    }

    @Test
    fun E2E01_bukaPertamaKali_splashTutorialLaluLogin() {
        BantuE2e.resetSesi(tutorialSudahDilihat = false)
        skenario = ActivityScenario.launch(SplashActivity::class.java)

        // Splash 2 detik -> Tutorial halaman 1
        tungguTampil(withId(R.id.btnNext), 15_000)
        onView(withId(R.id.btnPrev)).check(matches(withEffectiveVisibility(Visibility.GONE)))

        onView(withId(R.id.btnNext)).perform(click())
        tungguTampil(withId(R.id.btnPrev))
        onView(withId(R.id.btnNext)).perform(click())
        tunggu { onView(withId(R.id.btnNext)).check(matches(withText(R.string.tut_start))) }

        onView(withId(R.id.btnNext)).perform(click())
        tungguTampil(withId(R.id.btnLogin))
        assertTrue("tutorial_seen harus tersimpan", pref().getBoolean("tutorial_seen", false))
    }

    @Test
    fun E2E02_loginKosongAtauEmailSalah_munculPesanError() {
        BantuE2e.resetSesi()
        bukaLogin()

        onView(withId(R.id.btnLogin)).ketuk()
        tunggu { onView(withId(R.id.tilUsername)).check(matches(punyaError("Email wajib diisi"))) }

        isi(R.id.etUsername, "bukan-email")
        closeSoftKeyboard()
        onView(withId(R.id.btnLogin)).ketuk()
        tunggu { onView(withId(R.id.tilUsername)).check(matches(punyaError("Masukkan format email yang valid"))) }

        isi(R.id.etUsername, "warga@contoh.id")
        closeSoftKeyboard()
        onView(withId(R.id.btnLogin)).ketuk()
        tunggu { onView(withId(R.id.tilPassword)).check(matches(punyaError("Kata sandi wajib diisi"))) }

        assertFalse(pref().getBoolean("isLogin", false))
    }

    @Test
    fun E2E03_loginSandiSalah_munculDialogGagal() {
        BantuE2e.resetSesi()
        bukaLogin()

        isi(R.id.etUsername, "tidak.terdaftar.$cap@example.com")
        isi(R.id.etPassword, "SandiSalah123")
        closeSoftKeyboard()
        onView(withId(R.id.btnLogin)).ketuk()

        tungguDialog(withText(R.string.login_failed_title), 30_000)
        ketukTombolDialogPositif()
        onView(withId(R.id.etPassword)).check(matches(withText("")))
        assertFalse(pref().getBoolean("isLogin", false))
    }

    @Test
    fun E2E04_registrasiDataTidakValid_munculPesanError() {
        BantuE2e.resetSesi()
        bukaLogin()
        onView(withId(R.id.tvDaftarRelawan)).ketuk()
        tungguTampil(withId(R.id.btnRegister))

        isi(R.id.etNama, "A")
        closeSoftKeyboard()
        onView(withId(R.id.btnRegister)).ketuk()
        tunggu { onView(withId(R.id.tilNama)).check(matches(punyaError("Nama lengkap minimal 2 karakter"))) }

        isi(R.id.etNama, "Warga Uji")
        isi(R.id.etEmail, "salah-format")
        closeSoftKeyboard()
        onView(withId(R.id.btnRegister)).ketuk()
        tunggu { onView(withId(R.id.tilEmail)).check(matches(punyaError("Masukkan format email yang valid"))) }

        isi(R.id.etEmail, "warga.uji@example.com")
        isi(R.id.etPassword, "1234567")
        closeSoftKeyboard()
        onView(withId(R.id.btnRegister)).ketuk()
        tunggu { onView(withId(R.id.tilPassword)).check(matches(punyaError("Kata sandi minimal 8 karakter"))) }

        isi(R.id.etPassword, "12345678")
        isi(R.id.etConfirmPassword, "87654321")
        closeSoftKeyboard()
        onView(withId(R.id.btnRegister)).ketuk()
        tunggu { onView(withId(R.id.tilConfirmPassword)).check(matches(punyaError("Konfirmasi kata sandi tidak cocok"))) }
    }

    @Test
    fun E2E05_registrasiAkunBaru_langsungMasukBeranda() {
        BantuE2e.resetSesi()
        bukaLogin()
        onView(withId(R.id.tvDaftarRelawan)).ketuk()
        tungguTampil(withId(R.id.btnRegister))

        isi(R.id.etNama, NAMA_DAFTAR_BARU)
        isi(R.id.etEmail, emailDaftarBaru)
        isi(R.id.etPassword, SANDI)
        isi(R.id.etConfirmPassword, SANDI)
        closeSoftKeyboard()
        onView(withId(R.id.btnRegister)).ketuk()

        tungguTampil(allOf(withId(R.id.tvGreeting), withText("Halo, $NAMA_DAFTAR_BARU")), 40_000)
        assertTrue(pref().getBoolean("isLogin", false))
        assertEquals(emailDaftarBaru, pref().getString("user_email", ""))
        akunDibuat.add(pref().getString("user_id", "").orEmpty() to pref().getString("auth_token", "").orEmpty())
    }

    @Test
    fun E2E06_loginAkunTerdaftar_masukBeranda() {
        BantuE2e.resetSesi()
        bukaLogin()

        isi(R.id.etUsername, emailTerdaftar)
        isi(R.id.etPassword, SANDI)
        closeSoftKeyboard()
        onView(withId(R.id.btnLogin)).ketuk()

        tungguTampil(allOf(withId(R.id.tvGreeting), withText("Halo, $NAMA_TERDAFTAR")), 40_000)
        assertTrue(pref().getBoolean("isLogin", false))
        assertTrue("Token login harus tersimpan", pref().getString("auth_token", "").orEmpty().isNotBlank())
    }

    @Test
    fun E2E07_masukSebagaiTamu_berandaModeTamu() {
        BantuE2e.resetSesi()
        bukaLogin()

        onView(withId(R.id.btnTamu)).ketuk()

        tungguTampil(allOf(withId(R.id.tvGreeting), withText("Halo, Tamu")))
        onView(withId(R.id.tvStatus)).check(matches(withText(R.string.home_status_guest)))
        assertEquals("Tamu", pref().getString("username", ""))
    }

    @Test
    fun E2E08_kirimSos_laluBatalkanDariTracking() {
        bukaBerandaSebagaiTamu()

        onView(withId(R.id.btnSos)).perform(click())
        tungguDialog(withText(R.string.home_dialog_sos_title))
        ketukTombolDialogPositif()

        // Setelah terkirim, aplikasi pindah ke tab Tracking dan tombol Batal SOS muncul
        BantuE2e.tungguTampilMelewatiDialogIzin(withId(R.id.btnBatalSos), 60_000)
        val idSos = pref().getString("active_sos_id", null)
        assertTrue("ID SOS harus tersimpan", !idSos.isNullOrBlank())
        val diServer = runBlocking { RetrofitClient.service.getLaporan(filter = "id='$idSos'").items }
        assertEquals("SOS harus tersimpan di server", 1, diServer.size)
        assertEquals("Darurat", diServer[0].tingkatDarurat)

        onView(withId(R.id.btnBatalSos)).perform(click())
        tungguDialog(withText(R.string.track_dialog_cancel_title))
        ketukTombolDialogPositif()

        tunggu(30_000) { assertTrue(pref().getString("active_sos_id", null).isNullOrBlank()) }
        tunggu { onView(withId(R.id.btnBatalSos)).check(matches(withEffectiveVisibility(Visibility.GONE))) }
        val sisa = runBlocking { RetrofitClient.service.getLaporan(filter = "id='$idSos'").items }
        assertTrue("SOS harus terhapus dari server", sisa.isEmpty())
    }

    @Test
    fun E2E09_panduanP3k_bukaDetailSopDanTabFasilitas() {
        bukaBerandaSebagaiTamu()
        onView(withId(R.id.panduan)).perform(click())

        val judulSop = "Resusitasi Jantung Paru (CPR)"
        tungguTampil(withText(judulSop))
        onView(withText(judulSop)).perform(click())

        tungguTampil(allOf(withId(R.id.tvJudul), withText(judulSop)))
        pressBack()

        tungguTampil(withId(R.id.tabLayoutPanduan))
        onView(allOf(withText("Fasilitas"), isDescendantOfA(withId(R.id.tabLayoutPanduan)))).perform(click())
        tungguTampil(withId(R.id.rvFasilitas))
        onView(withId(R.id.tvJumlahFasilitas)).check(matches(isDisplayed()))
    }

    @Test
    fun E2E10_laporanDarurat_tambahUbahHapus() {
        bukaBerandaDenganAkunTerdaftar()
        onView(withId(R.id.laporan)).perform(click())
        tungguTampil(withId(R.id.fabAddLaporan))

        val judul = "UJI-E2E Banjir $cap"
        val deskripsiBaru = "Air naik 80 cm, uji ubah $cap"

        // Tambah
        onView(withId(R.id.fabAddLaporan)).perform(click())
        tungguTampil(withId(R.id.etJudul))
        isi(R.id.etJudul, judul)
        isi(R.id.etLokasi, "Jl. Uji E2E, Pekanbaru")
        closeSoftKeyboard()
        onView(withId(R.id.chipTingkatSiaga)).ketuk()
        isi(R.id.etDeskripsi, "Genangan 40 cm, data uji otomatis")
        closeSoftKeyboard()
        onView(withId(R.id.btnSaveLaporan)).ketuk()

        tungguTampil(withText(judul), 30_000)
        val diServer = runBlocking { RetrofitClient.service.getLaporan(filter = "judul='$judul'").items }
        assertEquals(1, diServer.size)
        assertEquals("Siaga", diServer[0].tingkatDarurat)
        assertEquals(NAMA_TERDAFTAR, diServer[0].pelapor)
        assertEquals(idAkunTerdaftar, diServer[0].pembuat)

        // Ubah
        val barisLaporan = allOf(withParent(withId(R.id.rvLaporan)), hasDescendant(withText(judul)))
        onView(allOf(withId(R.id.btnEdit), isDescendantOfA(barisLaporan))).perform(click())
        tungguTampil(withId(R.id.etJudul))
        onView(withId(R.id.etJudul)).check(matches(withText(judul)))
        isi(R.id.etDeskripsi, deskripsiBaru)
        closeSoftKeyboard()
        onView(withId(R.id.btnSaveLaporan)).ketuk()
        tungguTampil(withText(deskripsiBaru), 30_000)

        // Hapus
        onView(allOf(withId(R.id.btnDelete), isDescendantOfA(barisLaporan))).perform(click())
        tungguDialog(withText("Hapus laporan"))
        ketukTombolDialogPositif()
        tungguHilang(withText(judul), 30_000)
        val sisa = runBlocking { RetrofitClient.service.getLaporan(filter = "judul='$judul'").items }
        assertTrue("Laporan harus terhapus dari server", sisa.isEmpty())
    }

    @Test
    fun E2E11_hotlineDanTentang_membukaTeleponDanDetail() {
        bukaBerandaSebagaiTamu()
        Intents.init()
        try {
            // Aplikasi telepon tidak benar-benar dibuka, Intent-nya saja yang diperiksa
            intending(hasAction(Intent.ACTION_DIAL))
                .respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK, null))

            onView(withId(R.id.card112)).ketuk()
            intended(allOf(hasAction(Intent.ACTION_DIAL), hasData(Uri.parse("tel:112"))))

            onView(withId(R.id.tvSemuaHotline)).ketuk()
            tungguDialog(withText("119 - Ambulans / Medis"))
            onView(withText("119 - Ambulans / Medis")).inRoot(isDialog()).perform(click())
            intended(allOf(hasAction(Intent.ACTION_DIAL), hasData(Uri.parse("tel:119"))))

            onView(withId(R.id.btnToDetail)).ketuk()
            tungguTampil(withId(R.id.tvJudulProyek))
        } finally {
            Intents.release()
        }
    }

    @Test
    fun E2E12_keluarAkun_kembaliKeLoginTanpaTutorial() {
        bukaBerandaSebagaiTamu()
        onView(withId(R.id.profil)).perform(click())
        tungguTampil(withId(R.id.tvNama))

        onView(withId(R.id.btnLogout)).ketuk()
        tungguDialog(withText(R.string.dialog_logout_message))
        ketukTombolDialogPositif()

        tungguTampil(withId(R.id.btnLogin))
        assertFalse(pref().getBoolean("isLogin", false))
        assertTrue("Tutorial tidak boleh muncul lagi", pref().getBoolean("tutorial_seen", false))
    }
}
