package com.example.azenkivo.e2e

import android.Manifest
import android.content.Context
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import android.view.View
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.NoMatchingViewException
import androidx.test.espresso.PerformException
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.ViewInteraction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isEnabled
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.example.azenkivo.data.api.RetrofitClient
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import org.hamcrest.Description
import org.hamcrest.Matcher
import org.hamcrest.TypeSafeMatcher
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
import java.util.concurrent.TimeUnit

/** Alat bantu pengujian E2E AZENKIVO. */
object BantuE2e {

    const val PREF = "user_pref"

    val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    fun pref() = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    /** Kondisi awal: belum login, tutorial dianggap sudah dilihat (kecuali diminta). */
    fun resetSesi(tutorialSudahDilihat: Boolean = true) {
        pref().edit().clear().putBoolean("tutorial_seen", tutorialSudahDilihat).commit()
    }

    /** Masuk sebagai Tamu tanpa lewat layar login (untuk tes fitur di dalam aplikasi). */
    fun sesiTamu() {
        pref().edit()
            .clear()
            .putBoolean("tutorial_seen", true)
            .putBoolean("isLogin", true)
            .putString("username", "Tamu")
            .commit()
    }

    /** Masuk dengan akun terdaftar (membawa user_id dan auth_token). */
    fun sesiLogin(nama: String, email: String, userId: String, token: String) {
        pref().edit()
            .clear()
            .putBoolean("tutorial_seen", true)
            .putBoolean("isLogin", true)
            .putString("username", nama)
            .putString("user_email", email)
            .putString("user_id", userId)
            .putString("auth_token", token)
            .commit()
    }

    /**
     * Menunggu sampai pemeriksaan berhasil. Dipakai untuk layar yang muncul setelah
     * splash (delay 2 detik) atau setelah menunggu jawaban server VPS.
     */
    fun tunggu(batasMs: Long = 20_000, cek: () -> Unit) {
        val akhir = SystemClock.elapsedRealtime() + batasMs
        var galat: Throwable? = null
        while (SystemClock.elapsedRealtime() < akhir) {
            try {
                cek()
                return
            } catch (e: Throwable) {
                galat = e
                SystemClock.sleep(300)
            }
        }
        throw AssertionError("Tidak terpenuhi dalam ${batasMs / 1000} detik", galat)
    }

    fun tungguTampil(matcher: Matcher<View>, batasMs: Long = 20_000) =
        tunggu(batasMs) { onView(matcher).check(matches(isDisplayed())) }

    fun tungguDialog(matcher: Matcher<View>, batasMs: Long = 20_000) =
        tunggu(batasMs) { onView(matcher).inRoot(isDialog()).check(matches(isDisplayed())) }

    fun tungguHilang(matcher: Matcher<View>, batasMs: Long = 20_000) =
        tunggu(batasMs) { onView(matcher).check(doesNotExist()) }

