package com.example.davidsmonopoly.game

import kotlin.random.Random

enum class CardSuit(val symbol: String, val isRed: Boolean) {
    SPADES("♠", false),
    HEARTS("♥", true),
    DIAMONDS("♦", true),
    CLUBS("♣", false),
}

enum class CardRank(val label: String, val baseValue: Int) {
    ACE("A", 11),
    TWO("2", 2),
    THREE("3", 3),
    FOUR("4", 4),
    FIVE("5", 5),
    SIX("6", 6),
    SEVEN("7", 7),
    EIGHT("8", 8),
    NINE("9", 9),
    TEN("10", 10),
    JACK("J", 10),
    QUEEN("Q", 10),
    KING("K", 10),
}

data class PlayingCard(
    val rank: CardRank,
    val suit: CardSuit,
) {
    val shortLabel: String get() = "${rank.label}${suit.symbol}"
}

data class HandEvaluation(
    val total: Int,
    val isSoft: Boolean,
) {
    val displayLabel: String
        get() = when {
            total > 21 -> "BUST ($total)"
            isSoft && total < 21 -> "Soft $total"
            else -> "$total"
        }
}

enum class BlackjackPhase {
    BETTING,
    PLAYER_TURN,
    RESOLVED,
}

enum class BlackjackHandOutcome(val label: String) {
    BLACKJACK("BLACKJACK 3:2"),
    WIN("WIN"),
    PUSH("PUSH"),
    BUST("BUST"),
    LOSE("DEALER WINS"),
}

data class BlackjackHand(
    val cards: List<PlayingCard>,
    val wager: Int,
    val isDoubled: Boolean = false,
    val isFromSplit: Boolean = false,
    val isStood: Boolean = false,
    val outcome: BlackjackHandOutcome? = null,
    val payout: Int = 0,
) {
    val evaluation: HandEvaluation
        get() = BlackjackEngine.evaluateHand(cards)

    val isBust: Boolean
        get() = evaluation.total > 21

    val isNaturalBlackjack: Boolean
        get() = !isFromSplit && cards.size == 2 && evaluation.total == 21

    val canSplitPair: Boolean
        get() = cards.size == 2 && cards[0].rank.baseValue == cards[1].rank.baseValue

    val netProfit: Int
        get() = payout - wager
}

data class BlackjackSession(
    val playerId: Int,
    val playerName: String,
    val phase: BlackjackPhase = BlackjackPhase.BETTING,
    val hands: List<BlackjackHand> = emptyList(),
    val activeHandIndex: Int = 0,
    val dealerCards: List<PlayingCard> = emptyList(),
    val remainingDeck: List<PlayingCard> = emptyList(),
    val totalWagered: Int = 0,
    val totalPayout: Int = 0,
    val summaryText: String = "",
    val revealedCards: Set<PlayingCard> = emptySet(),
    val visibleDealerCardCount: Int = dealerCards.size,
    val isAnimating: Boolean = false,
    val isSettled: Boolean = false,
) {
    val activeHand: BlackjackHand?
        get() = hands.getOrNull(activeHandIndex)

    val dealerHoleCardHidden: Boolean
        get() = phase == BlackjackPhase.PLAYER_TURN

    val dealerVisibleEvaluation: HandEvaluation
        get() = if (dealerHoleCardHidden) {
            BlackjackEngine.evaluateHand(dealerCards.take(1))
        } else {
            BlackjackEngine.evaluateHand(dealerCards)
        }

    val netProfit: Int
        get() = totalPayout - totalWagered

    val canDismiss: Boolean
        get() = phase == BlackjackPhase.BETTING || (phase == BlackjackPhase.RESOLVED && isSettled && !isAnimating)

    fun canDoubleActiveHand(availableCash: Int): Boolean {
        if (phase != BlackjackPhase.PLAYER_TURN || isAnimating) return false
        val hand = activeHand ?: return false
        return hand.cards.size == 2 && !hand.isDoubled && availableCash >= hand.wager
    }

    fun canSplitActiveHand(availableCash: Int): Boolean {
        if (phase != BlackjackPhase.PLAYER_TURN || isAnimating) return false
        if (hands.size >= BlackjackEngine.MAX_SPLIT_HANDS) return false
        val hand = activeHand ?: return false
        return hand.canSplitPair && availableCash >= hand.wager
    }
}

