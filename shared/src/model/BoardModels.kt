package com.example.davidsmonopoly.model

import androidx.compose.ui.graphics.Color
import com.example.davidsmonopoly.game.BlackjackSession
import com.example.davidsmonopoly.multiplayer.OnlineSessionState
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

enum class AiPersonality(
    val displayName: String,
    val shortLabel: String,
    val tagline: String,
    val accentColor: Color,
) {
    BALANCED(
        displayName = "Tactician",
        shortLabel = "Tactician",
        tagline = "Balanced buys & ROI upgrades",
        accentColor = Color(0xFF38BDF8),
    ),
    AGGRESSIVE(
        displayName = "Expansionist",
        shortLabel = "Expansionist",
        tagline = "Buys rapidly, low cash reserve",
        accentColor = Color(0xFFFB7185),
    ),
    CONSERVATIVE(
        displayName = "Hoarder",
        shortLabel = "Hoarder",
        tagline = "High cash reserves, cautious buys",
        accentColor = Color(0xFF34D399),
    ),
    UPGRADER(
        displayName = "Architect",
        shortLabel = "Architect",
        tagline = "Focuses on rushing Star Citadels",
        accentColor = Color(0xFFFBBF24),
    ),
}

enum class PropertyIconType(val defaultTint: Color) {
    SALVAGE_BELT(Color(0xFF94A3B8)),
    MOON_OUTPOST(Color(0xFF60A5FA)),
    REFINERY(Color(0xFFF97316)),
    ION_FOUNDRY(Color(0xFF38BDF8)),
    SOLAR_ARRAY(Color(0xFFFACC15)),
    CRATER_DOME(Color(0xFF2DD4BF)),
    HELIOS_SPIRE(Color(0xFFFBBF24)),
    CRYO_LAB(Color(0xFF67E8F9)),
    PLASMA_CONDUIT(Color(0xFFC084FC)),
    BIODOME(Color(0xFF34D399)),
    PHOTON_MARKET(Color(0xFFF472B6)),
    COMET_RIDGE(Color(0xFF38BDF8)),
    GRAVITY_WELL(Color(0xFF818CF8)),
    ORBITAL_RING(Color(0xFF22D3EE)),
    SHIPYARD(Color(0xFFFB923C)),
    PULSAR(Color(0xFFE879F9)),
    CITADEL(Color(0xFF94A3B8)),
    QUANTUM_VAULT(Color(0xFF2DD4BF)),
    CHRONO_NEXUS(Color(0xFFA78BFA)),
    ASTRAL_PAVILION(Color(0xFF60A5FA)),
    SINGULARITY(Color(0xFFFB7185)),
    CELESTIAL_PRIME(Color(0xFFFBBF24)),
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
        val iconType: PropertyIconType = PropertyIconType.MOON_OUTPOST,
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
    val aiPersonality: AiPersonality = AiPersonality.BALANCED,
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
    val aiPersonality: AiPersonality = AiPersonality.BALANCED,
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

data class BoughtPropertySummary(
    val tileIndex: Int,
    val tileName: String,
    val sectorCode: String,
    val price: Int,
)

data class UpgradedPropertySummary(
    val tileIndex: Int,
    val tileName: String,
    val sectorCode: String,
    val fromLevel: Int,
    val toLevel: Int,
    val newRent: Int,
)

data class DrawnCardSummary(
    val deckName: String,
    val title: String,
    val description: String,
)

data class RentPaidSummary(
    val tileIndex: Int,
    val tileName: String,
    val sectorCode: String,
    val upgradeLevel: Int,
    val ownerName: String,
    val ownerPawn: PawnType,
    val amountPaid: Int,
    val causedBankruptcy: Boolean = false,
)

data class BlackjackTurnSummary(
    val summaryText: String,
    val totalWagered: Int,
    val totalPayout: Int,
    val handsPlayed: Int,
) {
    val netProfit: Int
        get() = totalPayout - totalWagered
}

data class TurnSummary(
    val turnNumber: Int,
    val playerId: Int,
    val playerName: String,
    val playerPawn: PawnType,
    val rentPaid: List<RentPaidSummary> = emptyList(),
    val propertiesBought: List<BoughtPropertySummary> = emptyList(),
    val chanceCards: List<DrawnCardSummary> = emptyList(),
    val propertiesUpgraded: List<UpgradedPropertySummary> = emptyList(),
    val blackjackResult: BlackjackTurnSummary? = null,
) {
    val hasNotableActions: Boolean
        get() = rentPaid.isNotEmpty() ||
            propertiesBought.isNotEmpty() ||
            chanceCards.isNotEmpty() ||
            propertiesUpgraded.isNotEmpty() ||
            blackjackResult != null
}

data class OpponentRentRisk(
    val tileIndex: Int,
    val tileName: String,
    val sectorCode: String,
    val upgradeLevel: Int,
    val ownerId: Int,
    val ownerName: String,
    val ownerPawn: PawnType,
    val rentAmount: Int,
    val creditsLeftAfterPurchase: Int,
)

data class PlayerStanding(
    val rank: Int,
    val player: Player,
    val propertyCount: Int,
    val cash: Int,
    val netWorth: Int,
    val isCurrentTurn: Boolean,
    val isMoneyBelowLowestOpponentRent: Boolean,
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
    val currentTurnSummary: TurnSummary? = null,
    val pendingTurnSummary: TurnSummary? = null,
    val forceNextHumanRollToBuyableProperty: Boolean = false,
    val hasPlayedBlackjackThisTurn: Boolean = false,
    val activeBlackjackSession: BlackjackSession? = null,
    val isOnlineLobbyOpen: Boolean = false,
    val onlineSession: OnlineSessionState? = null,
) {
    val currentPlayer: Player?
        get() = players.getOrNull(currentPlayerIndex)

    val winner: Player?
        get() = winnerId?.let { id -> players.firstOrNull { it.id == id } }

    val isOnlineGame: Boolean
        get() = onlineSession != null

    val localOnlinePlayer: Player?
        get() = onlineSession?.localPlayerId?.let { id -> players.firstOrNull { it.id == id } }

    val isLocalPlayersTurn: Boolean
        get() {
            val current = currentPlayer ?: return false
            if (current.isAi) return false
            val online = onlineSession ?: return true
            return online.localPlayerId != null && current.id == online.localPlayerId
        }

    fun ownershipOf(tileIndex: Int): PropertyOwnership? = ownerships[tileIndex]

    fun propertiesOwnedBy(playerId: Int): List<Pair<BoardTile.PropertyTile, PropertyOwnership>> =
        tiles.filterIsInstance<BoardTile.PropertyTile>()
            .mapNotNull { tile ->
                val ownership = ownerships[tile.index]
                if (ownership?.ownerId == playerId) tile to ownership else null
            }

    fun lowestOpponentRent(playerId: Int): Int? =
        tiles.filterIsInstance<BoardTile.PropertyTile>()
            .mapNotNull { prop ->
                val ownership = ownerships[prop.index] ?: return@mapNotNull null
                if (ownership.ownerId == playerId) return@mapNotNull null
                val hasActiveOwner = players.any { it.id == ownership.ownerId && !it.isBankrupt }
                if (!hasActiveOwner) return@mapNotNull null
                prop.rentForLevel(ownership.upgradeLevel)
            }
            .minOrNull()

    fun isMoneyBelowLowestOpponentRent(playerId: Int): Boolean {
        val player = players.firstOrNull { it.id == playerId } ?: return false
        if (player.isBankrupt) return false
        val lowestRent = lowestOpponentRent(playerId) ?: return false
        return player.cash < lowestRent
    }

    fun playerNetWorth(playerId: Int): Int {
        val player = players.firstOrNull { it.id == playerId } ?: return 0
        if (player.isBankrupt) return 0
        val assetValue = propertiesOwnedBy(playerId).sumOf { (tile, ownership) ->
            tile.purchasePrice + (ownership.upgradeLevel * tile.upgradeCost)
        }
        return player.cash + assetValue
    }

    fun rankedPlayerStandings(): List<PlayerStanding> {
        val activePlayerId = currentPlayer?.id
        val unsorted = players.map { player ->
            val owned = propertiesOwnedBy(player.id)
            val assetValue = if (player.isBankrupt) {
                0
            } else {
                owned.sumOf { (tile, ownership) ->
                    tile.purchasePrice + (ownership.upgradeLevel * tile.upgradeCost)
                }
            }
            val netWorth = if (player.isBankrupt) 0 else player.cash + assetValue
            PlayerStanding(
                rank = 0,
                player = player,
                propertyCount = owned.size,
                cash = player.cash,
                netWorth = netWorth,
                isCurrentTurn = player.id == activePlayerId,
                isMoneyBelowLowestOpponentRent = isMoneyBelowLowestOpponentRent(player.id),
            )
        }
        return unsorted
            .sortedWith(
                compareBy<PlayerStanding> { it.player.isBankrupt }
                    .thenByDescending { it.netWorth }
                    .thenByDescending { it.cash }
                    .thenByDescending { it.propertyCount }
                    .thenBy { it.player.id },
            )
            .mapIndexed { index, standing -> standing.copy(rank = index + 1) }
    }

    fun opponentRentRisksAfterPurchase(buyerId: Int, purchasePrice: Int): List<OpponentRentRisk> {
        val buyer = players.firstOrNull { it.id == buyerId } ?: return emptyList()
        val creditsAfterPurchase = buyer.cash - purchasePrice
        return tiles.filterIsInstance<BoardTile.PropertyTile>()
            .mapNotNull { prop ->
                val ownership = ownerships[prop.index] ?: return@mapNotNull null
                if (ownership.ownerId == buyerId) return@mapNotNull null
                val owner = players.firstOrNull { it.id == ownership.ownerId && !it.isBankrupt } ?: return@mapNotNull null
                val rent = prop.rentForLevel(ownership.upgradeLevel)
                OpponentRentRisk(
                    tileIndex = prop.index,
                    tileName = prop.name,
                    sectorCode = prop.sectorCode,
                    upgradeLevel = ownership.upgradeLevel,
                    ownerId = owner.id,
                    ownerName = owner.name,
                    ownerPawn = owner.pawn,
                    rentAmount = rent,
                    creditsLeftAfterPurchase = creditsAfterPurchase - rent,
                )
            }
            .sortedWith(compareByDescending<OpponentRentRisk> { it.rentAmount }.thenBy { it.tileIndex })
    }
}
