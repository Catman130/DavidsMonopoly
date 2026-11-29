package com.example.davidsmonopoly.multiplayer

import com.example.davidsmonopoly.game.BlackjackPhase
import com.example.davidsmonopoly.game.BlackjackSession
import com.example.davidsmonopoly.game.MonopolyGameEngine
import com.example.davidsmonopoly.game.MonopolyViewModel
import com.example.davidsmonopoly.game.PlayingCard
import com.example.davidsmonopoly.model.GameUiState
import com.example.davidsmonopoly.model.PawnType
import com.example.davidsmonopoly.model.PlayerSetupConfig
import com.example.davidsmonopoly.model.TurnPhase
import com.example.davidsmonopoly.model.TurnSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.random.Random

data class OnlineRoomTimings(
    val stepDelayMs: Long = MonopolyViewModel.STEP_DELAY_MS,
    val preMoveLockDelayMs: Long = MonopolyViewModel.PRE_MOVE_LOCK_DELAY_MS,
    val cardBackPauseMs: Long = MonopolyViewModel.CARD_BACK_PAUSE_MS,
    val cardFlipAnimMs: Long = MonopolyViewModel.CARD_FLIP_ANIM_MS,
    val aiThinkDelayMs: Long = 550L,
    val aiActionDelayMs: Long = 500L,
    val aiCardReadDelayMs: Long = MonopolyViewModel.CARD_BACK_PAUSE_MS + MonopolyViewModel.CARD_FLIP_ANIM_MS + 1100L,
) {
    companion object {
        val INSTANT = OnlineRoomTimings(
            stepDelayMs = 0L,
            preMoveLockDelayMs = 0L,
            cardBackPauseMs = 0L,
            cardFlipAnimMs = 0L,
            aiThinkDelayMs = 0L,
            aiActionDelayMs = 0L,
            aiCardReadDelayMs = 0L,
        )
    }
}

/**
 * Authoritative multi-room lobby and match coordinator shared between the Ktor server
 * and multiplatform unit tests.
 */
