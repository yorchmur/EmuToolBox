package com.emutoolbox.data.network

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNames
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

@Serializable
data class RaUserProfileDto(
    @SerialName("User") val user: String? = null,
    @SerialName("ULID") val ulid: String? = null,
    @SerialName("TotalPoints") val totalPoints: Int? = null,
)

@Serializable
data class RaConsoleDto(
    @SerialName("ID") val id: Int,
    @SerialName("Name") val name: String,
    @SerialName("IconURL") val iconUrl: String? = null,
    @SerialName("Active") val active: Boolean = true,
    @SerialName("IsGameSystem") val isGameSystem: Boolean = true,
)

@Serializable
data class RaGameListItemDto(
    @SerialName("ID") val id: Int,
    @SerialName("Title") val title: String = "",
    @SerialName("ConsoleID") val consoleId: Int = 0,
    @SerialName("ConsoleName") val consoleName: String = "",
    @SerialName("ImageIcon") val imageIcon: String? = null,
    @SerialName("NumAchievements") val numAchievements: Int = 0,
    @SerialName("Points") val points: Int = 0,
)

@Serializable
data class RaGameInfoAndProgressDto(
    @SerialName("ID") val id: Int = 0,
    @SerialName("Title") val title: String = "",
    @SerialName("ConsoleID") val consoleId: Int = 0,
    @SerialName("ConsoleName") val consoleName: String = "",
    @SerialName("ImageIcon") val imageIcon: String? = null,
    @SerialName("Developer") val developer: String? = null,
    @SerialName("Publisher") val publisher: String? = null,
    @SerialName("Genre") val genre: String? = null,
    @SerialName("Released") val released: String? = null,
    @SerialName("NumAchievements") val numAchievements: Int = 0,
    @SerialName("NumAwardedToUser") val numAwardedToUser: Int = 0,
    @SerialName("NumAwardedToUserHardcore") val numAwardedToUserHardcore: Int = 0,
    @SerialName("UserCompletion") val userCompletion: String? = null,
    @SerialName("UserCompletionHardcore") val userCompletionHardcore: String? = null,
    @Serializable(with = RaAchievementsMapSerializer::class)
    @SerialName("Achievements") val achievements: Map<String, RaAchievementDto> = emptyMap(),
)

@Serializable
data class RaAchievementDto(
    @SerialName("ID") val id: Int,
    @SerialName("Title") val title: String = "",
    @SerialName("Description") val description: String = "",
    @SerialName("Points") val points: Int = 0,
    @SerialName("BadgeName") val badgeName: String? = null,
    @SerialName("DisplayOrder") val displayOrder: Int = 0,
    @SerialName("DateEarned") val dateEarned: String? = null,
    @SerialName("DateEarnedHardcore") val dateEarnedHardcore: String? = null,
)

/**
 * RetroAchievements PHP returns `"Achievements": []` (an empty JSON array) instead of `{}` when a
 * game has no achievements, and a JSON object keyed by achievement ID otherwise.
 */
object RaAchievementsMapSerializer : KSerializer<Map<String, RaAchievementDto>> {
    private val delegate = MapSerializer(String.serializer(), RaAchievementDto.serializer())
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): Map<String, RaAchievementDto> {
        val jsonDecoder = decoder as? JsonDecoder ?: return delegate.deserialize(decoder)
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonObject -> jsonDecoder.json.decodeFromJsonElement(delegate, element)
            is JsonArray, is JsonNull -> emptyMap()
            else -> emptyMap()
        }
    }

    override fun serialize(encoder: Encoder, value: Map<String, RaAchievementDto>) {
        delegate.serialize(encoder, value)
    }
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class RaCommentsResponseDto(
    @SerialName("Count") @JsonNames("count") val count: Int = 0,
    @SerialName("Total") @JsonNames("total") val total: Int = 0,
    @SerialName("Results") @JsonNames("results") val results: List<RaCommentDto> = emptyList(),
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class RaCommentDto(
    @SerialName("User") @JsonNames("user") val user: String = "",
    @SerialName("Submitted") @JsonNames("submitted") val submitted: String = "",
    @SerialName("CommentText") @JsonNames("commentText") val commentText: String = "",
)
