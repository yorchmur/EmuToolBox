package com.emutoolbox.shell

import kotlinx.serialization.Serializable

@Serializable
data object Apps

@Serializable
data object Settings

@Serializable
data object AddSource

@Serializable
data class Details(val sourceId: Long) {
    companion object {
        /** Argument key, as read from `SavedStateHandle` by the Details ViewModel. */
        const val SOURCE_ID = "sourceId"
    }
}