class OnlineRoomManager(
    private val scope: CoroutineScope,
    private val sendToConnection: suspend (connectionId: String, message: ServerMessage) -> Unit,
    private val randomFactory: () -> Random = { Random.Default },
    private val codeRandom: Random = Random.Default,
    private val timings: OnlineRoomTimings = OnlineRoomTimings(),
) {
    private data class ClientBinding(
        val roomCode: String,
        val clientId: String,
    )

    private class ManagedRoom(
        var lobby: LobbyState,
        val clientConnections: MutableMap<String, String> = mutableMapOf(), // clientId -> connectionId
        var engine: MonopolyGameEngine? = null,
        var gameState: GameUiState? = null,
        var completedTurnSummarySeq: Long = 0L,
        var latestCompletedTurnSummary: TurnSummary? = null,
        var activeTurnJob: Job? = null,
        var blackjackAnimationJob: Job? = null,
    )

    private val mutex = Mutex()
    private val rooms = mutableMapOf<String, ManagedRoom>()
    private val connectionBindings = mutableMapOf<String, ClientBinding>()
    private var nextClientSeq = 1L
    private var nextBotSeq = 1L

    suspend fun handleMessage(connectionId: String, message: ClientMessage) {
        when (message) {
            is ClientMessage.CreateLobby -> handleCreateLobby(connectionId, message)
            is ClientMessage.JoinLobby -> handleJoinLobby(connectionId, message)
            is ClientMessage.Reconnect -> handleReconnect(connectionId, message)
            is ClientMessage.UpdateProfile -> handleUpdateProfile(connectionId, message)
            is ClientMessage.SetReady -> handleSetReady(connectionId, message)
            is ClientMessage.AddAiBot -> handleAddAiBot(connectionId, message)
            is ClientMessage.UpdateAiBot -> handleUpdateAiBot(connectionId, message)
            is ClientMessage.RemoveAiBot -> handleRemoveAiBot(connectionId, message)
            ClientMessage.StartMatch -> handleStartMatch(connectionId)
            ClientMessage.LeaveLobby -> handleLeaveLobby(connectionId, explicitLeave = true)
            is ClientMessage.GameAction -> handleGameAction(connectionId, message.action)
        }
    }

    suspend fun onDisconnected(connectionId: String) {
        handleLeaveLobby(connectionId, explicitLeave = false)
    }

    suspend fun getLobbySnapshot(roomCode: String): LobbyState? = mutex.withLock {
        rooms[LobbyCodeGenerator.normalize(roomCode)]?.lobby
    }

    suspend fun getGameStateSnapshot(roomCode: String): GameUiState? = mutex.withLock {
        rooms[LobbyCodeGenerator.normalize(roomCode)]?.gameState
    }

    private suspend fun handleCreateLobby(connectionId: String, msg: ClientMessage.CreateLobby) {
        // Detach from any previous room first
        handleLeaveLobby(connectionId, explicitLeave = true)

        val outbound = mutableListOf<Pair<String, ServerMessage>>()
        mutex.withLock {
            var code = LobbyCodeGenerator.generate(codeRandom)
            while (rooms.containsKey(code)) {
                code = LobbyCodeGenerator.generate(codeRandom)
            }
            val clientId = "p${nextClientSeq++}"
            val name = msg.displayName.trim().ifEmpty { "Commander" }.take(20)
            val host = LobbyMember(
                clientId = clientId,
                displayName = name,
                pawn = PawnType.entries.first(),
                isReady = true,
                isConnected = true,
            )
            val lobby = LobbyState(
                code = code,
                hostClientId = clientId,
                members = listOf(host),
                aiBots = emptyList(),
                maxPlayers = 4,
                status = LobbyStatus.WAITING,
            )
            val room = ManagedRoom(lobby = lobby)
            room.clientConnections[clientId] = connectionId
            rooms[code] = room
            connectionBindings[connectionId] = ClientBinding(code, clientId)

            outbound += connectionId to ServerMessage.SessionAssigned(clientId = clientId, roomCode = code)
            outbound += connectionId to ServerMessage.LobbyUpdated(lobby)
        }
        deliver(outbound)
    }

    private suspend fun handleJoinLobby(connectionId: String, msg: ClientMessage.JoinLobby) {
        handleLeaveLobby(connectionId, explicitLeave = true)

        val normalized = LobbyCodeGenerator.normalize(msg.roomCode)
        val outbound = mutableListOf<Pair<String, ServerMessage>>()

        mutex.withLock {
            val room = rooms[normalized]
            if (room == null) {
                outbound += connectionId to ServerMessage.ErrorNotice("Lobby code not found.")
                return@withLock
            }
            if (room.lobby.status != LobbyStatus.WAITING) {
                outbound += connectionId to ServerMessage.ErrorNotice("That match has already launched.")
                return@withLock
            }
            if (!room.lobby.canAddSeat) {
                outbound += connectionId to ServerMessage.ErrorNotice("Lobby is full (${room.lobby.maxPlayers}/${room.lobby.maxPlayers}).")
                return@withLock
            }

            val clientId = "p${nextClientSeq++}"
            val name = msg.displayName.trim().ifEmpty { "Pilot ${room.lobby.members.size + 1}" }.take(20)
            val pawn = PawnType.entries.firstOrNull { it !in room.lobby.usedPawns } ?: PawnType.STARFIGHTER
            val member = LobbyMember(
                clientId = clientId,
                displayName = name,
                pawn = pawn,
                isReady = false,
                isConnected = true,
            )
            room.lobby = room.lobby.copy(members = room.lobby.members + member)
            room.clientConnections[clientId] = connectionId
            connectionBindings[connectionId] = ClientBinding(normalized, clientId)

            outbound += connectionId to ServerMessage.SessionAssigned(clientId = clientId, roomCode = normalized)
            outbound += broadcastLobbyLocked(room)
        }
        deliver(outbound)
    }

    private suspend fun handleReconnect(connectionId: String, msg: ClientMessage.Reconnect) {
        val normalized = LobbyCodeGenerator.normalize(msg.roomCode)
        val outbound = mutableListOf<Pair<String, ServerMessage>>()

        mutex.withLock {
            val room = rooms[normalized]
            if (room == null) {
                outbound += connectionId to ServerMessage.ErrorNotice("Lobby no longer exists.")
                return@withLock
            }
            val existing = room.lobby.memberById(msg.clientId)
            if (existing == null) {
                outbound += connectionId to ServerMessage.ErrorNotice("Session not recognized in this lobby.")
                return@withLock
            }

            val oldConn = room.clientConnections[msg.clientId]
            if (oldConn != null && oldConn != connectionId) {
                connectionBindings.remove(oldConn)
            }
            room.clientConnections[msg.clientId] = connectionId
            connectionBindings[connectionId] = ClientBinding(normalized, msg.clientId)
            room.lobby = room.lobby.copy(
                members = room.lobby.members.map {
                    if (it.clientId == msg.clientId) it.copy(isConnected = true) else it
                },
            )

            outbound += connectionId to ServerMessage.SessionAssigned(clientId = msg.clientId, roomCode = normalized)
            outbound += broadcastLobbyLocked(room)
            if (room.gameState != null) {
                outbound += broadcastGameSyncLocked(room)
            }
        }
        deliver(outbound)
    }

    private suspend fun handleUpdateProfile(connectionId: String, msg: ClientMessage.UpdateProfile) {
        val outbound = mutableListOf<Pair<String, ServerMessage>>()
        mutex.withLock {
            val (room, clientId) = findRoomForConnectionLocked(connectionId) ?: return@withLock
            if (room.lobby.status != LobbyStatus.WAITING) {
                outbound += connectionId to ServerMessage.ErrorNotice("Cannot change pilot profile after launch.")
                return@withLock
            }
            val current = room.lobby.memberById(clientId) ?: return@withLock
            val otherUsedPawns = (
                room.lobby.members.filter { it.clientId != clientId }.map { it.pawn } +
                    room.lobby.aiBots.map { it.pawn }
                ).toSet()
            if (msg.pawn in otherUsedPawns) {
                outbound += connectionId to ServerMessage.ErrorNotice("That ship pawn is already taken.")
                return@withLock
            }
            val updatedName = msg.displayName.trim().ifEmpty { current.displayName }.take(20)
            room.lobby = room.lobby.copy(
                members = room.lobby.members.map {
                    if (it.clientId == clientId) it.copy(displayName = updatedName, pawn = msg.pawn) else it
                },
            )
            outbound += broadcastLobbyLocked(room)
        }
        deliver(outbound)
    }

    private suspend fun handleSetReady(connectionId: String, msg: ClientMessage.SetReady) {
        val outbound = mutableListOf<Pair<String, ServerMessage>>()
        mutex.withLock {
            val (room, clientId) = findRoomForConnectionLocked(connectionId) ?: return@withLock
            if (room.lobby.status != LobbyStatus.WAITING) return@withLock
            room.lobby = room.lobby.copy(
                members = room.lobby.members.map {
                    if (it.clientId == clientId) it.copy(isReady = msg.isReady) else it
                },
            )
            outbound += broadcastLobbyLocked(room)
        }
        deliver(outbound)
    }

    private suspend fun handleAddAiBot(connectionId: String, msg: ClientMessage.AddAiBot) {
        val outbound = mutableListOf<Pair<String, ServerMessage>>()
        mutex.withLock {
            val (room, clientId) = findRoomForConnectionLocked(connectionId) ?: return@withLock
            if (room.lobby.hostClientId != clientId) {
                outbound += connectionId to ServerMessage.ErrorNotice("Only the lobby host can add AI opponents.")
                return@withLock
            }
            if (room.lobby.status != LobbyStatus.WAITING) {
                outbound += connectionId to ServerMessage.ErrorNotice("Cannot add AI opponents after match launch.")
                return@withLock
            }
            if (!room.lobby.canAddSeat) {
                outbound += connectionId to ServerMessage.ErrorNotice("Lobby is already full (${room.lobby.maxPlayers}/${room.lobby.maxPlayers}).")
                return@withLock
            }
            if (msg.pawn in room.lobby.usedPawns) {
                outbound += connectionId to ServerMessage.ErrorNotice("That ship pawn is already taken.")
                return@withLock
            }
            val botId = "bot${nextBotSeq++}"
            val botName = msg.name.trim().ifEmpty { "AI-${room.lobby.aiBots.size + 1}" }.take(20)
            val bot = LobbyAiBot(
                botId = botId,
                name = botName,
                pawn = msg.pawn,
                personality = msg.personality,
            )
            room.lobby = room.lobby.copy(aiBots = room.lobby.aiBots + bot)
            outbound += broadcastLobbyLocked(room)
        }
        deliver(outbound)
    }

    private suspend fun handleUpdateAiBot(connectionId: String, msg: ClientMessage.UpdateAiBot) {
        val outbound = mutableListOf<Pair<String, ServerMessage>>()
        mutex.withLock {
            val (room, clientId) = findRoomForConnectionLocked(connectionId) ?: return@withLock
            if (room.lobby.hostClientId != clientId) {
                outbound += connectionId to ServerMessage.ErrorNotice("Only the lobby host can edit AI opponents.")
                return@withLock
            }
            if (room.lobby.status != LobbyStatus.WAITING) return@withLock
            val existing = room.lobby.aiBots.firstOrNull { it.botId == msg.botId }
            if (existing == null) {
                outbound += connectionId to ServerMessage.ErrorNotice("AI opponent not found.")
                return@withLock
            }
            val otherUsedPawns = (
                room.lobby.members.map { it.pawn } +
                    room.lobby.aiBots.filter { it.botId != msg.botId }.map { it.pawn }
                ).toSet()
            if (msg.pawn in otherUsedPawns) {
                outbound += connectionId to ServerMessage.ErrorNotice("That ship pawn is already taken.")
                return@withLock
            }
            val updatedName = msg.name.trim().ifEmpty { existing.name }.take(20)
            room.lobby = room.lobby.copy(
                aiBots = room.lobby.aiBots.map {
                    if (it.botId == msg.botId) {
                        it.copy(name = updatedName, pawn = msg.pawn, personality = msg.personality)
                    } else {
                        it
                    }
                },
            )
            outbound += broadcastLobbyLocked(room)
        }
        deliver(outbound)
    }

    private suspend fun handleRemoveAiBot(connectionId: String, msg: ClientMessage.RemoveAiBot) {
        val outbound = mutableListOf<Pair<String, ServerMessage>>()
        mutex.withLock {
            val (room, clientId) = findRoomForConnectionLocked(connectionId) ?: return@withLock
            if (room.lobby.hostClientId != clientId) {
                outbound += connectionId to ServerMessage.ErrorNotice("Only the lobby host can remove AI opponents.")
                return@withLock
            }
            if (room.lobby.status != LobbyStatus.WAITING) return@withLock
            val nextBots = room.lobby.aiBots.filterNot { it.botId == msg.botId }
            if (nextBots.size == room.lobby.aiBots.size) return@withLock
            room.lobby = room.lobby.copy(aiBots = nextBots)
            outbound += broadcastLobbyLocked(room)
        }
        deliver(outbound)
    }

    private suspend fun handleStartMatch(connectionId: String) {
        val outbound = mutableListOf<Pair<String, ServerMessage>>()
        var roomCodeToScheduleAi: String? = null

        mutex.withLock {
            val (room, clientId) = findRoomForConnectionLocked(connectionId) ?: return@withLock
            if (room.lobby.hostClientId != clientId) {
                outbound += connectionId to ServerMessage.ErrorNotice("Only the lobby host can start the match.")
                return@withLock
            }
            if (room.lobby.status != LobbyStatus.WAITING) {
                outbound += connectionId to ServerMessage.ErrorNotice("Match is already in progress.")
                return@withLock
            }
            if (room.lobby.totalSeats < 2) {
                outbound += connectionId to ServerMessage.ErrorNotice("Add another player or AI bot (2–4 pilots required).")
                return@withLock
            }
            if (!room.lobby.members.all { it.isReady && it.isConnected }) {
                outbound += connectionId to ServerMessage.ErrorNotice("All human pilots must be Ready before launch.")
                return@withLock
            }

            val assignedMembers = room.lobby.members.mapIndexed { idx, member ->
                member.copy(seatPlayerId = idx)
            }
            val setupConfigs = buildList {
                assignedMembers.forEach { m ->
                    add(
                        PlayerSetupConfig(
                            name = m.displayName,
                            pawn = m.pawn,
                            isAi = false,
                        ),
                    )
                }
                room.lobby.aiBots.forEach { bot ->
                    add(
                        PlayerSetupConfig(
                            name = bot.name,
                            pawn = bot.pawn,
                            isAi = true,
                            aiPersonality = bot.personality,
                        ),
                    )
                }
            }

            val engine = MonopolyGameEngine(random = randomFactory())
            val initialState = engine.createNewGame(setupConfigs)
            room.engine = engine
            room.gameState = initialState
            room.completedTurnSummarySeq = 0L
            room.latestCompletedTurnSummary = null
            room.lobby = room.lobby.copy(
                status = LobbyStatus.IN_GAME,
                members = assignedMembers,
            )

            outbound += broadcastLobbyLocked(room)
            outbound += broadcastGameSyncLocked(room)
            if (initialState.currentPlayer?.isAi == true) {
                roomCodeToScheduleAi = room.lobby.code
            }
        }
        deliver(outbound)
        roomCodeToScheduleAi?.let { scheduleAiTurnIfNeeded(it) }
    }

    private suspend fun handleLeaveLobby(connectionId: String, explicitLeave: Boolean) {
        val outbound = mutableListOf<Pair<String, ServerMessage>>()
        mutex.withLock {
            val binding = connectionBindings.remove(connectionId) ?: return@withLock
            val room = rooms[binding.roomCode] ?: return@withLock
            if (room.clientConnections[binding.clientId] == connectionId) {
                room.clientConnections.remove(binding.clientId)
            }

            if (room.lobby.status == LobbyStatus.WAITING) {
                val remaining = room.lobby.members.filterNot { it.clientId == binding.clientId }
                if (remaining.isEmpty()) {
                    room.activeTurnJob?.cancel()
                    room.blackjackAnimationJob?.cancel()
                    rooms.remove(binding.roomCode)
                } else {
                    val nextHostId = if (room.lobby.hostClientId == binding.clientId) {
                        remaining.first().clientId
                    } else {
                        room.lobby.hostClientId
                    }
                    room.lobby = room.lobby.copy(
                        hostClientId = nextHostId,
                        members = remaining,
                    )
                    outbound += broadcastLobbyLocked(room)
                }
            } else {
                // In-game: mark member disconnected so they can reconnect seamlessly
                room.lobby = room.lobby.copy(
                    members = room.lobby.members.map {
                        if (it.clientId == binding.clientId) it.copy(isConnected = false) else it
                    },
                )
                val anyConnected = room.lobby.members.any { it.isConnected }
                if (!anyConnected && explicitLeave) {
                    room.activeTurnJob?.cancel()
                    room.blackjackAnimationJob?.cancel()
                    rooms.remove(binding.roomCode)
                } else {
                    outbound += broadcastLobbyLocked(room)
                    if (room.gameState != null) {
                        outbound += broadcastGameSyncLocked(room)
                    }
                }
            }
        }
        deliver(outbound)
    }

    private suspend fun handleGameAction(connectionId: String, action: OnlineGameAction) {
        val outbound = mutableListOf<Pair<String, ServerMessage>>()
        var postActionJob: (() -> Unit)? = null

        mutex.withLock {
            val (room, clientId) = findRoomForConnectionLocked(connectionId) ?: return@withLock
            val engine = room.engine
            val state = room.gameState
            if (room.lobby.status != LobbyStatus.IN_GAME || engine == null || state == null) {
                outbound += connectionId to ServerMessage.ErrorNotice("Match is not active.")
                return@withLock
            }
            if (state.turnPhase == TurnPhase.GAME_OVER) return@withLock

            val senderSeatId = room.lobby.memberById(clientId)?.seatPlayerId
            val currentPlayer = state.currentPlayer
            if (senderSeatId == null || currentPlayer == null || currentPlayer.isAi || currentPlayer.id != senderSeatId) {
                outbound += connectionId to ServerMessage.ErrorNotice("It is not your turn.")
                return@withLock
            }

            val playerId = currentPlayer.id
            val roomCode = room.lobby.code

            when (action) {
                OnlineGameAction.PayStasisBail -> {
                    if (state.isMoving || state.activeBlackjackSession != null || state.turnPhase != TurnPhase.AWAITING_ROLL) return@withLock
                    room.gameState = engine.payStasisBail(state, playerId)
                    outbound += broadcastGameSyncLocked(room)
                }

                OnlineGameAction.UseStasisPass -> {
                    if (state.isMoving || state.activeBlackjackSession != null || state.turnPhase != TurnPhase.AWAITING_ROLL) return@withLock
                    room.gameState = engine.useStasisPass(state, playerId)
                    outbound += broadcastGameSyncLocked(room)
                }

                OnlineGameAction.RollDice -> {
                    if (state.isMoving || state.activeBlackjackSession != null || state.turnPhase != TurnPhase.AWAITING_ROLL) return@withLock
                    // Mark moving immediately under lock to prevent double-roll races
                    room.gameState = state.copy(isMoving = true, turnPhase = TurnPhase.MOVING)
                    room.activeTurnJob?.cancel()
                    postActionJob = {
                        room.activeTurnJob = scope.launch {
                            executeRollAndMove(roomCode, playerId)
                        }
                    }
                }

                OnlineGameAction.BuyProperty -> {
                    if (state.isMoving || state.turnPhase != TurnPhase.OFFER_PURCHASE) return@withLock
                    room.gameState = engine.buyOfferedProperty(state, playerId)
                    outbound += broadcastGameSyncLocked(room)
                }

                OnlineGameAction.DeclineProperty -> {
                    if (state.isMoving || state.turnPhase != TurnPhase.OFFER_PURCHASE) return@withLock
                    room.gameState = engine.declineOfferedProperty(state, playerId)
                    outbound += broadcastGameSyncLocked(room)
                }

                OnlineGameAction.ConfirmEventCard -> {
                    if (state.isMoving || state.turnPhase != TurnPhase.SHOWING_EVENT_CARD) return@withLock
                    room.gameState = state.copy(isMoving = true)
                    room.activeTurnJob?.cancel()
                    postActionJob = {
                        room.activeTurnJob = scope.launch {
                            resolveEventCardAndFollowUp(roomCode, playerId)
                        }
                    }
                }

                is OnlineGameAction.UpgradeProperty -> {
                    if (state.isMoving || state.activeBlackjackSession != null) return@withLock
                    room.gameState = engine.upgradeProperty(state, playerId, action.tileIndex)
                    outbound += broadcastGameSyncLocked(room)
                }

                is OnlineGameAction.DowngradeProperty -> {
                    if (state.isMoving || state.activeBlackjackSession != null) return@withLock
                    room.gameState = engine.downgradeProperty(state, playerId, action.tileIndex)
                    outbound += broadcastGameSyncLocked(room)
                }

                OnlineGameAction.EndTurn -> {
                    if (state.isMoving || state.activeBlackjackSession != null || state.turnPhase != TurnPhase.TURN_COMPLETE) return@withLock
                    val advanced = engine.advanceToNextPlayer(state)
                    val summary = advanced.pendingTurnSummary
                    if (summary != null) {
                        room.completedTurnSummarySeq += 1L
                        room.latestCompletedTurnSummary = summary
                    }
                    room.gameState = advanced.copy(pendingTurnSummary = null)
                    outbound += broadcastGameSyncLocked(room)
                    if (room.gameState?.currentPlayer?.isAi == true && room.gameState?.turnPhase != TurnPhase.GAME_OVER) {
                        postActionJob = {
                            scheduleAiTurnIfNeeded(roomCode)
                        }
                    }
                }

                OnlineGameAction.OpenBlackjack -> {
                    if (state.isMoving || state.activeBlackjackSession != null) return@withLock
                    val next = engine.openBlackjack(state, playerId)
                    if (next !== state) {
                        room.gameState = next
                        outbound += broadcastGameSyncLocked(room)
                    }
                }

                is OnlineGameAction.StartBlackjackHand -> {
                    val session = state.activeBlackjackSession ?: return@withLock
                    if (session.phase != BlackjackPhase.BETTING || session.isAnimating) return@withLock
                    val dealtState = engine.startBlackjackRound(
                        state = state,
                        playerId = playerId,
                        betAmount = action.betAmount,
                        settleImmediately = false,
                    )
                    val dealtSession = dealtState.activeBlackjackSession ?: return@withLock
                    if (dealtSession.phase == BlackjackPhase.BETTING) {
                        room.gameState = dealtState
                        outbound += broadcastGameSyncLocked(room)
                        return@withLock
                    }

                    val initialCardsToFlip = buildList {
                        dealtSession.hands.firstOrNull()?.cards?.let { addAll(it) }
                        dealtSession.dealerCards.firstOrNull()?.let { add(it) }
                    }
                    val shouldResolveDealer = dealtSession.phase == BlackjackPhase.RESOLVED
                    room.gameState = dealtState.copy(
                        activeBlackjackSession = dealtSession.copy(
                            revealedCards = emptySet(),
                            visibleDealerCardCount = dealtSession.dealerCards.size.coerceAtMost(2),
                            isAnimating = true,
                            isSettled = false,
                        ),
                    )
                    outbound += broadcastGameSyncLocked(room)

                    room.blackjackAnimationJob?.cancel()
                    postActionJob = {
                        room.blackjackAnimationJob = scope.launch {
                            animateInitialDeal(roomCode, playerId, initialCardsToFlip, shouldResolveDealer)
                        }
                    }
                }

                OnlineGameAction.BlackjackHit -> {
                    val session = state.activeBlackjackSession ?: return@withLock
                    if (session.phase != BlackjackPhase.PLAYER_TURN || session.isAnimating) return@withLock
                    val prevRevealed = session.revealedCards
                    val prevHandIndex = session.activeHandIndex
                    val nextState = engine.blackjackHit(state, playerId, settleImmediately = false)
                    val nextSession = nextState.activeBlackjackSession ?: return@withLock
                    val drawnCard = nextSession.hands.getOrNull(prevHandIndex)?.cards?.lastOrNull() ?: return@withLock

                    room.gameState = nextState.copy(
                        activeBlackjackSession = nextSession.copy(
                            activeHandIndex = prevHandIndex,
                            revealedCards = prevRevealed,
                            visibleDealerCardCount = nextSession.dealerCards.size.coerceAtMost(2),
                            isAnimating = true,
                            isSettled = false,
                        ),
                    )
                    outbound += broadcastGameSyncLocked(room)

                    val targetHandIndex = nextSession.activeHandIndex
                    val shouldResolveDealer = nextSession.phase == BlackjackPhase.RESOLVED
                    room.blackjackAnimationJob?.cancel()
                    postActionJob = {
                        room.blackjackAnimationJob = scope.launch {
                            animatePlayerCardsThenContinue(
                                roomCode = roomCode,
                                playerId = playerId,
                                cardsToReveal = listOf(drawnCard),
                                targetHandIndex = targetHandIndex,
                                shouldResolveDealer = shouldResolveDealer,
                            )
                        }
                    }
                }

                OnlineGameAction.BlackjackStand -> {
                    val session = state.activeBlackjackSession ?: return@withLock
                    if (session.phase != BlackjackPhase.PLAYER_TURN || session.isAnimating) return@withLock
                    val prevRevealed = session.revealedCards
                    val nextState = engine.blackjackStand(state, playerId, settleImmediately = false)
                    val nextSession = nextState.activeBlackjackSession ?: return@withLock

                    if (nextSession.phase == BlackjackPhase.PLAYER_TURN) {
                        room.gameState = nextState.copy(
                            activeBlackjackSession = nextSession.copy(
                                revealedCards = prevRevealed,
                                visibleDealerCardCount = nextSession.dealerCards.size.coerceAtMost(2),
                                isAnimating = false,
                                isSettled = false,
                            ),
                        )
                        outbound += broadcastGameSyncLocked(room)
                        return@withLock
                    }

                    room.gameState = nextState.copy(
                        activeBlackjackSession = nextSession.copy(
                            revealedCards = prevRevealed,
                            visibleDealerCardCount = nextSession.dealerCards.size.coerceAtMost(2),
                            isAnimating = true,
                            isSettled = false,
                        ),
                    )
                    outbound += broadcastGameSyncLocked(room)

                    room.blackjackAnimationJob?.cancel()
                    postActionJob = {
                        room.blackjackAnimationJob = scope.launch {
                            animateDealerRevealAndSettle(roomCode, playerId)
                        }
                    }
                }

                OnlineGameAction.BlackjackDoubleDown -> {
                    val session = state.activeBlackjackSession ?: return@withLock
                    if (session.phase != BlackjackPhase.PLAYER_TURN || session.isAnimating) return@withLock
                    val prevRevealed = session.revealedCards
                    val prevHandIndex = session.activeHandIndex
                    val nextState = engine.blackjackDoubleDown(state, playerId, settleImmediately = false)
                    if (nextState === state) return@withLock
                    val nextSession = nextState.activeBlackjackSession ?: return@withLock
                    val drawnCard = nextSession.hands.getOrNull(prevHandIndex)?.cards?.lastOrNull() ?: return@withLock

                    room.gameState = nextState.copy(
                        activeBlackjackSession = nextSession.copy(
                            activeHandIndex = prevHandIndex,
                            revealedCards = prevRevealed,
                            visibleDealerCardCount = nextSession.dealerCards.size.coerceAtMost(2),
                            isAnimating = true,
                            isSettled = false,
                        ),
                    )
                    outbound += broadcastGameSyncLocked(room)

                    val targetHandIndex = nextSession.activeHandIndex
                    val shouldResolveDealer = nextSession.phase == BlackjackPhase.RESOLVED
                    room.blackjackAnimationJob?.cancel()
                    postActionJob = {
                        room.blackjackAnimationJob = scope.launch {
                            animatePlayerCardsThenContinue(
                                roomCode = roomCode,
                                playerId = playerId,
                                cardsToReveal = listOf(drawnCard),
                                targetHandIndex = targetHandIndex,
                                shouldResolveDealer = shouldResolveDealer,
                            )
                        }
                    }
                }

                OnlineGameAction.BlackjackSplit -> {
                    val session = state.activeBlackjackSession ?: return@withLock
                    if (session.phase != BlackjackPhase.PLAYER_TURN || session.isAnimating) return@withLock
                    val prevRevealed = session.revealedCards
                    val prevHandIndex = session.activeHandIndex
                    val nextState = engine.blackjackSplit(state, playerId, settleImmediately = false)
                    if (nextState === state) return@withLock
                    val nextSession = nextState.activeBlackjackSession ?: return@withLock
                    val newCards = listOfNotNull(
                        nextSession.hands.getOrNull(prevHandIndex)?.cards?.lastOrNull(),
                        nextSession.hands.getOrNull(prevHandIndex + 1)?.cards?.lastOrNull(),
                    )

                    room.gameState = nextState.copy(
                        activeBlackjackSession = nextSession.copy(
                            activeHandIndex = prevHandIndex,
                            revealedCards = prevRevealed,
                            visibleDealerCardCount = nextSession.dealerCards.size.coerceAtMost(2),
                            isAnimating = true,
                            isSettled = false,
                        ),
                    )
                    outbound += broadcastGameSyncLocked(room)

                    val targetHandIndex = nextSession.activeHandIndex
                    val shouldResolveDealer = nextSession.phase == BlackjackPhase.RESOLVED
                    room.blackjackAnimationJob?.cancel()
                    postActionJob = {
                        room.blackjackAnimationJob = scope.launch {
                            animatePlayerCardsThenContinue(
                                roomCode = roomCode,
                                playerId = playerId,
                                cardsToReveal = newCards,
                                targetHandIndex = targetHandIndex,
                                shouldResolveDealer = shouldResolveDealer,
                            )
                        }
                    }
                }

                OnlineGameAction.CloseBlackjack -> {
                    val session = state.activeBlackjackSession ?: return@withLock
                    if (!session.canDismiss) return@withLock
                    room.blackjackAnimationJob?.cancel()
                    room.gameState = engine.closeBlackjack(state)
                    outbound += broadcastGameSyncLocked(room)
                }
            }
        }

        deliver(outbound)
        postActionJob?.invoke()
    }

    private suspend fun executeRollAndMove(roomCode: String, playerId: Int) {
        var stepsToWalk = 0
        var shouldResolveLanding = false

        val initialOutbound = mutex.withLock {
            val room = rooms[roomCode] ?: return@withLock emptyList()
            val engine = room.engine ?: return@withLock emptyList()
            val startState = room.gameState ?: return@withLock emptyList()
            val player = startState.players.firstOrNull { it.id == playerId } ?: return@withLock emptyList()

            val (d1, d2) = engine.rollDice()
            val total = d1 + d2
            val isDoubles = d1 == d2

            if (player.inStasis) {
                if (isDoubles) {
                    val freedPlayer = player.copy(inStasis = false, stasisTurns = 0)
                    room.gameState = engine.appendLog(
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
                    stepsToWalk = total
                    shouldResolveLanding = true
                } else {
                    val nextTurns = player.stasisTurns + 1
                    if (nextTurns >= 3) {
                        val paidBail = engine.payStasisBail(startState, playerId)
                        val released = paidBail.players.first { it.id == playerId }.copy(inStasis = false, stasisTurns = 0)
                        room.gameState = paidBail.copy(
                            players = paidBail.players.map { if (it.id == playerId) released else it },
                            lastDice = d1 to d2,
                            isMoving = true,
                            turnPhase = TurnPhase.MOVING,
                            statusBanner = "${player.name} served 3 turns in Stasis — advancing $total!",
                        )
                        stepsToWalk = total
                        shouldResolveLanding = true
                    } else {
                        val updatedPlayer = player.copy(stasisTurns = nextTurns)
                        room.gameState = engine.appendLog(
                            startState.copy(
                                players = startState.players.map { if (it.id == playerId) updatedPlayer else it },
                                lastDice = d1 to d2,
                                isMoving = false,
                                turnPhase = TurnPhase.TURN_COMPLETE,
                                hasRolledThisTurn = true,
                                statusBanner = "${player.name} rolled $d1+$d2 — still in Stasis (turn $nextTurns/3).",
                            ),
                            "${player.name} rolled $d1+$d2 and remained in Stasis Bay ($nextTurns/3).",
                            player.pawn.color,
                        )
                        stepsToWalk = 0
                        shouldResolveLanding = false
                    }
                }
            } else {
                room.gameState = engine.appendLog(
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
                stepsToWalk = total
                shouldResolveLanding = true
            }
            broadcastGameSyncLocked(room)
        }
        deliver(initialOutbound)

        if (!shouldResolveLanding) return

        delayIfPositive(timings.preMoveLockDelayMs)
        walkStepsWithDelay(roomCode = roomCode, playerId = playerId, steps = stepsToWalk, direction = 1, awardStartBonus = true)

        val landingOutbound = mutex.withLock {
            val room = rooms[roomCode] ?: return@withLock emptyList()
            val engine = room.engine ?: return@withLock emptyList()
            val state = room.gameState ?: return@withLock emptyList()
            val outcome = engine.resolveLanding(state, playerId)
            room.gameState = outcome.state.copy(isMoving = false)
            broadcastGameSyncLocked(room)
        }
        deliver(landingOutbound)
    }

    private suspend fun walkStepsWithDelay(
        roomCode: String,
        playerId: Int,
        steps: Int,
        direction: Int,
        awardStartBonus: Boolean,
    ) {
        if (steps <= 0) return
        repeat(steps) {
            val stepOutbound = mutex.withLock {
                val room = rooms[roomCode] ?: return@withLock emptyList()
                val engine = room.engine ?: return@withLock emptyList()
                val state = room.gameState ?: return@withLock emptyList()
                room.gameState = engine.stepPlayerOneTile(
                    state = state,
                    playerId = playerId,
                    direction = direction,
                    awardStartBonus = awardStartBonus,
                )
                broadcastGameSyncLocked(room)
            }
            deliver(stepOutbound)
            delayIfPositive(timings.stepDelayMs)
        }
    }

    private suspend fun resolveEventCardAndFollowUp(roomCode: String, playerId: Int) {
        var followUpSteps = 0
        var followUpDir = 1
        var followUpBonus = true

        val applyOutbound = mutex.withLock {
            val room = rooms[roomCode] ?: return@withLock emptyList()
            val engine = room.engine ?: return@withLock emptyList()
            val state = room.gameState ?: return@withLock emptyList()
            val outcome = engine.applyActiveEventCard(state, playerId)
            val followUp = outcome.followUp
            if (followUp != null && !followUp.instantTeleportToStasis && followUp.steps > 0) {
                followUpSteps = followUp.steps
                followUpDir = followUp.direction
                followUpBonus = followUp.awardStartBonus
                room.gameState = outcome.state
            } else {
                room.gameState = outcome.state.copy(isMoving = false)
            }
            broadcastGameSyncLocked(room)
        }
        deliver(applyOutbound)

        if (followUpSteps > 0) {
            delayIfPositive(timings.preMoveLockDelayMs)
            walkStepsWithDelay(
                roomCode = roomCode,
                playerId = playerId,
                steps = followUpSteps,
                direction = followUpDir,
                awardStartBonus = followUpBonus,
            )
            val landingOutbound = mutex.withLock {
                val room = rooms[roomCode] ?: return@withLock emptyList()
                val engine = room.engine ?: return@withLock emptyList()
                val state = room.gameState ?: return@withLock emptyList()
                val landing = engine.resolveLanding(state, playerId)
                room.gameState = landing.state.copy(isMoving = false)
                broadcastGameSyncLocked(room)
            }
            deliver(landingOutbound)
        }
    }

    private suspend fun animateInitialDeal(
        roomCode: String,
        playerId: Int,
        initialCardsToFlip: List<PlayingCard>,
        shouldResolveDealer: Boolean,
    ) {
        delayIfPositive(timings.cardBackPauseMs)
        updateBlackjackAndBroadcast(roomCode) { s ->
            s.copy(revealedCards = s.revealedCards + initialCardsToFlip)
        }
        delayIfPositive(timings.cardFlipAnimMs)
        if (shouldResolveDealer) {
            animateDealerRevealAndSettle(roomCode, playerId)
        } else {
            updateBlackjackAndBroadcast(roomCode) { s -> s.copy(isAnimating = false) }
        }
    }

    private suspend fun animatePlayerCardsThenContinue(
        roomCode: String,
        playerId: Int,
        cardsToReveal: List<PlayingCard>,
        targetHandIndex: Int,
        shouldResolveDealer: Boolean,
    ) {
        delayIfPositive(timings.cardBackPauseMs)
        updateBlackjackAndBroadcast(roomCode) { s ->
            s.copy(revealedCards = s.revealedCards + cardsToReveal)
        }
        delayIfPositive(timings.cardFlipAnimMs)
        updateBlackjackAndBroadcast(roomCode) { s ->
            s.copy(activeHandIndex = targetHandIndex)
        }
        if (shouldResolveDealer) {
            animateDealerRevealAndSettle(roomCode, playerId)
        } else {
            updateBlackjackAndBroadcast(roomCode) { s -> s.copy(isAnimating = false) }
        }
    }

    private suspend fun animateDealerRevealAndSettle(roomCode: String, playerId: Int) {
        val dealerCards = mutex.withLock {
            rooms[roomCode]?.gameState?.activeBlackjackSession?.dealerCards
        } ?: return

        val holeCardNeedsFlip = mutex.withLock {
            val s = rooms[roomCode]?.gameState?.activeBlackjackSession
            s != null && dealerCards.size >= 2 && dealerCards[1] !in s.revealedCards
        }
        if (holeCardNeedsFlip) {
            delayIfPositive(timings.cardBackPauseMs)
            updateBlackjackAndBroadcast(roomCode) { s ->
                s.copy(revealedCards = s.revealedCards + dealerCards[1])
            }
            delayIfPositive(timings.cardFlipAnimMs)
        }

        for (idx in 2 until dealerCards.size) {
            val nextCard = dealerCards[idx]
            updateBlackjackAndBroadcast(roomCode) { s ->
                s.copy(visibleDealerCardCount = idx + 1)
            }
            delayIfPositive(timings.cardBackPauseMs)
            updateBlackjackAndBroadcast(roomCode) { s ->
                s.copy(revealedCards = s.revealedCards + nextCard)
            }
            delayIfPositive(timings.cardFlipAnimMs)
        }

        val settleOutbound = mutex.withLock {
            val room = rooms[roomCode] ?: return@withLock emptyList()
            val engine = room.engine ?: return@withLock emptyList()
            val state = room.gameState ?: return@withLock emptyList()
            room.gameState = engine.settleBlackjackIfResolved(state, playerId)
            broadcastGameSyncLocked(room)
        }
        deliver(settleOutbound)
    }

    private suspend fun updateBlackjackAndBroadcast(
        roomCode: String,
        transform: (BlackjackSession) -> BlackjackSession,
    ) {
        val outbound = mutex.withLock {
            val room = rooms[roomCode] ?: return@withLock emptyList()
            val state = room.gameState ?: return@withLock emptyList()
            val current = state.activeBlackjackSession ?: return@withLock emptyList()
            room.gameState = state.copy(activeBlackjackSession = transform(current))
            broadcastGameSyncLocked(room)
        }
        deliver(outbound)
    }

    private fun scheduleAiTurnIfNeeded(roomCode: String) {
        scope.launch {
            val aiPlayerId = mutex.withLock {
                val room = rooms[roomCode] ?: return@withLock null
                val state = room.gameState ?: return@withLock null
                val current = state.currentPlayer ?: return@withLock null
                if (!current.isAi || state.turnPhase == TurnPhase.GAME_OVER) return@withLock null
                room.activeTurnJob?.cancel()
                val id = current.id
                room.activeTurnJob = scope.launch {
                    runAiTurnLoop(roomCode, id)
                }
                id
            }
            if (aiPlayerId == null) return@launch
        }
    }

    private suspend fun runAiTurnLoop(roomCode: String, initialAiPlayerId: Int) {
        var currentAiId = initialAiPlayerId
        while (true) {
            val snapshot = mutex.withLock {
                val room = rooms[roomCode] ?: return@withLock null
                val state = room.gameState ?: return@withLock null
                val ai = state.currentPlayer ?: return@withLock null
                if (ai.id != currentAiId || !ai.isAi || state.turnPhase == TurnPhase.GAME_OVER) {
                    return@withLock null
                }
                state to ai
            } ?: return

            delayIfPositive(timings.aiThinkDelayMs)

            val (state, ai) = snapshot
            when (state.turnPhase) {
                TurnPhase.AWAITING_ROLL -> {
                    if (ai.inStasis) {
                        val preRollOutbound = mutex.withLock {
                            val room = rooms[roomCode] ?: return@withLock emptyList()
                            val engine = room.engine ?: return@withLock emptyList()
                            val s = room.gameState ?: return@withLock emptyList()
                            val currentAi = s.players.firstOrNull { it.id == currentAiId } ?: return@withLock emptyList()
                            if (currentAi.stasisPassCount > 0) {
                                room.gameState = engine.useStasisPass(s, currentAiId)
                                broadcastGameSyncLocked(room)
                            } else if (engine.shouldAiPayStasisBail(currentAi)) {
                                room.gameState = engine.payStasisBail(s, currentAiId)
                                broadcastGameSyncLocked(room)
                            } else {
                                emptyList()
                            }
                        }
                        if (preRollOutbound.isNotEmpty()) {
                            deliver(preRollOutbound)
                            delayIfPositive(timings.aiActionDelayMs)
                        }
                    }
                    executeRollAndMove(roomCode, currentAiId)
                }

                TurnPhase.OFFER_PURCHASE -> {
                    val purchaseOutbound = mutex.withLock {
                        val room = rooms[roomCode] ?: return@withLock emptyList()
                        val engine = room.engine ?: return@withLock emptyList()
                        val s = room.gameState ?: return@withLock emptyList()
                        val offered = s.offeredPropertyTileIndex
                        room.gameState = if (offered != null && engine.shouldAiBuyProperty(s, currentAiId, offered)) {
                            engine.buyOfferedProperty(s, currentAiId)
                        } else {
                            engine.declineOfferedProperty(s, currentAiId)
                        }
                        broadcastGameSyncLocked(room)
                    }
                    deliver(purchaseOutbound)
                }

                TurnPhase.SHOWING_EVENT_CARD -> {
                    delayIfPositive(timings.aiCardReadDelayMs)
                    resolveEventCardAndFollowUp(roomCode, currentAiId)
                }

                TurnPhase.TURN_COMPLETE -> {
                    val maxUpgrades = mutex.withLock {
                        val room = rooms[roomCode] ?: return@withLock 0
                        val engine = room.engine ?: return@withLock 0
                        engine.aiMaxUpgradesPerTurn(ai)
                    }
                    repeat(maxUpgrades) {
                        val upgradeOutbound = mutex.withLock {
                            val room = rooms[roomCode] ?: return@withLock null
                            val engine = room.engine ?: return@withLock null
                            val s = room.gameState ?: return@withLock null
                            val target = engine.chooseAiUpgradeTileIndex(s, currentAiId) ?: return@withLock null
                            room.gameState = engine.upgradeProperty(s, currentAiId, target)
                            broadcastGameSyncLocked(room)
                        } ?: return@repeat
                        delayIfPositive(timings.aiActionDelayMs)
                        deliver(upgradeOutbound)
                    }

                    delayIfPositive(timings.aiActionDelayMs)
                    var nextAiId: Int? = null
                    val endTurnOutbound = mutex.withLock {
                        val room = rooms[roomCode] ?: return@withLock emptyList()
                        val engine = room.engine ?: return@withLock emptyList()
                        val s = room.gameState ?: return@withLock emptyList()
                        val advanced = engine.advanceToNextPlayer(s)
                        val summary = advanced.pendingTurnSummary
                        if (summary != null) {
                            room.completedTurnSummarySeq += 1L
                            room.latestCompletedTurnSummary = summary
                        }
                        room.gameState = advanced.copy(pendingTurnSummary = null)
                        val next = room.gameState?.currentPlayer
                        if (next != null && next.isAi && room.gameState?.turnPhase != TurnPhase.GAME_OVER) {
                            nextAiId = next.id
                        }
                        broadcastGameSyncLocked(room)
                    }
                    deliver(endTurnOutbound)
                    val resolvedNextAiId = nextAiId
                    if (resolvedNextAiId != null) {
                        currentAiId = resolvedNextAiId
                    } else {
                        return
                    }
                }

                TurnPhase.MOVING, TurnPhase.GAME_OVER -> return
            }
        }
    }

    private fun findRoomForConnectionLocked(connectionId: String): Pair<ManagedRoom, String>? {
        val binding = connectionBindings[connectionId] ?: return null
        val room = rooms[binding.roomCode] ?: return null
        return room to binding.clientId
    }

    private fun broadcastLobbyLocked(room: ManagedRoom): List<Pair<String, ServerMessage>> {
        val msg = ServerMessage.LobbyUpdated(room.lobby)
        return room.clientConnections.values.map { connId -> connId to msg }
    }

    private fun broadcastGameSyncLocked(room: ManagedRoom): List<Pair<String, ServerMessage>> {
        val payload = buildSyncPayloadLocked(room) ?: return emptyList()
        val msg = ServerMessage.GameSync(payload)
        return room.clientConnections.values.map { connId -> connId to msg }
    }

    private fun buildSyncPayloadLocked(room: ManagedRoom): OnlineGameSyncPayload? {
        val state = room.gameState ?: return null
        val connectedPlayerIds = room.lobby.members
            .filter { it.isConnected && it.seatPlayerId != null }
            .mapNotNull { it.seatPlayerId }
            .toSet()

        return OnlineGameSyncPayload(
            turnNumber = state.turnNumber,
            currentPlayerIndex = state.currentPlayerIndex,
            players = state.players,
            ownerships = state.ownerships,
            lastDice = state.lastDice,
            hasRolledThisTurn = state.hasRolledThisTurn,
            hasPlayedBlackjackThisTurn = state.hasPlayedBlackjackThisTurn,
            turnPhase = state.turnPhase,
            isMoving = state.isMoving,
            offeredPropertyTileIndex = state.offeredPropertyTileIndex,
            activeEventCardId = state.activeEventCard?.id,
            statusBanner = state.statusBanner,
            floatingNotice = state.floatingNotice,
            logs = state.logs,
            winnerId = state.winnerId,
            connectedPlayerIds = connectedPlayerIds,
            activeBlackjackSession = state.activeBlackjackSession?.copy(remainingDeck = emptyList()),
            completedTurnSummarySeq = room.completedTurnSummarySeq,
            completedTurnSummary = room.latestCompletedTurnSummary,
        )
    }

    private suspend fun deliver(messages: List<Pair<String, ServerMessage>>) {
        for ((connId, msg) in messages) {
            runCatching { sendToConnection(connId, msg) }
        }
    }

    private suspend fun delayIfPositive(ms: Long) {
        if (ms > 0L) delay(ms)
    }
}