data class BlackjackStepResult(
    val session: BlackjackSession,
    val additionalWager: Int = 0,
)

object BlackjackEngine {
    const val MAX_SPLIT_HANDS = 4
    val PRESET_BETS: List<Int> = listOf(10, 50, 100, 300)

    fun incrementBet(currentBet: Int, increment: Int, maxCash: Int): Int {
        if (maxCash <= 0) return 0
        val base = currentBet.coerceAtLeast(0)
        val delta = increment.coerceAtLeast(0)
        return (base.toLong() + delta.toLong()).coerceAtMost(maxCash.toLong()).toInt()
    }

    fun createShuffledDeck(random: Random = Random.Default): List<PlayingCard> {
        val deck = buildList(52) {
            for (suit in CardSuit.entries) {
                for (rank in CardRank.entries) {
                    add(PlayingCard(rank, suit))
                }
            }
        }
        return deck.shuffled(random)
    }

    fun evaluateHand(cards: List<PlayingCard>): HandEvaluation {
        var total = 0
        var acesAsEleven = 0
        for (card in cards) {
            total += card.rank.baseValue
            if (card.rank == CardRank.ACE) {
                acesAsEleven++
            }
        }
        while (total > 21 && acesAsEleven > 0) {
            total -= 10
            acesAsEleven--
        }
        return HandEvaluation(total = total, isSoft = acesAsEleven > 0)
    }

    fun createBettingSession(playerId: Int, playerName: String): BlackjackSession =
        BlackjackSession(
            playerId = playerId,
            playerName = playerName,
            phase = BlackjackPhase.BETTING,
        )

    fun deal(
        playerId: Int,
        playerName: String,
        betAmount: Int,
        random: Random = Random.Default,
        customDeck: List<PlayingCard>? = null,
    ): BlackjackSession {
        require(betAmount >= 1) { "Bet must be at least 1 credit." }
        val shoe = (customDeck ?: createShuffledDeck(random)).toMutableList()
        val p1 = shoe.removeAt(0)
        val d1 = shoe.removeAt(0)
        val p2 = shoe.removeAt(0)
        val d2 = shoe.removeAt(0)

        val initialHand = BlackjackHand(cards = listOf(p1, p2), wager = betAmount)
        val dealerCards = listOf(d1, d2)

        val playerNatural = initialHand.isNaturalBlackjack
        val dealerNatural = evaluateHand(dealerCards).total == 21

        val baseSession = BlackjackSession(
            playerId = playerId,
            playerName = playerName,
            phase = BlackjackPhase.PLAYER_TURN,
            hands = listOf(initialHand),
            activeHandIndex = 0,
            dealerCards = dealerCards,
            remainingDeck = shoe.toList(),
            totalWagered = betAmount,
            revealedCards = setOf(p1, p2, d1),
            visibleDealerCardCount = dealerCards.size,
        )

        if (playerNatural || dealerNatural) {
            val (outcome, payout) = when {
                playerNatural && dealerNatural -> BlackjackHandOutcome.PUSH to betAmount
                playerNatural -> BlackjackHandOutcome.BLACKJACK to (betAmount + blackjackProfit(betAmount))
                else -> BlackjackHandOutcome.LOSE to 0
            }
            val resolvedHand = initialHand.copy(
                isStood = true,
                outcome = outcome,
                payout = payout,
            )
            return baseSession.copy(
                phase = BlackjackPhase.RESOLVED,
                hands = listOf(resolvedHand),
                totalPayout = payout,
                summaryText = buildSummaryText(listOf(resolvedHand), betAmount, payout),
                revealedCards = setOf(p1, p2, d1, d2),
                visibleDealerCardCount = dealerCards.size,
            )
        }

        return baseSession
    }