    /** Tombol positif dialog (OK / Ya / Kirim / Hapus). */
    fun ketukTombolDialogPositif() {
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click())
    }

    /** Gulir ke elemen lalu ketuk; bila elemen tidak bisa digulir, ketuk langsung. */
    fun ViewInteraction.ketuk(): ViewInteraction = try {
        perform(scrollTo(), click())
    } catch (e: PerformException) {
        perform(klikLangsung())
    } catch (e: RuntimeException) {
        if (e is NoMatchingViewException) throw e
        perform(klikLangsung())
    }

    /** Memanggil performClick() pada elemen, untuk tombol yang tertutup sebagian. */
    fun klikLangsung(): ViewAction = object : ViewAction {
        override fun getConstraints(): Matcher<View> = isEnabled()
        override fun getDescription() = "klik langsung (performClick)"
        override fun perform(uiController: UiController, view: View) {
            view.performClick()
            uiController.loopMainThreadUntilIdle()
        }
    }

    /** Cocok bila TextInputLayout menampilkan pesan error tertentu. */
    fun punyaError(pesan: String): Matcher<View> = object : TypeSafeMatcher<View>() {
        override fun describeTo(description: Description) {
            description.appendText("TextInputLayout dengan error \"$pesan\"")
        }

        override fun matchesSafely(item: View): Boolean =
            item is TextInputLayout && item.error?.toString() == pesan
    }

    // ---------- Izin lokasi & dialog izin sistem ----------

    /**
     * Mencoba memberi izin lokasi sebelum tiap tes. Beberapa HP (OPPO/realme ColorOS dengan
     * "pemantauan izin" aktif) menolak pemberian izin otomatis; tes tetap berjalan tanpa izin,
     * dan dialog izin sistem yang muncul ditutup oleh tutupDialogIzinSistem().
     */
    class IzinLokasiOpsional : TestRule {
        override fun apply(base: Statement, description: org.junit.runner.Description): Statement =
            object : Statement() {
                override fun evaluate() {
                    val instr = InstrumentationRegistry.getInstrumentation()
                    val paket = instr.targetContext.packageName
                    listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                        .forEach { izin ->
                            runCatching { instr.uiAutomation.grantRuntimePermission(paket, izin) }
                                .onFailure { Log.w("UJI-E2E", "Izin $izin tidak bisa diberikan otomatis: ${it.message}") }
                        }
                    base.evaluate()
                }
            }
    }

    fun jalankanShell(perintah: String) {
        val pfd = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(perintah)
        ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes() }
    }

    /** True bila ada layar AZENKIVO yang sedang aktif di depan (tidak tertutup dialog sistem). */
    fun adaLayarAplikasiAktif(): Boolean {
        var ada = false
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            ada = ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED).isNotEmpty()
        }
        return ada
    }

    private var hitungTertutup = 0

    /**
     * Dipanggil berulang saat menunggu. Bila layar aplikasi tertutup jendela lain
     * (dialog izin lokasi sistem) lebih dari sekitar 2 detik, tekan Kembali untuk menutupnya.
     */
    fun tutupDialogIzinSistem() {
        if (adaLayarAplikasiAktif()) {
            hitungTertutup = 0
            return
        }
        hitungTertutup++
        if (hitungTertutup >= 6) {
            Log.i("UJI-E2E", "Dialog sistem menutupi aplikasi, menekan Kembali")
            jalankanShell("input keyevent KEYCODE_BACK")
            hitungTertutup = 0
        }
    }

    /** Seperti tungguTampil, sambil menutup dialog izin sistem bila muncul. */
    fun tungguTampilMelewatiDialogIzin(matcher: Matcher<View>, batasMs: Long = 60_000) {
        hitungTertutup = 0
        tunggu(batasMs) {
            if (!adaLayarAplikasiAktif()) {
                tutupDialogIzinSistem()
                throw AssertionError("Layar aplikasi masih tertutup jendela lain")
            }
            onView(matcher).check(matches(isDisplayed()))
        }
    }

    // ---------- Pembersihan data uji di server VPS ----------

    fun hapusLaporanUji(penanda: String, token: String? = null) = runBlocking {
        val prevToken = RetrofitClient.authTokenOverride
        try {
            if (!token.isNullOrBlank()) RetrofitClient.authTokenOverride = token
            runCatching {
                RetrofitClient.service.getLaporan(filter = "judul~'$penanda'").items
                    .forEach { RetrofitClient.service.deleteLaporan(it.id) }
            }
        } finally {
            RetrofitClient.authTokenOverride = prevToken
        }
    }

    fun hapusLaporan(id: String, token: String? = null, kodeBatal: String? = null) = runBlocking {
        val prevToken = RetrofitClient.authTokenOverride
        val prevKode = RetrofitClient.cancelCodeOverride
        try {
            if (!token.isNullOrBlank()) RetrofitClient.authTokenOverride = token
            if (!kodeBatal.isNullOrBlank()) RetrofitClient.cancelCodeOverride = kodeBatal
            runCatching { RetrofitClient.service.deleteLaporan(id) }
        } finally {
            RetrofitClient.authTokenOverride = prevToken
            RetrofitClient.cancelCodeOverride = prevKode
        }
    }

    fun hapusAkun(id: String, token: String) {
        if (id.isBlank() || token.isBlank()) return
        runCatching {
            val klien = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()
            val req = Request.Builder()
                .url(RetrofitClient.BASE_URL + "collections/users/records/$id")
                .header("Authorization", token)
                .delete()
                .build()
            klien.newCall(req).execute().close()
        }
    }
}
