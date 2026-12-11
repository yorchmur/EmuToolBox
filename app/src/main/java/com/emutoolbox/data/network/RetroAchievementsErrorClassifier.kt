package com.emutoolbox.data.network

import com.emutoolbox.domain.RetroAchievementsError
import kotlinx.serialization.SerializationException
import retrofit2.Response
import java.io.IOException

/**
 * Classifies RetroAchievements HTTP responses and exceptions into [RetroAchievementsError]
 * without ever retaining exception messages, request URLs, or API keys.
 */
object RetroAchievementsErrorClassifier {
    fun fromHttpCode(code: Int): RetroAchievementsError = when (code) {
        401, 403 -> RetroAchievementsError.InvalidCredentials
        404 -> RetroAchievementsError.NotFound
        429 -> RetroAchievementsError.RateLimited
        in 500..599 -> RetroAchievementsError.ServerUnavailable
        else -> RetroAchievementsError.Unexpected(httpCode = code)
    }

    fun fromResponse(response: Response<*>): RetroAchievementsError = fromHttpCode(response.code())

    fun fromThrowable(t: Throwable): RetroAchievementsError = when (t) {
        is IOException -> RetroAchievementsError.NoNetwork
        is SerializationException -> RetroAchievementsError.Unexpected()
        else -> RetroAchievementsError.Unexpected()
    }
}