    fun hit(session: BlackjackSession): BlackjackStepResult {
        if (session.phase != BlackjackPhase.PLAYER_TURN) return BlackjackStepResult(session)
        val hand = session.activeHand ?: return BlackjackStepResult(session)
        val deck = session.remainingDeck.toMutableList()
        if (deck.isEmpty()) return BlackjackStepResult(session)

        val drawn = deck.removeAt(0)
        val newCards = hand.cards + drawn
        val eval = evaluateHand(newCards)
        val finishedHand = eval.total >= 21
        val updatedHand = hand.copy(
            cards = newCards,
            isStood = finishedHand,
            outcome = if (eval.total > 21) BlackjackHandOutcome.BUST else null,
        )
        val updatedHands = session.hands.mapIndexed { idx, h ->
            if (idx == session.activeHandIndex) updatedHand else h
        }
        val nextSession = session.copy(
            hands = updatedHands,
            remainingDeck = deck.toList(),
            revealedCards = session.revealedCards + drawn,
        )
        return BlackjackStepResult(
            session = if (finishedHand) advanceHandOrResolve(nextSession) else nextSession,
        )
    }

    fun stand(session: BlackjackSession): BlackjackStepResult {
        if (session.phase != BlackjackPhase.PLAYER_TURN) return BlackjackStepResult(session)
        if (session.activeHand == null) return BlackjackStepResult(session)
        val updatedHands = session.hands.mapIndexed { idx, h ->
            if (idx == session.activeHandIndex) h.copy(isStood = true) else h
        }
        return BlackjackStepResult(
            session = advanceHandOrResolve(session.copy(hands = updatedHands)),
        )
    }

    fun doubleDown(session: BlackjackSession, availableCash: Int): BlackjackStepResult {
        if (!session.canDoubleActiveHand(availableCash)) return BlackjackStepResult(session)
        val hand = session.activeHand ?: return BlackjackStepResult(session)
        val deck = session.remainingDeck.toMutableList()
        if (deck.isEmpty()) return BlackjackStepResult(session)

        val extraWager = hand.wager
        val drawn = deck.removeAt(0)
        val newCards = hand.cards + drawn
        val eval = evaluateHand(newCards)
        val updatedHand = hand.copy(
            cards = newCards,
            wager = hand.wager + extraWager,
            isDoubled = true,
            isStood = true,
            outcome = if (eval.total > 21) BlackjackHandOutcome.BUST else null,
        )
        val updatedHands = session.hands.mapIndexed { idx, h ->
            if (idx == session.activeHandIndex) updatedHand else h
        }
        val nextSession = session.copy(
            hands = updatedHands,
            remainingDeck = deck.toList(),
            totalWagered = session.totalWagered + extraWager,
            revealedCards = session.revealedCards + drawn,
        )
        return BlackjackStepResult(
            session = advanceHandOrResolve(nextSession),
            additionalWager = extraWager,
        )
    }

    fun split(session: BlackjackSession, availableCash: Int): BlackjackStepResult {
        if (!session.canSplitActiveHand(availableCash)) return BlackjackStepResult(session)
        val hand = session.activeHand ?: return BlackjackStepResult(session)
        val deck = session.remainingDeck.toMutableList()
        if (deck.size < 2) return BlackjackStepResult(session)

        val extraWager = hand.wager
        val card1 = hand.cards[0]
        val card2 = hand.cards[1]
        val draw1 = deck.removeAt(0)
        val draw2 = deck.removeAt(0)

        val hand1Cards = listOf(card1, draw1)
        val hand2Cards = listOf(card2, draw2)
        val hand1Done = evaluateHand(hand1Cards).total == 21
        val hand2Done = evaluateHand(hand2Cards).total == 21

        val splitHand1 = BlackjackHand(
            cards = hand1Cards,
            wager = hand.wager,
            isFromSplit = true,
            isStood = hand1Done,
        )
        val splitHand2 = BlackjackHand(
            cards = hand2Cards,
            wager = hand.wager,
            isFromSplit = true,
            isStood = hand2Done,
        )

        val newHands = buildList(session.hands.size + 1) {
            session.hands.forEachIndexed { idx, existing ->
                if (idx == session.activeHandIndex) {
                    add(splitHand1)
                    add(splitHand2)
                } else {
                    add(existing)
                }
            }
        }

        val nextSession = session.copy(
            hands = newHands,
            remainingDeck = deck.toList(),
            totalWagered = session.totalWagered + extraWager,
            revealedCards = session.revealedCards + draw1 + draw2,
        )
        val resolvedOrActive = if (hand1Done) {
            advanceHandOrResolve(nextSession)
        } else {
            nextSession
        }
        return BlackjackStepResult(
            session = resolvedOrActive,
            additionalWager = extraWager,
        )
    }

