package com.example.davidsmonopoly.multiplayer

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

interface MultiplayerTransport {
    val incoming: SharedFlow<ServerMessage>
    val connectionStatus: StateFlow<ConnectionStatus>
    val lastError: StateFlow<String?>

    suspend fun connect(serverUrl: String): Boolean
    suspend fun send(message: ClientMessage): Boolean
    suspend fun disconnect()
}
