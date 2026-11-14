package com.emutoolbox.data.account

import com.emutoolbox.data.network.AccessTokenDto
import com.emutoolbox.data.network.DeviceCodeDto
import com.emutoolbox.data.network.GitHubApi
import com.emutoolbox.data.network.GitHubDeviceFlowApi
import com.emutoolbox.di.GitHubClientId
import com.emutoolbox.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import retrofit2.Response
import java.io.IOException
import javax.inject.Inject

/** What the user types on GitHub's verification page, and what the app polls with. */
data class DeviceCode(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresInSeconds: Int,
    val intervalSeconds: Int,
)

sealed interface SignInFailure {
    /** The build has no OAuth App client ID. */
    data object NotConfigured : SignInFailure
    data object NoNetwork : SignInFailure
    data object Expired : SignInFailure
    data object Denied : SignInFailure

    /** "Enable Device Flow" is off in the OAuth App's settings. */
    data object Disabled : SignInFailure

    /** GitHub issued a token but the device's Keystore could not store it. */
    data object CannotStore : SignInFailure
    data class Unknown(val httpCode: Int?) : SignInFailure
}

sealed interface DeviceCodeResult {
    data class Success(val code: DeviceCode) : DeviceCodeResult
    data class Failure(val reason: SignInFailure) : DeviceCodeResult
}

sealed interface SignInResult {
    data class Success(val account: GitHubAccount) : SignInResult
    data class Failure(val reason: SignInFailure) : SignInResult
}

/** GitHub's OAuth device flow: get a code, wait for the user to approve it, then save the token. */
class GitHubAuth @Inject constructor(
    private val deviceFlow: GitHubDeviceFlowApi,
    private val api: GitHubApi,
    private val credentials: GitHubCredentials,
    @GitHubClientId private val clientId: String,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    val isAvailable: Boolean get() = clientId.isNotBlank()

    suspend fun requestCode(): DeviceCodeResult {
        if (!isAvailable) return DeviceCodeResult.Failure(SignInFailure.NotConfigured)
        val response = try {
            deviceFlow.requestCode(clientId)
        } catch (_: IOException) {
            return DeviceCodeResult.Failure(SignInFailure.NoNetwork)
        } catch (_: SerializationException) {
            return DeviceCodeResult.Failure(SignInFailure.Unknown(null))
        }
        val body = response.bodyOrError(DeviceCodeDto.serializer())
        val code = body?.let {
            DeviceCode(
                deviceCode = it.deviceCode ?: return@let null,
                userCode = it.userCode ?: return@let null,
                verificationUri = it.verificationUri ?: return@let null,
                expiresInSeconds = it.expiresIn ?: return@let null,
                intervalSeconds = it.interval ?: DEFAULT_INTERVAL_SECONDS,
            )
        }
        return when {
            code != null -> DeviceCodeResult.Success(code)
            else -> DeviceCodeResult.Failure(failureFor(body?.error, response.code()))
        }
    }

    /**
     * Polls until GitHub issues a token, the user denies, or the code expires. Expiry is the sum of the
     * waits, so the loop needs no clock. Network errors are retried at the next interval.
     */
    suspend fun awaitApproval(code: DeviceCode): SignInResult {
        var interval = code.intervalSeconds.coerceAtLeast(1)
        var waited = 0
        while (true) {
            delay(interval * 1000L)
            waited += interval
            if (waited > code.expiresInSeconds) return SignInResult.Failure(SignInFailure.Expired)

            val response = try {
                deviceFlow.pollToken(clientId, code.deviceCode)
            } catch (_: IOException) {
                continue
            } catch (_: SerializationException) {
                return SignInResult.Failure(SignInFailure.Unknown(null))
            }
            val body = response.bodyOrError(AccessTokenDto.serializer())
            body?.accessToken?.let { return finishSignIn(it) }
            when (body?.error) {
                "authorization_pending" -> Unit
                "slow_down" -> interval = body.interval ?: (interval + SLOW_DOWN_STEP_SECONDS)
                else -> return SignInResult.Failure(failureFor(body?.error, response.code()))
            }
        }
    }

    fun signOut() = credentials.signOut()

    private suspend fun finishSignIn(token: String): SignInResult {
        val login = try {
            api.user("Bearer $token").body()?.login
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        }
        val saved = withContext(io) { credentials.save(token, login) }
        return if (saved) SignInResult.Success(GitHubAccount(login)) else SignInResult.Failure(SignInFailure.CannotStore)
    }

    private fun failureFor(error: String?, httpCode: Int): SignInFailure = when (error) {
        "expired_token" -> SignInFailure.Expired
        "access_denied" -> SignInFailure.Denied
        "device_flow_disabled" -> SignInFailure.Disabled
        else -> SignInFailure.Unknown(httpCode)
    }

    /** GitHub usually reports device-flow errors with HTTP 200, but read a non-2xx body the same way. */
    private fun <T> Response<T>.bodyOrError(deserializer: DeserializationStrategy<T>): T? = body()
        ?: errorBody()?.use { error ->
            try {
                GitHubDeviceFlowApi.json.decodeFromString(deserializer, error.string())
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: IOException) {
                null
            }
        }

    private companion object {
        /** GitHub's documented minimum polling interval. */
        const val DEFAULT_INTERVAL_SECONDS = 5
        const val SLOW_DOWN_STEP_SECONDS = 5
    }
}
