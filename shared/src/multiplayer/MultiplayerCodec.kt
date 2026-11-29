package com.example.davidsmonopoly.multiplayer

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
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

/**
 * Dependency-free, escaping-safe wire codec for online lobby and live match sync.
 * Identical across Android, Desktop JVM, Web WasmJS, and the Ktor Server module.
 */
object MultiplayerCodec {

    fun encodeClientMessage(message: ClientMessage): String = when (message) {
        is ClientMessage.CreateLobby ->
            "CREATE_LOBBY|${escape(message.displayName)}"
        is ClientMessage.JoinLobby ->
            "JOIN_LOBBY|${escape(message.roomCode)}|${escape(message.displayName)}"
        is ClientMessage.Reconnect ->
            "RECONNECT|${escape(message.roomCode)}|${escape(message.clientId)}"
        is ClientMessage.UpdateProfile ->
            "UPDATE_PROFILE|${escape(message.displayName)}|${message.pawn.name}"
        is ClientMessage.SetReady ->
            "SET_READY|${message.isReady}"
        is ClientMessage.AddAiBot ->
            "ADD_AI_BOT|${escape(message.name)}|${message.pawn.name}|${message.personality.name}"
        is ClientMessage.UpdateAiBot ->
            "UPDATE_AI_BOT|${escape(message.botId)}|${escape(message.name)}|${message.pawn.name}|${message.personality.name}"
        is ClientMessage.RemoveAiBot ->
            "REMOVE_AI_BOT|${escape(message.botId)}"
        ClientMessage.StartMatch -> "START_MATCH"
        ClientMessage.LeaveLobby -> "LEAVE_LOBBY"
        is ClientMessage.GameAction -> "GAME_ACTION|${encodeAction(message.action)}"
    }

    fun decodeClientMessage(raw: String): ClientMessage? {
        if (raw.isBlank()) return null
        val parts = raw.trim().split('|')
        return runCatching {
            when (parts[0]) {
                "CREATE_LOBBY" -> ClientMessage.CreateLobby(unescape(parts[1]))
                "JOIN_LOBBY" -> ClientMessage.JoinLobby(unescape(parts[1]), unescape(parts[2]))
                "RECONNECT" -> ClientMessage.Reconnect(unescape(parts[1]), unescape(parts[2]))
                "UPDATE_PROFILE" -> ClientMessage.UpdateProfile(unescape(parts[1]), PawnType.valueOf(parts[2]))
                "SET_READY" -> ClientMessage.SetReady(parts[1].toBooleanStrict())
                "ADD_AI_BOT" -> ClientMessage.AddAiBot(
                    name = unescape(parts[1]),
                    pawn = PawnType.valueOf(parts[2]),
                    personality = AiPersonality.valueOf(parts[3]),
                )
                "UPDATE_AI_BOT" -> ClientMessage.UpdateAiBot(
                    botId = unescape(parts[1]),
                    name = unescape(parts[2]),
                    pawn = PawnType.valueOf(parts[3]),
                    personality = AiPersonality.valueOf(parts[4]),
                )
                "REMOVE_AI_BOT" -> ClientMessage.RemoveAiBot(unescape(parts[1]))
                "START_MATCH" -> ClientMessage.StartMatch
                "LEAVE_LOBBY" -> ClientMessage.LeaveLobby
                "GAME_ACTION" -> decodeAction(parts.drop(1))?.let { ClientMessage.GameAction(it) }
                else -> null
            }
        }.getOrNull()
    }

    fun encodeServerMessage(message: ServerMessage): String = when (message) {
        is ServerMessage.SessionAssigned ->
            "SESSION_ASSIGNED\nclientId=${escape(message.clientId)}\nroomCode=${escape(message.roomCode)}"
        is ServerMessage.LobbyUpdated ->
            "LOBBY_UPDATED\n${encodeLobby(message.lobby)}"
        is ServerMessage.GameSync ->
            "GAME_SYNC\n${encodeGameSync(message.payload)}"
        is ServerMessage.ErrorNotice ->
            "ERROR_NOTICE\nmessage=${escape(message.message)}"
        is ServerMessage.LobbyClosed ->
            "LOBBY_CLOSED\nreason=${escape(message.reason)}"
    }

