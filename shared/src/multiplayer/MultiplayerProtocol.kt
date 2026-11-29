package com.example.davidsmonopoly.multiplayer

import com.example.davidsmonopoly.game.BlackjackSession
import com.example.davidsmonopoly.model.AiPersonality
import com.example.davidsmonopoly.model.GameLogEntry
import com.example.davidsmonopoly.model.PawnType
import com.example.davidsmonopoly.model.Player
import com.example.davidsmonopoly.model.PropertyOwnership
import com.example.davidsmonopoly.model.TurnPhase
import com.example.davidsmonopoly.model.TurnSummary

sealed interface OnlineGameAction {
    data object RollDice : OnlineGameAction
    data object PayStasisBail : OnlineGameAction
    data object UseStasisPass : OnlineGameAction
    data object BuyProperty : OnlineGameAction
    data object DeclineProperty : OnlineGameAction
    data object ConfirmEventCard : OnlineGameAction
    data class UpgradeProperty(val tileIndex: Int) : OnlineGameAction
    data class DowngradeProperty(val tileIndex: Int) : OnlineGameAction
    data object EndTurn : OnlineGameAction
    data object OpenBlackjack : OnlineGameAction
    data class StartBlackjackHand(val betAmount: Int) : OnlineGameAction
    data object BlackjackHit : OnlineGameAction
    data object BlackjackStand : OnlineGameAction
    data object BlackjackDoubleDown : OnlineGameAction
    data object BlackjackSplit : OnlineGameAction
    data object CloseBlackjack : OnlineGameAction
}

sealed interface ClientMessage {
    data class CreateLobby(val displayName: String) : ClientMessage
    data class JoinLobby(val roomCode: String, val displayName: String) : ClientMessage
    data class Reconnect(val roomCode: String, val clientId: String) : ClientMessage
    data class UpdateProfile(val displayName: String, val pawn: PawnType) : ClientMessage
    data class SetReady(val isReady: Boolean) : ClientMessage
    data class AddAiBot(
        val name: String,
        val pawn: PawnType,
        val personality: AiPersonality,
    ) : ClientMessage
    data class UpdateAiBot(
        val botId: String,
        val name: String,
        val pawn: PawnType,
        val personality: AiPersonality,
    ) : ClientMessage
    data class RemoveAiBot(val botId: String) : ClientMessage
    data object StartMatch : ClientMessage
    data object LeaveLobby : ClientMessage
    data class GameAction(val action: OnlineGameAction) : ClientMessage
}

data class OnlineGameSyncPayload(
    val turnNumber: Int,
    val currentPlayerIndex: Int,
    val players: List<Player>,
    val ownerships: Map<Int, PropertyOwnership>,
    val lastDice: Pair<Int, Int>,
    val hasRolledThisTurn: Boolean,
    val hasPlayedBlackjackThisTurn: Boolean,
    val turnPhase: TurnPhase,
    val isMoving: Boolean,
    val offeredPropertyTileIndex: Int?,
    val activeEventCardId: String?,
    val statusBanner: String,
    val floatingNotice: String?,
    val logs: List<GameLogEntry>,
    val winnerId: Int?,
    val connectedPlayerIds: Set<Int>,
    val activeBlackjackSession: BlackjackSession?,
    val completedTurnSummarySeq: Long,
    val completedTurnSummary: TurnSummary?,
)

sealed interface ServerMessage {
    data class SessionAssigned(val clientId: String, val roomCode: String) : ServerMessage
    data class LobbyUpdated(val lobby: LobbyState) : ServerMessage
    data class GameSync(val payload: OnlineGameSyncPayload) : ServerMessage
    data class ErrorNotice(val message: String) : ServerMessage
    data class LobbyClosed(val reason: String) : ServerMessage
}
