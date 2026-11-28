package com.example.davidsmonopoly

import com.example.davidsmonopoly.data.BoardCatalog
import com.example.davidsmonopoly.game.MonopolyGameEngine
import com.example.davidsmonopoly.model.BoardTile
import com.example.davidsmonopoly.model.PawnType
import com.example.davidsmonopoly.model.PlayerSetupConfig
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
}
