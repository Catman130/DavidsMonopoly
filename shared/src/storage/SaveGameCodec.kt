package com.example.davidsmonopoly.storage

import com.example.davidsmonopoly.model.AiPersonality
import com.example.davidsmonopoly.model.PawnType
import com.example.davidsmonopoly.model.Player
import com.example.davidsmonopoly.model.PropertyOwnership
import com.example.davidsmonopoly.model.TurnPhase

/**
 * Dependency-free, escaping-safe serializer for [SavedGameSnapshot].
 * Works identically across Android, Desktop JVM, and Web WasmJS.
 */
object SaveGameCodec {

    private const val HEADER = "NEBULA_FRONTIER_SAVE"

    fun encode(snapshot: SavedGameSnapshot): String {
        val lines = mutableListOf<String>()
        lines += "$HEADER=${snapshot.version}"
        lines += "slotId=${snapshot.slotId}"
        lines += "slotLabel=${escape(snapshot.slotLabel)}"
        lines += "turnNumber=${snapshot.turnNumber}"
        lines += "currentPlayerIndex=${snapshot.currentPlayerIndex}"
        lines += "lastDice=${snapshot.lastDice.first},${snapshot.lastDice.second}"
        lines += "hasRolledThisTurn=${snapshot.hasRolledThisTurn}"
        lines += "hasPlayedBlackjackThisTurn=${snapshot.hasPlayedBlackjackThisTurn}"
        lines += "turnPhase=${snapshot.turnPhase.name}"
        lines += "offeredPropertyTileIndex=${snapshot.offeredPropertyTileIndex ?: ""}"
        lines += "activeEventCardId=${escape(snapshot.activeEventCardId ?: "")}"
        lines += "statusBanner=${escape(snapshot.statusBanner)}"
        lines += "winnerId=${snapshot.winnerId ?: ""}"
        lines += "signalDeck=${snapshot.signalDeckIds.joinToString(",") { escape(it) }}"
        lines += "anomalyDeck=${snapshot.anomalyDeckIds.joinToString(",") { escape(it) }}"

        for (p in snapshot.players) {
            lines += "player=${p.id}|${escape(p.name)}|${p.pawn.name}|${p.isAi}|${p.cash}|${p.position}|${p.inStasis}|${p.stasisTurns}|${p.stasisPassCount}|${p.isBankrupt}|${p.aiPersonality.name}"
        }

        for (own in snapshot.ownerships.values.sortedBy { it.tileIndex }) {
            lines += "ownership=${own.tileIndex}|${own.ownerId}|${own.upgradeLevel}"
        }

        for (log in snapshot.logs.take(20)) {
            lines += "log=${escape(log)}"
        }

        return lines.joinToString("\n")
    }

