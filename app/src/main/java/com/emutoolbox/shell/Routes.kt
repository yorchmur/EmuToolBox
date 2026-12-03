package com.emutoolbox.shell

import kotlinx.serialization.Serializable

@Serializable
data object Apps

@Serializable
data object Settings

@Serializable
data object About

/** The open-source licences list, pushed on top of About. */
@Serializable
data object Licenses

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
