package com.emutoolbox.data.account

import com.emutoolbox.data.network.RetroAchievementsApi
import com.emutoolbox.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import java.io.IOException
import javax.inject.Inject

sealed interface RaSignInFailure {
    data object InvalidCredentials : RaSignInFailure
    data object NoNetwork : RaSignInFailure
    data object RateLimited : RaSignInFailure
    data object CannotStore : RaSignInFailure
    data class Unknown(val httpCode: Int? = null) : RaSignInFailure
}

sealed interface RaSignInResult {
    data class Success(val username: String) : RaSignInResult
    data class Failure(val reason: RaSignInFailure) : RaSignInResult
}

/** Validates RetroAchievements username + Web API key against `API_GetUserProfile.php` before saving. */
class RetroAchievementsAuth @Inject constructor(
    private val api: RetroAchievementsApi,
    private val credentials: RetroAchievementsCredentials,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    suspend fun signIn(rawUsername: String, rawApiKey: String): RaSignInResult = withContext(io) {
        val username = rawUsername.trim()
        val apiKey = rawApiKey.trim()
        if (username.isEmpty() || apiKey.isEmpty()) {
            return@withContext RaSignInResult.Failure(RaSignInFailure.InvalidCredentials)
        }
        val response = try {
            api.userProfile(username = username, apiKey = apiKey)
        } catch (_: IOException) {
            return@withContext RaSignInResult.Failure(RaSignInFailure.NoNetwork)
        } catch (_: SerializationException) {
            return@withContext RaSignInResult.Failure(RaSignInFailure.Unknown())
        }

        if (!response.isSuccessful) {
            val failure = when (response.code()) {
                401, 403, 404, 422 -> RaSignInFailure.InvalidCredentials
                429 -> RaSignInFailure.RateLimited
                else -> RaSignInFailure.Unknown(httpCode = response.code())
            }
            return@withContext RaSignInResult.Failure(failure)
        }

        val canonicalUser = response.body()?.user?.trim()?.takeIf { it.isNotEmpty() }
            ?: return@withContext RaSignInResult.Failure(RaSignInFailure.InvalidCredentials)

        if (!credentials.save(username = canonicalUser, apiKey = apiKey)) {
            return@withContext RaSignInResult.Failure(RaSignInFailure.CannotStore)
        }
        RaSignInResult.Success(canonicalUser)
    }

    fun signOut() {
        credentials.signOut()
    }
}