    fun decode(raw: String): SavedGameSnapshot? {
        if (raw.isBlank()) return null
        return try {
            val lines = raw.lineSequence()
                .map { it.trimEnd('\r') }
                .filter { it.isNotEmpty() }
                .toList()
            if (lines.isEmpty()) return null

            val headerParts = lines.first().split('=', limit = 2)
            if (headerParts.size != 2 || headerParts[0] != HEADER) return null
            val version = headerParts[1].toIntOrNull() ?: return null
            if (version != SavedGameSnapshot.CURRENT_VERSION) return null

            val fields = mutableMapOf<String, String>()
            val players = mutableListOf<Player>()
            val ownerships = mutableMapOf<Int, PropertyOwnership>()
            val logs = mutableListOf<String>()

            for (i in 1 until lines.size) {
                val eqIdx = lines[i].indexOf('=')
                if (eqIdx <= 0) continue
                val key = lines[i].substring(0, eqIdx)
                val value = lines[i].substring(eqIdx + 1)
                when (key) {
                    "player" -> {
                        val parts = value.split('|')
                        if (parts.size < 10) return null
                        val personality = parts.getOrNull(10)
                            ?.let { runCatching { AiPersonality.valueOf(it) }.getOrNull() }
                            ?: AiPersonality.BALANCED
                        players += Player(
                            id = parts[0].toInt(),
                            name = unescape(parts[1]),
                            pawn = PawnType.valueOf(parts[2]),
                            isAi = parts[3].toBooleanStrict(),
                            aiPersonality = personality,
                            cash = parts[4].toInt(),
                            position = parts[5].toInt(),
                            inStasis = parts[6].toBooleanStrict(),
                            stasisTurns = parts[7].toInt(),
                            stasisPassCount = parts[8].toInt(),
                            isBankrupt = parts[9].toBooleanStrict(),
                        )
                    }

                    "ownership" -> {
                        val parts = value.split('|')
                        if (parts.size < 3) return null
                        val tileIdx = parts[0].toInt()
                        ownerships[tileIdx] = PropertyOwnership(
                            tileIndex = tileIdx,
                            ownerId = parts[1].toInt(),
                            upgradeLevel = parts[2].toInt(),
                        )
                    }

                    "log" -> {
                        logs += unescape(value)
                    }

                    else -> fields[key] = value
                }
            }

            if (players.size !in 2..4) return null

            val slotId = fields["slotId"]?.toIntOrNull() ?: return null
            val slotLabel = fields["slotLabel"]?.let(::unescape)?.ifBlank { SavedGameSnapshot.defaultSlotLabel(slotId) }
                ?: SavedGameSnapshot.defaultSlotLabel(slotId)
            val turnNumber = (fields["turnNumber"]?.toIntOrNull() ?: 1).coerceAtLeast(1)
            val currentPlayerIndex = (fields["currentPlayerIndex"]?.toIntOrNull() ?: 0)
                .coerceIn(0, players.lastIndex)

            val diceParts = fields["lastDice"]?.split(',')
            val lastDice = if (diceParts != null && diceParts.size == 2) {
                (diceParts[0].toIntOrNull() ?: 1).coerceIn(1, 6) to
                    (diceParts[1].toIntOrNull() ?: 1).coerceIn(1, 6)
            } else {
                1 to 1
            }

            val hasRolledThisTurn = fields["hasRolledThisTurn"]?.toBooleanStrictOrNull() ?: false
            val hasPlayedBlackjackThisTurn = fields["hasPlayedBlackjackThisTurn"]?.toBooleanStrictOrNull() ?: false
            val turnPhase = fields["turnPhase"]?.let { runCatching { TurnPhase.valueOf(it) }.getOrNull() }
                ?: TurnPhase.AWAITING_ROLL
            val offeredPropertyTileIndex = fields["offeredPropertyTileIndex"]?.takeIf { it.isNotEmpty() }?.toIntOrNull()
            val activeEventCardId = fields["activeEventCardId"]?.takeIf { it.isNotEmpty() }?.let(::unescape)
            val statusBanner = fields["statusBanner"]?.let(::unescape) ?: "Mission resumed!"
            val winnerId = fields["winnerId"]?.takeIf { it.isNotEmpty() }?.toIntOrNull()
            val signalDeckIds = fields["signalDeck"]
                ?.takeIf { it.isNotEmpty() }
                ?.split(',')
                ?.map(::unescape)
                ?: emptyList()
            val anomalyDeckIds = fields["anomalyDeck"]
                ?.takeIf { it.isNotEmpty() }
                ?.split(',')
                ?.map(::unescape)
                ?: emptyList()

            SavedGameSnapshot(
                version = version,
                slotId = slotId,
                slotLabel = slotLabel,
                turnNumber = turnNumber,
                players = players,
                currentPlayerIndex = currentPlayerIndex,
                ownerships = ownerships,
                lastDice = lastDice,
                hasRolledThisTurn = hasRolledThisTurn,
                hasPlayedBlackjackThisTurn = hasPlayedBlackjackThisTurn,
                turnPhase = turnPhase,
                offeredPropertyTileIndex = offeredPropertyTileIndex,
                activeEventCardId = activeEventCardId,
                statusBanner = statusBanner,
                signalDeckIds = signalDeckIds,
                anomalyDeckIds = anomalyDeckIds,
                logs = logs,
                winnerId = winnerId,
            )
        } catch (_: Exception) {
            null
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
