package com.example.davidsmonopoly.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.davidsmonopoly.model.GameUiState
import com.example.davidsmonopoly.model.PlayerSetupConfig
import com.example.davidsmonopoly.model.TurnPhase
import com.example.davidsmonopoly.storage.GameSaveStorage
import com.example.davidsmonopoly.storage.InMemoryGameSaveStorage
import com.example.davidsmonopoly.storage.SAVE_SLOT_COUNT
import com.example.davidsmonopoly.storage.SaveGameCodec
import com.example.davidsmonopoly.storage.SaveSlotSummary
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MonopolyViewModel(
    private val engine: MonopolyGameEngine = MonopolyGameEngine(),
    private val saveStorage: GameSaveStorage = InMemoryGameSaveStorage(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(GameUiState(saveSlots = loadAllSlotSummaries()))
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var activeTurnJob: Job? = null
    private var blackjackAnimationJob: Job? = null

    fun refreshSaveSlots() {
        val summaries = loadAllSlotSummaries()
        _uiState.update { it.copy(saveSlots = summaries) }
    }

    fun startNewGame(configs: List<PlayerSetupConfig>) {
        activeTurnJob?.cancel()
        blackjackAnimationJob?.cancel()
        val initial = engine.createNewGame(configs).copy(
            activeSaveSlotId = null,
            saveSlots = loadAllSlotSummaries(),
        )
        _uiState.value = initial
        scheduleAiTurnIfNeeded()
    }

    fun saveToSlot(slotId: Int): Boolean {
        val state = _uiState.value
        if (!state.isGameStarted || state.isMoving || state.activeBlackjackSession != null) return false
        return persistToSlot(slotId, showNotice = "Saved to Slot $slotId")
    }

    fun quickSaveActiveSlot(): Boolean {
        val slotId = _uiState.value.activeSaveSlotId ?: return false
        return saveToSlot(slotId)
    }

    fun loadFromSlot(slotId: Int): Boolean {
        val raw = saveStorage.loadSlot(slotId) ?: return false
        val snapshot = SaveGameCodec.decode(raw) ?: return false
        activeTurnJob?.cancel()
        blackjackAnimationJob?.cancel()
        val restored = engine.restoreSnapshot(snapshot).copy(
            saveSlots = loadAllSlotSummaries(),
        )
        _uiState.value = restored
        scheduleAiTurnIfNeeded()
        return true
    }

    fun deleteSaveSlot(slotId: Int) {
        saveStorage.deleteSlot(slotId)
        val summaries = loadAllSlotSummaries()
        _uiState.update { state ->
            state.copy(
                activeSaveSlotId = if (state.activeSaveSlotId == slotId) null else state.activeSaveSlotId,
                saveSlots = summaries,
                floatingNotice = if (state.isGameStarted) "Deleted Slot $slotId" else null,
            )
        }
    }

    fun saveAndReturnToSetup() {
        val slotId = _uiState.value.activeSaveSlotId
        if (slotId != null && _uiState.value.isGameStarted && !_uiState.value.isMoving) {
            persistToSlot(slotId, showNotice = null)
        }
        returnToSetup()
    }

    fun returnToSetup() {
        activeTurnJob?.cancel()
        blackjackAnimationJob?.cancel()
        _uiState.value = GameUiState(saveSlots = loadAllSlotSummaries())
    }

    fun inspectTile(tileIndex: Int?) {
        _uiState.update { it.copy(selectedInspectTileIndex = tileIndex) }
    }

    fun dismissTurnSummary() {
        if (_uiState.value.pendingTurnSummary == null) return
        _uiState.update { it.copy(pendingTurnSummary = null) }
        scheduleAiTurnIfNeeded()
    }

    fun toggleForceNextRollToBuyableProperty() {
        _uiState.update { state ->
            val nextEnabled = !state.forceNextHumanRollToBuyableProperty
            state.copy(
                forceNextHumanRollToBuyableProperty = nextEnabled,
                floatingNotice = if (nextEnabled) {
                    "Test armed: Next roll lands on a buyable property"
                } else {
                    "Test scenario cleared"
                },
            )
        }
    }

    fun requestCenterOnCurrentPlayer() {
        _uiState.update { state ->
            val currentPos = state.currentPlayer?.position ?: 0
            state.copy(
                cameraFocusRequestId = state.cameraFocusRequestId + 1,
                cameraFocusTileIndex = currentPos,
            )
        }
    }

    fun onPayStasisBail() {
        val state = _uiState.value
        val player = state.currentPlayer ?: return
        if (state.isMoving || state.turnPhase != TurnPhase.AWAITING_ROLL || player.isAi) return
        _uiState.value = engine.payStasisBail(state, player.id)
    }

    fun onUseStasisPass() {
        val state = _uiState.value
        val player = state.currentPlayer ?: return
        if (state.isMoving || state.turnPhase != TurnPhase.AWAITING_ROLL || player.isAi) return
        _uiState.value = engine.useStasisPass(state, player.id)
    }

    fun onRollDiceClicked() {
        val state = _uiState.value
        val player = state.currentPlayer ?: return
        if (state.isMoving || state.activeBlackjackSession != null || state.turnPhase != TurnPhase.AWAITING_ROLL || player.isAi) return
        launchRollSequence(player.id)
    }

    fun onOpenBlackjack() {
        val state = _uiState.value
        val player = state.currentPlayer ?: return
        _uiState.value = engine.openBlackjack(state, player.id)
    }

    fun onStartBlackjackHand(betAmount: Int) {
        val state = _uiState.value
        val player = state.currentPlayer ?: return
        val session = state.activeBlackjackSession ?: return
        if (session.phase != BlackjackPhase.BETTING || session.isAnimating) return

        val dealtState = engine.startBlackjackRound(
            state = state,
            playerId = player.id,
            betAmount = betAmount,
            settleImmediately = false,
        )
        val dealtSession = dealtState.activeBlackjackSession ?: return
        if (dealtSession.phase == BlackjackPhase.BETTING) return

        val initialCardsToFlip = buildList {
            dealtSession.hands.firstOrNull()?.cards?.let { addAll(it) }
            dealtSession.dealerCards.firstOrNull()?.let { add(it) }
        }
        _uiState.value = dealtState.copy(
            activeBlackjackSession = dealtSession.copy(
                revealedCards = emptySet(),
                visibleDealerCardCount = dealtSession.dealerCards.size.coerceAtMost(2),
                isAnimating = true,
                isSettled = false,
            ),
        )

        blackjackAnimationJob?.cancel()
        blackjackAnimationJob = viewModelScope.launch {
            delay(CARD_BACK_PAUSE_MS)
            updateBlackjackSession { s ->
                s.copy(revealedCards = s.revealedCards + initialCardsToFlip)
            }
            delay(CARD_FLIP_ANIM_MS)
            if (dealtSession.phase == BlackjackPhase.RESOLVED) {
                animateDealerRevealAndSettle(player.id)
            } else {
                updateBlackjackSession { s -> s.copy(isAnimating = false) }
            }
        }
    }

    fun onBlackjackHit() {
        val state = _uiState.value
        val player = state.currentPlayer ?: return
        val session = state.activeBlackjackSession ?: return
        if (session.phase != BlackjackPhase.PLAYER_TURN || session.isAnimating) return

        val prevRevealed = session.revealedCards
        val prevHandIndex = session.activeHandIndex
        val nextState = engine.blackjackHit(state, player.id, settleImmediately = false)
        val nextSession = nextState.activeBlackjackSession ?: return
        val drawnCard = nextSession.hands.getOrNull(prevHandIndex)?.cards?.lastOrNull() ?: return

        _uiState.value = nextState.copy(
            activeBlackjackSession = nextSession.copy(
                activeHandIndex = prevHandIndex,
                revealedCards = prevRevealed,
                visibleDealerCardCount = nextSession.dealerCards.size.coerceAtMost(2),
                isAnimating = true,
                isSettled = false,
            ),
        )

        blackjackAnimationJob?.cancel()
        blackjackAnimationJob = viewModelScope.launch {
            animatePlayerCardsThenContinue(
                playerId = player.id,
                cardsToReveal = listOf(drawnCard),
                targetHandIndex = nextSession.activeHandIndex,
                shouldResolveDealer = nextSession.phase == BlackjackPhase.RESOLVED,
            )
        }
    }

    fun onBlackjackStand() {
        val state = _uiState.value
        val player = state.currentPlayer ?: return
        val session = state.activeBlackjackSession ?: return
        if (session.phase != BlackjackPhase.PLAYER_TURN || session.isAnimating) return

        val prevRevealed = session.revealedCards
        val nextState = engine.blackjackStand(state, player.id, settleImmediately = false)
        val nextSession = nextState.activeBlackjackSession ?: return

        if (nextSession.phase == BlackjackPhase.PLAYER_TURN) {
            _uiState.value = nextState.copy(
                activeBlackjackSession = nextSession.copy(
                    revealedCards = prevRevealed,
                    visibleDealerCardCount = nextSession.dealerCards.size.coerceAtMost(2),
                    isAnimating = false,
                    isSettled = false,
                ),
            )
            return
        }

        _uiState.value = nextState.copy(
            activeBlackjackSession = nextSession.copy(
                revealedCards = prevRevealed,
                visibleDealerCardCount = nextSession.dealerCards.size.coerceAtMost(2),
                isAnimating = true,
                isSettled = false,
            ),
        )

        blackjackAnimationJob?.cancel()
        blackjackAnimationJob = viewModelScope.launch {
            animateDealerRevealAndSettle(player.id)
        }
    }

    fun onBlackjackDoubleDown() {
        val state = _uiState.value
        val player = state.currentPlayer ?: return
        val session = state.activeBlackjackSession ?: return
        if (session.phase != BlackjackPhase.PLAYER_TURN || session.isAnimating) return

        val prevRevealed = session.revealedCards
        val prevHandIndex = session.activeHandIndex
        val nextState = engine.blackjackDoubleDown(state, player.id, settleImmediately = false)
        if (nextState === state) return
        val nextSession = nextState.activeBlackjackSession ?: return
        val drawnCard = nextSession.hands.getOrNull(prevHandIndex)?.cards?.lastOrNull() ?: return

        _uiState.value = nextState.copy(
            activeBlackjackSession = nextSession.copy(
                activeHandIndex = prevHandIndex,
                revealedCards = prevRevealed,
                visibleDealerCardCount = nextSession.dealerCards.size.coerceAtMost(2),
                isAnimating = true,
                isSettled = false,
            ),
        )

        blackjackAnimationJob?.cancel()
        blackjackAnimationJob = viewModelScope.launch {
            animatePlayerCardsThenContinue(
                playerId = player.id,
                cardsToReveal = listOf(drawnCard),
                targetHandIndex = nextSession.activeHandIndex,
                shouldResolveDealer = nextSession.phase == BlackjackPhase.RESOLVED,
            )
        }
    }

    fun onBlackjackSplit() {
        val state = _uiState.value
        val player = state.currentPlayer ?: return
        val session = state.activeBlackjackSession ?: return
        if (session.phase != BlackjackPhase.PLAYER_TURN || session.isAnimating) return

        val prevRevealed = session.revealedCards
        val prevHandIndex = session.activeHandIndex
        val nextState = engine.blackjackSplit(state, player.id, settleImmediately = false)
        if (nextState === state) return
        val nextSession = nextState.activeBlackjackSession ?: return
        val newCards = listOfNotNull(
            nextSession.hands.getOrNull(prevHandIndex)?.cards?.lastOrNull(),
            nextSession.hands.getOrNull(prevHandIndex + 1)?.cards?.lastOrNull(),
        )

        _uiState.value = nextState.copy(
            activeBlackjackSession = nextSession.copy(
                activeHandIndex = prevHandIndex,
                revealedCards = prevRevealed,
                visibleDealerCardCount = nextSession.dealerCards.size.coerceAtMost(2),
                isAnimating = true,
                isSettled = false,
            ),
        )

        blackjackAnimationJob?.cancel()
        blackjackAnimationJob = viewModelScope.launch {
            animatePlayerCardsThenContinue(
                playerId = player.id,
                cardsToReveal = newCards,
                targetHandIndex = nextSession.activeHandIndex,
                shouldResolveDealer = nextSession.phase == BlackjackPhase.RESOLVED,
            )
        }
    }

    fun onCloseBlackjack() {
        val session = _uiState.value.activeBlackjackSession ?: return
        if (!session.canDismiss) return
        blackjackAnimationJob?.cancel()
        _uiState.value = engine.closeBlackjack(_uiState.value)
    }

    private suspend fun animatePlayerCardsThenContinue(
        playerId: Int,
        cardsToReveal: List<PlayingCard>,
        targetHandIndex: Int,
        shouldResolveDealer: Boolean,
    ) {
        delay(CARD_BACK_PAUSE_MS)
        updateBlackjackSession { s ->
            s.copy(revealedCards = s.revealedCards + cardsToReveal)
        }
        delay(CARD_FLIP_ANIM_MS)
        updateBlackjackSession { s ->
            s.copy(activeHandIndex = targetHandIndex)
        }
        if (shouldResolveDealer) {
            animateDealerRevealAndSettle(playerId)
        } else {
            updateBlackjackSession { s -> s.copy(isAnimating = false) }
        }
    }

    private suspend fun animateDealerRevealAndSettle(playerId: Int) {
        val currentSession = _uiState.value.activeBlackjackSession ?: return
        val dealerCards = currentSession.dealerCards

        // Flip dealer's face-down hole card first
        if (dealerCards.size >= 2 && dealerCards[1] !in currentSession.revealedCards) {
            delay(CARD_BACK_PAUSE_MS)
            updateBlackjackSession { s ->
                s.copy(revealedCards = s.revealedCards + dealerCards[1])
            }
            delay(CARD_FLIP_ANIM_MS)
        }

        // Deal and flip each subsequent dealer hit card one by one
        for (idx in 2 until dealerCards.size) {
            val nextCard = dealerCards[idx]
            updateBlackjackSession { s ->
                s.copy(visibleDealerCardCount = idx + 1)
            }
            delay(CARD_BACK_PAUSE_MS)
            updateBlackjackSession { s ->
                s.copy(revealedCards = s.revealedCards + nextCard)
            }
            delay(CARD_FLIP_ANIM_MS)
        }

        _uiState.value = engine.settleBlackjackIfResolved(_uiState.value, playerId)
    }

    private fun updateBlackjackSession(transform: (BlackjackSession) -> BlackjackSession) {
        _uiState.update { state ->
            val current = state.activeBlackjackSession ?: return@update state
            state.copy(activeBlackjackSession = transform(current))
        }
    }

    fun onBuyOfferedProperty() {
        val state = _uiState.value
        val player = state.currentPlayer ?: return
        if (state.turnPhase != TurnPhase.OFFER_PURCHASE || player.isAi) return
        _uiState.value = engine.buyOfferedProperty(state, player.id)
    }

    fun onDeclineOfferedProperty() {
        val state = _uiState.value
        val player = state.currentPlayer ?: return
        if (state.turnPhase != TurnPhase.OFFER_PURCHASE || player.isAi) return
        _uiState.value = engine.declineOfferedProperty(state, player.id)
    }

    fun onConfirmEventCard() {
        val state = _uiState.value
        val player = state.currentPlayer ?: return
        if (state.turnPhase != TurnPhase.SHOWING_EVENT_CARD || player.isAi) return
        activeTurnJob?.cancel()
        activeTurnJob = viewModelScope.launch {
            resolveEventCardAndFollowUp(player.id)
        }
    }

    fun onUpgradeProperty(tileIndex: Int) {
        val state = _uiState.value
        val player = state.currentPlayer ?: return
        if (state.isMoving || player.isAi || state.turnPhase == TurnPhase.GAME_OVER) return
        _uiState.value = engine.upgradeProperty(state, player.id, tileIndex)
    }

    fun onDowngradeProperty(tileIndex: Int) {
        val state = _uiState.value
        val player = state.currentPlayer ?: return
        if (state.isMoving || player.isAi || state.turnPhase == TurnPhase.GAME_OVER) return
        _uiState.value = engine.downgradeProperty(state, player.id, tileIndex)
    }

    fun onEndTurnClicked() {
        val state = _uiState.value
        val player = state.currentPlayer ?: return
        if (state.isMoving || state.activeBlackjackSession != null || state.turnPhase != TurnPhase.TURN_COMPLETE || player.isAi) return
        _uiState.value = engine.advanceToNextPlayer(state)
        scheduleAiTurnIfNeeded()
    }

    private fun launchRollSequence(playerId: Int) {
        activeTurnJob?.cancel()
        activeTurnJob = viewModelScope.launch {
            executeRollAndMove(playerId)
        }
    }

    private suspend fun executeRollAndMove(playerId: Int) {
        val rawState = _uiState.value
        val player = rawState.players.firstOrNull { it.id == playerId } ?: return

        val shouldForceBuyable = !player.isAi && rawState.forceNextHumanRollToBuyableProperty
        val forcedDice = if (shouldForceBuyable) {
            engine.findDiceForBuyableProperty(rawState, playerId)
        } else {
            null
        }
        val startState = if (shouldForceBuyable) {
            rawState.copy(forceNextHumanRollToBuyableProperty = false)
        } else {
            rawState
        }

        val (d1, d2) = forcedDice ?: engine.rollDice()
        val total = d1 + d2
        val isDoubles = d1 == d2

        // Handle player currently detained in Stasis Bay
        if (player.inStasis) {
            if (isDoubles) {
                val freedPlayer = player.copy(inStasis = false, stasisTurns = 0)
                val updated = engine.appendLog(
                    startState.copy(
                        players = startState.players.map { if (it.id == playerId) freedPlayer else it },
                        lastDice = d1 to d2,
                        isMoving = true,
                        turnPhase = TurnPhase.MOVING,
                        statusBanner = "${player.name} rolled doubles ($d1+$d2) and broke out of Stasis!",
                        floatingNotice = "Doubles! Released!",
                    ),
                    "${player.name} rolled doubles ($d1+$d2) to escape Stasis Bay!",
                    player.pawn.color,
                )
                _uiState.value = updated
                walkStepsWithDelay(playerId = playerId, steps = total, direction = 1, awardStartBonus = true)
                val outcome = engine.resolveLanding(_uiState.value, playerId)
                _uiState.value = outcome.state.copy(isMoving = false)
                return
            } else {
                val nextTurns = player.stasisTurns + 1
                if (nextTurns >= 3) {
                    val paidBail = engine.payStasisBail(startState, playerId)
                    val released = paidBail.players.first { it.id == playerId }.copy(inStasis = false, stasisTurns = 0)
                    _uiState.value = paidBail.copy(
                        players = paidBail.players.map { if (it.id == playerId) released else it },
                        lastDice = d1 to d2,
                        isMoving = true,
                        turnPhase = TurnPhase.MOVING,
                        statusBanner = "${player.name} served 3 turns in Stasis — advancing $total!",
                    )
                    walkStepsWithDelay(playerId = playerId, steps = total, direction = 1, awardStartBonus = true)
                    val outcome = engine.resolveLanding(_uiState.value, playerId)
                    _uiState.value = outcome.state.copy(isMoving = false)
                    return
                } else {
                    val updatedPlayer = player.copy(stasisTurns = nextTurns)
                    _uiState.value = engine.appendLog(
                        startState.copy(
                            players = startState.players.map { if (it.id == playerId) updatedPlayer else it },
                            lastDice = d1 to d2,
                            turnPhase = TurnPhase.TURN_COMPLETE,
                            hasRolledThisTurn = true,
                            statusBanner = "${player.name} rolled $d1+$d2 — still in Stasis (turn $nextTurns/3).",
                        ),
                        "${player.name} rolled $d1+$d2 and remained in Stasis Bay ($nextTurns/3).",
                        player.pawn.color,
                    )
                    return
                }
            }
        }

        // Standard movement outside Stasis (no extra turns on doubles)
        _uiState.value = engine.appendLog(
            startState.copy(
                lastDice = d1 to d2,
                isMoving = true,
                turnPhase = TurnPhase.MOVING,
                floatingNotice = null,
                statusBanner = "${player.name} rolled $d1 + $d2 = $total",
            ),
            "${player.name} rolled $d1 + $d2 = $total.",
            player.pawn.color,
        )

        // Slight pause so the camera smoothly centers on the pawn before the first step
        delay(PRE_MOVE_LOCK_DELAY_MS)
        walkStepsWithDelay(playerId = playerId, steps = total, direction = 1, awardStartBonus = true)

        val outcome = engine.resolveLanding(_uiState.value, playerId)
        _uiState.value = outcome.state.copy(isMoving = false)
    }

    private suspend fun walkStepsWithDelay(
        playerId: Int,
        steps: Int,
        direction: Int,
        awardStartBonus: Boolean,
    ) {
        if (steps <= 0) return
        repeat(steps) {
            _uiState.value = engine.stepPlayerOneTile(
                state = _uiState.value,
                playerId = playerId,
                direction = direction,
                awardStartBonus = awardStartBonus,
            )
            delay(STEP_DELAY_MS)
        }
    }

    private suspend fun resolveEventCardAndFollowUp(playerId: Int) {
        val outcome = engine.applyActiveEventCard(_uiState.value, playerId)
        _uiState.value = outcome.state
        val followUp = outcome.followUp
        if (followUp != null && !followUp.instantTeleportToStasis && followUp.steps > 0) {
            delay(PRE_MOVE_LOCK_DELAY_MS)
            walkStepsWithDelay(
                playerId = playerId,
                steps = followUp.steps,
                direction = followUp.direction,
                awardStartBonus = followUp.awardStartBonus,
            )
            val landing = engine.resolveLanding(_uiState.value, playerId)
            _uiState.value = landing.state.copy(isMoving = false)
        } else {
            _uiState.update { it.copy(isMoving = false) }
        }
    }

    private fun scheduleAiTurnIfNeeded() {
        val state = _uiState.value
        val current = state.currentPlayer ?: return
        if (!state.isGameStarted || !current.isAi || state.turnPhase == TurnPhase.GAME_OVER) return
        if (state.pendingTurnSummary != null) return

        activeTurnJob?.cancel()
        activeTurnJob = viewModelScope.launch {
            runAiTurnLoop(current.id)
        }
    }

    private suspend fun runAiTurnLoop(aiPlayerId: Int) {
        while (true) {
            val state = _uiState.value
            val ai = state.currentPlayer ?: return
            if (ai.id != aiPlayerId || !ai.isAi || state.turnPhase == TurnPhase.GAME_OVER) return

            delay(AI_THINK_DELAY_MS)

            when (state.turnPhase) {
                TurnPhase.AWAITING_ROLL -> {
                    if (ai.inStasis) {
                        if (ai.stasisPassCount > 0) {
                            _uiState.value = engine.useStasisPass(_uiState.value, aiPlayerId)
                            delay(AI_ACTION_DELAY_MS)
                        } else if (engine.shouldAiPayStasisBail(ai)) {
                            _uiState.value = engine.payStasisBail(_uiState.value, aiPlayerId)
                            delay(AI_ACTION_DELAY_MS)
                        }
                    }
                    executeRollAndMove(aiPlayerId)
                }

                TurnPhase.OFFER_PURCHASE -> {
                    val offered = state.offeredPropertyTileIndex
                    if (offered != null && engine.shouldAiBuyProperty(state, aiPlayerId, offered)) {
                        _uiState.value = engine.buyOfferedProperty(state, aiPlayerId)
                    } else {
                        _uiState.value = engine.declineOfferedProperty(state, aiPlayerId)
                    }
                }

                TurnPhase.SHOWING_EVENT_CARD -> {
                    delay(AI_CARD_READ_DELAY_MS)
                    resolveEventCardAndFollowUp(aiPlayerId)
                }

                TurnPhase.TURN_COMPLETE -> {
                    // AI considers individual property upgrades based on its personality archetype
                    repeat(engine.aiMaxUpgradesPerTurn(ai)) {
                        val currentState = _uiState.value
                        val upgradeTarget = engine.chooseAiUpgradeTileIndex(currentState, aiPlayerId) ?: return@repeat
                        delay(AI_ACTION_DELAY_MS)
                        _uiState.value = engine.upgradeProperty(_uiState.value, aiPlayerId, upgradeTarget)
                    }
                    delay(AI_ACTION_DELAY_MS)
                    _uiState.value = engine.advanceToNextPlayer(_uiState.value)
                    if (_uiState.value.pendingTurnSummary != null) {
                        return
                    }
                    val nextPlayer = _uiState.value.currentPlayer
                    if (nextPlayer != null && nextPlayer.isAi && _uiState.value.turnPhase != TurnPhase.GAME_OVER) {
                        runAiTurnLoop(nextPlayer.id)
                    }
                    return
                }

                TurnPhase.MOVING, TurnPhase.GAME_OVER -> return
            }
        }
    }

    private fun persistToSlot(slotId: Int, showNotice: String?): Boolean {
        val state = _uiState.value
        if (!state.isGameStarted) return false
        val snapshot = engine.exportSnapshot(state, slotId = slotId)
        val encoded = SaveGameCodec.encode(snapshot)
        val ok = saveStorage.saveSlot(slotId, encoded)
        if (ok) {
            val updatedSlots = loadAllSlotSummaries()
            _uiState.update { current ->
                current.copy(
                    activeSaveSlotId = slotId,
                    saveSlots = updatedSlots,
                    floatingNotice = showNotice ?: current.floatingNotice,
                )
            }
        }
        return ok
    }

    private fun loadAllSlotSummaries(): Map<Int, SaveSlotSummary> {
        val result = mutableMapOf<Int, SaveSlotSummary>()
        for (slotId in 1..SAVE_SLOT_COUNT) {
            val raw = saveStorage.loadSlot(slotId) ?: continue
            val snapshot = SaveGameCodec.decode(raw) ?: continue
            result[slotId] = snapshot.toSummary()
        }
        return result
    }

    companion object {
        const val STEP_DELAY_MS = 320L
        const val PRE_MOVE_LOCK_DELAY_MS = 220L
        const val CARD_BACK_PAUSE_MS = 1500L
        const val CARD_FLIP_ANIM_MS = 480L
        private const val AI_THINK_DELAY_MS = 550L
        private const val AI_ACTION_DELAY_MS = 500L
        private const val AI_CARD_READ_DELAY_MS = CARD_BACK_PAUSE_MS + CARD_FLIP_ANIM_MS + 1100L
    }
}
