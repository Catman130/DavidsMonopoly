package com.example.davidsmonopoly

import com.example.davidsmonopoly.data.BoardCatalog
import com.example.davidsmonopoly.game.MonopolyGameEngine
import com.example.davidsmonopoly.model.AiPersonality
import com.example.davidsmonopoly.model.BoardTile
import com.example.davidsmonopoly.model.PawnType
import com.example.davidsmonopoly.model.PlayerSetupConfig
import com.example.davidsmonopoly.model.PropertyOwnership
import com.example.davidsmonopoly.model.TurnPhase
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MonopolyGameEngineTest {

    private fun twoPlayerConfigs() = listOf(
        PlayerSetupConfig("Commander", PawnType.STARFIGHTER, isAi = false),
        PlayerSetupConfig("Nova-AI", PawnType.HOVER_DRONE, isAi = true),
    )

    @Test
    fun boardHas40UniqueTilesAndAllSixRailroadUtilitySlotsAreSafeAreas() {
        val tiles = BoardCatalog.createBoardTiles()
        assertEquals(40, tiles.size)
        assertEquals((0..39).toList(), tiles.map { it.index })

        // Former Railroads (5, 15, 25, 35) and Utilities (12, 28) must all be Safe Areas
        for (safeIdx in listOf(5, 12, 15, 25, 28, 35)) {
            assertIs<BoardTile.SafeAreaTile>(tiles[safeIdx], "Tile $safeIdx must be a SafeAreaTile")
        }

        val properties = tiles.filterIsInstance<BoardTile.PropertyTile>()
        assertEquals(22, properties.size)
        assertEquals(22, properties.map { it.name }.toSet().size, "All property names must be unique")
        assertEquals(22, properties.map { it.iconType }.toSet().size, "Every property tile must have a distinct icon")
    }

    @Test
    fun landingOnSafeAreaChargesNoCreditsAndOffersNoPurchase() {
        val engine = MonopolyGameEngine(Random(42))
        var state = engine.createNewGame(twoPlayerConfigs())
        val startCash = state.players.first().cash

        // Move player 0 to Tranquility Dock (index 5 - Safe Area)
        repeat(5) {
            state = engine.stepPlayerOneTile(state, playerId = 0)
        }
        assertEquals(5, state.players.first().position)

        val outcome = engine.resolveLanding(state, playerId = 0)
        assertEquals(startCash, outcome.state.players.first().cash)
        assertNull(outcome.state.offeredPropertyTileIndex)
        assertEquals(TurnPhase.TURN_COMPLETE, outcome.state.turnPhase)
    }

    @Test
    fun propertyCanBeUpgradedIndividuallyWithoutColorSets() {
        val engine = MonopolyGameEngine(Random(7))
        var state = engine.createNewGame(twoPlayerConfigs())

        // Land player 0 on Scrapyard Belt (index 1) and buy it
        state = engine.stepPlayerOneTile(state, playerId = 0)
        state = engine.resolveLanding(state, playerId = 0).state
        assertEquals(1, state.offeredPropertyTileIndex)

        state = engine.buyOfferedProperty(state, playerId = 0)
        assertEquals(TurnPhase.TURN_COMPLETE, state.turnPhase)
        val tile = state.tiles[1] as BoardTile.PropertyTile
        assertEquals(0, state.ownershipOf(1)?.upgradeLevel)
        assertEquals(1, state.ownerships.size)

        // Upgrade the single owned property all the way from Level 0 to Level 5 individually
        val cashAfterBuy = state.players.first().cash
        for (expectedLevel in 1..BoardTile.PropertyTile.MAX_UPGRADE_LEVEL) {
            state = engine.upgradeProperty(state, playerId = 0, tileIndex = 1)
            assertEquals(expectedLevel, state.ownershipOf(1)?.upgradeLevel)
        }
        assertEquals(cashAfterBuy - tile.upgradeCost * 5, state.players.first().cash)

        // Further upgrade beyond Level 5 is ignored
        val cappedState = engine.upgradeProperty(state, playerId = 0, tileIndex = 1)
        assertEquals(5, cappedState.ownershipOf(1)?.upgradeLevel)

        // Opponent landing on the Level 5 property pays Level 5 rent
        var p1State = cappedState.copy(
            currentPlayerIndex = 1,
            players = cappedState.players.map { if (it.id == 1) it.copy(position = 1) else it },
        )
        val p1CashBefore = p1State.players[1].cash
        val p0CashBefore = p1State.players[0].cash
        p1State = engine.resolveLanding(p1State, playerId = 1).state
        val expectedRent = tile.rentForLevel(5)
        assertEquals(p1CashBefore - expectedRent, p1State.players[1].cash)
        assertEquals(p0CashBefore + expectedRent, p1State.players[0].cash)
    }

    @Test
    fun passingLaunchpadAlphaAwards200Credits() {
        val engine = MonopolyGameEngine(Random(99))
        var state = engine.createNewGame(twoPlayerConfigs())
        state = state.copy(
            players = state.players.map { if (it.id == 0) it.copy(position = 39) else it },
        )
        val before = state.players[0].cash
        state = engine.stepPlayerOneTile(state, playerId = 0)
        assertEquals(0, state.players[0].position)
        assertEquals(before + BoardCatalog.PASS_START_REWARD, state.players[0].cash)
    }

    @Test
    fun bankruptcyDeclaresRemainingPlayerWinner() {
        val engine = MonopolyGameEngine(Random(11))
        var state = engine.createNewGame(twoPlayerConfigs())
        // Drain player 0 to 10 credits and land on Orbital Customs (index 4, tax ₵150)
        state = state.copy(
            players = state.players.map {
                if (it.id == 0) it.copy(cash = 10, position = 4) else it
            },
        )
        val outcome = engine.resolveLanding(state, playerId = 0)
        assertTrue(outcome.state.players[0].isBankrupt)
        assertFalse(outcome.state.players[1].isBankrupt)
        assertEquals(1, outcome.state.winnerId)
        assertEquals(TurnPhase.GAME_OVER, outcome.state.turnPhase)
    }

    @Test
    fun turnSummarySkippedWhenNoNotableEventsOccurred() {
        val engine = MonopolyGameEngine(Random(42))
        var state = engine.createNewGame(twoPlayerConfigs())

        // Land on Safe Area (index 5) — no rent, no purchase, no card, no upgrade
        repeat(5) {
            state = engine.stepPlayerOneTile(state, playerId = 0)
        }
        state = engine.resolveLanding(state, playerId = 0).state
        state = engine.advanceToNextPlayer(state)

        assertNull(state.pendingTurnSummary)
        assertNull(state.currentTurnSummary)
    }

    @Test
    fun turnSummaryCapturesPurchasesMergedUpgradesChanceCardsAndRentPaid() {
        val engine = MonopolyGameEngine(Random(21))
        var state = engine.createNewGame(twoPlayerConfigs())

        // Turn 1 (Player 0): Buy Scrapyard Belt (index 1) and upgrade it twice (Lv.0 -> Lv.2)
        state = engine.stepPlayerOneTile(state, playerId = 0)
        state = engine.resolveLanding(state, playerId = 0).state
        state = engine.buyOfferedProperty(state, playerId = 0)
        state = engine.upgradeProperty(state, playerId = 0, tileIndex = 1)
        state = engine.upgradeProperty(state, playerId = 0, tileIndex = 1)
        state = engine.advanceToNextPlayer(state)

        val turn1Summary = state.pendingTurnSummary
        assertTrue(turn1Summary != null && turn1Summary.hasNotableActions)
        assertEquals(1, turn1Summary.turnNumber)
        assertEquals("Commander", turn1Summary.playerName)
        assertEquals(1, turn1Summary.propertiesBought.size)
        assertEquals(1, turn1Summary.propertiesBought.first().tileIndex)
        assertEquals(1, turn1Summary.propertiesUpgraded.size)
        assertEquals(0, turn1Summary.propertiesUpgraded.first().fromLevel)
        assertEquals(2, turn1Summary.propertiesUpgraded.first().toLevel)
        assertTrue(turn1Summary.rentPaid.isEmpty())
        assertTrue(turn1Summary.chanceCards.isEmpty())

        // Turn 2 (Player 1): Lands on Player 0's upgraded property (pays rent) + draws Signal card (index 2)
        state = state.copy(pendingTurnSummary = null)
        state = engine.stepPlayerOneTile(state, playerId = 1) // pos 1 (owned by P0, Lv.2)
        state = engine.resolveLanding(state, playerId = 1).state
        state = engine.stepPlayerOneTile(state, playerId = 1) // pos 2 (Signal event tile)
        state = engine.resolveLanding(state, playerId = 1).state
        state = engine.advanceToNextPlayer(state)

        val turn2Summary = state.pendingTurnSummary
        assertTrue(turn2Summary != null && turn2Summary.hasNotableActions)
        assertEquals(2, turn2Summary.turnNumber)
        assertEquals("Nova-AI", turn2Summary.playerName)
        assertEquals(1, turn2Summary.rentPaid.size)
        val tile1 = state.tiles[1] as BoardTile.PropertyTile
        assertEquals(tile1.rentForLevel(2), turn2Summary.rentPaid.first().amountPaid)
        assertEquals("Commander", turn2Summary.rentPaid.first().ownerName)
        assertEquals(1, turn2Summary.chanceCards.size)
        assertEquals("Starlight Signal", turn2Summary.chanceCards.first().deckName)
    }

    @Test
    fun opponentRentRisksExcludeOwnPropertiesSortHighestToLowestAndComputeLeftoverCredits() {
        val engine = MonopolyGameEngine(Random(33))
        var state = engine.createNewGame(twoPlayerConfigs())

        // Player 0 owns tile 1 (excluded from Player 0's opponent risks)
        // Player 1 owns tile 3 (Lv.0), tile 6 (Lv.3), tile 39 (Lv.2)
        val tile3 = state.tiles[3] as BoardTile.PropertyTile
        val tile6 = state.tiles[6] as BoardTile.PropertyTile
        val tile39 = state.tiles[39] as BoardTile.PropertyTile
        state = state.copy(
            players = state.players.map {
                if (it.id == 0) it.copy(cash = 500) else it
            },
            ownerships = mapOf(
                1 to PropertyOwnership(1, ownerId = 0, upgradeLevel = 4),
                3 to PropertyOwnership(3, ownerId = 1, upgradeLevel = 0),
                6 to PropertyOwnership(6, ownerId = 1, upgradeLevel = 3),
                39 to PropertyOwnership(39, ownerId = 1, upgradeLevel = 2),
            ),
        )

        // Player 0 is considering a ₵200 purchase (leaving ₵300)
        val risks = state.opponentRentRisksAfterPurchase(buyerId = 0, purchasePrice = 200)
        assertEquals(3, risks.size)
        assertTrue(risks.none { it.tileIndex == 1 })

        // Verify sorted highest to lowest rent
        val expectedOrder = listOf(
            39 to tile39.rentForLevel(2),
            6 to tile6.rentForLevel(3),
            3 to tile3.rentForLevel(0),
        ).sortedByDescending { it.second }
        assertEquals(expectedOrder.map { it.first }, risks.map { it.tileIndex })
        assertEquals(expectedOrder.map { it.second }, risks.map { it.rentAmount })

        // Verify leftover credits calculation: (500 - 200) - rent
        for (risk in risks) {
            assertEquals(300 - risk.rentAmount, risk.creditsLeftAfterPurchase)
        }
        // Highest rent (tile 39 Lv.2 = ₵600) causes negative leftover (-₵300)
        assertTrue(risks.first().creditsLeftAfterPurchase < 0)
    }

    @Test
    fun findDiceForBuyablePropertyReturnsValidDiceLandingOnUnownedAffordableProperty() {
        val engine = MonopolyGameEngine(Random(77))
        val state = engine.createNewGame(twoPlayerConfigs())

        val dice = engine.findDiceForBuyableProperty(state, playerId = 0)
        assertTrue(dice != null)
        val (d1, d2) = dice
        assertTrue(d1 in 1..6 && d2 in 1..6)

        val landedIndex = (state.players[0].position + d1 + d2) % state.tiles.size
        val landedTile = assertIs<BoardTile.PropertyTile>(state.tiles[landedIndex])
        assertFalse(state.ownerships.containsKey(landedTile.index))
        assertTrue(state.players[0].cash >= landedTile.purchasePrice)

        // In Stasis Bay, forced roll must be doubles so the player escapes and lands on a buyable property
        val stasisState = state.copy(
            players = state.players.map {
                if (it.id == 0) it.copy(position = BoardCatalog.STASIS_BAY_INDEX, inStasis = true) else it
            },
        )
        val stasisDice = engine.findDiceForBuyableProperty(stasisState, playerId = 0)
        assertTrue(stasisDice != null)
        assertEquals(stasisDice.first, stasisDice.second, "Forced roll in Stasis must be doubles")
        val stasisLanded = (BoardCatalog.STASIS_BAY_INDEX + stasisDice.first + stasisDice.second) % state.tiles.size
        assertIs<BoardTile.PropertyTile>(state.tiles[stasisLanded])
    }

    @Test
    fun aiPersonalitiesHaveDistinctBuyingUpgradingAndStasisBailStrategies() {
        val engine = MonopolyGameEngine(Random(55))
        val configs = listOf(
            PlayerSetupConfig("Tactician", PawnType.STARFIGHTER, isAi = true, aiPersonality = AiPersonality.BALANCED),
            PlayerSetupConfig("Expansionist", PawnType.HOVER_DRONE, isAi = true, aiPersonality = AiPersonality.AGGRESSIVE),
            PlayerSetupConfig("Hoarder", PawnType.QUANTUM_CORE, isAi = true, aiPersonality = AiPersonality.CONSERVATIVE),
            PlayerSetupConfig("Architect", PawnType.MECH_WALKER, isAi = true, aiPersonality = AiPersonality.UPGRADER),
        )
        val baseState = engine.createNewGame(configs)
        assertEquals(AiPersonality.BALANCED, baseState.players[0].aiPersonality)
        assertEquals(AiPersonality.AGGRESSIVE, baseState.players[1].aiPersonality)
        assertEquals(AiPersonality.CONSERVATIVE, baseState.players[2].aiPersonality)
        assertEquals(AiPersonality.UPGRADER, baseState.players[3].aiPersonality)

        // Tile 6 costs ₵100. With ₵160 cash (leaving ₵60): Expansionist buys (>=40), Tactician/Hoarder/Architect pass
        val tightCashState = baseState.copy(
            players = baseState.players.map { it.copy(cash = 160) },
        )
        assertFalse(engine.shouldAiBuyProperty(tightCashState, playerId = 0, tileIndex = 6))
        assertTrue(engine.shouldAiBuyProperty(tightCashState, playerId = 1, tileIndex = 6))
        assertFalse(engine.shouldAiBuyProperty(tightCashState, playerId = 2, tileIndex = 6))
        assertFalse(engine.shouldAiBuyProperty(tightCashState, playerId = 3, tileIndex = 6))

        // With ₵360 cash (leaving ₵260 on tile 6): Tactician & Architect buy, Hoarder still holds out (>=320 reserve)
        val midCashState = baseState.copy(
            players = baseState.players.map { it.copy(cash = 360) },
        )
        assertTrue(engine.shouldAiBuyProperty(midCashState, playerId = 0, tileIndex = 6))
        assertFalse(engine.shouldAiBuyProperty(midCashState, playerId = 2, tileIndex = 6))
        assertTrue(engine.shouldAiBuyProperty(midCashState, playerId = 3, tileIndex = 6))

        // Upgrade targeting: give each AI two properties (tile 1 cheap upgrade ₵50 Lv.0, tile 37 expensive upgrade ₵200 Lv.2)
        val upgradeState = baseState.copy(
            players = baseState.players.map { it.copy(cash = 1000) },
            ownerships = mapOf(
                1 to PropertyOwnership(1, ownerId = 2, upgradeLevel = 0),
                37 to PropertyOwnership(37, ownerId = 2, upgradeLevel = 2),
                3 to PropertyOwnership(3, ownerId = 3, upgradeLevel = 0),
                39 to PropertyOwnership(39, ownerId = 3, upgradeLevel = 2),
            ),
        )
        // Hoarder picks lowest upgradeCost (tile 1, ₵50)
        assertEquals(1, engine.chooseAiUpgradeTileIndex(upgradeState, playerId = 2))
        // Architect prioritizes highest current upgradeLevel to rush Lv.5 Star Citadel (tile 39, Lv.2)
        assertEquals(39, engine.chooseAiUpgradeTileIndex(upgradeState, playerId = 3))

        // Max upgrades per turn & stasis bail thresholds
        assertEquals(2, engine.aiMaxUpgradesPerTurn(baseState.players[0]))
        assertEquals(3, engine.aiMaxUpgradesPerTurn(baseState.players[1]))
        assertEquals(1, engine.aiMaxUpgradesPerTurn(baseState.players[2]))
        assertEquals(3, engine.aiMaxUpgradesPerTurn(baseState.players[3]))

        assertTrue(engine.shouldAiPayStasisBail(baseState.players[1].copy(cash = 160)))
        assertFalse(engine.shouldAiPayStasisBail(baseState.players[0].copy(cash = 160)))
        assertFalse(engine.shouldAiPayStasisBail(baseState.players[2].copy(cash = 450)))
        assertTrue(engine.shouldAiPayStasisBail(baseState.players[2].copy(cash = 500)))
    }

    @Test
    fun lowestOpponentRentAndMoneyWarningHandleEdgeCases() {
        val engine = MonopolyGameEngine(Random(91))
        val configs = listOf(
            PlayerSetupConfig("Alice", PawnType.STARFIGHTER, isAi = false),
            PlayerSetupConfig("Bob", PawnType.HOVER_DRONE, isAi = true),
            PlayerSetupConfig("Cara", PawnType.QUANTUM_CORE, isAi = true),
        )
        var state = engine.createNewGame(configs)

        // No opponents own properties yet -> lowestOpponentRent is null, warning is false even at ₵0
        val emptyZeroCash = state.copy(players = state.players.map { if (it.id == 0) it.copy(cash = 0) else it })
        assertEquals(null, emptyZeroCash.lowestOpponentRent(0))
        assertFalse(emptyZeroCash.isMoneyBelowLowestOpponentRent(0))

        // Player 0 owns tile 1 (ignored), Player 1 owns tile 6 (Lv.2) and tile 39 (Lv.0),
        // Player 2 is bankrupt (ignored even if somehow listed)
        val tile6 = state.tiles[6] as BoardTile.PropertyTile
        val tile39 = state.tiles[39] as BoardTile.PropertyTile
        val expectedLowest = minOf(tile6.rentForLevel(2), tile39.rentForLevel(0))

        state = state.copy(
            players = state.players.map {
                when (it.id) {
                    2 -> it.copy(isBankrupt = true, cash = 0)
                    else -> it
                }
            },
            ownerships = mapOf(
                1 to PropertyOwnership(1, ownerId = 0, upgradeLevel = 0),
                6 to PropertyOwnership(6, ownerId = 1, upgradeLevel = 2),
                39 to PropertyOwnership(39, ownerId = 1, upgradeLevel = 0),
                3 to PropertyOwnership(3, ownerId = 2, upgradeLevel = 0),
            ),
        )

        assertEquals(expectedLowest, state.lowestOpponentRent(0))

        // Cash strictly below lowest opponent rent -> warning true
        val belowState = state.copy(players = state.players.map { if (it.id == 0) it.copy(cash = expectedLowest - 1) else it })
        assertTrue(belowState.isMoneyBelowLowestOpponentRent(0))

        // Cash equal to lowest opponent rent -> warning false
        val equalState = state.copy(players = state.players.map { if (it.id == 0) it.copy(cash = expectedLowest) else it })
        assertFalse(equalState.isMoneyBelowLowestOpponentRent(0))

        // Cash above lowest opponent rent -> warning false
        val aboveState = state.copy(players = state.players.map { if (it.id == 0) it.copy(cash = expectedLowest + 100) else it })
        assertFalse(aboveState.isMoneyBelowLowestOpponentRent(0))
    }

    @Test
    fun rankedPlayerStandingsSortByNetWorthWithBankruptPlayersLast() {
        val engine = MonopolyGameEngine(Random(92))
        val configs = listOf(
            PlayerSetupConfig("Alice", PawnType.STARFIGHTER, isAi = false),
            PlayerSetupConfig("Bob", PawnType.HOVER_DRONE, isAi = true),
            PlayerSetupConfig("Cara", PawnType.QUANTUM_CORE, isAi = true),
            PlayerSetupConfig("Dex", PawnType.MECH_WALKER, isAi = true),
        )
        var state = engine.createNewGame(configs)

        val tile1 = state.tiles[1] as BoardTile.PropertyTile
        val tile6 = state.tiles[6] as BoardTile.PropertyTile
        val tile39 = state.tiles[39] as BoardTile.PropertyTile

        // Alice: ₵400 cash + tile39 (purchase + 2 upgrades) -> highest net worth
        // Bob: ₵900 cash + 0 properties -> second highest net worth
        // Cara: ₵10 cash + tile1 (Lv.0) + tile6 (Lv.1) -> low cash (below lowest opponent rent), 3rd net worth
        // Dex: bankrupt -> always last with 0 net worth
        val aliceExpectedWorth = 400 + tile39.purchasePrice + (2 * tile39.upgradeCost)
        val bobExpectedWorth = 900
        val caraExpectedWorth = 10 + tile1.purchasePrice + tile6.purchasePrice + tile6.upgradeCost

        state = state.copy(
            currentPlayerIndex = 2,
            players = state.players.map {
                when (it.id) {
                    0 -> it.copy(cash = 400)
                    1 -> it.copy(cash = 900)
                    2 -> it.copy(cash = 10)
                    3 -> it.copy(cash = 0, isBankrupt = true)
                    else -> it
                }
            },
            ownerships = mapOf(
                39 to PropertyOwnership(39, ownerId = 0, upgradeLevel = 2),
                1 to PropertyOwnership(1, ownerId = 2, upgradeLevel = 0),
                6 to PropertyOwnership(6, ownerId = 2, upgradeLevel = 1),
            ),
        )

        assertEquals(aliceExpectedWorth, state.playerNetWorth(0))
        assertEquals(bobExpectedWorth, state.playerNetWorth(1))
        assertEquals(caraExpectedWorth, state.playerNetWorth(2))
        assertEquals(0, state.playerNetWorth(3))

        val standings = state.rankedPlayerStandings()
        assertEquals(listOf(0, 1, 2, 3), standings.map { it.player.id })
        assertEquals(listOf(1, 2, 3, 4), standings.map { it.rank })
        assertEquals(listOf(1, 0, 2, 0), standings.map { it.propertyCount })
        assertEquals(listOf(aliceExpectedWorth, bobExpectedWorth, caraExpectedWorth, 0), standings.map { it.netWorth })

        // Current turn is Cara (id = 2) and her ₵10 cash is below Alice's tile 39 Lv.2 rent
        val caraStanding = standings.first { it.player.id == 2 }
        assertTrue(caraStanding.isCurrentTurn)
        assertTrue(caraStanding.isMoneyBelowLowestOpponentRent)
        assertFalse(standings.first { it.player.id == 0 }.isCurrentTurn)
    }
}