    fun decodeServerMessage(raw: String): ServerMessage? {
        if (raw.isBlank()) return null
        val lines = raw.lineSequence().map { it.trimEnd('\r') }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty()) return null
        val type = lines.first()
        val body = lines.drop(1)
        return runCatching {
            when (type) {
                "SESSION_ASSIGNED" -> {
                    val map = parseKeyValues(body)
                    ServerMessage.SessionAssigned(
                        clientId = unescape(map["clientId"] ?: return null),
                        roomCode = unescape(map["roomCode"] ?: return null),
                    )
                }
                "LOBBY_UPDATED" -> decodeLobby(body)?.let { ServerMessage.LobbyUpdated(it) }
                "GAME_SYNC" -> decodeGameSync(body)?.let { ServerMessage.GameSync(it) }
                "ERROR_NOTICE" -> {
                    val map = parseKeyValues(body)
                    ServerMessage.ErrorNotice(unescape(map["message"] ?: "Server error"))
                }
                "LOBBY_CLOSED" -> {
                    val map = parseKeyValues(body)
                    ServerMessage.LobbyClosed(unescape(map["reason"] ?: "Lobby closed"))
                }
                else -> null
            }
        }.getOrNull()
    }

    private fun encodeAction(action: OnlineGameAction): String = when (action) {
        OnlineGameAction.RollDice -> "ROLL"
        OnlineGameAction.PayStasisBail -> "PAY_BAIL"
        OnlineGameAction.UseStasisPass -> "USE_PASS"
        OnlineGameAction.BuyProperty -> "BUY"
        OnlineGameAction.DeclineProperty -> "DECLINE"
        OnlineGameAction.ConfirmEventCard -> "CONFIRM_EVENT"
        is OnlineGameAction.UpgradeProperty -> "UPGRADE|${action.tileIndex}"
        is OnlineGameAction.DowngradeProperty -> "DOWNGRADE|${action.tileIndex}"
        OnlineGameAction.EndTurn -> "END_TURN"
        OnlineGameAction.OpenBlackjack -> "BJ_OPEN"
        is OnlineGameAction.StartBlackjackHand -> "BJ_DEAL|${action.betAmount}"
        OnlineGameAction.BlackjackHit -> "BJ_HIT"
        OnlineGameAction.BlackjackStand -> "BJ_STAND"
        OnlineGameAction.BlackjackDoubleDown -> "BJ_DOUBLE"
        OnlineGameAction.BlackjackSplit -> "BJ_SPLIT"
        OnlineGameAction.CloseBlackjack -> "BJ_CLOSE"
    }

    private fun decodeAction(parts: List<String>): OnlineGameAction? {
        if (parts.isEmpty()) return null
        return when (parts[0]) {
            "ROLL" -> OnlineGameAction.RollDice
            "PAY_BAIL" -> OnlineGameAction.PayStasisBail
            "USE_PASS" -> OnlineGameAction.UseStasisPass
            "BUY" -> OnlineGameAction.BuyProperty
            "DECLINE" -> OnlineGameAction.DeclineProperty
            "CONFIRM_EVENT" -> OnlineGameAction.ConfirmEventCard
            "UPGRADE" -> OnlineGameAction.UpgradeProperty(parts[1].toInt())
            "DOWNGRADE" -> OnlineGameAction.DowngradeProperty(parts[1].toInt())
            "END_TURN" -> OnlineGameAction.EndTurn
            "BJ_OPEN" -> OnlineGameAction.OpenBlackjack
            "BJ_DEAL" -> OnlineGameAction.StartBlackjackHand(parts[1].toInt())
            "BJ_HIT" -> OnlineGameAction.BlackjackHit
            "BJ_STAND" -> OnlineGameAction.BlackjackStand
            "BJ_DOUBLE" -> OnlineGameAction.BlackjackDoubleDown
            "BJ_SPLIT" -> OnlineGameAction.BlackjackSplit
            "BJ_CLOSE" -> OnlineGameAction.CloseBlackjack
            else -> null
        }
    }

    private fun encodeLobby(lobby: LobbyState): String = buildList {
        add("code=${escape(lobby.code)}")
        add("hostClientId=${escape(lobby.hostClientId)}")
        add("maxPlayers=${lobby.maxPlayers}")
        add("status=${lobby.status.name}")
        for (m in lobby.members) {
            add(
                "member=${escape(m.clientId)}|${escape(m.displayName)}|${m.pawn.name}|${m.isReady}|${m.isConnected}|${m.seatPlayerId ?: ""}",
            )
        }
        for (b in lobby.aiBots) {
            add("bot=${escape(b.botId)}|${escape(b.name)}|${b.pawn.name}|${b.personality.name}")
        }
    }.joinToString("\n")

    private fun decodeLobby(lines: List<String>): LobbyState? {
        val fields = mutableMapOf<String, String>()
        val members = mutableListOf<LobbyMember>()
        val bots = mutableListOf<LobbyAiBot>()
        for (line in lines) {
            val eq = line.indexOf('=')
            if (eq <= 0) continue
            val key = line.substring(0, eq)
            val value = line.substring(eq + 1)
            when (key) {
                "member" -> {
                    val p = value.split('|')
                    if (p.size < 6) return null
                    members += LobbyMember(
                        clientId = unescape(p[0]),
                        displayName = unescape(p[1]),
                        pawn = PawnType.valueOf(p[2]),
                        isReady = p[3].toBooleanStrict(),
                        isConnected = p[4].toBooleanStrict(),
                        seatPlayerId = p[5].takeIf { it.isNotEmpty() }?.toIntOrNull(),
                    )
                }
                "bot" -> {
                    val p = value.split('|')
                    if (p.size < 4) return null
                    bots += LobbyAiBot(
                        botId = unescape(p[0]),
                        name = unescape(p[1]),
                        pawn = PawnType.valueOf(p[2]),
                        personality = AiPersonality.valueOf(p[3]),
                    )
                }
                else -> fields[key] = value
            }
        }
        return LobbyState(
            code = unescape(fields["code"] ?: return null),
            hostClientId = unescape(fields["hostClientId"] ?: return null),
            members = members,
            aiBots = bots,
            maxPlayers = fields["maxPlayers"]?.toIntOrNull() ?: 4,
            status = fields["status"]?.let { LobbyStatus.valueOf(it) } ?: LobbyStatus.WAITING,
        )
    }

    private fun encodeGameSync(payload: OnlineGameSyncPayload): String = buildList {
        add("turnNumber=${payload.turnNumber}")
        add("currentPlayerIndex=${payload.currentPlayerIndex}")
        add("lastDice=${payload.lastDice.first},${payload.lastDice.second}")
        add("hasRolledThisTurn=${payload.hasRolledThisTurn}")
        add("hasPlayedBlackjackThisTurn=${payload.hasPlayedBlackjackThisTurn}")
        add("turnPhase=${payload.turnPhase.name}")
        add("isMoving=${payload.isMoving}")
        add("offeredPropertyTileIndex=${payload.offeredPropertyTileIndex ?: ""}")
        add("activeEventCardId=${escape(payload.activeEventCardId ?: "")}")
        add("statusBanner=${escape(payload.statusBanner)}")
        add("floatingNotice=${escape(payload.floatingNotice ?: "")}")
        add("winnerId=${payload.winnerId ?: ""}")
        add("connectedPlayerIds=${payload.connectedPlayerIds.sorted().joinToString(",")}")
        add("completedTurnSummarySeq=${payload.completedTurnSummarySeq}")

        for (p in payload.players) {
            add(
                "player=${p.id}|${escape(p.name)}|${p.pawn.name}|${p.isAi}|${p.cash}|${p.position}|${p.inStasis}|${p.stasisTurns}|${p.stasisPassCount}|${p.isBankrupt}|${p.aiPersonality.name}",
            )
        }
        for (own in payload.ownerships.values.sortedBy { it.tileIndex }) {
            add("ownership=${own.tileIndex}|${own.ownerId}|${own.upgradeLevel}")
        }
        for (log in payload.logs.take(25)) {
            val argb = log.accentColor?.toArgb()?.toString() ?: ""
            add("log=${log.id}|$argb|${escape(log.message)}")
        }

        payload.activeBlackjackSession?.let { bj ->
            add(
                "bj=${bj.playerId}|${escape(bj.playerName)}|${bj.phase.name}|${bj.activeHandIndex}|${bj.totalWagered}|${bj.totalPayout}|${escape(bj.summaryText)}|${bj.visibleDealerCardCount}|${bj.isAnimating}|${bj.isSettled}",
            )
            add("bjDealer=${bj.dealerCards.joinToString(",") { encodeCard(it) }}")
            add("bjRevealed=${bj.revealedCards.joinToString(",") { encodeCard(it) }}")
            for (h in bj.hands) {
                val cardsStr = h.cards.joinToString(",") { encodeCard(it) }
                add(
                    "bjHand=$cardsStr|${h.wager}|${h.isDoubled}|${h.isFromSplit}|${h.isStood}|${h.outcome?.name ?: ""}|${h.payout}",
                )
            }
        }

        payload.completedTurnSummary?.let { ts ->
            add("tsMeta=${ts.turnNumber}|${ts.playerId}|${escape(ts.playerName)}|${ts.playerPawn.name}")
            for (r in ts.rentPaid) {
                add(
                    "tsRent=${r.tileIndex}|${escape(r.tileName)}|${escape(r.sectorCode)}|${r.upgradeLevel}|${escape(r.ownerName)}|${r.ownerPawn.name}|${r.amountPaid}|${r.causedBankruptcy}",
                )
            }
            for (b in ts.propertiesBought) {
                add("tsBought=${b.tileIndex}|${escape(b.tileName)}|${escape(b.sectorCode)}|${b.price}")
            }
            for (c in ts.chanceCards) {
                add("tsCard=${escape(c.deckName)}|${escape(c.title)}|${escape(c.description)}")
            }
            for (u in ts.propertiesUpgraded) {
                add(
                    "tsUpgrade=${u.tileIndex}|${escape(u.tileName)}|${escape(u.sectorCode)}|${u.fromLevel}|${u.toLevel}|${u.newRent}",
                )
            }
            ts.blackjackResult?.let { bj ->
                add("tsBj=${escape(bj.summaryText)}|${bj.totalWagered}|${bj.totalPayout}|${bj.handsPlayed}")
            }
        }
    }.joinToString("\n")

    private fun decodeGameSync(lines: List<String>): OnlineGameSyncPayload? {
        val fields = mutableMapOf<String, String>()
        val players = mutableListOf<Player>()
        val ownerships = mutableMapOf<Int, PropertyOwnership>()
        val logs = mutableListOf<GameLogEntry>()
        val bjHands = mutableListOf<BlackjackHand>()

        val tsRents = mutableListOf<RentPaidSummary>()
        val tsBought = mutableListOf<BoughtPropertySummary>()
        val tsCards = mutableListOf<DrawnCardSummary>()
        val tsUpgrades = mutableListOf<UpgradedPropertySummary>()
        var tsBj: BlackjackTurnSummary? = null

        for (line in lines) {
            val eq = line.indexOf('=')
            if (eq <= 0) continue
            val key = line.substring(0, eq)
            val value = line.substring(eq + 1)
            when (key) {
                "player" -> {
                    val p = value.split('|')
                    if (p.size < 11) return null
                    players += Player(
                        id = p[0].toInt(),
                        name = unescape(p[1]),
                        pawn = PawnType.valueOf(p[2]),
                        isAi = p[3].toBooleanStrict(),
                        cash = p[4].toInt(),
                        position = p[5].toInt(),
                        inStasis = p[6].toBooleanStrict(),
                        stasisTurns = p[7].toInt(),
                        stasisPassCount = p[8].toInt(),
                        isBankrupt = p[9].toBooleanStrict(),
                        aiPersonality = AiPersonality.valueOf(p[10]),
                    )
                }
                "ownership" -> {
                    val p = value.split('|')
                    if (p.size < 3) return null
                    val tileIndex = p[0].toInt()
                    ownerships[tileIndex] = PropertyOwnership(tileIndex, p[1].toInt(), p[2].toInt())
                }
                "log" -> {
                    val p = value.split('|', limit = 3)
                    if (p.size < 3) continue
                    val accent = p[1].toIntOrNull()?.let { Color(it) }
                    logs += GameLogEntry(id = p[0].toLong(), message = unescape(p[2]), accentColor = accent)
                }
                "bjHand" -> {
                    val p = value.split('|')
                    if (p.size < 7) return null
                    val cards = p[0].takeIf { it.isNotEmpty() }?.split(',')?.mapNotNull(::decodeCard) ?: emptyList()
                    bjHands += BlackjackHand(
                        cards = cards,
                        wager = p[1].toInt(),
                        isDoubled = p[2].toBooleanStrict(),
                        isFromSplit = p[3].toBooleanStrict(),
                        isStood = p[4].toBooleanStrict(),
                        outcome = p[5].takeIf { it.isNotEmpty() }?.let { BlackjackHandOutcome.valueOf(it) },
                        payout = p[6].toInt(),
                    )
                }
                "tsRent" -> {
                    val p = value.split('|')
                    if (p.size >= 8) {
                        tsRents += RentPaidSummary(
                            tileIndex = p[0].toInt(),
                            tileName = unescape(p[1]),
                            sectorCode = unescape(p[2]),
                            upgradeLevel = p[3].toInt(),
                            ownerName = unescape(p[4]),
                            ownerPawn = PawnType.valueOf(p[5]),
                            amountPaid = p[6].toInt(),
                            causedBankruptcy = p[7].toBooleanStrict(),
                        )
                    }
                }
                "tsBought" -> {
                    val p = value.split('|')
                    if (p.size >= 4) {
                        tsBought += BoughtPropertySummary(
                            tileIndex = p[0].toInt(),
                            tileName = unescape(p[1]),
                            sectorCode = unescape(p[2]),
                            price = p[3].toInt(),
                        )
                    }
                }
                "tsCard" -> {
                    val p = value.split('|')
                    if (p.size >= 3) {
                        tsCards += DrawnCardSummary(
                            deckName = unescape(p[0]),
                            title = unescape(p[1]),
                            description = unescape(p[2]),
                        )
                    }
                }
                "tsUpgrade" -> {
                    val p = value.split('|')
                    if (p.size >= 6) {
                        tsUpgrades += UpgradedPropertySummary(
                            tileIndex = p[0].toInt(),
                            tileName = unescape(p[1]),
                            sectorCode = unescape(p[2]),
                            fromLevel = p[3].toInt(),
                            toLevel = p[4].toInt(),
                            newRent = p[5].toInt(),
                        )
                    }
                }
                "tsBj" -> {
                    val p = value.split('|')
                    if (p.size >= 4) {
                        tsBj = BlackjackTurnSummary(
                            summaryText = unescape(p[0]),
                            totalWagered = p[1].toInt(),
                            totalPayout = p[2].toInt(),
                            handsPlayed = p[3].toInt(),
                        )
                    }
                }
                else -> fields[key] = value
            }
        }

        if (players.size !in 2..4) return null

        val diceParts = fields["lastDice"]?.split(',')
        val lastDice = if (diceParts != null && diceParts.size == 2) {
            (diceParts[0].toIntOrNull() ?: 1) to (diceParts[1].toIntOrNull() ?: 1)
        } else {
            1 to 1
        }
        val connectedIds = fields["connectedPlayerIds"]
            ?.takeIf { it.isNotEmpty() }
            ?.split(',')
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?: emptySet()

        val blackjackSession = fields["bj"]?.let { rawBj ->
            val p = rawBj.split('|')
            if (p.size < 10) return null
            val dealerCards = fields["bjDealer"]
                ?.takeIf { it.isNotEmpty() }
                ?.split(',')
                ?.mapNotNull(::decodeCard)
                ?: emptyList()
            val revealedCards = fields["bjRevealed"]
                ?.takeIf { it.isNotEmpty() }
                ?.split(',')
                ?.mapNotNull(::decodeCard)
                ?.toSet()
                ?: emptySet()
            BlackjackSession(
                playerId = p[0].toInt(),
                playerName = unescape(p[1]),
                phase = BlackjackPhase.valueOf(p[2]),
                hands = bjHands,
                activeHandIndex = p[3].toInt(),
                dealerCards = dealerCards,
                remainingDeck = emptyList(),
                totalWagered = p[4].toInt(),
                totalPayout = p[5].toInt(),
                summaryText = unescape(p[6]),
                revealedCards = revealedCards,
                visibleDealerCardCount = p[7].toInt(),
                isAnimating = p[8].toBooleanStrict(),
                isSettled = p[9].toBooleanStrict(),
            )
        }

        val turnSummary = fields["tsMeta"]?.let { meta ->
            val p = meta.split('|')
            if (p.size < 4) null
            else TurnSummary(
                turnNumber = p[0].toInt(),
                playerId = p[1].toInt(),
                playerName = unescape(p[2]),
                playerPawn = PawnType.valueOf(p[3]),
                rentPaid = tsRents,
                propertiesBought = tsBought,
                chanceCards = tsCards,
                propertiesUpgraded = tsUpgrades,
                blackjackResult = tsBj,
            )
        }

        return OnlineGameSyncPayload(
            turnNumber = fields["turnNumber"]?.toIntOrNull() ?: 1,
            currentPlayerIndex = (fields["currentPlayerIndex"]?.toIntOrNull() ?: 0).coerceIn(0, players.lastIndex),
            players = players,
            ownerships = ownerships,
            lastDice = lastDice,
            hasRolledThisTurn = fields["hasRolledThisTurn"]?.toBooleanStrictOrNull() ?: false,
            hasPlayedBlackjackThisTurn = fields["hasPlayedBlackjackThisTurn"]?.toBooleanStrictOrNull() ?: false,
            turnPhase = fields["turnPhase"]?.let { TurnPhase.valueOf(it) } ?: TurnPhase.AWAITING_ROLL,
            isMoving = fields["isMoving"]?.toBooleanStrictOrNull() ?: false,
            offeredPropertyTileIndex = fields["offeredPropertyTileIndex"]?.takeIf { it.isNotEmpty() }?.toIntOrNull(),
            activeEventCardId = fields["activeEventCardId"]?.takeIf { it.isNotEmpty() }?.let(::unescape),
            statusBanner = fields["statusBanner"]?.let(::unescape) ?: "",
            floatingNotice = fields["floatingNotice"]?.takeIf { it.isNotEmpty() }?.let(::unescape),
            logs = logs,
            winnerId = fields["winnerId"]?.takeIf { it.isNotEmpty() }?.toIntOrNull(),
            connectedPlayerIds = connectedIds,
            activeBlackjackSession = blackjackSession,
            completedTurnSummarySeq = fields["completedTurnSummarySeq"]?.toLongOrNull() ?: 0L,
            completedTurnSummary = turnSummary,
        )
    }

    private fun encodeCard(card: PlayingCard): String = "${card.rank.name}:${card.suit.name}"

    private fun decodeCard(raw: String): PlayingCard? {
        val parts = raw.split(':')
        if (parts.size != 2) return null
        return runCatching {
            PlayingCard(CardRank.valueOf(parts[0]), CardSuit.valueOf(parts[1]))
        }.getOrNull()
    }

    private fun parseKeyValues(lines: List<String>): Map<String, String> = buildMap {
        for (line in lines) {
            val eq = line.indexOf('=')
            if (eq > 0) {
                put(line.substring(0, eq), line.substring(eq + 1))
            }
        }
    }

    private fun escape(text: String): String = buildString(text.length) {
        for (ch in text) {
            when (ch) {
                '%' -> append("%25")
                '|' -> append("%7C")
                ',' -> append("%2C")
                '=' -> append("%3D")
                '\n' -> append("%0A")
                '\r' -> append("%0D")
                else -> append(ch)
            }
        }
    }

    private fun unescape(text: String): String = buildString(text.length) {
        var i = 0
        while (i < text.length) {
            if (text[i] == '%' && i + 2 < text.length) {
                when (text.substring(i, i + 3)) {
                    "%25" -> { append('%'); i += 3 }
                    "%7C" -> { append('|'); i += 3 }
                    "%2C" -> { append(','); i += 3 }
                    "%3D" -> { append('='); i += 3 }
                    "%0A" -> { append('\n'); i += 3 }
                    "%0D" -> { append('\r'); i += 3 }
                    else -> { append(text[i]); i++ }
                }
            } else {
                append(text[i])
                i++
            }
        }
    }
}
