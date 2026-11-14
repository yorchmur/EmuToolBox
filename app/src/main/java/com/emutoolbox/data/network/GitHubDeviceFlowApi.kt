package com.emutoolbox.data.network

import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

/**
 * GitHub's OAuth device flow on `github.com`. Needs only the OAuth App's public client ID; no scope is
 * requested, so the token reads public data only.
 */
interface GitHubDeviceFlowApi {
    @FormUrlEncoded
    @POST("login/device/code")
    suspend fun requestCode(@Field("client_id") clientId: String): Response<DeviceCodeDto>

    @FormUrlEncoded
    @POST("login/oauth/access_token")
    suspend fun pollToken(
        @Field("client_id") clientId: String,
        @Field("device_code") deviceCode: String,
        @Field("grant_type") grantType: String = GRANT_TYPE,
    ): Response<AccessTokenDto>

    companion object {
        const val BASE_URL = "https://github.com/"
        const val GRANT_TYPE = "urn:ietf:params:oauth:grant-type:device_code"
        private const val TIMEOUT_SECONDS = 15L

        val json = Json { ignoreUnknownKeys = true }

        /** No cache and no token: these endpoints are only ever called during sign-in. */
        fun okHttpClient(userAgent: String): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(TIMEOUT_SECONDS * 2, TimeUnit.SECONDS)
            .addInterceptor(
                Interceptor { chain ->
                    chain.proceed(
                        chain.request().newBuilder()
                            .header("Accept", "application/json")
                            .header("User-Agent", userAgent)
                            .build(),
                    )
                },
            )
            .build()

        fun create(baseUrl: String, client: OkHttpClient): GitHubDeviceFlowApi = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GitHubDeviceFlowApi::class.java)
    }
}