    private fun advanceHandOrResolve(session: BlackjackSession): BlackjackSession {
        val nextUnstoodIdx = session.hands.indexOfFirst { !it.isStood }
        if (nextUnstoodIdx >= 0) {
            return session.copy(activeHandIndex = nextUnstoodIdx)
        }
        return resolveDealerAndSettle(session)
    }

    private fun resolveDealerAndSettle(session: BlackjackSession): BlackjackSession {
        val deck = session.remainingDeck.toMutableList()
        val dealerCards = session.dealerCards.toMutableList()
        val anyLiveHand = session.hands.any { !it.isBust }

        if (anyLiveHand) {
            while (evaluateHand(dealerCards).total < 17 && deck.isNotEmpty()) {
                dealerCards += deck.removeAt(0)
            }
        }

        val dealerTotal = evaluateHand(dealerCards).total
        val settledHands = session.hands.map { hand ->
            val handTotal = hand.evaluation.total
            val (outcome, payout) = when {
                handTotal > 21 -> BlackjackHandOutcome.BUST to 0
                dealerTotal > 21 -> BlackjackHandOutcome.WIN to (hand.wager * 2)
                handTotal > dealerTotal -> BlackjackHandOutcome.WIN to (hand.wager * 2)
                handTotal == dealerTotal -> BlackjackHandOutcome.PUSH to hand.wager
                else -> BlackjackHandOutcome.LOSE to 0
            }
            hand.copy(
                isStood = true,
                outcome = outcome,
                payout = payout,
            )
        }

        val totalPayout = settledHands.sumOf { it.payout }
        return session.copy(
            phase = BlackjackPhase.RESOLVED,
            hands = settledHands,
            dealerCards = dealerCards.toList(),
            remainingDeck = deck.toList(),
            totalPayout = totalPayout,
            summaryText = buildSummaryText(settledHands, session.totalWagered, totalPayout),
            revealedCards = (settledHands.flatMap { it.cards } + dealerCards).toSet(),
            visibleDealerCardCount = dealerCards.size,
        )
    }

    private fun blackjackProfit(betAmount: Int): Int = ((betAmount * 3) / 2).coerceAtLeast(1)

    private fun buildSummaryText(
        hands: List<BlackjackHand>,
        totalWagered: Int,
        totalPayout: Int,
    ): String {
        val net = totalPayout - totalWagered
        if (hands.size == 1) {
            val only = hands.first()
            return when (only.outcome) {
                BlackjackHandOutcome.BLACKJACK -> "BLACKJACK! Won +₵$net (3:2 payout)"
                BlackjackHandOutcome.WIN -> "YOU WIN! +₵$net credits"
                BlackjackHandOutcome.PUSH -> "PUSH — ₵$totalWagered wager returned"
                BlackjackHandOutcome.BUST -> "BUST — Lost ₵$totalWagered"
                BlackjackHandOutcome.LOSE, null -> "DEALER WINS — Lost ₵$totalWagered"
            }
        }
        val wins = hands.count { it.outcome == BlackjackHandOutcome.WIN || it.outcome == BlackjackHandOutcome.BLACKJACK }
        val pushes = hands.count { it.outcome == BlackjackHandOutcome.PUSH }
        val losses = hands.size - wins - pushes
        val netLabel = when {
            net > 0 -> "+₵$net"
            net < 0 -> "-₵${-net}"
            else -> "₵0"
        }
        return "Split complete ($wins W / $pushes P / $losses L) • Net $netLabel"
    }
}
