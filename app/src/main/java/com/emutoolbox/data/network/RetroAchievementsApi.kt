package com.emutoolbox.data.network

import com.emutoolbox.data.account.RetroAchievementsApiCredentials
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

/**
 * RetroAchievements Web API v1 (`https://retroachievements.org/API/`).
 * Requests are strictly read-only GET calls. Never attach an OkHttp disk cache to this client:
 * RetroAchievements authenticates via the `y` query parameter, which an HTTP disk cache would
 * persist on disk in plaintext.
 */
interface RetroAchievementsApi {
    /** Validates a username + Web API key before saving them. */
    @GET("API_GetUserProfile.php")
    suspend fun userProfile(
        @Query("u") username: String,
        @Query("y") apiKey: String,
    ): Response<RaUserProfileDto>

    /** Active gaming systems (`a=1&g=1`). */
    @GET("API_GetConsoleIDs.php")
    suspend fun consoleIds(
        @Query("a") activeOnly: Int = 1,
        @Query("g") gameSystemsOnly: Int = 1,
    ): Response<List<RaConsoleDto>>

    /** Games with achievement sets (`f=1`) for [consoleId]. */
    @GET("API_GetGameList.php")
    suspend fun gameList(
        @Query("i") consoleId: Int,
        @Query("f") withAchievementsOnly: Int = 1,
    ): Response<List<RaGameListItemDto>>

    /** Game metadata, achievement definitions, and [username]'s unlock progress. */
    @GET("API_GetGameInfoAndUserProgress.php")
    suspend fun gameInfoAndUserProgress(
        @Query("g") gameId: Int,
        @Query("u") username: String,
    ): Response<RaGameInfoAndProgressDto>

    /** Community comments on an achievement wall (`t=2`). */
    @GET("API_GetComments.php")
    suspend fun achievementComments(
        @Query("i") achievementId: Int,
        @Query("t") type: Int = COMMENT_TYPE_ACHIEVEMENT,
        @Query("o") offset: Int = 0,
        @Query("c") count: Int = DEFAULT_COMMENTS_PAGE_SIZE,
    ): Response<RaCommentsResponseDto>

    companion object {
        const val BASE_URL = "https://retroachievements.org/API/"
        const val API_HOST = "retroachievements.org"
        const val COMMENT_TYPE_ACHIEVEMENT = 2
        const val DEFAULT_COMMENTS_PAGE_SIZE = 100
        private const val TIMEOUT_SECONDS = 20L

        fun headersInterceptor(userAgent: String) = Interceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("Accept", "application/json")
                    .header("User-Agent", userAgent)
                    .build(),
            )
        }

        /**
         * Dedicated cache-free OkHttpClient scoped to [authHost]. Disables automatic redirects so
         * the `y` query parameter can never be forwarded to a different host.
         */
        fun okHttpClient(
            userAgent: String,
            credentials: RetroAchievementsApiCredentials? = null,
            authHost: String = API_HOST,
        ): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(TIMEOUT_SECONDS * 2, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .cache(null)
            .addInterceptor(headersInterceptor(userAgent))
            .apply {
                if (credentials != null) {
                    addInterceptor(RetroAchievementsAuthInterceptor(credentials, authHost))
                }
            }
            .build()

        internal val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

        fun create(baseUrl: String, client: OkHttpClient): RetroAchievementsApi = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(RetroAchievementsApi::class.java)
    }
}
