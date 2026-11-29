package com.example.davidsmonopoly.game

import androidx.compose.ui.graphics.Color
import com.example.davidsmonopoly.data.BoardCatalog
import com.example.davidsmonopoly.model.AiPersonality
import com.example.davidsmonopoly.model.BlackjackTurnSummary
import com.example.davidsmonopoly.model.BoardTile
import com.example.davidsmonopoly.model.BoughtPropertySummary
import com.example.davidsmonopoly.model.DrawnCardSummary
import com.example.davidsmonopoly.model.EventCard
import com.example.davidsmonopoly.model.EventDeckType
import com.example.davidsmonopoly.model.EventEffect
import com.example.davidsmonopoly.model.GameLogEntry
import com.example.davidsmonopoly.model.GameUiState
import com.example.davidsmonopoly.model.Player
import com.example.davidsmonopoly.model.PlayerSetupConfig
import com.example.davidsmonopoly.model.PropertyOwnership
import com.example.davidsmonopoly.model.RentPaidSummary
import com.example.davidsmonopoly.model.TurnPhase
import com.example.davidsmonopoly.model.TurnSummary
import com.example.davidsmonopoly.model.UpgradedPropertySummary
import com.example.davidsmonopoly.storage.SavedGameSnapshot
import kotlin.random.Random

data class MovementFollowUp(
    val steps: Int,
    val direction: Int = 1,
    val awardStartBonus: Boolean = true,
    val instantTeleportToStasis: Boolean = false,
)

data class LandingOutcome(
    val state: GameUiState,
    val followUp: MovementFollowUp? = null,
)

