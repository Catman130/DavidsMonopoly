package com.example.davidsmonopoly

import com.example.davidsmonopoly.game.MonopolyGameEngine
import com.example.davidsmonopoly.game.MonopolyViewModel
import com.example.davidsmonopoly.model.AiPersonality
import com.example.davidsmonopoly.model.PawnType
import com.example.davidsmonopoly.model.PlayerSetupConfig
import com.example.davidsmonopoly.model.TurnPhase
import com.example.davidsmonopoly.storage.InMemoryGameSaveStorage
import com.example.davidsmonopoly.storage.SaveGameCodec
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SavePersistenceTest {

    private fun twoHumanConfigs() = listOf(
        PlayerSetupConfig("Cmdr | Alpha=1", PawnType.STARFIGHTER, isAi = false),
        PlayerSetupConfig("Pilot, Beta%2", PawnType.WARP_COMET, isAi = false),
    )

    @Test
    fun codecRoundTripsFullSnapshotIncludingSpecialCharactersAndUpgrades() {
        val engine = MonopolyGameEngine(Random(123))
        var state = engine.createNewGame(twoHumanConfigs())

        // Player 0 moves to Scrapyard Belt (index 1), buys it, and upgrades to level 3
        state = engine.stepPlayerOneTile(state, playerId = 0)
        state = engine.resolveLanding(state, playerId = 0).state
        state = engine.buyOfferedProperty(state, playerId = 0)
        repeat(3) {
            state = engine.upgradeProperty(state, playerId = 0, tileIndex = 1)
        }
        state = engine.advanceToNextPlayer(state)

        val snapshot = engine.exportSnapshot(state, slotId = 2)
        val encoded = SaveGameCodec.encode(snapshot)
        val decoded = SaveGameCodec.decode(encoded)

        assertNotNull(decoded)
        assertEquals(2, decoded.slotId)
        assertEquals(state.turnNumber, decoded.turnNumber)
        assertEquals(state.currentPlayerIndex, decoded.currentPlayerIndex)
        assertEquals(state.players, decoded.players)
        assertEquals(state.ownerships, decoded.ownerships)
        assertEquals(3, decoded.ownerships[1]?.upgradeLevel)
        assertEquals("Cmdr | Alpha=1", decoded.players[0].name)
        assertEquals("Pilot, Beta%2", decoded.players[1].name)

        // Restore into a fresh engine and verify GameUiState matches
        val freshEngine = MonopolyGameEngine(Random(999))
        val restored = freshEngine.restoreSnapshot(decoded)
        assertTrue(restored.isGameStarted)
        assertEquals(2, restored.activeSaveSlotId)
        assertEquals(40, restored.tiles.size)
        assertEquals(state.players, restored.players)
        assertEquals(state.ownerships, restored.ownerships)
    }

    @Test
    fun codecReturnsNullForCorruptOrUnsupportedPayloads() {
        assertNull(SaveGameCodec.decode(""))
        assertNull(SaveGameCodec.decode("RANDOM_GARBAGE=1\nfoo=bar"))
        assertNull(SaveGameCodec.decode("NEBULA_FRONTIER_SAVE=999\nslotId=1"))
    }

    @Test
    fun newGameStartsUnsavedAndQuickSaveActivatesOnlyAfterManualSaveOrLoad() {
        val storage = InMemoryGameSaveStorage()

        // Starting a new game must NOT save to any slot initially
        val vm1 = MonopolyViewModel(engine = MonopolyGameEngine(Random(5)), saveStorage = storage)
        vm1.startNewGame(twoHumanConfigs())
        assertTrue(vm1.uiState.value.isGameStarted)
        assertNull(vm1.uiState.value.activeSaveSlotId)
        assertTrue(vm1.uiState.value.saveSlots.isEmpty())
        assertFalse(vm1.quickSaveActiveSlot())

        // Manually save to Slot 1 -> activates Slot 1 for quick-save
        assertTrue(vm1.saveToSlot(1))
        assertEquals(1, vm1.uiState.value.activeSaveSlotId)
        assertEquals(setOf(1), vm1.uiState.value.saveSlots.keys)
        assertTrue(vm1.quickSaveActiveSlot())

        // Manually save a separate snapshot to Slot 3 -> active slot becomes Slot 3
        assertTrue(vm1.saveToSlot(3))
        assertEquals(3, vm1.uiState.value.activeSaveSlotId)
        assertEquals(setOf(1, 3), vm1.uiState.value.saveSlots.keys)

        // Fresh ViewModel (simulating closed & reopened app) sees both Slot 1 and Slot 3
        val vm2 = MonopolyViewModel(engine = MonopolyGameEngine(Random(5)), saveStorage = storage)
        assertEquals(setOf(1, 3), vm2.uiState.value.saveSlots.keys)
        assertFalse(vm2.uiState.value.isGameStarted)

        // Load Slot 1 after restart -> active slot becomes Slot 1
        assertTrue(vm2.loadFromSlot(1))
        assertTrue(vm2.uiState.value.isGameStarted)
        assertEquals(1, vm2.uiState.value.activeSaveSlotId)
        assertEquals(1, vm2.uiState.value.turnNumber)
        assertEquals(0, vm2.uiState.value.currentPlayerIndex)

        // Deleting Slot 1 clears activeSaveSlotId and disables quick-save until saved/loaded again
        vm2.deleteSaveSlot(1)
        assertEquals(setOf(3), vm2.uiState.value.saveSlots.keys)
        assertNull(vm2.uiState.value.activeSaveSlotId)
        assertFalse(vm2.quickSaveActiveSlot())
    }

    @Test
    fun endingHumanTurnDoesNotAutoSaveUntilQuickSaveIsPressed() {
        val storage = InMemoryGameSaveStorage()
        val engine = MonopolyGameEngine(Random(17))
        var state = engine.createNewGame(twoHumanConfigs())
        // Put state in TURN_COMPLETE (as after a roll) and save to Slot 2
        state = state.copy(turnPhase = TurnPhase.TURN_COMPLETE, hasRolledThisTurn = true)
        storage.saveSlot(2, SaveGameCodec.encode(engine.exportSnapshot(state, slotId = 2)))

        // Reopen app, load Slot 2, and end the player's turn
        val reopenedVm = MonopolyViewModel(engine = MonopolyGameEngine(Random(17)), saveStorage = storage)
        assertTrue(reopenedVm.loadFromSlot(2))
        assertEquals(2, reopenedVm.uiState.value.activeSaveSlotId)
        assertEquals(1, reopenedVm.uiState.value.turnNumber)
        assertEquals(0, reopenedVm.uiState.value.currentPlayerIndex)

        reopenedVm.onEndTurnClicked()

        // Turn advanced in memory, but Slot 2 on disk must NOT be auto-overwritten
        assertEquals(2, reopenedVm.uiState.value.turnNumber)
        assertEquals(1, reopenedVm.uiState.value.currentPlayerIndex)
        val persistedBeforeQuickSave = SaveGameCodec.decode(storage.loadSlot(2)!!)
        assertNotNull(persistedBeforeQuickSave)
        assertEquals(1, persistedBeforeQuickSave.turnNumber)
        assertEquals(0, persistedBeforeQuickSave.currentPlayerIndex)

        // Pressing quick-save writes the updated Turn 2 state directly to Slot 2
        assertTrue(reopenedVm.quickSaveActiveSlot())
        val persistedAfterQuickSave = SaveGameCodec.decode(storage.loadSlot(2)!!)
        assertNotNull(persistedAfterQuickSave)
        assertEquals(2, persistedAfterQuickSave.turnNumber)
        assertEquals(1, persistedAfterQuickSave.currentPlayerIndex)
        assertEquals(TurnPhase.AWAITING_ROLL, persistedAfterQuickSave.turnPhase)
    }

    @Test
    fun codecPersistsAiPersonalitiesAndDefaultsLegacy10FieldPlayersToBalanced() {
        val engine = MonopolyGameEngine(Random(88))
        val configs = listOf(
            PlayerSetupConfig("Commander", PawnType.STARFIGHTER, isAi = false, aiPersonality = AiPersonality.BALANCED),
            PlayerSetupConfig("Vega-AI", PawnType.HOVER_DRONE, isAi = true, aiPersonality = AiPersonality.AGGRESSIVE),
            PlayerSetupConfig("Sentinel-AI", PawnType.QUANTUM_CORE, isAi = true, aiPersonality = AiPersonality.CONSERVATIVE),
            PlayerSetupConfig("Orion-AI", PawnType.MECH_WALKER, isAi = true, aiPersonality = AiPersonality.UPGRADER),
        )
        val state = engine.createNewGame(configs)
        val encoded = SaveGameCodec.encode(engine.exportSnapshot(state, slotId = 1))
        val decoded = SaveGameCodec.decode(encoded)

        assertNotNull(decoded)
        assertEquals(
            listOf(AiPersonality.BALANCED, AiPersonality.AGGRESSIVE, AiPersonality.CONSERVATIVE, AiPersonality.UPGRADER),
            decoded.players.map { it.aiPersonality },
        )

        // Strip the 11th field from every player= line to simulate an older save file
        val legacyEncoded = encoded.lineSequence().joinToString("\n") { line ->
            if (line.startsWith("player=")) {
                val payload = line.removePrefix("player=").split("|").take(10).joinToString("|")
                "player=$payload"
            } else {
                line
            }
        }
        val legacyDecoded = SaveGameCodec.decode(legacyEncoded)
        assertNotNull(legacyDecoded)
        assertEquals(4, legacyDecoded.players.size)
        assertTrue(legacyDecoded.players.all { it.aiPersonality == AiPersonality.BALANCED })
    }
}
