package com.example.davidsmonopoly.model

import androidx.compose.ui.graphics.Color
import com.example.davidsmonopoly.storage.SaveSlotSummary

enum class PawnType(
    val displayName: String,
    val tagline: String,
    val color: Color,
    val accentColor: Color,
) {
    STARFIGHTER(
        displayName = "Starfighter",
        tagline = "Delta-wing interceptor",
        color = Color(0xFFF43F5E),
        accentColor = Color(0xFFFFA3B1),
    ),
    HOVER_DRONE(
        displayName = "Hover Drone",
        tagline = "Orbital recon unit",
        color = Color(0xFF06B6D4),
        accentColor = Color(0xFF67E8F9),
    ),
    QUANTUM_CORE(
        displayName = "Quantum Core",
        tagline = "Resonance crystal",
        color = Color(0xFF10B981),
        accentColor = Color(0xFF6EE7B7),
    ),
    MECH_WALKER(
        displayName = "Mech Walker",
        tagline = "Heavy planetary scout",
        color = Color(0xFFF59E0B),
        accentColor = Color(0xFFFDE68A),
    ),
    LUNAR_ROVER(
        displayName = "Lunar Rover",
        tagline = "Six-wheel explorer",
        color = Color(0xFF8B5CF6),
        accentColor = Color(0xFFC4B5FD),
    ),
    WARP_COMET(
        displayName = "Warp Comet",
        tagline = "Hyperlight cruiser",
        color = Color(0xFFEC4899),
        accentColor = Color(0xFFF9A8D4),
    ),
}

enum class EventDeckType(val displayName: String) {
    SIGNAL("Starlight Signal"),
    ANOMALY("Quantum Anomaly"),
}

sealed interface BoardTile {
    val index: Int
    val name: String
    val shortName: String
    val subtitle: String

    data class StartTile(
        override val index: Int,
        override val name: String,
        override val shortName: String,
        val passReward: Int = 200,
    ) : BoardTile {
        override val subtitle: String = "+₵$passReward"
    }

    /**
     * Individual property with NO color-set grouping.
     * Each property can be upgraded independently from level 0 to [MAX_UPGRADE_LEVEL].
     */
    data class PropertyTile(
        override val index: Int,
        override val name: String,
        override val shortName: String,
        val sectorCode: String,
        val purchasePrice: Int,
        val upgradeCost: Int,
        val rentByLevel: List<Int>,
    ) : BoardTile {
        init {
            require(rentByLevel.size == MAX_UPGRADE_LEVEL + 1) {
                "Property $name must define rents for levels 0..$MAX_UPGRADE_LEVEL"
            }
        }

        override val subtitle: String = "₵$purchasePrice"

        fun rentForLevel(level: Int): Int =
            rentByLevel[level.coerceIn(0, MAX_UPGRADE_LEVEL)]

        companion object {
            const val MAX_UPGRADE_LEVEL = 5

            fun levelTitle(level: Int): String = when (level.coerceIn(0, MAX_UPGRADE_LEVEL)) {
                0 -> "Outpost"
                1 -> "Relay"
                2 -> "Habitat"
                3 -> "Reactor"
                4 -> "Megastructure"
                else -> "Star Citadel"
            }
        }
    }

    /**
     * Safe Areas replace classic Railroads (5, 15, 25, 35) and Utilities (12, 28).
     * Landing here never charges rent or penalties.
     */
    data class SafeAreaTile(
        override val index: Int,
        override val name: String,
        override val shortName: String,
        val description: String,
    ) : BoardTile {
        override val subtitle: String = "SAFE AREA"
    }

    data class EventTile(
        override val index: Int,
        override val name: String,
        override val shortName: String,
        val deckType: EventDeckType,
    ) : BoardTile {
        override val subtitle: String = when (deckType) {
            EventDeckType.SIGNAL -> "SIGNAL"
            EventDeckType.ANOMALY -> "ANOMALY"
        }
    }

    data class TaxTile(
        override val index: Int,
        override val name: String,
        override val shortName: String,
        val amount: Int,
    ) : BoardTile {
        override val subtitle: String = "PAY ₵$amount"
    }