class MonopolyGameEngine(
    private val random: Random = Random.Default,
) {
    private var signalDeck: MutableList<EventCard> = mutableListOf()
    private var anomalyDeck: MutableList<EventCard> = mutableListOf()
    private var nextLogId: Long = 1L

    fun createNewGame(configs: List<PlayerSetupConfig>): GameUiState {
        require(configs.size in 2..4) { "Game requires between 2 and 4 players." }
        signalDeck = BoardCatalog.createSignalDeck().shuffled(random).toMutableList()
        anomalyDeck = BoardCatalog.createAnomalyDeck().shuffled(random).toMutableList()

        val players = configs.mapIndexed { idx, config ->
            Player(
                id = idx,
                name = config.name.trim().ifEmpty { "Pilot ${idx + 1}" },
                pawn = config.pawn,
                isAi = config.isAi,
                aiPersonality = config.aiPersonality,
                cash = Player.STARTING_CASH,
                position = BoardCatalog.START_TILE_INDEX,
            )
        }
        val firstPlayer = players.first()
        val initialLog = GameLogEntry(
            id = nextLogId++,
            message = "Mission launched! ${firstPlayer.name} takes the first roll.",
            accentColor = firstPlayer.pawn.color,
        )

        return GameUiState(
            isGameStarted = true,
            tiles = BoardCatalog.createBoardTiles(),
            players = players,
            currentPlayerIndex = 0,
            ownerships = emptyMap(),
            turnPhase = TurnPhase.AWAITING_ROLL,
            statusBanner = "${firstPlayer.name}'s turn — Roll to launch!",
            logs = listOf(initialLog),
            cameraFocusRequestId = 1L,
            cameraFocusTileIndex = BoardCatalog.START_TILE_INDEX,
        )
    }

    fun rollDice(): Pair<Int, Int> {
        val d1 = random.nextInt(1, 7)
        val d2 = random.nextInt(1, 7)
        return d1 to d2
    }

    /**
     * Desktop test-scenario helper: finds a valid 2d6 roll (1..6 each) that lands [playerId]
     * on an unowned property tile (preferring one the player can afford; using doubles if in Stasis).
     */
    fun findDiceForBuyableProperty(state: GameUiState, playerId: Int): Pair<Int, Int>? {
        val player = state.players.firstOrNull { it.id == playerId } ?: return null
        val tileCount = state.tiles.size
        if (tileCount == 0) return null

        val candidateSteps = if (player.inStasis) {
            listOf(2, 4, 6, 8, 10, 12)
        } else {
            (2..12).toList()
        }

        val affordableStep = candidateSteps.firstOrNull { steps ->
            val targetIdx = (player.position + steps) % tileCount
            val tile = state.tiles.getOrNull(targetIdx) as? BoardTile.PropertyTile ?: return@firstOrNull false
            !state.ownerships.containsKey(tile.index) && player.cash >= tile.purchasePrice
        }
        val anyUnownedStep = affordableStep ?: candidateSteps.firstOrNull { steps ->
            val targetIdx = (player.position + steps) % tileCount
            val tile = state.tiles.getOrNull(targetIdx) as? BoardTile.PropertyTile ?: return@firstOrNull false
            !state.ownerships.containsKey(tile.index)
        } ?: return null

        return if (player.inStasis) {
            val half = anyUnownedStep / 2
            half to half
        } else {
            val d1 = anyUnownedStep / 2
            val d2 = anyUnownedStep - d1
            d1 to d2
        }
    }

    fun stepPlayerOneTile(
        state: GameUiState,
        playerId: Int,
        direction: Int = 1,
        awardStartBonus: Boolean = true,
    ): GameUiState {
        val player = state.players.firstOrNull { it.id == playerId } ?: return state
        val count = state.tiles.size
        val nextPos = ((player.position + direction) % count + count) % count
        val passedStart = awardStartBonus && direction > 0 && nextPos == BoardCatalog.START_TILE_INDEX
        val updatedPlayer = player.copy(
            position = nextPos,
            cash = if (passedStart) player.cash + BoardCatalog.PASS_START_REWARD else player.cash,
        )
        val updatedPlayers = state.players.map { if (it.id == playerId) updatedPlayer else it }
        var nextState = state.copy(players = updatedPlayers)
        if (passedStart) {
            nextState = appendLog(
                state = nextState,
                message = "${player.name} crossed Launchpad Alpha (+₵${BoardCatalog.PASS_START_REWARD}).",
                accentColor = Color(0xFF34D399),
            ).copy(
                floatingNotice = "+₵${BoardCatalog.PASS_START_REWARD} Launchpad Bonus!",
            )
        }
        return nextState
    }

    fun payStasisBail(state: GameUiState, playerId: Int): GameUiState {
        val player = state.players.firstOrNull { it.id == playerId } ?: return state
        if (!player.inStasis || player.cash < BoardCatalog.STASIS_BAIL_AMOUNT) return state
        val updated = player.copy(
            cash = player.cash - BoardCatalog.STASIS_BAIL_AMOUNT,
            inStasis = false,
            stasisTurns = 0,
        )
        return appendLog(
            state = state.copy(
                players = state.players.map { if (it.id == playerId) updated else it },
                statusBanner = "${player.name} paid ₵${BoardCatalog.STASIS_BAIL_AMOUNT} bail. Roll to move!",
                floatingNotice = "Released from Stasis Bay",
            ),
            message = "${player.name} paid ₵${BoardCatalog.STASIS_BAIL_AMOUNT} to exit Stasis Bay.",
            accentColor = player.pawn.color,
        )
    }

    fun useStasisPass(state: GameUiState, playerId: Int): GameUiState {
        val player = state.players.firstOrNull { it.id == playerId } ?: return state
        if (!player.inStasis || player.stasisPassCount <= 0) return state
        val updated = player.copy(
            stasisPassCount = player.stasisPassCount - 1,
            inStasis = false,
            stasisTurns = 0,
        )
        return appendLog(
            state = state.copy(
                players = state.players.map { if (it.id == playerId) updated else it },
                statusBanner = "${player.name} used an Override Pass. Roll to move!",
                floatingNotice = "Override Pass Activated",
            ),
            message = "${player.name} used an Override Clearance Key to leave Stasis Bay.",
            accentColor = player.pawn.color,
        )
    }

    fun sendPlayerToStasis(state: GameUiState, playerId: Int, reason: String): GameUiState {
        val player = state.players.firstOrNull { it.id == playerId } ?: return state
        val updated = player.copy(
            position = BoardCatalog.STASIS_BAY_INDEX,
            inStasis = true,
            stasisTurns = 0,
        )
        return appendLog(
            state = state.copy(
                players = state.players.map { if (it.id == playerId) updated else it },
                turnPhase = TurnPhase.TURN_COMPLETE,
                hasRolledThisTurn = true,
                statusBanner = "${player.name} detained in Stasis Bay!",
                floatingNotice = "Sent to Stasis Bay",
                cameraFocusRequestId = state.cameraFocusRequestId + 1,
                cameraFocusTileIndex = BoardCatalog.STASIS_BAY_INDEX,
            ),
            message = "${player.name} was sent to Stasis Bay ($reason).",
            accentColor = Color(0xFFFB7185),
        )
    }

    fun resolveLanding(
        state: GameUiState,
        playerId: Int,
    ): LandingOutcome {
        val player = state.players.firstOrNull { it.id == playerId } ?: return LandingOutcome(state)
        val tile = state.tiles.getOrNull(player.position) ?: return LandingOutcome(state)
        val finishPhase = TurnPhase.TURN_COMPLETE

        return when (tile) {
            is BoardTile.StartTile -> {
                val msg = "${player.name} landed on ${tile.name}."
                LandingOutcome(
                    appendLog(
                        state.copy(
                            turnPhase = finishPhase,
                            hasRolledThisTurn = true,
                            statusBanner = msg,
                        ),
                        msg,
                        Color(0xFF34D399),
                    ),
                )
            }

            is BoardTile.SafeAreaTile -> {
                val msg = "${player.name} docked at ${tile.name} (Safe Area — no charges)."
                LandingOutcome(
                    appendLog(
                        state.copy(
                            turnPhase = finishPhase,
                            hasRolledThisTurn = finishPhase == TurnPhase.TURN_COMPLETE,
                            statusBanner = "Safe Area: ${tile.name} — Rest easy!",
                            floatingNotice = "Safe Area — No Rent",
                        ),
                        msg,
                        Color(0xFF34D399),
                    ),
                )
            }

            is BoardTile.FreeDriftTile -> {
                val msg = "${player.name} is cruising safely in ${tile.name}."
                LandingOutcome(
                    appendLog(
                        state.copy(
                            turnPhase = finishPhase,
                            hasRolledThisTurn = finishPhase == TurnPhase.TURN_COMPLETE,
                            statusBanner = "${tile.name} — Safe rest zone.",
                            floatingNotice = "Free Drift Zone",
                        ),
                        msg,
                        Color(0xFF34D399),
                    ),
                )
            }

            is BoardTile.StasisBayTile -> {
                val msg = "${player.name} passed through ${tile.name} (just visiting)."
                LandingOutcome(
                    appendLog(
                        state.copy(
                            turnPhase = finishPhase,
                            hasRolledThisTurn = finishPhase == TurnPhase.TURN_COMPLETE,
                            statusBanner = "${player.name} is just visiting ${tile.name}.",
                        ),
                        msg,
                        player.pawn.color,
                    ),
                )
            }

            is BoardTile.GoToStasisTile -> {
                LandingOutcome(
                    sendPlayerToStasis(state, playerId, "triggered ${tile.name}"),
                )
            }

            is BoardTile.TaxTile -> {
                val paidState = chargePlayer(
                    state = state,
                    payerId = playerId,
                    amount = tile.amount,
                    creditorId = null,
                    reason = tile.name,
                )
                LandingOutcome(
                    finalizePhaseAfterPayment(paidState, playerId),
                )
            }

            is BoardTile.EventTile -> {
                val card = drawCard(tile.deckType)
                val cardSummary = DrawnCardSummary(
                    deckName = tile.deckType.displayName,
                    title = card.title,
                    description = card.description,
                )
                LandingOutcome(
                    appendLog(
                        recordTurnAction(
                            state.copy(
                                activeEventCard = card,
                                turnPhase = TurnPhase.SHOWING_EVENT_CARD,
                                statusBanner = "${player.name} drew a ${tile.deckType.displayName} card...",
                            ),
                            player,
                        ) { summary ->
                            summary.copy(chanceCards = summary.chanceCards + cardSummary)
                        },
                        "${player.name} drew ${tile.deckType.displayName}: ${card.title}.",
                        Color(0xFFA78BFA),
                    ),
                )
            }

            is BoardTile.PropertyTile -> {
                val ownership = state.ownershipOf(tile.index)
                when {
                    ownership == null -> {
                        if (player.cash >= tile.purchasePrice) {
                            LandingOutcome(
                                state.copy(
                                    offeredPropertyTileIndex = tile.index,
                                    turnPhase = TurnPhase.OFFER_PURCHASE,
                                    statusBanner = "${tile.name} is available for ₵${tile.purchasePrice}!",
                                ),
                            )
                        } else {
                            val msg = "${player.name} landed on ${tile.name} but needs ₵${tile.purchasePrice} to buy it."
                            LandingOutcome(
                                appendLog(
                                    state.copy(
                                        turnPhase = finishPhase,
                                        hasRolledThisTurn = finishPhase == TurnPhase.TURN_COMPLETE,
                                        statusBanner = msg,
                                    ),
                                    msg,
                                    player.pawn.color,
                                ),
                            )
                        }
                    }

                    ownership.ownerId == playerId -> {
                        val levelName = BoardTile.PropertyTile.levelTitle(ownership.upgradeLevel)
                        val msg = "${player.name} visited own sector ${tile.name} (Lv.${ownership.upgradeLevel} $levelName)."
                        LandingOutcome(
                            appendLog(
                                state.copy(
                                    turnPhase = finishPhase,
                                    hasRolledThisTurn = finishPhase == TurnPhase.TURN_COMPLETE,
                                    statusBanner = if (ownership.upgradeLevel < BoardTile.PropertyTile.MAX_UPGRADE_LEVEL) {
                                        "Home sector ${tile.name}! You can upgrade it individually."
                                    } else {
                                        "Home sector ${tile.name} is maxed at Star Citadel!"
                                    },
                                ),
                                msg,
                                player.pawn.color,
                            ),
                        )
                    }

                    else -> {
                        val owner = state.players.firstOrNull { it.id == ownership.ownerId }
                        val rent = tile.rentForLevel(ownership.upgradeLevel)
                        val ownerCashBefore = owner?.cash ?: 0
                        val paidState = chargePlayer(
                            state = state,
                            payerId = playerId,
                            amount = rent,
                            creditorId = owner?.id,
                            reason = "rent at ${tile.name} (Lv.${ownership.upgradeLevel})",
                        )
                        val recordedState = if (owner != null) {
                            val ownerCashAfter = paidState.players.firstOrNull { it.id == owner.id }?.cash ?: ownerCashBefore
                            val payerAfter = paidState.players.firstOrNull { it.id == playerId }
                            val actualPaid = (ownerCashAfter - ownerCashBefore).coerceAtLeast(0)
                            val rentEntry = RentPaidSummary(
                                tileIndex = tile.index,
                                tileName = tile.name,
                                sectorCode = tile.sectorCode,
                                upgradeLevel = ownership.upgradeLevel,
                                ownerName = owner.name,
                                ownerPawn = owner.pawn,
                                amountPaid = actualPaid,
                                causedBankruptcy = payerAfter?.isBankrupt == true,
                            )
                            recordTurnAction(paidState, player) { summary ->
                                summary.copy(rentPaid = summary.rentPaid + rentEntry)
                            }
                        } else {
                            paidState
                        }
                        LandingOutcome(
                            finalizePhaseAfterPayment(recordedState, playerId),
                        )
                    }
                }
            }
        }
    }

    fun buyOfferedProperty(state: GameUiState, playerId: Int): GameUiState {
        val tileIndex = state.offeredPropertyTileIndex ?: return state
        val tile = state.tiles.getOrNull(tileIndex) as? BoardTile.PropertyTile ?: return state
        val player = state.players.firstOrNull { it.id == playerId } ?: return state
        if (state.ownerships.containsKey(tileIndex) || player.cash < tile.purchasePrice) return state

        val updatedPlayer = player.copy(cash = player.cash - tile.purchasePrice)
        val updatedOwnerships = state.ownerships + (tileIndex to PropertyOwnership(tileIndex, playerId, 0))
        val boughtEntry = BoughtPropertySummary(
            tileIndex = tile.index,
            tileName = tile.name,
            sectorCode = tile.sectorCode,
            price = tile.purchasePrice,
        )
        val nextState = recordTurnAction(
            state.copy(
                players = state.players.map { if (it.id == playerId) updatedPlayer else it },
                ownerships = updatedOwnerships,
                offeredPropertyTileIndex = null,
                turnPhase = TurnPhase.TURN_COMPLETE,
                hasRolledThisTurn = true,
                statusBanner = "${player.name} claimed ${tile.name}! Ready to upgrade anytime.",
                floatingNotice = "Acquired ${tile.shortName}",
            ),
            player,
        ) { summary ->
            summary.copy(propertiesBought = summary.propertiesBought + boughtEntry)
        }
        return appendLog(
            state = nextState,
            message = "${player.name} purchased ${tile.name} for ₵${tile.purchasePrice}.",
            accentColor = player.pawn.color,
        )
    }

    fun declineOfferedProperty(state: GameUiState, playerId: Int): GameUiState {
        val tileIndex = state.offeredPropertyTileIndex ?: return state
        val tile = state.tiles.getOrNull(tileIndex) as? BoardTile.PropertyTile ?: return state
        val player = state.players.firstOrNull { it.id == playerId } ?: return state
        return appendLog(
            state = state.copy(
                offeredPropertyTileIndex = null,
                turnPhase = TurnPhase.TURN_COMPLETE,
                hasRolledThisTurn = true,
                statusBanner = "${player.name} passed on ${tile.name}.",
            ),
            message = "${player.name} passed on buying ${tile.name}.",
            accentColor = player.pawn.color,
        )
    }

    /**
     * Upgrades a single property individually without requiring any color set.
     */
    fun upgradeProperty(state: GameUiState, playerId: Int, tileIndex: Int): GameUiState {
        val tile = state.tiles.getOrNull(tileIndex) as? BoardTile.PropertyTile ?: return state
        val ownership = state.ownerships[tileIndex] ?: return state
        val player = state.players.firstOrNull { it.id == playerId } ?: return state
        if (ownership.ownerId != playerId) return state
        if (ownership.upgradeLevel >= BoardTile.PropertyTile.MAX_UPGRADE_LEVEL) return state
        if (player.cash < tile.upgradeCost) return state

        val newLevel = ownership.upgradeLevel + 1
        val updatedPlayer = player.copy(cash = player.cash - tile.upgradeCost)
        val updatedOwnerships = state.ownerships + (tileIndex to ownership.copy(upgradeLevel = newLevel))
        val levelTitle = BoardTile.PropertyTile.levelTitle(newLevel)
        val newRent = tile.rentForLevel(newLevel)

        val nextState = recordTurnAction(
            state.copy(
                players = state.players.map { if (it.id == playerId) updatedPlayer else it },
                ownerships = updatedOwnerships,
                floatingNotice = "${tile.shortName} -> Lv.$newLevel $levelTitle!",
                statusBanner = "${tile.name} upgraded to Lv.$newLevel ($levelTitle) — Rent ₵$newRent.",
            ),
            player,
        ) { summary ->
            val existingIdx = summary.propertiesUpgraded.indexOfFirst { it.tileIndex == tileIndex }
            val updatedList = if (existingIdx >= 0) {
                summary.propertiesUpgraded.mapIndexed { idx, item ->
                    if (idx == existingIdx) {
                        item.copy(toLevel = newLevel, newRent = newRent)
                    } else {
                        item
                    }
                }
            } else {
                summary.propertiesUpgraded + UpgradedPropertySummary(
                    tileIndex = tile.index,
                    tileName = tile.name,
                    sectorCode = tile.sectorCode,
                    fromLevel = ownership.upgradeLevel,
                    toLevel = newLevel,
                    newRent = newRent,
                )
            }
            summary.copy(propertiesUpgraded = updatedList)
        }

        return appendLog(
            state = nextState,
            message = "${player.name} upgraded ${tile.name} to Lv.$newLevel $levelTitle for ₵${tile.upgradeCost} (Rent: ₵$newRent).",
            accentColor = Color(0xFFFBBF24),
        )
    }

    fun downgradeProperty(state: GameUiState, playerId: Int, tileIndex: Int): GameUiState {
        val tile = state.tiles.getOrNull(tileIndex) as? BoardTile.PropertyTile ?: return state
        val ownership = state.ownerships[tileIndex] ?: return state
        val player = state.players.firstOrNull { it.id == playerId } ?: return state
        if (ownership.ownerId != playerId || ownership.upgradeLevel <= 0) return state

        val refund = tile.upgradeCost / 2
        val newLevel = ownership.upgradeLevel - 1
        val updatedPlayer = player.copy(cash = player.cash + refund)
        val updatedOwnerships = state.ownerships + (tileIndex to ownership.copy(upgradeLevel = newLevel))

        return appendLog(
            state = state.copy(
                players = state.players.map { if (it.id == playerId) updatedPlayer else it },
                ownerships = updatedOwnerships,
                floatingNotice = "Salvaged upgrade (+₵$refund)",
            ),
            message = "${player.name} downgraded ${tile.name} to Lv.$newLevel (+₵$refund).",
            accentColor = player.pawn.color,
        )
    }

    fun applyActiveEventCard(
        state: GameUiState,
        playerId: Int,
    ): LandingOutcome {
        val card = state.activeEventCard ?: return LandingOutcome(state)
        val player = state.players.firstOrNull { it.id == playerId } ?: return LandingOutcome(state)
        val cleared = state.copy(activeEventCard = null)

        return when (val effect = card.effect) {
            is EventEffect.GainCredits -> {
                val updated = player.copy(cash = player.cash + effect.amount)
                val nextState = cleared.copy(
                    players = cleared.players.map { if (it.id == playerId) updated else it },
                    floatingNotice = "+₵${effect.amount}",
                )
                LandingOutcome(
                    finalizePhaseAfterPayment(
                        appendLog(nextState, "${player.name} gained ₵${effect.amount} (${card.title}).", Color(0xFF34D399)),
                        playerId,
                    ),
                )
            }

            is EventEffect.PayCredits -> {
                val paid = chargePlayer(cleared, playerId, effect.amount, null, card.title)
                LandingOutcome(finalizePhaseAfterPayment(paid, playerId))
            }

            is EventEffect.GainStasisPass -> {
                val updated = player.copy(stasisPassCount = player.stasisPassCount + 1)
                val nextState = cleared.copy(
                    players = cleared.players.map { if (it.id == playerId) updated else it },
                    floatingNotice = "+1 Override Pass",
                )
                LandingOutcome(
                    finalizePhaseAfterPayment(
                        appendLog(nextState, "${player.name} received an Override Clearance Key.", Color(0xFF38BDF8)),
                        playerId,
                    ),
                )
            }

            is EventEffect.RepairPerUpgrade -> {
                val totalLevels = cleared.ownerships.values
                    .filter { it.ownerId == playerId }
                    .sumOf { it.upgradeLevel }
                val totalFee = totalLevels * effect.costPerLevel
                if (totalFee <= 0) {
                    val nextState = appendLog(
                        cleared,
                        "${player.name} had no upgrades to service (₵0 paid).",
                        Color(0xFF34D399),
                    )
                    LandingOutcome(finalizePhaseAfterPayment(nextState, playerId))
                } else {
                    val paid = chargePlayer(cleared, playerId, totalFee, null, "${card.title} ($totalLevels upgrades)")
                    LandingOutcome(finalizePhaseAfterPayment(paid, playerId))
                }
            }

            is EventEffect.CollectFromEachPlayer -> {
                var runningState = cleared
                val others = runningState.players.filter { it.id != playerId && !it.isBankrupt }
                for (other in others) {
                    runningState = chargePlayer(
                        state = runningState,
                        payerId = other.id,
                        amount = effect.amount,
                        creditorId = playerId,
                        reason = card.title,
                    )
                }
                LandingOutcome(finalizePhaseAfterPayment(runningState, playerId))
            }

            is EventEffect.MoveToTile -> {
                val count = cleared.tiles.size
                val forwardSteps = (effect.targetTile - player.position + count) % count
                val steps = if (forwardSteps == 0 && effect.targetTile == BoardCatalog.START_TILE_INDEX) count else forwardSteps
                LandingOutcome(
                    state = cleared.copy(turnPhase = TurnPhase.MOVING, isMoving = true),
                    followUp = MovementFollowUp(
                        steps = steps,
                        direction = 1,
                        awardStartBonus = effect.collectStartBonus,
                    ),
                )
            }

            is EventEffect.MoveToNearestSafeArea -> {
                val count = cleared.tiles.size
                val steps = (1..count).firstOrNull { offset ->
                    ((player.position + offset) % count) in BoardCatalog.SAFE_AREA_INDICES
                } ?: 0
                LandingOutcome(
                    state = cleared.copy(turnPhase = TurnPhase.MOVING, isMoving = true),
                    followUp = MovementFollowUp(
                        steps = steps,
                        direction = 1,
                        awardStartBonus = true,
                    ),
                )
            }

            is EventEffect.MoveRelative -> {
                val dir = if (effect.delta >= 0) 1 else -1
                val steps = if (effect.delta >= 0) effect.delta else -effect.delta
                LandingOutcome(
                    state = cleared.copy(turnPhase = TurnPhase.MOVING, isMoving = true),
                    followUp = MovementFollowUp(
                        steps = steps,
                        direction = dir,
                        awardStartBonus = dir > 0,
                    ),
                )
            }

            is EventEffect.SendToStasis -> {
                LandingOutcome(
                    sendPlayerToStasis(cleared, playerId, card.title),
                    followUp = MovementFollowUp(steps = 0, instantTeleportToStasis = true),
                )
            }
        }
    }

    fun advanceToNextPlayer(state: GameUiState): GameUiState {
        if (state.winnerId != null) return state
        val activePlayers = state.players.filter { !it.isBankrupt }
        if (activePlayers.size <= 1) {
            val winner = activePlayers.firstOrNull()
            return state.copy(
                winnerId = winner?.id,
                turnPhase = TurnPhase.GAME_OVER,
                statusBanner = winner?.let { "${it.name} dominates the Nebula Frontier!" } ?: "Game Over",
            )
        }

        val total = state.players.size
        var nextIndex = (state.currentPlayerIndex + 1) % total
        var guard = 0
        while (state.players[nextIndex].isBankrupt && guard < total) {
            nextIndex = (nextIndex + 1) % total
            guard++
        }
        val nextPlayer = state.players[nextIndex]
        val completedSummary = state.currentTurnSummary?.takeIf { it.hasNotableActions }
        return state.copy(
            turnNumber = state.turnNumber + 1,
            currentPlayerIndex = nextIndex,
            hasRolledThisTurn = false,
            hasPlayedBlackjackThisTurn = false,
            activeBlackjackSession = null,
            offeredPropertyTileIndex = null,
            activeEventCard = null,
            turnPhase = TurnPhase.AWAITING_ROLL,
            floatingNotice = null,
            statusBanner = if (nextPlayer.inStasis) {
                "${nextPlayer.name} is in Stasis Bay — Roll doubles or pay bail."
            } else {
                "${nextPlayer.name}'s turn — Ready to roll."
            },
            cameraFocusRequestId = state.cameraFocusRequestId + 1,
            cameraFocusTileIndex = nextPlayer.position,
            currentTurnSummary = null,
            pendingTurnSummary = completedSummary,
        )
    }

    fun openBlackjack(state: GameUiState, playerId: Int): GameUiState {
        val player = state.players.firstOrNull { it.id == playerId } ?: return state
        if (player.isAi || player.isBankrupt || player.cash < 1) return state
        if (state.isMoving || state.hasPlayedBlackjackThisTurn || state.activeBlackjackSession != null) return state
        if (state.turnPhase != TurnPhase.AWAITING_ROLL && state.turnPhase != TurnPhase.TURN_COMPLETE) return state
        return state.copy(
            activeBlackjackSession = BlackjackEngine.createBettingSession(player.id, player.name),
        )
    }

    fun startBlackjackRound(
        state: GameUiState,
        playerId: Int,
        betAmount: Int,
        customDeck: List<PlayingCard>? = null,
        settleImmediately: Boolean = true,
    ): GameUiState {
        val session = state.activeBlackjackSession ?: return state
        if (session.playerId != playerId || session.phase != BlackjackPhase.BETTING) return state
        if (state.hasPlayedBlackjackThisTurn) return state
        val player = state.players.firstOrNull { it.id == playerId } ?: return state
        if (betAmount < 1 || betAmount > player.cash) return state

        val dealt = BlackjackEngine.deal(
            playerId = player.id,
            playerName = player.name,
            betAmount = betAmount,
            random = random,
            customDeck = customDeck,
        )
        val afterBetState = state.copy(
            players = state.players.map {
                if (it.id == playerId) it.copy(cash = it.cash - betAmount) else it
            },
            hasPlayedBlackjackThisTurn = true,
            activeBlackjackSession = dealt,
        )
        return if (settleImmediately) settleBlackjackIfResolved(afterBetState, playerId) else afterBetState
    }

    fun blackjackHit(
        state: GameUiState,
        playerId: Int,
        settleImmediately: Boolean = true,
    ): GameUiState {
        val session = state.activeBlackjackSession ?: return state
        if (session.playerId != playerId || session.phase != BlackjackPhase.PLAYER_TURN || session.isAnimating) return state
        val result = BlackjackEngine.hit(session)
        val updated = state.copy(activeBlackjackSession = result.session)
        return if (settleImmediately) settleBlackjackIfResolved(updated, playerId) else updated
    }

    fun blackjackStand(
        state: GameUiState,
        playerId: Int,
        settleImmediately: Boolean = true,
    ): GameUiState {
        val session = state.activeBlackjackSession ?: return state
        if (session.playerId != playerId || session.phase != BlackjackPhase.PLAYER_TURN || session.isAnimating) return state
        val result = BlackjackEngine.stand(session)
        val updated = state.copy(activeBlackjackSession = result.session)
        return if (settleImmediately) settleBlackjackIfResolved(updated, playerId) else updated
    }

    fun blackjackDoubleDown(
        state: GameUiState,
        playerId: Int,
        settleImmediately: Boolean = true,
    ): GameUiState {
        val session = state.activeBlackjackSession ?: return state
        if (session.playerId != playerId || session.phase != BlackjackPhase.PLAYER_TURN || session.isAnimating) return state
        val player = state.players.firstOrNull { it.id == playerId } ?: return state
        val result = BlackjackEngine.doubleDown(session, availableCash = player.cash)
        if (result.additionalWager <= 0) return state

        val updatedState = state.copy(
            players = state.players.map {
                if (it.id == playerId) it.copy(cash = it.cash - result.additionalWager) else it
            },
            activeBlackjackSession = result.session,
        )
        return if (settleImmediately) settleBlackjackIfResolved(updatedState, playerId) else updatedState
    }

    fun blackjackSplit(
        state: GameUiState,
        playerId: Int,
        settleImmediately: Boolean = true,
    ): GameUiState {
        val session = state.activeBlackjackSession ?: return state
        if (session.playerId != playerId || session.phase != BlackjackPhase.PLAYER_TURN || session.isAnimating) return state
        val player = state.players.firstOrNull { it.id == playerId } ?: return state
        val result = BlackjackEngine.split(session, availableCash = player.cash)
        if (result.additionalWager <= 0) return state

        val updatedState = state.copy(
            players = state.players.map {
                if (it.id == playerId) it.copy(cash = it.cash - result.additionalWager) else it
            },
            activeBlackjackSession = result.session,
        )
        return if (settleImmediately) settleBlackjackIfResolved(updatedState, playerId) else updatedState
    }

    fun closeBlackjack(state: GameUiState): GameUiState {
        val session = state.activeBlackjackSession ?: return state
        if (!session.canDismiss) return state
        return state.copy(activeBlackjackSession = null)
    }

    fun settleBlackjackIfResolved(state: GameUiState, playerId: Int): GameUiState {
        val session = state.activeBlackjackSession ?: return state
        if (session.phase != BlackjackPhase.RESOLVED || session.isSettled) return state
        val player = state.players.firstOrNull { it.id == playerId } ?: return state

        val updatedPlayers = if (session.totalPayout > 0) {
            state.players.map {
                if (it.id == playerId) it.copy(cash = it.cash + session.totalPayout) else it
            }
        } else {
            state.players
        }
        val settledSession = session.copy(
            revealedCards = (session.hands.flatMap { it.cards } + session.dealerCards).toSet(),
            visibleDealerCardCount = session.dealerCards.size,
            isAnimating = false,
            isSettled = true,
        )
        val net = session.netProfit
        val notice = when {
            net > 0 -> "Blackjack +₵$net!"
            net < 0 -> "Blackjack -₵${-net}"
            else -> "Blackjack Push (₵0)"
        }
        val accent = when {
            net > 0 -> Color(0xFF34D399)
            net < 0 -> Color(0xFFFB7185)
            else -> Color(0xFF38BDF8)
        }
        val blackjackSummary = BlackjackTurnSummary(
            summaryText = session.summaryText,
            totalWagered = session.totalWagered,
            totalPayout = session.totalPayout,
            handsPlayed = session.hands.size,
        )
        val settledState = recordTurnAction(
            state = state.copy(
                players = updatedPlayers,
                activeBlackjackSession = settledSession,
                floatingNotice = notice,
                statusBanner = "${player.name} — ${session.summaryText}",
            ),
            player = player,
        ) { summary ->
            summary.copy(blackjackResult = blackjackSummary)
        }
        return appendLog(
            state = settledState,
            message = "${player.name} played Orbital Blackjack: ${session.summaryText}.",
            accentColor = accent,
        )
    }

    fun exportSnapshot(
        state: GameUiState,
        slotId: Int,
        slotLabel: String = SavedGameSnapshot.defaultSlotLabel(slotId),
    ): SavedGameSnapshot {
        val safePhase = if (state.turnPhase == TurnPhase.MOVING) {
            TurnPhase.AWAITING_ROLL
        } else {
            state.turnPhase
        }
        return SavedGameSnapshot(
            slotId = slotId,
            slotLabel = slotLabel,
            turnNumber = state.turnNumber,
            players = state.players,
            currentPlayerIndex = state.currentPlayerIndex,
            ownerships = state.ownerships,
            lastDice = state.lastDice,
            hasRolledThisTurn = state.hasRolledThisTurn,
            hasPlayedBlackjackThisTurn = state.hasPlayedBlackjackThisTurn,
            turnPhase = safePhase,
            offeredPropertyTileIndex = state.offeredPropertyTileIndex,
            activeEventCardId = state.activeEventCard?.id,
            statusBanner = state.statusBanner,
            signalDeckIds = signalDeck.map { it.id },
            anomalyDeckIds = anomalyDeck.map { it.id },
            logs = state.logs.map { it.message },
            winnerId = state.winnerId,
        )
    }

    fun restoreSnapshot(snapshot: SavedGameSnapshot): GameUiState {
        val allSignal = BoardCatalog.createSignalDeck().associateBy { it.id }
        val allAnomaly = BoardCatalog.createAnomalyDeck().associateBy { it.id }

        signalDeck = snapshot.signalDeckIds
            .mapNotNull { allSignal[it] }
            .ifEmpty { BoardCatalog.createSignalDeck().shuffled(random) }
            .toMutableList()

        anomalyDeck = snapshot.anomalyDeckIds
            .mapNotNull { allAnomaly[it] }
            .ifEmpty { BoardCatalog.createAnomalyDeck().shuffled(random) }
            .toMutableList()

        val activeCard = snapshot.activeEventCardId?.let { id ->
            allSignal[id] ?: allAnomaly[id]
        }
        val restoredPhase = when {
            snapshot.winnerId != null -> TurnPhase.GAME_OVER
            snapshot.turnPhase == TurnPhase.MOVING -> TurnPhase.AWAITING_ROLL
            snapshot.turnPhase == TurnPhase.SHOWING_EVENT_CARD && activeCard == null -> TurnPhase.TURN_COMPLETE
            snapshot.turnPhase == TurnPhase.OFFER_PURCHASE && snapshot.offeredPropertyTileIndex == null -> TurnPhase.TURN_COMPLETE
            else -> snapshot.turnPhase
        }

        val restoredLogs = snapshot.logs.map { msg ->
            GameLogEntry(id = nextLogId++, message = msg)
        }
        val activePlayer = snapshot.players.getOrNull(snapshot.currentPlayerIndex) ?: snapshot.players.first()

        return GameUiState(
            isGameStarted = true,
            turnNumber = snapshot.turnNumber,
            tiles = BoardCatalog.createBoardTiles(),
            players = snapshot.players,
            currentPlayerIndex = snapshot.currentPlayerIndex,
            ownerships = snapshot.ownerships,
            lastDice = snapshot.lastDice,
            hasRolledThisTurn = snapshot.hasRolledThisTurn,
            hasPlayedBlackjackThisTurn = snapshot.hasPlayedBlackjackThisTurn,
            activeBlackjackSession = null,
            turnPhase = restoredPhase,
            isMoving = false,
            activeEventCard = activeCard,
            offeredPropertyTileIndex = snapshot.offeredPropertyTileIndex,
            statusBanner = snapshot.statusBanner,
            floatingNotice = "Loaded ${snapshot.slotLabel}",
            logs = restoredLogs,
            winnerId = snapshot.winnerId,
            cameraFocusRequestId = 2L,
            cameraFocusTileIndex = activePlayer.position,
            activeSaveSlotId = snapshot.slotId,
            currentTurnSummary = null,
            pendingTurnSummary = null,
        )
    }

    /**
     * AI helper: decides whether to buy the offered property based on the AI's personality archetype.
     */
    fun shouldAiBuyProperty(state: GameUiState, playerId: Int, tileIndex: Int): Boolean {
        val player = state.players.firstOrNull { it.id == playerId } ?: return false
        val tile = state.tiles.getOrNull(tileIndex) as? BoardTile.PropertyTile ?: return false
        if (player.cash < tile.purchasePrice) return false
        val ownedCount = state.ownerships.values.count { it.ownerId == playerId }
        val cashAfter = player.cash - tile.purchasePrice

        return when (player.aiPersonality) {
            AiPersonality.BALANCED -> {
                val reserve = if (ownedCount < 3) 80 else 160
                cashAfter >= reserve
            }

            AiPersonality.AGGRESSIVE -> {
                cashAfter >= 40
            }

            AiPersonality.CONSERVATIVE -> {
                val reserve = if (tile.purchasePrice > 300) 420 else 320
                cashAfter >= reserve
            }

            AiPersonality.UPGRADER -> {
                // Acquires a focused portfolio of up to 3 sectors, then conserves cash to rush upgrades.
                val reserve = if (ownedCount < 4) 100 else 350
                cashAfter >= reserve
            }
        }
    }

    /**
     * AI helper: picks the best owned property to upgrade individually according to the AI's personality.
     */
    fun chooseAiUpgradeTileIndex(state: GameUiState, playerId: Int): Int? {
        val player = state.players.firstOrNull { it.id == playerId } ?: return null
        val reserve = when (player.aiPersonality) {
            AiPersonality.BALANCED -> 240
            AiPersonality.AGGRESSIVE -> 120
            AiPersonality.CONSERVATIVE -> 450
            AiPersonality.UPGRADER -> 180
        }
        val candidates = state.propertiesOwnedBy(playerId)
            .filter { (tile, ownership) ->
                ownership.upgradeLevel < BoardTile.PropertyTile.MAX_UPGRADE_LEVEL &&
                    (player.cash - tile.upgradeCost) >= reserve
            }
        if (candidates.isEmpty()) return null

        return when (player.aiPersonality) {
            AiPersonality.BALANCED -> candidates.maxByOrNull { (tile, ownership) ->
                val currentRent = tile.rentForLevel(ownership.upgradeLevel)
                val nextRent = tile.rentForLevel(ownership.upgradeLevel + 1)
                (nextRent - currentRent).toFloat() / tile.upgradeCost.toFloat()
            }?.first?.index

            AiPersonality.AGGRESSIVE -> candidates.maxByOrNull { (tile, ownership) ->
                tile.rentForLevel(ownership.upgradeLevel + 1)
            }?.first?.index

            AiPersonality.CONSERVATIVE -> candidates.minByOrNull { (tile, _) ->
                tile.upgradeCost
            }?.first?.index

            AiPersonality.UPGRADER -> candidates.maxWithOrNull(
                compareBy<Pair<BoardTile.PropertyTile, PropertyOwnership>>(
                    { it.second.upgradeLevel },
                    { it.first.rentForLevel(it.second.upgradeLevel + 1) },
                ),
            )?.first?.index
        }
    }

    /**
     * Maximum number of individual upgrades an AI opponent will perform on a single turn.
     */
    fun aiMaxUpgradesPerTurn(player: Player): Int = when (player.aiPersonality) {
        AiPersonality.BALANCED -> 2
        AiPersonality.AGGRESSIVE -> 3
        AiPersonality.CONSERVATIVE -> 1
        AiPersonality.UPGRADER -> 3
    }

    /**
     * Whether an AI opponent detained in Stasis Bay chooses to pay bail immediately instead of waiting for doubles.
     */
    fun shouldAiPayStasisBail(player: Player): Boolean {
        val threshold = when (player.aiPersonality) {
            AiPersonality.BALANCED -> 300
            AiPersonality.AGGRESSIVE -> 150
            AiPersonality.CONSERVATIVE -> 500
            AiPersonality.UPGRADER -> 250
        }
        return player.cash >= threshold
    }

    private fun chargePlayer(
        state: GameUiState,
        payerId: Int,
        amount: Int,
        creditorId: Int?,
        reason: String,
    ): GameUiState {
        var workingState = state
        var payer = workingState.players.firstOrNull { it.id == payerId } ?: return workingState

        // Auto-liquidate upgrades and then base properties if needed to cover the obligation.
        if (payer.cash < amount) {
            workingState = autoLiquidateToCover(workingState, payerId, amount)
            payer = workingState.players.first { it.id == payerId }
        }

        val creditor = creditorId?.let { id -> workingState.players.firstOrNull { it.id == id } }
        return if (payer.cash >= amount) {
            val updatedPlayers = workingState.players.map { p ->
                when (p.id) {
                    payerId -> p.copy(cash = p.cash - amount)
                    creditorId -> p.copy(cash = p.cash + amount)
                    else -> p
                }
            }
            val msg = if (creditor != null) {
                "${payer.name} paid ₵$amount to ${creditor.name} for $reason."
            } else {
                "${payer.name} paid ₵$amount for $reason."
            }
            appendLog(
                workingState.copy(
                    players = updatedPlayers,
                    statusBanner = msg,
                    floatingNotice = "-₵$amount",
                ),
                msg,
                Color(0xFFFB7185),
            )
        } else {
            // Player is bankrupt
            val transfer = payer.cash.coerceAtLeast(0)
            val updatedPlayers = workingState.players.map { p ->
                when (p.id) {
                    payerId -> p.copy(cash = 0, isBankrupt = true, inStasis = false)
                    creditorId -> p.copy(cash = p.cash + transfer)
                    else -> p
                }
            }
            val remainingOwnerships = workingState.ownerships.filterValues { it.ownerId != payerId }
            val activePlayers = updatedPlayers.filter { !it.isBankrupt }
            val winner = if (activePlayers.size == 1) activePlayers.first() else null
            val msg = "${payer.name} went bankrupt from $reason!"
            appendLog(
                workingState.copy(
                    players = updatedPlayers,
                    ownerships = remainingOwnerships,
                    winnerId = winner?.id,
                    turnPhase = if (winner != null) TurnPhase.GAME_OVER else TurnPhase.TURN_COMPLETE,
                    statusBanner = winner?.let { "${it.name} wins Nebula Frontier!" } ?: msg,
                    floatingNotice = "${payer.name} Bankrupt!",
                ),
                msg,
                Color(0xFFEF4444),
            )
        }
    }

    private fun autoLiquidateToCover(state: GameUiState, playerId: Int, targetAmount: Int): GameUiState {
        var current = state
        // 1. Sell upgrade levels first
        while ((current.players.first { it.id == playerId }.cash) < targetAmount) {
            val upgraded = current.propertiesOwnedBy(playerId)
                .filter { (_, own) -> own.upgradeLevel > 0 }
                .minByOrNull { (tile, _) -> tile.upgradeCost }
                ?: break
            current = downgradeProperty(current, playerId, upgraded.first.index)
        }
        // 2. Sell unimproved properties at 50% if still short
        while ((current.players.first { it.id == playerId }.cash) < targetAmount) {
            val baseProp = current.propertiesOwnedBy(playerId)
                .minByOrNull { (tile, _) -> tile.purchasePrice }
                ?: break
            val tile = baseProp.first
            val refund = tile.purchasePrice / 2
            val updatedPlayers = current.players.map {
                if (it.id == playerId) it.copy(cash = it.cash + refund) else it
            }
            current = appendLog(
                current.copy(
                    players = updatedPlayers,
                    ownerships = current.ownerships - tile.index,
                ),
                "${current.players.first { it.id == playerId }.name} liquidated ${tile.name} (+₵$refund).",
                Color(0xFFF59E0B),
            )
        }
        return current
    }

    private fun finalizePhaseAfterPayment(
        state: GameUiState,
        playerId: Int,
    ): GameUiState {
        if (state.winnerId != null) return state.copy(turnPhase = TurnPhase.GAME_OVER)
        val player = state.players.firstOrNull { it.id == playerId } ?: return state
        if (player.isBankrupt || player.inStasis) {
            return state.copy(turnPhase = TurnPhase.TURN_COMPLETE, hasRolledThisTurn = true)
        }
        return state.copy(
            turnPhase = TurnPhase.TURN_COMPLETE,
            hasRolledThisTurn = true,
        )
    }

    private fun drawCard(deckType: EventDeckType): EventCard {
        val deck = when (deckType) {
            EventDeckType.SIGNAL -> {
                if (signalDeck.isEmpty()) {
                    signalDeck = BoardCatalog.createSignalDeck().shuffled(random).toMutableList()
                }
                signalDeck
            }

            EventDeckType.ANOMALY -> {
                if (anomalyDeck.isEmpty()) {
                    anomalyDeck = BoardCatalog.createAnomalyDeck().shuffled(random).toMutableList()
                }
                anomalyDeck
            }
        }
        val drawn = deck.removeAt(0)
        deck.add(drawn)
        return drawn
    }

    private fun recordTurnAction(
        state: GameUiState,
        player: Player,
        update: (TurnSummary) -> TurnSummary,
    ): GameUiState {
        val base = state.currentTurnSummary?.takeIf {
            it.playerId == player.id && it.turnNumber == state.turnNumber
        } ?: TurnSummary(
            turnNumber = state.turnNumber,
            playerId = player.id,
            playerName = player.name,
            playerPawn = player.pawn,
        )
        return state.copy(currentTurnSummary = update(base))
    }

    fun appendLog(state: GameUiState, message: String, accentColor: Color? = null): GameUiState {
        val entry = GameLogEntry(id = nextLogId++, message = message, accentColor = accentColor)
        return state.copy(logs = (listOf(entry) + state.logs).take(30))
    }
}
