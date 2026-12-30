package com.example.data.remote

import com.example.data.model.CourtRecordEntity
import com.example.data.model.RecordTypes
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class HealthResponse(
    val ok: Boolean = false,
    val database: String? = null,
    val auth: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class LoginRequest(
    val username: String,
    val password: String,
)

@JsonClass(generateAdapter = true)
data class LoginResponse(
    val username: String = "",
    val role: String = "viewer",
    val token: String = "",
)

@JsonClass(generateAdapter = true)
data class RecordDto(
    val id: String,
    val date: String,
    val recordType: String? = null,
    val name: String? = null,
    val value: Int? = null,
    val amount: Double? = null,
    val sponsor: String? = null,
    val person: String? = null,
) {
    fun toEntity(): CourtRecordEntity = CourtRecordEntity(
        id = id,
        date = date,
        recordType = recordType ?: RecordTypes.PARTICIPATION,
        name = name,
        value = value ?: 1,
        amount = amount ?: 0.0,
        sponsor = sponsor,
        person = person,
    )
}

fun CourtRecordEntity.toDto(): RecordDto = RecordDto(
    id = id,
    date = date,
    recordType = recordType,
    name = name,
    value = if (isParticipation) value else null,
    amount = if (!isParticipation) amount else null,
    sponsor = sponsor,
    person = person,
)

interface BadmintonApiService {
    @GET("api/health")
    suspend fun health(): Response<HealthResponse>

    @POST("api/login")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>

    @GET("api/records")
    suspend fun getRecords(@Header("Authorization") authHeader: String): Response<List<RecordDto>>

    @POST("api/records")
    suspend fun upsertRecord(
        @Header("Authorization") authHeader: String,
        @Body record: RecordDto,
    ): Response<RecordDto>

    @POST("api/records/batch")
    suspend fun upsertBatch(
        @Header("Authorization") authHeader: String,
        @Body records: List<RecordDto>,
    ): Response<Unit>

    @DELETE("api/records/{id}")
    suspend fun deleteRecord(
        @Header("Authorization") authHeader: String,
        @Path(value = "id", encoded = false) id: String,
    ): Response<Unit>
}

object BadmintonApiFactory {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            },
        )
        .build()

    fun create(baseUrl: String): BadmintonApiService {
        val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(BadmintonApiService::class.java)
    }
}
