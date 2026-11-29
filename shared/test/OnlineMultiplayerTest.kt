package com.example.davidsmonopoly

import androidx.compose.ui.graphics.Color
import com.example.davidsmonopoly.game.BlackjackHand
import com.example.davidsmonopoly.game.BlackjackHandOutcome
import com.example.davidsmonopoly.game.BlackjackPhase
import com.example.davidsmonopoly.game.BlackjackSession
import com.example.davidsmonopoly.game.CardRank
import com.example.davidsmonopoly.game.CardSuit
import com.example.davidsmonopoly.game.PlayingCard
import com.example.davidsmonopoly.model.AiPersonality
import com.example.davidsmonopoly.model.BlackjackTurnSummary
import com.example.davidsmonopoly.model.BoughtPropertySummary
import com.example.davidsmonopoly.model.DrawnCardSummary
import com.example.davidsmonopoly.model.GameLogEntry
import com.example.davidsmonopoly.model.PawnType
import com.example.davidsmonopoly.model.Player
import com.example.davidsmonopoly.model.PropertyOwnership
import com.example.davidsmonopoly.model.RentPaidSummary
import com.example.davidsmonopoly.model.TurnPhase
import com.example.davidsmonopoly.model.TurnSummary
import com.example.davidsmonopoly.model.UpgradedPropertySummary
import com.example.davidsmonopoly.multiplayer.ClientMessage
import com.example.davidsmonopoly.multiplayer.FirebaseAuthSession
import com.example.davidsmonopoly.multiplayer.FirestoreActionDoc
import com.example.davidsmonopoly.multiplayer.FirestoreBackend
import com.example.davidsmonopoly.multiplayer.FirestoreMultiplayerTransport
import com.example.davidsmonopoly.multiplayer.FirestoreNoticeDoc
import com.example.davidsmonopoly.multiplayer.FirestoreRoomDoc
import com.example.davidsmonopoly.multiplayer.LobbyAiBot
import com.example.davidsmonopoly.multiplayer.LobbyCodeGenerator
import com.example.davidsmonopoly.multiplayer.LobbyMember
import com.example.davidsmonopoly.multiplayer.LobbyState
import com.example.davidsmonopoly.multiplayer.LobbyStatus
import com.example.davidsmonopoly.multiplayer.MultiplayerCodec
import com.example.davidsmonopoly.multiplayer.OnlineGameAction
import com.example.davidsmonopoly.multiplayer.OnlineGameSyncPayload
import com.example.davidsmonopoly.multiplayer.OnlineRoomManager
import com.example.davidsmonopoly.multiplayer.OnlineRoomTimings
import com.example.davidsmonopoly.multiplayer.ServerMessage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class OnlineMultiplayerTest {

    @Test
    fun lobbyCodeGeneratorProducesValidNormalizedAndFormattedCodes() {
        val code = LobbyCodeGenerator.generate(Random(42))
        assertEquals(6, code.length)
        assertFalse(code.contains('0'))
        assertFalse(code.contains('O'))
        assertFalse(code.contains('1'))
        assertFalse(code.contains('I'))

        val formatted = LobbyCodeGenerator.formatDisplay(code)
        assertEquals(7, formatted.length)
        assertEquals('-', formatted[3])
        assertEquals(code, LobbyCodeGenerator.normalize(" ${formatted.lowercase()} "))
    }

    @Test
    fun codecRoundTripsAllClientMessages() {
        val messages = listOf<ClientMessage>(
            ClientMessage.CreateLobby("Cmdr | Alpha=1"),
            ClientMessage.JoinLobby("K7M9P2", "Pilot;Beta,2"),
            ClientMessage.Reconnect("K7M9P2", "p12"),
            ClientMessage.UpdateProfile("Nova\nCaptain", PawnType.WARP_COMET),
            ClientMessage.SetReady(true),
            ClientMessage.SetReady(false),
            ClientMessage.AddAiBot("Vega-AI", PawnType.MECH_WALKER, AiPersonality.AGGRESSIVE),
            ClientMessage.UpdateAiBot("bot1", "Orion-AI", PawnType.LUNAR_ROVER, AiPersonality.UPGRADER),
            ClientMessage.RemoveAiBot("bot1"),
            ClientMessage.StartMatch,
            ClientMessage.LeaveLobby,
            ClientMessage.GameAction(OnlineGameAction.RollDice),
            ClientMessage.GameAction(OnlineGameAction.PayStasisBail),
            ClientMessage.GameAction(OnlineGameAction.UseStasisPass),
            ClientMessage.GameAction(OnlineGameAction.BuyProperty),
            ClientMessage.GameAction(OnlineGameAction.DeclineProperty),
            ClientMessage.GameAction(OnlineGameAction.ConfirmEventCard),
            ClientMessage.GameAction(OnlineGameAction.UpgradeProperty(14)),
            ClientMessage.GameAction(OnlineGameAction.DowngradeProperty(23)),
            ClientMessage.GameAction(OnlineGameAction.EndTurn),
            ClientMessage.GameAction(OnlineGameAction.OpenBlackjack),
            ClientMessage.GameAction(OnlineGameAction.StartBlackjackHand(250)),
            ClientMessage.GameAction(OnlineGameAction.BlackjackHit),
            ClientMessage.GameAction(OnlineGameAction.BlackjackStand),
            ClientMessage.GameAction(OnlineGameAction.BlackjackDoubleDown),
            ClientMessage.GameAction(OnlineGameAction.BlackjackSplit),
            ClientMessage.GameAction(OnlineGameAction.CloseBlackjack),
        )

        for (original in messages) {
            val encoded = MultiplayerCodec.encodeClientMessage(original)
            val decoded = MultiplayerCodec.decodeClientMessage(encoded)
            assertEquals(original, decoded, "Failed round-trip for $original")
        }
    }

    @Test
    fun codecRoundTripsGameSyncWithLiveBlackjackAndTurnSummary() {
        val aceSpades = PlayingCard(CardRank.ACE, CardSuit.SPADES)
        val kingHearts = PlayingCard(CardRank.KING, CardSuit.HEARTS)
        val sevenClubs = PlayingCard(CardRank.SEVEN, CardSuit.CLUBS)
        val tenDiamonds = PlayingCard(CardRank.TEN, CardSuit.DIAMONDS)

        val blackjack = BlackjackSession(
            playerId = 0,
            playerName = "Commander | One",
            phase = BlackjackPhase.PLAYER_TURN,
            dealerCards = listOf(sevenClubs, tenDiamonds),
            hands = listOf(
                BlackjackHand(
                    cards = listOf(aceSpades, kingHearts),
                    wager = 100,
                    isDoubled = false,
                    isFromSplit = false,
                    isStood = true,
                    outcome = BlackjackHandOutcome.BLACKJACK,
                    payout = 250,
                ),
            ),
            activeHandIndex = 0,
            remainingDeck = emptyList(),
            totalWagered = 100,
            totalPayout = 250,
            summaryText = "Natural Blackjack! +₵150",
            revealedCards = setOf(aceSpades, kingHearts, sevenClubs),
            visibleDealerCardCount = 2,
            isAnimating = true,
            isSettled = false,
        )

        val turnSummary = TurnSummary(
            turnNumber = 4,
            playerId = 1,
            playerName = "Pilot;Two",
            playerPawn = PawnType.HOVER_DRONE,
            rentPaid = listOf(
                RentPaidSummary(
                    tileIndex = 6,
                    tileName = "Helios Spire",
                    sectorCode = "S-06",
                    upgradeLevel = 2,
                    ownerName = "Commander | One",
                    ownerPawn = PawnType.STARFIGHTER,
                    amountPaid = 120,
                    causedBankruptcy = false,
                ),
            ),
            propertiesBought = listOf(
                BoughtPropertySummary(tileIndex = 11, tileName = "Cryo Lab", sectorCode = "S-11", price = 160),
            ),
            chanceCards = listOf(
                DrawnCardSummary(deckName = "Signal", title = "Solar Surge", description = "Collect ₵100; bonus"),
            ),
            propertiesUpgraded = listOf(
                UpgradedPropertySummary(
                    tileIndex = 11,
                    tileName = "Cryo Lab",
                    sectorCode = "S-11",
                    fromLevel = 0,
                    toLevel = 1,
                    newRent = 55,
                ),
            ),
            blackjackResult = BlackjackTurnSummary(
                summaryText = "Won ₵100 at Orbital Blackjack",
                totalWagered = 100,
                totalPayout = 200,
                handsPlayed = 1,
            ),
        )

        val payload = OnlineGameSyncPayload(
            turnNumber = 5,
            currentPlayerIndex = 0,
            players = listOf(
                Player(id = 0, name = "Commander | One", pawn = PawnType.STARFIGHTER, isAi = false, cash = 1650, position = 6),
                Player(
                    id = 1,
                    name = "Vega-AI",
                    pawn = PawnType.MECH_WALKER,
                    isAi = true,
                    aiPersonality = AiPersonality.AGGRESSIVE,
                    cash = 1320,
                    position = 14,
                    inStasis = true,
                    stasisTurns = 1,
                    stasisPassCount = 1,
                ),
            ),
            ownerships = mapOf(6 to PropertyOwnership(tileIndex = 6, ownerId = 0, upgradeLevel = 2)),
            lastDice = 4 to 3,
            hasRolledThisTurn = true,
            hasPlayedBlackjackThisTurn = true,
            turnPhase = TurnPhase.TURN_COMPLETE,
            isMoving = false,
            offeredPropertyTileIndex = null,
            activeEventCardId = "sig_01",
            statusBanner = "Commander | One won at Blackjack!",
            floatingNotice = "Natural 21!",
            logs = listOf(GameLogEntry(id = 7L, message = "Line1\nLine2 | ok", accentColor = Color(0xFF06B6D4))),
            winnerId = null,
            connectedPlayerIds = setOf(0),
            activeBlackjackSession = blackjack,
            completedTurnSummarySeq = 3L,
            completedTurnSummary = turnSummary,
        )

        val lobby = LobbyState(
            code = "K7M9P2",
            hostClientId = "p1",
            members = listOf(
                LobbyMember(clientId = "p1", displayName = "Commander | One", pawn = PawnType.STARFIGHTER, isReady = true, isConnected = true, seatPlayerId = 0),
            ),
            aiBots = listOf(
                LobbyAiBot(botId = "bot1", name = "Vega-AI", pawn = PawnType.MECH_WALKER, personality = AiPersonality.AGGRESSIVE),
            ),
            maxPlayers = 4,
            status = LobbyStatus.IN_GAME,
        )

        val serverMessages = listOf<ServerMessage>(
            ServerMessage.SessionAssigned(clientId = "p1", roomCode = "K7M9P2"),
            ServerMessage.LobbyUpdated(lobby),
            ServerMessage.GameSync(payload),
            ServerMessage.ErrorNotice("Only host can add AI | try again"),
            ServerMessage.LobbyClosed("Host disbanded room"),
        )

        for (original in serverMessages) {
            val encoded = MultiplayerCodec.encodeServerMessage(original)
            val decoded = MultiplayerCodec.decodeServerMessage(encoded)
            assertEquals(original, decoded, "Failed round-trip for $original")
        }
    }

    @Test
    fun hostOnlyAiBotControlAndLobbyLifecycle() = runTest {
        val inbox = mutableMapOf<String, MutableList<ServerMessage>>()
        val manager = OnlineRoomManager(
            scope = this,
            sendToConnection = { connId, msg ->
                inbox.getOrPut(connId) { mutableListOf() }.add(msg)
            },
            randomFactory = { Random(123) },
            codeRandom = Random(99),
            timings = OnlineRoomTimings.INSTANT,
        )

        // 1. Host creates lobby
        manager.handleMessage("conn-host", ClientMessage.CreateLobby("HostPilot"))
        val assignedHost = inbox["conn-host"]!!.filterIsInstance<ServerMessage.SessionAssigned>().last()
        val roomCode = assignedHost.roomCode
        assertEquals(6, roomCode.length)

        // 2. Guest joins using lowercase hyphenated code
        val formatted = LobbyCodeGenerator.formatDisplay(roomCode).lowercase()
        manager.handleMessage("conn-guest", ClientMessage.JoinLobby(formatted, "GuestPilot"))
        val lobbyAfterJoin = manager.getLobbySnapshot(roomCode)!!
        assertEquals(2, lobbyAfterJoin.members.size)
        assertTrue(lobbyAfterJoin.members[0].pawn != lobbyAfterJoin.members[1].pawn)

        // 3. Guest CANNOT add AI bots (host-only!)
        manager.handleMessage(
            "conn-guest",
            ClientMessage.AddAiBot("SneakyBot", PawnType.QUANTUM_CORE, AiPersonality.AGGRESSIVE),
        )
        assertTrue(manager.getLobbySnapshot(roomCode)!!.aiBots.isEmpty())
        val guestError = inbox["conn-guest"]!!.filterIsInstance<ServerMessage.ErrorNotice>().last()
        assertTrue(guestError.message.contains("host", ignoreCase = true))

        // 4. Host CAN add AI bot
        manager.handleMessage(
            "conn-host",
            ClientMessage.AddAiBot("Nova-AI", PawnType.QUANTUM_CORE, AiPersonality.UPGRADER),
        )
        val lobbyWithBot = manager.getLobbySnapshot(roomCode)!!
        assertEquals(1, lobbyWithBot.aiBots.size)
        val botId = lobbyWithBot.aiBots.first().botId

        // 5. Guest CANNOT update or remove AI bot
        manager.handleMessage(
            "conn-guest",
            ClientMessage.UpdateAiBot(botId, "HackedBot", PawnType.MECH_WALKER, AiPersonality.CONSERVATIVE),
        )
        manager.handleMessage("conn-guest", ClientMessage.RemoveAiBot(botId))
        assertEquals("Nova-AI", manager.getLobbySnapshot(roomCode)!!.aiBots.single().name)

        // 6. Duplicate pawn is rejected on profile update
        manager.handleMessage("conn-guest", ClientMessage.UpdateProfile("GuestPilot", PawnType.QUANTUM_CORE))
        assertTrue(manager.getLobbySnapshot(roomCode)!!.members[1].pawn != PawnType.QUANTUM_CORE)

        // 7. Host CAN update and remove AI bot
        manager.handleMessage(
            "conn-host",
            ClientMessage.UpdateAiBot(botId, "Vega-AI", PawnType.MECH_WALKER, AiPersonality.AGGRESSIVE),
        )
        assertEquals("Vega-AI", manager.getLobbySnapshot(roomCode)!!.aiBots.single().name)
        assertEquals(AiPersonality.AGGRESSIVE, manager.getLobbySnapshot(roomCode)!!.aiBots.single().personality)

        // 8. Non-host cannot start match, and host cannot start before guest is ready
        manager.handleMessage("conn-guest", ClientMessage.StartMatch)
        assertEquals(LobbyStatus.WAITING, manager.getLobbySnapshot(roomCode)!!.status)

        manager.handleMessage("conn-host", ClientMessage.StartMatch)
        assertEquals(LobbyStatus.WAITING, manager.getLobbySnapshot(roomCode)!!.status)

        // 9. Guest marks Ready -> Host launches match!
        manager.handleMessage("conn-guest", ClientMessage.SetReady(true))
        manager.handleMessage("conn-host", ClientMessage.StartMatch)
        val startedLobby = manager.getLobbySnapshot(roomCode)!!
        assertEquals(LobbyStatus.IN_GAME, startedLobby.status)
        assertEquals(0, startedLobby.members[0].seatPlayerId)
        assertEquals(1, startedLobby.members[1].seatPlayerId)

        val gameSyncHost = inbox["conn-host"]!!.filterIsInstance<ServerMessage.GameSync>().last().payload
        val gameSyncGuest = inbox["conn-guest"]!!.filterIsInstance<ServerMessage.GameSync>().last().payload
        assertEquals(3, gameSyncHost.players.size)
        assertEquals(gameSyncHost, gameSyncGuest)
        assertTrue(gameSyncHost.players[2].isAi)
    }

    @Test
    fun turnAuthorityLiveBlackjackSpectatingAndReconnectWorkEndToEnd() = runTest {
        val inbox = mutableMapOf<String, MutableList<ServerMessage>>()
        val manager = OnlineRoomManager(
            scope = this,
            sendToConnection = { connId, msg ->
                inbox.getOrPut(connId) { mutableListOf() }.add(msg)
            },
            randomFactory = { Random(7) },
            codeRandom = Random(77),
            timings = OnlineRoomTimings.INSTANT,
        )

        manager.handleMessage("host", ClientMessage.CreateLobby("Alice"))
        val hostSession = inbox["host"]!!.filterIsInstance<ServerMessage.SessionAssigned>().last()
        val code = hostSession.roomCode
        manager.handleMessage("guest", ClientMessage.JoinLobby(code, "Bob"))
        val guestSession = inbox["guest"]!!.filterIsInstance<ServerMessage.SessionAssigned>().last()
        manager.handleMessage("guest", ClientMessage.SetReady(true))
        manager.handleMessage("host", ClientMessage.StartMatch)

        // Out-of-turn guest cannot roll or open blackjack
        manager.handleMessage("guest", ClientMessage.GameAction(OnlineGameAction.RollDice))
        val guestErr = inbox["guest"]!!.filterIsInstance<ServerMessage.ErrorNotice>().last()
        assertTrue(guestErr.message.contains("not your turn", ignoreCase = true))

        // Alice opens Orbital Blackjack -> Bob receives live BETTING session
        manager.handleMessage("host", ClientMessage.GameAction(OnlineGameAction.OpenBlackjack))
        val bobSeesBetting = inbox["guest"]!!.filterIsInstance<ServerMessage.GameSync>().last().payload
        val bobBlackjack = bobSeesBetting.activeBlackjackSession
        assertNotNull(bobBlackjack)
        assertEquals(BlackjackPhase.BETTING, bobBlackjack.phase)

        // Alice deals a hand -> Bob receives live animating/face-down broadcast AND revealed broadcast!
        val guestSyncCountBeforeDeal = inbox["guest"]!!.filterIsInstance<ServerMessage.GameSync>().size
        manager.handleMessage("host", ClientMessage.GameAction(OnlineGameAction.StartBlackjackHand(50)))
        advanceUntilIdle()

        val guestSyncsAfterDeal = inbox["guest"]!!
            .filterIsInstance<ServerMessage.GameSync>()
            .drop(guestSyncCountBeforeDeal)
            .mapNotNull { it.payload.activeBlackjackSession }

        assertTrue(guestSyncsAfterDeal.any { it.isAnimating && it.revealedCards.isEmpty() }, "Spectator should see face-down cards before flip")
        assertTrue(guestSyncsAfterDeal.any { it.revealedCards.isNotEmpty() }, "Spectator should see cards flip live")

        // If hand is still in PLAYER_TURN, Alice stands so it resolves and settles
        val currentSession = manager.getGameStateSnapshot(code)!!.activeBlackjackSession!!
        if (currentSession.phase == BlackjackPhase.PLAYER_TURN) {
            manager.handleMessage("host", ClientMessage.GameAction(OnlineGameAction.BlackjackStand))
            advanceUntilIdle()
        }
        val settledForBob = inbox["guest"]!!.filterIsInstance<ServerMessage.GameSync>().last().payload.activeBlackjackSession!!
        assertEquals(BlackjackPhase.RESOLVED, settledForBob.phase)
        assertTrue(settledForBob.isSettled)
        assertFalse(settledForBob.isAnimating)

        // Alice closes Blackjack -> both players return to board
        manager.handleMessage("host", ClientMessage.GameAction(OnlineGameAction.CloseBlackjack))
        assertNull(inbox["guest"]!!.filterIsInstance<ServerMessage.GameSync>().last().payload.activeBlackjackSession)

        // Alice rolls dice and finishes her turn (handles landing phase if offer/event)
        manager.handleMessage("host", ClientMessage.GameAction(OnlineGameAction.RollDice))
        advanceUntilIdle()
        when (manager.getGameStateSnapshot(code)!!.turnPhase) {
            TurnPhase.OFFER_PURCHASE -> {
                manager.handleMessage("host", ClientMessage.GameAction(OnlineGameAction.DeclineProperty))
            }
            TurnPhase.SHOWING_EVENT_CARD -> {
                manager.handleMessage("host", ClientMessage.GameAction(OnlineGameAction.ConfirmEventCard))
                advanceUntilIdle()
                if (manager.getGameStateSnapshot(code)!!.turnPhase == TurnPhase.OFFER_PURCHASE) {
                    manager.handleMessage("host", ClientMessage.GameAction(OnlineGameAction.DeclineProperty))
                }
            }
            else -> Unit
        }
        if (manager.getGameStateSnapshot(code)!!.turnPhase == TurnPhase.TURN_COMPLETE) {
            manager.handleMessage("host", ClientMessage.GameAction(OnlineGameAction.EndTurn))
        }

        // Turn advances to Bob (seat 1) and TurnSummary includes Alice's Blackjack round!
        val afterEndTurn = inbox["guest"]!!.filterIsInstance<ServerMessage.GameSync>().last().payload
        assertEquals(1, afterEndTurn.currentPlayerIndex)
        assertEquals(1L, afterEndTurn.completedTurnSummarySeq)
        assertNotNull(afterEndTurn.completedTurnSummary?.blackjackResult)

        // Bob disconnects and reconnects on a new connection ID
        manager.onDisconnected("guest")
        val afterDrop = inbox["host"]!!.filterIsInstance<ServerMessage.GameSync>().last().payload
        assertEquals(setOf(0), afterDrop.connectedPlayerIds)

        manager.handleMessage("guest-reconnected", ClientMessage.Reconnect(code, guestSession.clientId))
        val afterReconnect = inbox["guest-reconnected"]!!.filterIsInstance<ServerMessage.GameSync>().last().payload
        assertEquals(setOf(0, 1), afterReconnect.connectedPlayerIds)
        assertEquals(1, afterReconnect.currentPlayerIndex)
    }

    private class FakeCloudFirestoreStore {
        val rooms = mutableMapOf<String, FirestoreRoomDoc>()
        val actions = mutableMapOf<String, MutableList<FirestoreActionDoc>>()
        val notices = mutableMapOf<Pair<String, String>, FirestoreNoticeDoc>()
        var nextActionSeq = 1L

        fun backendFor(uid: String): FirestoreBackend = object : FirestoreBackend {
            override suspend fun ensureSignedIn() = FirebaseAuthSession(
                uid = uid,
                idToken = "token-$uid",
                refreshToken = "refresh-$uid",
                expiresAtMs = Long.MAX_VALUE,
            )

            override suspend fun getRoom(roomCode: String): FirestoreRoomDoc? = rooms[roomCode]

            override suspend fun createRoom(doc: FirestoreRoomDoc) {
                rooms[doc.code] = doc
            }

            override suspend fun updateRoom(doc: FirestoreRoomDoc) {
                rooms[doc.code] = doc
            }

            override suspend fun deleteRoom(roomCode: String) {
                rooms.remove(roomCode)
            }

            override suspend fun createAction(
                roomCode: String,
                senderUid: String,
                payload: String,
                createdAt: Long,
            ): String {
                val id = "act-${nextActionSeq++}"
                actions.getOrPut(roomCode) { mutableListOf() }
                    .add(FirestoreActionDoc(id, senderUid, payload, createdAt))
                return id
            }

            override suspend fun listActions(roomCode: String): List<FirestoreActionDoc> =
                actions[roomCode]?.toList().orEmpty()

            override suspend fun deleteAction(roomCode: String, actionId: String) {
                actions[roomCode]?.removeAll { it.actionId == actionId }
            }

            override suspend fun upsertNotice(roomCode: String, doc: FirestoreNoticeDoc) {
                notices[roomCode to doc.targetUid] = doc
            }

            override suspend fun getNotice(roomCode: String, targetUid: String): FirestoreNoticeDoc? =
                notices[roomCode to targetUid]

            override suspend fun close() = Unit
        }
    }

    @Test
    fun firestoreMultiplayerTransportSyncsHostAndGuestThroughCloudDocuments() = runTest {
        val cloud = FakeCloudFirestoreStore()
        val hostTransport = FirestoreMultiplayerTransport(
            backend = cloud.backendFor("uid-host"),
            scope = this,
            pollIntervalMs = 0L,
            roomTimings = OnlineRoomTimings.INSTANT,
            randomFactory = { Random(55) },
            codeRandom = Random(88),
        )
        val guestTransport = FirestoreMultiplayerTransport(
            backend = cloud.backendFor("uid-guest"),
            scope = this,
            pollIntervalMs = 0L,
            roomTimings = OnlineRoomTimings.INSTANT,
            randomFactory = { Random(55) },
            codeRandom = Random(88),
        )

        val hostInbox = mutableListOf<ServerMessage>()
        val guestInbox = mutableListOf<ServerMessage>()
        val hostCollector = launch(UnconfinedTestDispatcher(testScheduler)) {
            hostTransport.incoming.collect { hostInbox += it }
        }
        val guestCollector = launch(UnconfinedTestDispatcher(testScheduler)) {
            guestTransport.incoming.collect { guestInbox += it }
        }

        assertTrue(hostTransport.connect("Firebase Cloud Firestore"))
        assertTrue(guestTransport.connect("Firebase Cloud Firestore"))

        // 1. Host creates lobby in Cloud Firestore
        assertTrue(hostTransport.send(ClientMessage.CreateLobby("HostCmdr")))
        advanceUntilIdle()
        val hostAssigned = hostInbox.filterIsInstance<ServerMessage.SessionAssigned>().last()
        val roomCode = hostAssigned.roomCode
        assertNotNull(cloud.rooms[roomCode])
        assertEquals("uid-host", cloud.rooms[roomCode]?.hostUid)

        // 2. Guest joins by code -> host processes Firestore action -> guest receives SessionAssigned + LobbyUpdated
        assertTrue(guestTransport.send(ClientMessage.JoinLobby(roomCode, "GuestPilot")))
        hostTransport.pollOnceForTesting()
        guestTransport.pollOnceForTesting()
        advanceUntilIdle()

        val guestAssigned = guestInbox.filterIsInstance<ServerMessage.SessionAssigned>().lastOrNull()
        assertNotNull(guestAssigned)
        assertEquals(roomCode, guestAssigned.roomCode)
        val guestLobby = guestInbox.filterIsInstance<ServerMessage.LobbyUpdated>().last().lobby
        assertEquals(2, guestLobby.members.size)

        // 3. Guest cannot add AI bot -> receives ErrorNotice via Firestore notices/{uid-guest}
        guestTransport.send(ClientMessage.AddAiBot("IllegalBot", PawnType.QUANTUM_CORE, AiPersonality.AGGRESSIVE))
        hostTransport.pollOnceForTesting()
        guestTransport.pollOnceForTesting()
        advanceUntilIdle()
        val guestErr = guestInbox.filterIsInstance<ServerMessage.ErrorNotice>().lastOrNull()
        assertNotNull(guestErr)
        assertTrue(guestErr.message.contains("host", ignoreCase = true))

        // 4. Host adds AI bot, guest marks Ready, host starts match
        hostTransport.send(ClientMessage.AddAiBot("Nova-AI", PawnType.QUANTUM_CORE, AiPersonality.BALANCED))
        guestTransport.send(ClientMessage.SetReady(true))
        hostTransport.pollOnceForTesting()
        hostTransport.send(ClientMessage.StartMatch)
        guestTransport.pollOnceForTesting()
        advanceUntilIdle()

        val guestStartSync = guestInbox.filterIsInstance<ServerMessage.GameSync>().last().payload
        assertEquals(3, guestStartSync.players.size)
        assertTrue(guestStartSync.players[2].isAi)

        // 5. Host plays Orbital Blackjack -> Guest watches the live cards through Firestore sync!
        hostTransport.send(ClientMessage.GameAction(OnlineGameAction.OpenBlackjack))
        guestTransport.pollOnceForTesting()
        advanceUntilIdle()
        assertEquals(
            BlackjackPhase.BETTING,
            guestInbox.filterIsInstance<ServerMessage.GameSync>().last().payload.activeBlackjackSession?.phase,
        )

        hostTransport.send(ClientMessage.GameAction(OnlineGameAction.StartBlackjackHand(50)))
        advanceUntilIdle()
        guestTransport.pollOnceForTesting()
        advanceUntilIdle()
        val liveSessionForGuest = guestInbox.filterIsInstance<ServerMessage.GameSync>().last().payload.activeBlackjackSession
        assertNotNull(liveSessionForGuest)
        assertTrue(liveSessionForGuest.revealedCards.isNotEmpty())

        // 6. Host disconnects -> room marked CLOSED -> guest receives LobbyClosed
        hostTransport.disconnect()
        guestTransport.pollOnceForTesting()
        advanceUntilIdle()
        assertTrue(guestInbox.filterIsInstance<ServerMessage.LobbyClosed>().isNotEmpty())

        hostCollector.cancel()
        guestCollector.cancel()
    }
}
