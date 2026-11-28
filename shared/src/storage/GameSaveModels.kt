package com.example.davidsmonopoly.storage

import com.example.davidsmonopoly.model.PawnType
import com.example.davidsmonopoly.model.Player
import com.example.davidsmonopoly.model.PropertyOwnership
import com.example.davidsmonopoly.model.TurnPhase

const val SAVE_SLOT_COUNT = 3

data class SavedGameSnapshot(
    val version: Int = CURRENT_VERSION,
    val slotId: Int,
    val slotLabel: String = defaultSlotLabel(slotId),
    val turnNumber: Int,
    val players: List<Player>,
    val currentPlayerIndex: Int,
    val ownerships: Map<Int, PropertyOwnership>,
    val lastDice: Pair<Int, Int>,
    val hasRolledThisTurn: Boolean,
    val hasPlayedBlackjackThisTurn: Boolean = false,
    val turnPhase: TurnPhase,
    val offeredPropertyTileIndex: Int?,
    val activeEventCardId: String?,
    val statusBanner: String,
    val signalDeckIds: List<String>,
    val anomalyDeckIds: List<String>,
    val logs: List<String>,
    val winnerId: Int?,
) {
    fun toSummary(): SaveSlotSummary {
        val active = players.getOrNull(currentPlayerIndex) ?: players.first()
        return SaveSlotSummary(
            slotId = slotId,
            slotLabel = slotLabel,
            turnNumber = turnNumber,
            activePlayerName = active.name,
            activePlayerPawn = active.pawn,
            playerCount = players.size,
            ownedSectorsCount = ownerships.size,
            playersPreview = players.map { it.name to it.cash },
            isGameOver = winnerId != null || turnPhase == TurnPhase.GAME_OVER,
        )
    }

    companion object {
        const val CURRENT_VERSION = 1

        fun defaultSlotLabel(slotId: Int): String = "Slot $slotId"
    }
}

data class SaveSlotSummary(
    val slotId: Int,
    val slotLabel: String,
    val turnNumber: Int,
    val activePlayerName: String,
    val activePlayerPawn: PawnType,
    val playerCount: Int,
    val ownedSectorsCount: Int,
    val playersPreview: List<Pair<String, Int>>,
    val isGameOver: Boolean,
)
