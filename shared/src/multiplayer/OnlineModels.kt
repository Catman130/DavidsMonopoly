package com.example.davidsmonopoly.multiplayer

import com.example.davidsmonopoly.model.AiPersonality
import com.example.davidsmonopoly.model.PawnType
import kotlin.random.Random

object LobbyCodeGenerator {
    // Excludes ambiguous glyphs: 0/O, 1/I
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val CODE_LENGTH = 6

    fun generate(random: Random = Random.Default): String = buildString(CODE_LENGTH) {
        repeat(CODE_LENGTH) {
            append(ALPHABET[random.nextInt(ALPHABET.length)])
        }
    }

    fun normalize(raw: String): String = raw
        .uppercase()
        .filter { it in ALPHABET }
        .take(CODE_LENGTH)

    fun formatDisplay(code: String): String {
        val clean = normalize(code)
        return if (clean.length == CODE_LENGTH) {
            "${clean.substring(0, 3)}-${clean.substring(3, 6)}"
        } else {
            clean
        }
    }
}

enum class LobbyStatus {
    WAITING,
    IN_GAME,
}

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    ERROR,
}

data class LobbyMember(
    val clientId: String,
    val displayName: String,
    val pawn: PawnType,
    val isReady: Boolean = false,
    val isConnected: Boolean = true,
    val seatPlayerId: Int? = null,
)

data class LobbyAiBot(
    val botId: String,
    val name: String,
    val pawn: PawnType,
    val personality: AiPersonality = AiPersonality.BALANCED,
)

data class LobbyState(
    val code: String,
    val hostClientId: String,
    val members: List<LobbyMember>,
    val aiBots: List<LobbyAiBot> = emptyList(),
    val maxPlayers: Int = 4,
    val status: LobbyStatus = LobbyStatus.WAITING,
) {
    val totalSeats: Int
        get() = members.size + aiBots.size

    val usedPawns: Set<PawnType>
        get() = (members.map { it.pawn } + aiBots.map { it.pawn }).toSet()

    val canAddSeat: Boolean
        get() = status == LobbyStatus.WAITING && totalSeats < maxPlayers

    val canStart: Boolean
        get() = status == LobbyStatus.WAITING &&
            totalSeats in 2..maxPlayers &&
            members.isNotEmpty() &&
            members.all { it.isReady && it.isConnected }

    fun memberById(clientId: String): LobbyMember? = members.firstOrNull { it.clientId == clientId }
}

data class OnlineSessionState(
    val serverUrl: String,
    val roomCode: String = "",
    val clientId: String = "",
    val localPlayerId: Int? = null,
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val lobby: LobbyState? = null,
    val connectedPlayerIds: Set<Int> = emptySet(),
    val errorMessage: String? = null,
) {
    val isHost: Boolean
        get() = lobby != null && lobby.hostClientId == clientId && clientId.isNotEmpty()

    val localMember: LobbyMember?
        get() = lobby?.memberById(clientId)
}
