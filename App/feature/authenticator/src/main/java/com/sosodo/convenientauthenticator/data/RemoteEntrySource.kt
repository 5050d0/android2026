package com.sosodo.convenientauthenticator.data

import com.sosodo.convenientauthenticator.domain.Entry
import com.sosodo.convenientauthenticator.domain.NetworkError
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

internal const val PAGE_SIZE = 3

internal interface EntryApi {
    @GET("entries")
    suspend fun entries(
        @Query("query") query: String,
        @Query("group") group: String,
        @Query("page") page: Int,
        @Query("limit") limit: Int,
        @Query("id") ids: List<String> = emptyList(),
    ): PageDto
}

@Serializable
internal data class PageDto(val items: List<EntryDto>, val hasMore: Boolean)

@Serializable
internal data class EntryDto(
    val id: String,
    val issuer: String,
    val username: String,
    val group: String,
    val code: String,
    val period: Int = 30,
    val expiresAt: Long? = null,
) {
    fun toEntry(): Entry {
        require(period > 0)
        require(code.matches(Regex("[0-9]{6}")) && issuer.isNotBlank())
        return Entry(
            uuid = UUID.fromString(id), issuer = issuer, username = username,
            group = group, secret = "", remoteCode = code, period = period,
            expiresAt = expiresAt ?: (System.currentTimeMillis() / 1000 / period + 1) * period,
        )
    }
}

@Singleton
internal class Session @Inject constructor() {
    @Volatile var token = "demo"
}

private val json = Json { ignoreUnknownKeys = true }

internal fun createEntryApi(
    session: Session,
    baseUrl: String = "http://127.0.0.1:8080/",
    client: OkHttpClient = OkHttpClient(),
): EntryApi = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client.newBuilder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .followRedirects(false)
            .addInterceptor { chain ->
                chain.proceed(chain.request().newBuilder()
                    .header("Authorization", "Bearer ${session.token}").build())
            }.build())
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build().create(EntryApi::class.java)

internal class RemoteEntrySource @Inject constructor(private val api: EntryApi, private val session: Session) {
    fun signIn(token: String) {
        session.token = token
    }

    data class Page(
        val items: List<Entry> = emptyList(),
        val hasMore: Boolean = false,
        val error: NetworkError? = null,
    )

    suspend fun load(query: String, group: String, page: Int, ids: List<String> = emptyList()): Page = try {
        val dto = api.entries(query, group, page, ids.size.takeIf { it > 0 } ?: PAGE_SIZE, ids)
        Page(dto.items.map { it.toEntry() }, dto.hasMore)
    } catch (e: HttpException) {
        e.response()?.errorBody()?.close()
        Page(error = when (e.code()) {
            401 -> NetworkError.Unauthorized
            404 -> NetworkError.Missing
            409 -> NetworkError.Conflict
            429 -> NetworkError.RateLimited
            in 500..599 -> NetworkError.Server
            else -> NetworkError.Unknown
        })
    } catch (_: IllegalArgumentException) {
        Page(error = NetworkError.InvalidData)
    } catch (e: IOException) {
        currentCoroutineContext().ensureActive()
        Page(error = when (e) {
            is java.io.InterruptedIOException -> NetworkError.Timeout
            is java.io.EOFException -> NetworkError.InvalidData
            else -> NetworkError.Offline
        })
    }
}
