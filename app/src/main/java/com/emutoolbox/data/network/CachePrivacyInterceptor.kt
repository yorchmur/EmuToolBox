package com.emutoolbox.data.network

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Keeps the token out of the HTTP cache. OkHttp writes the request headers named by `Vary` into each
 * cache file, and GitHub sends `Vary: Authorization`, so the bearer token would land on disk in plain
 * text. This network interceptor drops `Authorization` from `Vary` instead. Signed-in and anonymous
 * answers are kept apart another way: the cache is emptied whenever the account changes (see
 * [GitHubApi.okHttpClient]), and an answer to a request whose `Authorization` no longer matches the
 * current account (an explicit header, or a sign-in or sign-out while it was in flight) is not stored.
 */
class CachePrivacyInterceptor(private val credentials: ApiCredentials) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        val vary = response.headers(VARY)
            .flatMap { it.split(',') }
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals(AUTHORIZATION, ignoreCase = true) }
        val builder = response.newBuilder().removeHeader(VARY)
        if (vary.isNotEmpty()) builder.header(VARY, vary.joinToString(", "))
        val current = credentials.token()?.let { "Bearer $it" }
        if (request.header(AUTHORIZATION) != current) builder.header(CACHE_CONTROL, "no-store")
        return builder.build()
    }

    private companion object {
        const val AUTHORIZATION = "Authorization"
        const val VARY = "Vary"
        const val CACHE_CONTROL = "Cache-Control"
    }
}
