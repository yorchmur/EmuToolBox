package com.emutoolbox.data.network

import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Owner and repo are URL-encoded by Retrofit and only ever come from validated sources. */
interface GitHubApi {
    @GET("repos/{owner}/{repo}/releases/latest")
    suspend fun latestRelease(@Path("owner") owner: String, @Path("repo") repo: String): Response<ReleaseDto>

    /** Newest first; includes pre-releases, and drafts only for authenticated callers with push access. */
    @GET("repos/{owner}/{repo}/releases")
    suspend fun listReleases(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int,
    ): Response<List<ReleaseDto>>

    /** The signed-in user. Takes its own header so a new token can be checked before it is saved. */
    @GET("user")
    suspend fun user(@Header("Authorization") authorization: String): Response<UserDto>

    companion object {
        const val BASE_URL = "https://api.github.com/"
        const val API_HOST = "api.github.com"
        const val API_VERSION = "2022-11-28"
        private const val TIMEOUT_SECONDS = 15L

        fun headersInterceptor(userAgent: String) = Interceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("Accept", "application/vnd.github+json")
                    .header("X-GitHub-Api-Version", API_VERSION)
                    .header("User-Agent", userAgent)
                    .build(),
            )
        }

        /**
         * [cache] reuses answers as GitHub's cache headers allow. With [credentials], requests to [authHost]
         * carry the signed-in user's token. With both, the token is kept out of the cache files and the
         * cache is emptied whenever the account changes, so signed-in and anonymous answers never mix
         * (see [CachePrivacyInterceptor]).
         */
        fun okHttpClient(
            userAgent: String,
            cache: Cache? = null,
            credentials: ApiCredentials? = null,
            authHost: String = API_HOST,
        ): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(TIMEOUT_SECONDS * 2, TimeUnit.SECONDS)
            .addInterceptor(headersInterceptor(userAgent))
            .apply { if (credentials != null) addInterceptor(AuthInterceptor(credentials, authHost)) }
            .apply {
                if (cache != null && credentials != null) {
                    addNetworkInterceptor(CachePrivacyInterceptor(credentials))
                    credentials.addChangeListener {
                        try {
                            cache.evictAll()
                        } catch (_: IOException) {
                            // A cache that cannot be cleared only costs a refetch; OkHttp drops broken entries.
                        }
                    }
                }
            }
            .cache(cache)
            .build()

        private val json = Json { ignoreUnknownKeys = true }

        fun create(baseUrl: String, client: OkHttpClient): GitHubApi = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GitHubApi::class.java)
    }
}
