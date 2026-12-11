package com.emutoolbox.domain

/** Error categories for RetroAchievements API lookups; never carries raw URLs or API keys. */
sealed interface RetroAchievementsError {
    data object NotSignedIn : RetroAchievementsError
    data object InvalidCredentials : RetroAchievementsError
    data object NoNetwork : RetroAchievementsError
    data object RateLimited : RetroAchievementsError
    data object NotFound : RetroAchievementsError
    data object ServerUnavailable : RetroAchievementsError
    data class Unexpected(val httpCode: Int? = null) : RetroAchievementsError
}

sealed interface RetroAchievementsResult<out T> {
    data class Success<T>(val data: T) : RetroAchievementsResult<T>
    data class Failure(val error: RetroAchievementsError) : RetroAchievementsResult<Nothing>
}

data class RaConsole(
    val id: Int,
    val name: String,
    val iconUrl: String? = null,
)

data class RaGameSummary(
    val id: Int,
    val consoleId: Int,
    val title: String,
    val consoleName: String,
    val imageIcon: String? = null,
    val numAchievements: Int = 0,
    val points: Int = 0,
)

data class RaAchievement(
    val id: Int,
    val title: String,
    val description: String,
    val points: Int,
    val badgeName: String?,
    val displayOrder: Int = 0,
    val unlocked: Boolean = false,
    val unlockedHardcore: Boolean = false,
)

data class RaGameDetails(
    val id: Int,
    val title: String,
    val consoleId: Int,
    val consoleName: String,
    val imageIcon: String? = null,
    val developer: String? = null,
    val publisher: String? = null,
    val genre: String? = null,
    val released: String? = null,
    val numAchievements: Int = 0,
    val numAwardedToUser: Int = 0,
    val numAwardedToUserHardcore: Int = 0,
    val achievements: List<RaAchievement> = emptyList(),
)

data class RaComment(
    val user: String,
    val submitted: String,
    val text: String,
)

data class RaCommentsPage(
    val comments: List<RaComment>,
    val total: Int,
)

/** Network operations against RetroAchievements; replaced with a fake in instrumented tests. */
interface RetroAchievementsService {
    suspend fun getConsoles(): RetroAchievementsResult<List<RaConsole>>
    suspend fun getGamesForConsole(consoleId: Int, consoleName: String): RetroAchievementsResult<List<RaGameSummary>>
    suspend fun getGameDetails(gameId: Int): RetroAchievementsResult<RaGameDetails>
    suspend fun getAchievementComments(
        achievementId: Int,
        offset: Int = 0,
        count: Int = 100,
    ): RetroAchievementsResult<RaCommentsPage>
}
