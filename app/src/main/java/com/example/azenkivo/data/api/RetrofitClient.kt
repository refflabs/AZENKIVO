package com.example.azenkivo.data.api

import android.content.Context
import androidx.core.content.edit
import com.example.azenkivo.data.model.Tenant
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

// Client REST API Self-Hosted BaaS & SaaS AZENKIVO (PocketBase di VPS Ubuntu, tanpa Supabase)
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

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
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

    // Filter isolasi data SaaS Multi-Tenant untuk query PocketBase
    fun tenantFilter(context: Context): String? {
        val code = getTenantCode(context)
        return if (code == ALL_TENANTS_CODE) null else "tenant_code='$code'"
    }

    // Tenant code untuk operasi tulis (POST) agar tidak pernah tersimpan "all"
    fun writableTenantCode(context: Context): String {
        val code = getTenantCode(context)
        return if (code == ALL_TENANTS_CODE) DEFAULT_TENANT_CODE else code
    }
}
