package com.example.azenkivo.data.api

import android.content.Context
import androidx.core.content.edit
import com.example.azenkivo.data.model.Tenant
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {
    const val BASE_URL = "https://azenkivo.kasihnama.my.id/api/"
    const val ADMIN_DASHBOARD_URL = "https://azenkivo.kasihnama.my.id/_/"

    const val DEFAULT_TENANT_CODE = "bpbd-pku"
    const val DEFAULT_TENANT_NAME = "BPBD Kota Pekanbaru"
    const val DEFAULT_TENANT_PLAN = "Pusdalops Kota"
    const val ALL_TENANTS_CODE = "all"

    private const val PREF_NAME = "user_pref"
    private const val KEY_TENANT_CODE = "tenant_code"
    private const val KEY_TENANT_NAME = "tenant_name"
    private const val KEY_TENANT_PLAN = "tenant_plan"
    private const val KEY_AUTH_TOKEN = "auth_token"
    private const val KEY_USER_ID = "user_id"
    const val KEY_SOS_CANCEL_CODE = "active_sos_cancel_code"

    @Volatile
    private var appContext: Context? = null

    /** Override token untuk pengujian SIT di JVM tanpa Android Context. */
    @Volatile
    var authTokenOverride: String? = null

    /** Override kode batal SOS untuk pengujian SIT di JVM. */
    @Volatile
    var cancelCodeOverride: String? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private val authInterceptor = Interceptor { chain ->
        val original = chain.request()
        val builder = original.newBuilder()
        val path = original.url().encodedPath()
        val method = original.method()

        val isPublicAuthEndpoint = path.endsWith("/collections/users/auth-with-password") ||
            (method == "POST" && path.endsWith("/collections/users/records"))

        if (!isPublicAuthEndpoint && original.header("Authorization").isNullOrBlank()) {
            val token = authTokenOverride ?: appContext
                ?.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                ?.getString(KEY_AUTH_TOKEN, null)
            if (!token.isNullOrBlank()) {
                builder.header("Authorization", token)
            }
        }

        if (original.header("X-Kode-Batal").isNullOrBlank() &&
            path.contains("collections/laporan_darurat/records") &&
            (method == "POST" || method == "DELETE")
        ) {
            val kodeBatal = cancelCodeOverride ?: appContext
                ?.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                ?.getString(KEY_SOS_CANCEL_CODE, null)
            if (!kodeBatal.isNullOrBlank()) {
                builder.header("X-Kode-Batal", kodeBatal)
            }
        }

        chain.proceed(builder.build())
    }

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    val service: LaporanApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(httpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(LaporanApiService::class.java)
    }

    fun getUserId(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_USER_ID, "")
            .orEmpty()

    fun isAuthenticated(context: Context): Boolean =
        !context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_AUTH_TOKEN, null)
            .isNullOrBlank()

    fun getTenantCode(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TENANT_CODE, DEFAULT_TENANT_CODE)
            ?.takeIf { it.isNotBlank() } ?: DEFAULT_TENANT_CODE

    fun getTenantName(context: Context): String {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TENANT_NAME, DEFAULT_TENANT_NAME)
            ?.takeIf { it.isNotBlank() } ?: DEFAULT_TENANT_NAME
        return when (raw) {
            "Relawan Kampus PCR" -> "Satgas Kampus PCR"
            "Semua Instansi (Mode Admin)" -> "Semua Wilayah"
            else -> raw
        }
    }

    fun getTenantPlan(context: Context): String {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TENANT_PLAN, DEFAULT_TENANT_PLAN)
            ?.takeIf { it.isNotBlank() } ?: DEFAULT_TENANT_PLAN
        return when (raw) {
            "Pro" -> "Pusdalops Kota"
            "Free" -> "Unit Relawan Kampus"
            "Multi-Tenant" -> "Koordinasi Gabungan"
            else -> raw
        }
    }

    fun saveTenant(context: Context, tenant: Tenant) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit {
            putString(KEY_TENANT_CODE, tenant.code)
            putString(KEY_TENANT_NAME, tenant.name)
            putString(KEY_TENANT_PLAN, tenant.plan)
        }
    }

    fun tenantFilter(context: Context): String? {
        val code = getTenantCode(context)
        if (code == ALL_TENANTS_CODE) return null
        val escaped = code.replace("\\", "\\\\").replace("'", "\\'")
        return "tenant_code='$escaped'"
    }

    fun writableTenantCode(context: Context): String {
        val code = getTenantCode(context)
        return if (code == ALL_TENANTS_CODE) DEFAULT_TENANT_CODE else code
    }
}
