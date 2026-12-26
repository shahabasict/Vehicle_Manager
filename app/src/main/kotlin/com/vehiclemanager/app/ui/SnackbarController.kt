package com.vehiclemanager.app.ui

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject
import javax.inject.Singleton

/** App-wide snackbar messages, so a message survives navigating away from the screen that sent it. */
@Singleton
class SnackbarController @Inject constructor() {
    private val channel = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = channel.receiveAsFlow()
    fun show(message: String) { channel.trySend(message) }
}

const val OFFLINE_SAVED_MESSAGE = "Saved offline. It will sync when you're online."
