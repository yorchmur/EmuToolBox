package com.emutoolbox.data.network

import okhttp3.Interceptor
import okhttp3.Response

/** The signed-in user's token, as the API client sees it. */
interface ApiCredentials {
    /** The current token, or null when signed out. */
    fun token(): String?

    /** GitHub rejected [token]: forget it, unless a newer one has replaced it meanwhile. */
    fun invalidate(token: String)

    /** Calls [listener] after every sign-in, sign-out or invalidation (not when the store is first read). */
    fun addChangeListener(listener: () -> Unit)
}

/**
 * Adds `Authorization: Bearer <token>` to requests for [host] while a token is held, unless the request
 * already names its own. A `401` to a request it authorized means the token was revoked or expired:
 * the token is forgotten and the request is retried once without it.
 */
class AuthInterceptor(
    private val credentials: ApiCredentials,
    private val host: String,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val token = credentials.token()
        if (token == null || request.url.host != host || request.header(AUTHORIZATION) != null) {
            return chain.proceed(request)
        }
        val response = chain.proceed(request.newBuilder().header(AUTHORIZATION, "Bearer $token").build())
        if (response.code != HTTP_UNAUTHORIZED) return response
        response.close()
        credentials.invalidate(token)
        return chain.proceed(request)
    }

    private companion object {
        const val AUTHORIZATION = "Authorization"
        const val HTTP_UNAUTHORIZED = 401
    }
}
