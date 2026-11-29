package com.example.davidsmonopoly.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.davidsmonopoly.data.BoardCatalog
import com.example.davidsmonopoly.getPlatform
import com.example.davidsmonopoly.model.AiPersonality
import com.example.davidsmonopoly.model.GameUiState
import com.example.davidsmonopoly.model.PawnType
import com.example.davidsmonopoly.model.PlayerSetupConfig
import com.example.davidsmonopoly.model.TurnPhase
import com.example.davidsmonopoly.multiplayer.ClientMessage
import com.example.davidsmonopoly.multiplayer.ConnectionStatus
import com.example.davidsmonopoly.multiplayer.FirestoreMultiplayerTransport
import com.example.davidsmonopoly.multiplayer.LobbyCodeGenerator
import com.example.davidsmonopoly.multiplayer.MultiplayerTransport
import com.example.davidsmonopoly.multiplayer.OnlineGameAction
import com.example.davidsmonopoly.multiplayer.OnlineGameSyncPayload
import com.example.davidsmonopoly.multiplayer.OnlineSessionState
import com.example.davidsmonopoly.multiplayer.ServerMessage
import com.example.davidsmonopoly.storage.GameSaveStorage
import com.example.davidsmonopoly.storage.InMemoryGameSaveStorage
import com.example.davidsmonopoly.storage.SAVE_SLOT_COUNT
import com.example.davidsmonopoly.storage.SaveGameCodec
import com.example.davidsmonopoly.storage.SaveSlotSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
    private val multiplayerTransport: MultiplayerTransport = FirestoreMultiplayerTransport(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(GameUiState(saveSlots = loadAllSlotSummaries()))
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var activeTurnJob: Job? = null
    private var blackjackAnimationJob: Job? = null

    private var latestReceivedTurnSummarySeq: Long = 0L
    private var lastDismissedTurnSummarySeq: Long = 0L

    private val eventCardById by lazy {
        (BoardCatalog.createSignalDeck() + BoardCatalog.createAnomalyDeck()).associateBy { it.id }
    }

    init {
        viewModelScope.launch {
            multiplayerTransport.connectionStatus.collect { status ->
                _uiState.update { state ->
                    val session = state.onlineSession ?: return@update state
                    val err = if (status == ConnectionStatus.ERROR) {
                        multiplayerTransport.lastError.value ?: session.errorMessage
                    } else if (status == ConnectionStatus.CONNECTED) {
                        session.errorMessage
                    } else {
                        session.errorMessage
                    }
                    state.copy(
                        onlineSession = session.copy(
                            connectionStatus = status,
                            errorMessage = err,
                        ),
                    )
                }
            }
        }
        viewModelScope.launch {
            multiplayerTransport.incoming.collect { message ->
                handleServerMessage(message)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeTurnJob?.cancel()
        blackjackAnimationJob?.cancel()
        CoroutineScope(Dispatchers.Default).launch {
            runCatching { multiplayerTransport.disconnect() }
        }
    }

    // --- Online Multiplayer Lobby & Connection API ---

    fun openOnlineLobby(defaultServerUrl: String = getPlatform().defaultServerUrl) {
        _uiState.update { state ->
            val session = state.onlineSession ?: OnlineSessionState(serverUrl = defaultServerUrl)
            state.copy(
                isOnlineLobbyOpen = true,
                onlineSession = session,
            )
        }
    }

    fun closeOnlineLobby() {
        leaveOnlineSession()
    }

    fun clearOnlineError() {
        _uiState.update { state ->
            val session = state.onlineSession ?: return@update state
            state.copy(onlineSession = session.copy(errorMessage = null))
        }
    }

    fun createOnlineLobby(serverUrl: String, displayName: String) {
        val trimmedUrl = serverUrl.trim().ifEmpty { getPlatform().defaultServerUrl }
        val trimmedName = displayName.trim().ifEmpty { "Commander" }
        activeTurnJob?.cancel()
        blackjackAnimationJob?.cancel()
        latestReceivedTurnSummarySeq = 0L
        lastDismissedTurnSummarySeq = 0L

        _uiState.update { state ->
            state.copy(
                isOnlineLobbyOpen = true,
                onlineSession = OnlineSessionState(
                    serverUrl = trimmedUrl,
                    connectionStatus = ConnectionStatus.CONNECTING,
                    errorMessage = null,
                ),
            )
        }

        viewModelScope.launch {
            val ok = multiplayerTransport.connect(trimmedUrl)
            if (ok) {
                multiplayerTransport.send(ClientMessage.CreateLobby(displayName = trimmedName))
            } else {
                val err = multiplayerTransport.lastError.value ?: "Could not connect to $trimmedUrl"
                _uiState.update { state ->
                    val s = state.onlineSession ?: OnlineSessionState(serverUrl = trimmedUrl)
                    state.copy(
                        onlineSession = s.copy(
                            connectionStatus = ConnectionStatus.ERROR,
                            errorMessage = err,
                        ),
                    )
                }
            }
        }
    }

    fun joinOnlineLobby(serverUrl: String, roomCode: String, displayName: String) {
        val trimmedUrl = serverUrl.trim().ifEmpty { getPlatform().defaultServerUrl }
        val normalizedCode = LobbyCodeGenerator.normalize(roomCode)
        val trimmedName = displayName.trim().ifEmpty { "Pilot" }

        if (normalizedCode.length != LobbyCodeGenerator.CODE_LENGTH) {
            _uiState.update { state ->
                val s = state.onlineSession ?: OnlineSessionState(serverUrl = trimmedUrl)
                state.copy(
                    isOnlineLobbyOpen = true,
                    onlineSession = s.copy(
                        serverUrl = trimmedUrl,
                        errorMessage = "Enter a 6-character lobby code.",
                    ),
                )
            }
            return
        }

        activeTurnJob?.cancel()
        blackjackAnimationJob?.cancel()
        latestReceivedTurnSummarySeq = 0L
        lastDismissedTurnSummarySeq = 0L

        _uiState.update { state ->
            state.copy(
                isOnlineLobbyOpen = true,
                onlineSession = OnlineSessionState(
                    serverUrl = trimmedUrl,
                    roomCode = normalizedCode,
                    connectionStatus = ConnectionStatus.CONNECTING,
                    errorMessage = null,
                ),
            )
        }

        viewModelScope.launch {
            val ok = multiplayerTransport.connect(trimmedUrl)
            if (ok) {
                multiplayerTransport.send(
                    ClientMessage.JoinLobby(
                        roomCode = normalizedCode,
                        displayName = trimmedName,
                    ),
                )
            } else {
                val err = multiplayerTransport.lastError.value ?: "Could not connect to $trimmedUrl"
                _uiState.update { state ->
                    val s = state.onlineSession ?: OnlineSessionState(serverUrl = trimmedUrl)
                    state.copy(
                        onlineSession = s.copy(
                            connectionStatus = ConnectionStatus.ERROR,
                            errorMessage = err,
                        ),
                    )
                }
            }
        }
    }

    fun reconnectOnlineSession() {
        val session = _uiState.value.onlineSession ?: return
        if (session.roomCode.isEmpty() || session.clientId.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                onlineSession = session.copy(
                    connectionStatus = ConnectionStatus.RECONNECTING,
                    errorMessage = null,
                ),
            )
        }
        viewModelScope.launch {
            val ok = multiplayerTransport.connect(session.serverUrl)
            if (ok) {
                multiplayerTransport.send(
                    ClientMessage.Reconnect(
                        roomCode = session.roomCode,
                        clientId = session.clientId,
                    ),
                )
            } else {
                val err = multiplayerTransport.lastError.value ?: "Reconnection failed"
                _uiState.update { state ->
                    val s = state.onlineSession ?: return@update state
                    state.copy(
                        onlineSession = s.copy(
                            connectionStatus = ConnectionStatus.ERROR,
                            errorMessage = err,
                        ),
                    )
                }
            }
        }
    }

    fun updateOnlineProfile(displayName: String, pawn: PawnType) {
        sendClientMessage(ClientMessage.UpdateProfile(displayName = displayName, pawn = pawn))
    }

    fun setOnlineReady(isReady: Boolean) {
        sendClientMessage(ClientMessage.SetReady(isReady = isReady))
    }

    fun addOnlineAiBot(name: String, pawn: PawnType, personality: AiPersonality) {
        sendClientMessage(ClientMessage.AddAiBot(name = name, pawn = pawn, personality = personality))
    }

    fun updateOnlineAiBot(botId: String, name: String, pawn: PawnType, personality: AiPersonality) {
        sendClientMessage(
            ClientMessage.UpdateAiBot(
                botId = botId,
                name = name,
                pawn = pawn,
                personality = personality,
            ),
        )
    }

    fun removeOnlineAiBot(botId: String) {
        sendClientMessage(ClientMessage.RemoveAiBot(botId = botId))
    }

    fun startOnlineMatch() {
        sendClientMessage(ClientMessage.StartMatch)
    }

    fun leaveOnlineSession() {
        activeTurnJob?.cancel()
        blackjackAnimationJob?.cancel()
        latestReceivedTurnSummarySeq = 0L
        lastDismissedTurnSummarySeq = 0L
        viewModelScope.launch {
            runCatching { multiplayerTransport.send(ClientMessage.LeaveLobby) }
            runCatching { multiplayerTransport.disconnect() }
        }
        _uiState.value = GameUiState(saveSlots = loadAllSlotSummaries())
    }

    private fun sendClientMessage(message: ClientMessage) {
        viewModelScope.launch {
            val ok = multiplayerTransport.send(message)
            if (!ok) {
                _uiState.update { state ->
                    val s = state.onlineSession ?: return@update state
                    state.copy(
                        onlineSession = s.copy(
                            errorMessage = multiplayerTransport.lastError.value ?: "Not connected to server.",
                        ),
                    )
                }
            }
        }
    }

    private fun sendOnlineAction(action: OnlineGameAction) {
        sendClientMessage(ClientMessage.GameAction(action))
    }

    private fun handleServerMessage(message: ServerMessage) {
        when (message) {
            is ServerMessage.SessionAssigned -> {
                _uiState.update { state ->
                    val session = state.onlineSession ?: OnlineSessionState(serverUrl = getPlatform().defaultServerUrl)
                    state.copy(
                        onlineSession = session.copy(
                            clientId = message.clientId,
                            roomCode = message.roomCode,
                            connectionStatus = ConnectionStatus.CONNECTED,
                            errorMessage = null,
                        ),
                    )
                }
            }

            is ServerMessage.LobbyUpdated -> {
                _uiState.update { state ->
                    val session = state.onlineSession ?: OnlineSessionState(serverUrl = getPlatform().defaultServerUrl)
                    val localSeat = message.lobby.memberById(session.clientId)?.seatPlayerId ?: session.localPlayerId
                    state.copy(
                        onlineSession = session.copy(
                            roomCode = message.lobby.code,
                            localPlayerId = localSeat,
                            lobby = message.lobby,
                            connectionStatus = ConnectionStatus.CONNECTED,
                            errorMessage = null,
                        ),
                    )
                }
            }

            is ServerMessage.GameSync -> {
                applyOnlineGameSync(message.payload)
            }

            is ServerMessage.ErrorNotice -> {
                _uiState.update { state ->
                    val session = state.onlineSession
                    state.copy(
                        onlineSession = session?.copy(errorMessage = message.message),
                        floatingNotice = if (state.isGameStarted) message.message else state.floatingNotice,
                    )
                }
            }

            is ServerMessage.LobbyClosed -> {
                _uiState.update { state ->
                    val session = state.onlineSession
                    state.copy(
                        isGameStarted = false,
                        isOnlineLobbyOpen = true,
                        onlineSession = session?.copy(
                            lobby = null,
                            connectionStatus = ConnectionStatus.DISCONNECTED,
                            errorMessage = message.reason,
                        ),
                    )
                }
            }
        }
    }

    private fun applyOnlineGameSync(payload: OnlineGameSyncPayload) {
        if (payload.completedTurnSummarySeq > latestReceivedTurnSummarySeq) {
            latestReceivedTurnSummarySeq = payload.completedTurnSummarySeq
        }

        _uiState.update { prev ->
            val tiles = prev.tiles.ifEmpty { BoardCatalog.createBoardTiles() }
            val activeEventCard = payload.activeEventCardId?.let { eventCardById[it] }
            val showSummary = if (
                payload.completedTurnSummary != null &&
                payload.completedTurnSummarySeq > lastDismissedTurnSummarySeq &&
                payload.turnPhase != TurnPhase.GAME_OVER
            ) {
                payload.completedTurnSummary
            } else {
                null
            }

            val turnOrLaunchChanged = !prev.isGameStarted || prev.currentPlayerIndex != payload.currentPlayerIndex
            val focusPos = payload.players.getOrNull(payload.currentPlayerIndex)?.position ?: prev.cameraFocusTileIndex
            val nextFocusId = if (turnOrLaunchChanged) prev.cameraFocusRequestId + 1L else prev.cameraFocusRequestId

            val updatedSession = prev.onlineSession?.copy(
                connectedPlayerIds = payload.connectedPlayerIds,
                errorMessage = null,
            )

            prev.copy(
                isGameStarted = true,
                isOnlineLobbyOpen = false,
                turnNumber = payload.turnNumber,
                tiles = tiles,
                players = payload.players,
                currentPlayerIndex = payload.currentPlayerIndex,
                ownerships = payload.ownerships,
                lastDice = payload.lastDice,
                hasRolledThisTurn = payload.hasRolledThisTurn,
                hasPlayedBlackjackThisTurn = payload.hasPlayedBlackjackThisTurn,
                turnPhase = payload.turnPhase,
                isMoving = payload.isMoving,
                activeEventCard = activeEventCard,
                offeredPropertyTileIndex = payload.offeredPropertyTileIndex,
                statusBanner = payload.statusBanner,
                floatingNotice = payload.floatingNotice,
                logs = payload.logs,
                winnerId = payload.winnerId,
                activeBlackjackSession = payload.activeBlackjackSession,
                pendingTurnSummary = showSummary,
                cameraFocusRequestId = nextFocusId,
                cameraFocusTileIndex = focusPos,
                onlineSession = updatedSession,
            )
        }
    }

    // --- Offline Local Save & Setup API ---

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
        if (state.isOnlineGame || !state.isGameStarted || state.isMoving || state.activeBlackjackSession != null) return false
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
        if (_uiState.value.isOnlineGame) {
            leaveOnlineSession()
            return
        }
        val slotId = _uiState.value.activeSaveSlotId
        if (slotId != null && _uiState.value.isGameStarted && !_uiState.value.isMoving) {
            persistToSlot(slotId, showNotice = null)
        }
        returnToSetup()
    }

    fun returnToSetup() {
        if (_uiState.value.isOnlineGame) {
            leaveOnlineSession()
            return
        }
        activeTurnJob?.cancel()
        blackjackAnimationJob?.cancel()
        _uiState.value = GameUiState(saveSlots = loadAllSlotSummaries())
    }

    fun inspectTile(tileIndex: Int?) {
        _uiState.update { it.copy(selectedInspectTileIndex = tileIndex) }
    }

    fun dismissTurnSummary() {
        val state = _uiState.value
        if (state.pendingTurnSummary == null) return
        if (state.isOnlineGame) {
            lastDismissedTurnSummarySeq = latestReceivedTurnSummarySeq
            _uiState.update { it.copy(pendingTurnSummary = null) }
            return
        }
        _uiState.update { it.copy(pendingTurnSummary = null) }
        scheduleAiTurnIfNeeded()
    }

    fun toggleForceNextRollToBuyableProperty() {
        if (_uiState.value.isOnlineGame) return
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
        if (state.isOnlineGame) {
            if (!state.isLocalPlayersTurn || state.isMoving || state.turnPhase != TurnPhase.AWAITING_ROLL) return
            sendOnlineAction(OnlineGameAction.PayStasisBail)
            return
        }
        val player = state.currentPlayer ?: return
        if (state.isMoving || state.turnPhase != TurnPhase.AWAITING_ROLL || player.isAi) return
        _uiState.value = engine.payStasisBail(state, player.id)
    }

    fun onUseStasisPass() {
        val state = _uiState.value
        if (state.isOnlineGame) {
            if (!state.isLocalPlayersTurn || state.isMoving || state.turnPhase != TurnPhase.AWAITING_ROLL) return
            sendOnlineAction(OnlineGameAction.UseStasisPass)
            return
        }
        val player = state.currentPlayer ?: return
        if (state.isMoving || state.turnPhase != TurnPhase.AWAITING_ROLL || player.isAi) return
        _uiState.value = engine.useStasisPass(state, player.id)
    }

    fun onRollDiceClicked() {
        val state = _uiState.value
        if (state.isOnlineGame) {
            if (!state.isLocalPlayersTurn || state.isMoving || state.activeBlackjackSession != null || state.turnPhase != TurnPhase.AWAITING_ROLL) return
            sendOnlineAction(OnlineGameAction.RollDice)
            return
        }
        val player = state.currentPlayer ?: return
        if (state.isMoving || state.activeBlackjackSession != null || state.turnPhase != TurnPhase.AWAITING_ROLL || player.isAi) return
        launchRollSequence(player.id)
    }

    fun onOpenBlackjack() {
        val state = _uiState.value
        if (state.isOnlineGame) {
            if (!state.isLocalPlayersTurn || state.isMoving || state.activeBlackjackSession != null) return
            sendOnlineAction(OnlineGameAction.OpenBlackjack)
            return
        }
        val player = state.currentPlayer ?: return
        _uiState.value = engine.openBlackjack(state, player.id)
    }

    fun onStartBlackjackHand(betAmount: Int) {
        val state = _uiState.value
        val session = state.activeBlackjackSession ?: return
        if (session.phase != BlackjackPhase.BETTING || session.isAnimating) return
        if (state.isOnlineGame) {
            if (!state.isLocalPlayersTurn) return
            sendOnlineAction(OnlineGameAction.StartBlackjackHand(betAmount))
            return
        }
        val player = state.currentPlayer ?: return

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
        val session = state.activeBlackjackSession ?: return
        if (session.phase != BlackjackPhase.PLAYER_TURN || session.isAnimating) return
        if (state.isOnlineGame) {
            if (!state.isLocalPlayersTurn) return
            sendOnlineAction(OnlineGameAction.BlackjackHit)
            return
        }
        val player = state.currentPlayer ?: return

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
        val session = state.activeBlackjackSession ?: return
        if (session.phase != BlackjackPhase.PLAYER_TURN || session.isAnimating) return
        if (state.isOnlineGame) {
            if (!state.isLocalPlayersTurn) return
            sendOnlineAction(OnlineGameAction.BlackjackStand)
            return
        }
        val player = state.currentPlayer ?: return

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
        val session = state.activeBlackjackSession ?: return
        if (session.phase != BlackjackPhase.PLAYER_TURN || session.isAnimating) return
        if (state.isOnlineGame) {
            if (!state.isLocalPlayersTurn) return
            sendOnlineAction(OnlineGameAction.BlackjackDoubleDown)
            return
        }
        val player = state.currentPlayer ?: return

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
        val session = state.activeBlackjackSession ?: return
        if (session.phase != BlackjackPhase.PLAYER_TURN || session.isAnimating) return
        if (state.isOnlineGame) {
            if (!state.isLocalPlayersTurn) return
            sendOnlineAction(OnlineGameAction.BlackjackSplit)
            return
        }
        val player = state.currentPlayer ?: return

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
        val state = _uiState.value
        val session = state.activeBlackjackSession ?: return
        if (!session.canDismiss) return
        if (state.isOnlineGame) {
            if (!state.isLocalPlayersTurn) return
            sendOnlineAction(OnlineGameAction.CloseBlackjack)
            return
        }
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
        if (state.isOnlineGame) {
            if (!state.isLocalPlayersTurn || state.turnPhase != TurnPhase.OFFER_PURCHASE) return
            sendOnlineAction(OnlineGameAction.BuyProperty)
            return
        }
        val player = state.currentPlayer ?: return
        if (state.turnPhase != TurnPhase.OFFER_PURCHASE || player.isAi) return
        _uiState.value = engine.buyOfferedProperty(state, player.id)
    }

    fun onDeclineOfferedProperty() {
        val state = _uiState.value
        if (state.isOnlineGame) {
            if (!state.isLocalPlayersTurn || state.turnPhase != TurnPhase.OFFER_PURCHASE) return
            sendOnlineAction(OnlineGameAction.DeclineProperty)
            return
        }
        val player = state.currentPlayer ?: return
        if (state.turnPhase != TurnPhase.OFFER_PURCHASE || player.isAi) return
        _uiState.value = engine.declineOfferedProperty(state, player.id)
    }

    fun onConfirmEventCard() {
        val state = _uiState.value
        if (state.isOnlineGame) {
            if (!state.isLocalPlayersTurn || state.turnPhase != TurnPhase.SHOWING_EVENT_CARD) return
            sendOnlineAction(OnlineGameAction.ConfirmEventCard)
            return
        }
        val player = state.currentPlayer ?: return
        if (state.turnPhase != TurnPhase.SHOWING_EVENT_CARD || player.isAi) return
        activeTurnJob?.cancel()
        activeTurnJob = viewModelScope.launch {
            resolveEventCardAndFollowUp(player.id)
        }
    }

    fun onUpgradeProperty(tileIndex: Int) {
        val state = _uiState.value
        if (state.isOnlineGame) {
            if (!state.isLocalPlayersTurn || state.isMoving || state.turnPhase == TurnPhase.GAME_OVER) return
            sendOnlineAction(OnlineGameAction.UpgradeProperty(tileIndex))
            return
        }
        val player = state.currentPlayer ?: return
        if (state.isMoving || player.isAi || state.turnPhase == TurnPhase.GAME_OVER) return
        _uiState.value = engine.upgradeProperty(state, player.id, tileIndex)
    }

    fun onDowngradeProperty(tileIndex: Int) {
        val state = _uiState.value
        if (state.isOnlineGame) {
            if (!state.isLocalPlayersTurn || state.isMoving || state.turnPhase == TurnPhase.GAME_OVER) return
            sendOnlineAction(OnlineGameAction.DowngradeProperty(tileIndex))
            return
        }
        val player = state.currentPlayer ?: return
        if (state.isMoving || player.isAi || state.turnPhase == TurnPhase.GAME_OVER) return
        _uiState.value = engine.downgradeProperty(state, player.id, tileIndex)
    }

    fun onEndTurnClicked() {
        val state = _uiState.value
        if (state.isOnlineGame) {
            if (!state.isLocalPlayersTurn || state.isMoving || state.activeBlackjackSession != null || state.turnPhase != TurnPhase.TURN_COMPLETE) return
            sendOnlineAction(OnlineGameAction.EndTurn)
            return
        }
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
        if (state.isOnlineGame) return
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
        const val CARD_BACK_PAUSE_MS = 450L
        const val CARD_FLIP_ANIM_MS = 380L
        private const val AI_THINK_DELAY_MS = 550L
        private const val AI_ACTION_DELAY_MS = 500L
        private const val AI_CARD_READ_DELAY_MS = CARD_BACK_PAUSE_MS + CARD_FLIP_ANIM_MS + 1100L
    }
}
