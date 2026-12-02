package com.emutoolbox.data.network

import com.emutoolbox.domain.RepoHost
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

/**
 * The release endpoints of a Forgejo (Gitea v1) server, used for git.eden-emu.dev. Owner and repo are
 * URL-encoded by Retrofit and only ever come from validated sources. The answers share [ReleaseDto] with
 * GitHub, since the field names match.
 */
interface ForgejoApi {
    /** The newest stable release; 404 when the repository is missing or has none. */
    @GET("repos/{owner}/{repo}/releases/latest")
    suspend fun latestRelease(@Path("owner") owner: String, @Path("repo") repo: String): Response<ReleaseDto>

    /** Newest first, pre-releases included. Forgejo ignores `per_page`; `limit` sets the page size. */
    @GET("repos/{owner}/{repo}/releases")
    suspend fun listReleases(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("limit") limit: Int,
    ): Response<List<ReleaseDto>>

    companion object {
        val BASE_URL = RepoHost.EDEN.apiBaseUrl
        private const val TIMEOUT_SECONDS = 15L

        fun headersInterceptor(userAgent: String) = Interceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("Accept", "application/json")
                    .header("User-Agent", userAgent)
                    .build(),
            )
        }

        /**
         * [cache] reuses answers as the server's cache headers allow. This client has no `AuthInterceptor`
         * and no `CachePrivacyInterceptor` on purpose: no code path can attach the GitHub token to a
         * request it makes, and no account change touches its cache.
         */
        fun okHttpClient(userAgent: String, cache: Cache? = null): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(TIMEOUT_SECONDS * 2, TimeUnit.SECONDS)
            .addInterceptor(headersInterceptor(userAgent))
            .cache(cache)
            .build()

        private val json = Json { ignoreUnknownKeys = true }

        fun create(baseUrl: String, client: OkHttpClient): ForgejoApi = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(ForgejoApi::class.java)
    }
}
