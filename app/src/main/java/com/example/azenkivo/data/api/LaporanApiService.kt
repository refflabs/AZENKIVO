package com.example.azenkivo.data.api

import com.example.azenkivo.data.model.AuthResponse
import com.example.azenkivo.data.model.Laporan
import com.example.azenkivo.data.model.LiveResponder
import com.example.azenkivo.data.model.PbListResponse
import com.example.azenkivo.data.model.Posko
import com.example.azenkivo.data.model.Tenant
import com.example.azenkivo.data.model.UserRecord
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

// REST API PocketBase untuk autentikasi, wilayah, laporan, posko, dan petugas
interface LaporanApiService {

    @POST("collections/users/records")
    suspend fun registerUser(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<UserRecord>

    @POST("collections/users/auth-with-password")
    suspend fun loginUser(
        @Body body: Map<String, String>
    ): Response<AuthResponse>

    @GET("collections/tenants/records")
    suspend fun getTenants(
        @Query("sort") sort: String = "name",
        @Query("perPage") perPage: Int = 50
    ): PbListResponse<Tenant>

    @GET("collections/laporan_darurat/records")
    suspend fun getLaporan(
        @Query("filter") filter: String? = null,
        @Query("sort") sort: String = "-created",
        @Query("perPage") perPage: Int = 100
    ): PbListResponse<Laporan>

    @POST("collections/laporan_darurat/records")
    suspend fun addLaporan(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<Laporan>

    @PATCH("collections/laporan_darurat/records/{id}")
    suspend fun editLaporan(
        @Path("id") id: String,
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<Laporan>

    @DELETE("collections/laporan_darurat/records/{id}")
    suspend fun deleteLaporan(
        @Path("id") id: String
    ): Response<Unit>

    @GET("collections/posko_evakuasi/records")
    suspend fun getPosko(
        @Query("filter") filter: String? = null,
        @Query("sort") sort: String = "-created",
        @Query("perPage") perPage: Int = 100
    ): PbListResponse<Posko>

    @POST("collections/posko_evakuasi/records")
    suspend fun addPosko(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<Posko>

    @PATCH("collections/posko_evakuasi/records/{id}")
    suspend fun editPosko(
        @Path("id") id: String,
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<Posko>

    @DELETE("collections/posko_evakuasi/records/{id}")
    suspend fun deletePosko(
        @Path("id") id: String
    ): Response<Unit>

    @GET("collections/live_responders/records")
    suspend fun getResponders(
        @Query("filter") filter: String? = null,
        @Query("sort") sort: String = "nama_unit",
        @Query("perPage") perPage: Int = 50
    ): PbListResponse<LiveResponder>
}
