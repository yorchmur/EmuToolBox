package com.emutoolbox.data.network

import com.emutoolbox.data.account.RetroAchievementsApiCredentials
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Adds the RetroAchievements Web API key (`y`) to requests for [host] while signed in, unless the
 * request already specifies its own `y` parameter (such as pre-save credential validation).
 * On HTTP 401 for an interceptor-authenticated call, invalidates the stored key immediately so
 * the app transitions to signed out.
 */
class RetroAchievementsAuthInterceptor(
    private val credentials: RetroAchievementsApiCredentials,
    private val host: String,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url
        if (!url.host.equals(host, ignoreCase = true) || url.queryParameter(PARAM_API_KEY) != null) {
            return chain.proceed(request)
        }
        val apiKey = credentials.apiKey() ?: return chain.proceed(request)
        val authedUrl = url.newBuilder()
            .addQueryParameter(PARAM_API_KEY, apiKey)
            .build()
        val response = chain.proceed(request.newBuilder().url(authedUrl).build())
        if (response.code == HTTP_UNAUTHORIZED) {
            credentials.invalidate(apiKey)
        }
        return response
    }

    private companion object {
        const val PARAM_API_KEY = "y"
        const val HTTP_UNAUTHORIZED = 401
    }
}
