package com.emutoolbox.data.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ReleaseDto(
    @SerialName("tag_name") val tagName: String,
    @SerialName("html_url") val htmlUrl: String,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    /** The release notes, as Markdown. Only the Eden checker reads them (see `extractNoteApkLinks`). */
    val body: String? = null,
    val assets: List<AssetDto> = emptyList(),
)

@Serializable
data class AssetDto(
    val name: String,
    @SerialName("browser_download_url") val browserDownloadUrl: String,
)

@Serializable
data class UserDto(val login: String)

/** Answer to `POST login/device/code`. Fields are nullable because errors come back in the same shape. */
@Serializable
data class DeviceCodeDto(
    @SerialName("device_code") val deviceCode: String? = null,
    @SerialName("user_code") val userCode: String? = null,
    @SerialName("verification_uri") val verificationUri: String? = null,
    @SerialName("expires_in") val expiresIn: Int? = null,
    val interval: Int? = null,
    val error: String? = null,
)

/** Answer to `POST login/oauth/access_token`: a token, or an `error` such as `authorization_pending`. */
@Serializable
data class AccessTokenDto(
    @SerialName("access_token") val accessToken: String? = null,
    val error: String? = null,
    val interval: Int? = null,
)