    data class StasisBayTile(
        override val index: Int,
        override val name: String,
        override val shortName: String,
        val bailAmount: Int = 50,
    ) : BoardTile {
        override val subtitle: String = "STASIS"
    }

    data class FreeDriftTile(
        override val index: Int,
        override val name: String,
        override val shortName: String,
    ) : BoardTile {
        override val subtitle: String = "SAFE ZONE"
    }

    data class GoToStasisTile(
        override val index: Int,
        override val name: String,
        override val shortName: String,
    ) : BoardTile {
        override val subtitle: String = "LOCKDOWN"
    }
}

data class PropertyOwnership(
    val tileIndex: Int,
    val ownerId: Int,
    val upgradeLevel: Int = 0,
)

data class Player(
    val id: Int,
    val name: String,
    val pawn: PawnType,
    val isAi: Boolean,
    val cash: Int = STARTING_CASH,
    val position: Int = 0,
    val inStasis: Boolean = false,
    val stasisTurns: Int = 0,
    val stasisPassCount: Int = 0,
    val isBankrupt: Boolean = false,
) {
    companion object {
        const val STARTING_CASH = 1500
    }
}

data class PlayerSetupConfig(
    val name: String,
    val pawn: PawnType,
    val isAi: Boolean,
)

sealed interface EventEffect {
    data class GainCredits(val amount: Int) : EventEffect
    data class PayCredits(val amount: Int) : EventEffect
    data class MoveToTile(val targetTile: Int, val collectStartBonus: Boolean = true) : EventEffect
    data object MoveToNearestSafeArea : EventEffect
    data class MoveRelative(val delta: Int) : EventEffect
    data object GainStasisPass : EventEffect
    data class RepairPerUpgrade(val costPerLevel: Int) : EventEffect
    data class CollectFromEachPlayer(val amount: Int) : EventEffect
    data object SendToStasis : EventEffect
}

data class EventCard(
    val id: String,
    val deckType: EventDeckType,
    val title: String,
    val description: String,
    val effect: EventEffect,
)

enum class TurnPhase {
    AWAITING_ROLL,
    MOVING,
    OFFER_PURCHASE,
    SHOWING_EVENT_CARD,
    TURN_COMPLETE,
    GAME_OVER,
}

data class GameLogEntry(
    val id: Long,
    val message: String,
    val accentColor: Color? = null,
)

data class GameUiState(
    val isGameStarted: Boolean = false,
    val turnNumber: Int = 1,
    val tiles: List<BoardTile> = emptyList(),
    val players: List<Player> = emptyList(),
    val currentPlayerIndex: Int = 0,
    val ownerships: Map<Int, PropertyOwnership> = emptyMap(),
    val lastDice: Pair<Int, Int> = 1 to 1,
    val hasRolledThisTurn: Boolean = false,
    val turnPhase: TurnPhase = TurnPhase.AWAITING_ROLL,
    val isMoving: Boolean = false,
    val activeEventCard: EventCard? = null,
    val offeredPropertyTileIndex: Int? = null,
    val selectedInspectTileIndex: Int? = null,
    val statusBanner: String = "Roll the quantum dice to begin!",
    val floatingNotice: String? = null,
    val logs: List<GameLogEntry> = emptyList(),
    val winnerId: Int? = null,
    val cameraFocusRequestId: Long = 0L,
    val cameraFocusTileIndex: Int? = null,
    val activeSaveSlotId: Int? = null,
    val saveSlots: Map<Int, SaveSlotSummary> = emptyMap(),
) {
    val currentPlayer: Player?
        get() = players.getOrNull(currentPlayerIndex)

    val winner: Player?
        get() = winnerId?.let { id -> players.firstOrNull { it.id == id } }

    fun ownershipOf(tileIndex: Int): PropertyOwnership? = ownerships[tileIndex]

    fun propertiesOwnedBy(playerId: Int): List<Pair<BoardTile.PropertyTile, PropertyOwnership>> =
        tiles.filterIsInstance<BoardTile.PropertyTile>()
            .mapNotNull { tile ->
                val ownership = ownerships[tile.index]
                if (ownership?.ownerId == playerId) tile to ownership else null
            }
}
