package com.emutoolbox.shell

import kotlinx.serialization.Serializable

@Serializable
data object Apps

@Serializable
data object RetroAchievements

@Serializable
data object Settings

/** Account credentials (GitHub and RetroAchievements), pushed on top of Settings. */
@Serializable
data object SettingsCredentials

/** Watched repository sources and import/export, pushed on top of Settings. */
@Serializable
data object SettingsSources

@Serializable
data object About

/** The open-source licences list, pushed on top of About. */
@Serializable
data object Licenses

/** RetroAchievements game details and achievement list, pushed on top of RetroAchievements. */
@Serializable
data class RetroAchievementsGame(val gameId: Int) {
    companion object {
        const val GAME_ID = "gameId"
    }
}

/** Full-screen RetroAchievements achievement tracking view with scrollable comments. */
@Serializable
data class RetroAchievementsTrack(
    val achievementId: Int,
    val gameId: Int,
    val title: String,
    val description: String,
    val badgeName: String? = null,
) {
    companion object {
        const val ACHIEVEMENT_ID = "achievementId"
        const val GAME_ID = "gameId"
        const val TITLE = "title"
        const val DESCRIPTION = "description"
        const val BADGE_NAME = "badgeName"
    }
}

/** The source form: adds a source when [sourceId] is null, otherwise edits that source. */
@Serializable
data class AddSource(val sourceId: Long? = null) {
    companion object {
        /** Argument key, as read from `SavedStateHandle` by the form's ViewModel. */
        const val SOURCE_ID = "sourceId"
    }
}

@Serializable
data class Details(val sourceId: Long) {
    companion object {
        /** Argument key, as read from `SavedStateHandle` by the Details ViewModel. */
        const val SOURCE_ID = "sourceId"
    }
}
