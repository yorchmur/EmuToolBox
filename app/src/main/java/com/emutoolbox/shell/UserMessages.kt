package com.emutoolbox.shell

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject
import javax.inject.Singleton

sealed interface UserMessage {
    data class DownloadIncomplete(val appName: String) : UserMessage
}

/** App-wide one-shot messages, buffered until the shell shows them. */
@Singleton
class UserMessages @Inject constructor() {
    private val channel = Channel<UserMessage>(Channel.BUFFERED)
    val messages: Flow<UserMessage> = channel.receiveAsFlow()

    fun post(message: UserMessage) {
        channel.trySend(message)
    }
}
