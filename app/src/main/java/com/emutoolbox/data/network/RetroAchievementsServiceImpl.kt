package com.emutoolbox.data.network

import com.emutoolbox.data.account.RetroAchievementsCredentials
import com.emutoolbox.di.IoDispatcher
import com.emutoolbox.domain.RaAchievement
import com.emutoolbox.domain.RaComment
import com.emutoolbox.domain.RaCommentsPage
import com.emutoolbox.domain.RaConsole
import com.emutoolbox.domain.RaGameDetails
import com.emutoolbox.domain.RaGameSummary
import com.emutoolbox.domain.RetroAchievementsError
import com.emutoolbox.domain.RetroAchievementsResult
import com.emutoolbox.domain.RetroAchievementsService
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import retrofit2.Response
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RetroAchievementsServiceImpl @Inject constructor(
    private val api: RetroAchievementsApi,
    private val credentials: RetroAchievementsCredentials,
    @IoDispatcher private val io: CoroutineDispatcher,
) : RetroAchievementsService {

    override suspend fun getConsoles(): RetroAchievementsResult<List<RaConsole>> = guardedCall {
        val response = api.consoleIds()
        mapResponse(response) { list ->
            list.filter { it.active && it.isGameSystem && it.name.isNotBlank() }
                .map { RaConsole(id = it.id, name = it.name.trim(), iconUrl = it.iconUrl) }
                .sortedBy { it.name.lowercase() }
        }
    }

    override suspend fun getGamesForConsole(
        consoleId: Int,
        consoleName: String,
    ): RetroAchievementsResult<List<RaGameSummary>> = guardedCall {
        val response = api.gameList(consoleId = consoleId)
        mapResponse(response) { list ->
            list.filter { it.title.isNotBlank() }.map { item ->
                RaGameSummary(
                    id = item.id,
                    consoleId = if (item.consoleId > 0) item.consoleId else consoleId,
                    title = item.title.trim(),
                    consoleName = item.consoleName.ifBlank { consoleName },
                    imageIcon = item.imageIcon,
                    numAchievements = item.numAchievements,
                    points = item.points,
                )
            }
        }
    }

    override suspend fun getGameDetails(gameId: Int): RetroAchievementsResult<RaGameDetails> = guardedCall { username ->
        val response = api.gameInfoAndUserProgress(gameId = gameId, username = username)
        mapResponse(response) { dto ->
            val achievements = dto.achievements.values
                .sortedWith(compareBy<RaAchievementDto> { it.displayOrder }.thenBy { it.id })
                .map { ach ->
                    val unlockedHardcore = !ach.dateEarnedHardcore.isNullOrBlank()
                    val unlocked = unlockedHardcore || !ach.dateEarned.isNullOrBlank()
                    RaAchievement(
                        id = ach.id,
                        title = ach.title.trim(),
                        description = ach.description.trim(),
                        points = ach.points,
                        badgeName = ach.badgeName?.takeIf { it.isNotBlank() },
                        displayOrder = ach.displayOrder,
                        unlocked = unlocked,
                        unlockedHardcore = unlockedHardcore,
                    )
                }
            RaGameDetails(
                id = if (dto.id > 0) dto.id else gameId,
                title = dto.title.trim(),
                consoleId = dto.consoleId,
                consoleName = dto.consoleName.trim(),
                imageIcon = dto.imageIcon,
                developer = dto.developer?.trim()?.takeIf { it.isNotEmpty() },
                publisher = dto.publisher?.trim()?.takeIf { it.isNotEmpty() },
                genre = dto.genre?.trim()?.takeIf { it.isNotEmpty() },
                released = dto.released?.trim()?.takeIf { it.isNotEmpty() },
                numAchievements = dto.numAchievements.takeIf { it > 0 } ?: achievements.size,
                numAwardedToUser = dto.numAwardedToUser,
                numAwardedToUserHardcore = dto.numAwardedToUserHardcore,
                achievements = achievements,
            )
        }
    }

    override suspend fun getAchievementComments(
        achievementId: Int,
        offset: Int,
        count: Int,
    ): RetroAchievementsResult<RaCommentsPage> = guardedCall {
        val boundedCount = count.coerceIn(1, MAX_COMMENTS_PAGE_SIZE)
        val response = api.achievementComments(
            achievementId = achievementId,
            offset = offset.coerceAtLeast(0),
            count = boundedCount,
        )
        mapResponse(response) { dto ->
            val comments = dto.results.map { item ->
                RaComment(
                    user = item.user.trim().ifEmpty { "Unknown" },
                    submitted = item.submitted.trim(),
                    text = item.commentText.trim(),
                )
            }
            RaCommentsPage(comments = comments, total = dto.total.coerceAtLeast(comments.size))
        }
    }

    private suspend fun <T> guardedCall(
        block: suspend (username: String) -> RetroAchievementsResult<T>,
    ): RetroAchievementsResult<T> = withContext(io) {
        val username = credentials.username()
        val apiKey = credentials.apiKey()
        if (username.isNullOrBlank() || apiKey.isNullOrBlank()) {
            return@withContext RetroAchievementsResult.Failure(RetroAchievementsError.NotSignedIn)
        }
        try {
            block(username)
        } catch (t: IOException) {
            RetroAchievementsResult.Failure(RetroAchievementsErrorClassifier.fromThrowable(t))
        } catch (t: SerializationException) {
            RetroAchievementsResult.Failure(RetroAchievementsErrorClassifier.fromThrowable(t))
        }
    }

    private fun <D, T> mapResponse(
        response: Response<D>,
        transform: (D) -> T,
    ): RetroAchievementsResult<T> {
        if (!response.isSuccessful) {
            return RetroAchievementsResult.Failure(RetroAchievementsErrorClassifier.fromResponse(response))
        }
        val body = response.body()
            ?: return RetroAchievementsResult.Failure(RetroAchievementsError.Unexpected(response.code()))
        return RetroAchievementsResult.Success(transform(body))
    }

    private companion object {
        const val MAX_COMMENTS_PAGE_SIZE = 500
    }
}
