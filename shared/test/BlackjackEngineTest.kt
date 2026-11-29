package com.example.davidsmonopoly

import com.example.davidsmonopoly.game.BlackjackEngine
import com.example.davidsmonopoly.game.BlackjackHandOutcome
import com.example.davidsmonopoly.game.BlackjackPhase
import com.example.davidsmonopoly.game.CardRank
import com.example.davidsmonopoly.game.CardSuit
import com.example.davidsmonopoly.game.MonopolyGameEngine
import com.example.davidsmonopoly.game.PlayingCard
import com.example.davidsmonopoly.model.PawnType
import com.example.davidsmonopoly.model.PlayerSetupConfig
import com.example.davidsmonopoly.storage.SaveGameCodec
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BlackjackEngineTest {

    private fun card(rank: CardRank, suit: CardSuit = CardSuit.SPADES) = PlayingCard(rank, suit)

    private fun twoPlayerConfigs() = listOf(
        PlayerSetupConfig("Commander", PawnType.STARFIGHTER, isAi = false),
        PlayerSetupConfig("Pilot 2", PawnType.HOVER_DRONE, isAi = false),
    )

    @Test
    fun softAceEvaluationAdjustsToPreventBust() {
        val soft17 = BlackjackEngine.evaluateHand(listOf(card(CardRank.ACE), card(CardRank.SIX)))
        assertEquals(17, soft17.total)
        assertTrue(soft17.isSoft)

        val hard17 = BlackjackEngine.evaluateHand(listOf(card(CardRank.ACE), card(CardRank.SIX), card(CardRank.TEN)))
        assertEquals(17, hard17.total)
        assertFalse(hard17.isSoft)

        val twoAcesAndNine = BlackjackEngine.evaluateHand(listOf(card(CardRank.ACE), card(CardRank.ACE), card(CardRank.NINE)))
        assertEquals(21, twoAcesAndNine.total)
        assertTrue(twoAcesAndNine.isSoft)
    }

    @Test
    fun naturalBlackjackPaysThreeToTwoImmediatelyAndConsumesTurnLimit() {
        val engine = MonopolyGameEngine(Random(1))
        var state = engine.createNewGame(twoPlayerConfigs())
        val startCash = state.players[0].cash

        // Deck order: p1=Ace, d1=10, p2=King (Natural 21!), d2=8 (Dealer 18)
        val deck = listOf(
            card(CardRank.ACE, CardSuit.SPADES),
            card(CardRank.TEN, CardSuit.CLUBS),
            card(CardRank.KING, CardSuit.HEARTS),
            card(CardRank.EIGHT, CardSuit.DIAMONDS),
        )

        state = engine.openBlackjack(state, playerId = 0)
        assertNotNull(state.activeBlackjackSession)
        state = engine.startBlackjackRound(state, playerId = 0, betAmount = 100, customDeck = deck)

        val session = assertNotNull(state.activeBlackjackSession)
        assertEquals(BlackjackPhase.RESOLVED, session.phase)
        assertEquals(BlackjackHandOutcome.BLACKJACK, session.hands.single().outcome)
        assertEquals(250, session.totalPayout)
        assertEquals(startCash + 150, state.players[0].cash)
        assertTrue(state.hasPlayedBlackjackThisTurn)

        // Closing after resolution prevents opening another round on the same turn
        state = engine.closeBlackjack(state)
        assertNull(state.activeBlackjackSession)
        val reopened = engine.openBlackjack(state, playerId = 0)
        assertNull(reopened.activeBlackjackSession, "Player must be limited to one Blackjack round per turn")

        // Save/Load preserves hasPlayedBlackjackThisTurn so reloading cannot bypass the limit
        val encoded = SaveGameCodec.encode(engine.exportSnapshot(state, slotId = 1))
        val decoded = assertNotNull(SaveGameCodec.decode(encoded))
        assertTrue(decoded.hasPlayedBlackjackThisTurn)
        val restored = engine.restoreSnapshot(decoded)
        assertTrue(restored.hasPlayedBlackjackThisTurn)

        // Next turn resets the once-per-turn flag
        val nextTurn = engine.advanceToNextPlayer(state)
        assertFalse(nextTurn.hasPlayedBlackjackThisTurn)
    }

    @Test
    fun cancelBeforeDealingDoesNotConsumeRoundAndCustomBetsAreValidated() {
        val engine = MonopolyGameEngine(Random(2))
        var state = engine.createNewGame(twoPlayerConfigs())
        val startCash = state.players[0].cash

        state = engine.openBlackjack(state, playerId = 0)
        assertNotNull(state.activeBlackjackSession)

        // Invalid custom bets (0 and > cash) are rejected
        val zeroBet = engine.startBlackjackRound(state, playerId = 0, betAmount = 0)
        assertEquals(BlackjackPhase.BETTING, zeroBet.activeBlackjackSession?.phase)
        assertFalse(zeroBet.hasPlayedBlackjackThisTurn)

        val overBet = engine.startBlackjackRound(state, playerId = 0, betAmount = startCash + 1)
        assertEquals(BlackjackPhase.BETTING, overBet.activeBlackjackSession?.phase)
        assertFalse(overBet.hasPlayedBlackjackThisTurn)

        // Cancel during BETTING leaves hasPlayedBlackjackThisTurn false
        state = engine.closeBlackjack(state)
        assertNull(state.activeBlackjackSession)
        assertFalse(state.hasPlayedBlackjackThisTurn)

        // Re-open and place a custom bet of ₵73
        val deck = listOf(
            card(CardRank.TEN),
            card(CardRank.NINE),
            card(CardRank.NINE), // Player 19
            card(CardRank.EIGHT), // Dealer 17
        )
        state = engine.openBlackjack(state, playerId = 0)
        state = engine.startBlackjackRound(state, playerId = 0, betAmount = 73, customDeck = deck)
        state = engine.blackjackStand(state, playerId = 0)
        assertEquals(startCash + 73, state.players[0].cash)
    }

    @Test
    fun doubleDownDoublesWagerDrawsOneCardAndAutoStands() {
        val engine = MonopolyGameEngine(Random(3))
        var state = engine.createNewGame(twoPlayerConfigs())
        val startCash = state.players[0].cash

        // p1=5, d1=9, p2=6 (Player 11), d2=7 (Dealer 16), next card=10 (Player 21), dealer draw=2 (Dealer 18)
        val deck = listOf(
            card(CardRank.FIVE),
            card(CardRank.NINE),
            card(CardRank.SIX),
            card(CardRank.SEVEN),
            card(CardRank.TEN),
            card(CardRank.TWO),
        )
        state = engine.openBlackjack(state, playerId = 0)
        state = engine.startBlackjackRound(state, playerId = 0, betAmount = 100, customDeck = deck)
        assertEquals(startCash - 100, state.players[0].cash)
        assertTrue(state.activeBlackjackSession!!.canDoubleActiveHand(state.players[0].cash))

        state = engine.blackjackDoubleDown(state, playerId = 0)
        val session = assertNotNull(state.activeBlackjackSession)
        assertEquals(BlackjackPhase.RESOLVED, session.phase)
        assertEquals(200, session.totalWagered)
        assertEquals(400, session.totalPayout)
        assertTrue(session.hands.single().isDoubled)
        assertEquals(BlackjackHandOutcome.WIN, session.hands.single().outcome)
        assertEquals(startCash + 200, state.players[0].cash)
    }

    @Test
    fun splitHandsSupportsDoubleAfterSplitAndSettlesEachHandIndependently() {
        val engine = MonopolyGameEngine(Random(4))
        var state = engine.createNewGame(twoPlayerConfigs())
        val startCash = state.players[0].cash

        // Initial: p1=8, d1=10, p2=8 (pair!), d2=8 (Dealer 18)
        // Split draws: hand1 gets 3 (-> 11), hand2 gets 9 (-> 17)
        // Hand 1 doubles: draws 10 (-> 21, wager ₵100 -> beats Dealer 18, wins ₵200)
        // Hand 2 stands on 17 (wager ₵50 -> loses to Dealer 18, payout ₵0)
        // Total wagered = 150, total payout = 200, net = +50
        val deck = listOf(
            card(CardRank.EIGHT, CardSuit.SPADES),
            card(CardRank.TEN, CardSuit.CLUBS),
            card(CardRank.EIGHT, CardSuit.HEARTS),
            card(CardRank.EIGHT, CardSuit.DIAMONDS),
            card(CardRank.THREE, CardSuit.SPADES),
            card(CardRank.NINE, CardSuit.HEARTS),
            card(CardRank.TEN, CardSuit.SPADES),
        )

        state = engine.openBlackjack(state, playerId = 0)
        state = engine.startBlackjackRound(state, playerId = 0, betAmount = 50, customDeck = deck)
        assertTrue(state.activeBlackjackSession!!.canSplitActiveHand(state.players[0].cash))

        // Split the 8-8 pair (deducts second ₵50 wager)
        state = engine.blackjackSplit(state, playerId = 0)
        val afterSplit = assertNotNull(state.activeBlackjackSession)
        assertEquals(BlackjackPhase.PLAYER_TURN, afterSplit.phase)
        assertEquals(2, afterSplit.hands.size)
        assertEquals(0, afterSplit.activeHandIndex)
        assertEquals(11, afterSplit.hands[0].evaluation.total)
        assertEquals(17, afterSplit.hands[1].evaluation.total)
        assertEquals(startCash - 100, state.players[0].cash)

        // Double Down on Hand 1 (11 + 10 = 21) -> automatically moves to Hand 2
        state = engine.blackjackDoubleDown(state, playerId = 0)
        val afterHand1 = assertNotNull(state.activeBlackjackSession)
        assertEquals(BlackjackPhase.PLAYER_TURN, afterHand1.phase)
        assertEquals(1, afterHand1.activeHandIndex)
        assertEquals(21, afterHand1.hands[0].evaluation.total)
        assertEquals(100, afterHand1.hands[0].wager)
        assertEquals(startCash - 150, state.players[0].cash)

        // Stand on Hand 2 (17 vs Dealer 18) -> resolves both hands
        state = engine.blackjackStand(state, playerId = 0)
        val resolved = assertNotNull(state.activeBlackjackSession)
        assertEquals(BlackjackPhase.RESOLVED, resolved.phase)
        assertEquals(BlackjackHandOutcome.WIN, resolved.hands[0].outcome)
        assertEquals(200, resolved.hands[0].payout)
        assertEquals(BlackjackHandOutcome.LOSE, resolved.hands[1].outcome)
        assertEquals(0, resolved.hands[1].payout)
        assertEquals(150, resolved.totalWagered)
        assertEquals(200, resolved.totalPayout)
        assertEquals(startCash + 50, state.players[0].cash)
    }

    @Test
    fun deferredSettlementWithholdsPayoutUntilFlipCompletesAndIsIdempotent() {
        val engine = MonopolyGameEngine(Random(5))
        var state = engine.createNewGame(twoPlayerConfigs())
        val startCash = state.players[0].cash

        // Player gets Natural Blackjack (Ace + King) vs Dealer 18 (10 + 8)
        val deck = listOf(
            card(CardRank.ACE, CardSuit.SPADES),
            card(CardRank.TEN, CardSuit.CLUBS),
            card(CardRank.KING, CardSuit.HEARTS),
            card(CardRank.EIGHT, CardSuit.DIAMONDS),
        )

        state = engine.openBlackjack(state, playerId = 0)
        state = engine.startBlackjackRound(
            state = state,
            playerId = 0,
            betAmount = 100,
            customDeck = deck,
            settleImmediately = false,
        )

        // Bet is deducted, but payout is NOT credited yet and dialog cannot be dismissed before settlement
        val unsettled = assertNotNull(state.activeBlackjackSession)
        assertEquals(BlackjackPhase.RESOLVED, unsettled.phase)
        assertFalse(unsettled.isSettled)
        assertFalse(unsettled.canDismiss)
        assertEquals(startCash - 100, state.players[0].cash)
        assertNotNull(engine.closeBlackjack(state).activeBlackjackSession)

        // Once card flips finish, settleBlackjackIfResolved credits ₵250 payout (+₵150 net)
        state = engine.settleBlackjackIfResolved(state, playerId = 0)
        val settled = assertNotNull(state.activeBlackjackSession)
        assertTrue(settled.isSettled)
        assertTrue(settled.canDismiss)
        assertFalse(settled.isAnimating)
        assertEquals(startCash + 150, state.players[0].cash)
        assertEquals(4, settled.revealedCards.size)
        assertEquals(2, settled.visibleDealerCardCount)

        // Calling settleBlackjackIfResolved again is a no-op (no double payout)
        val doubleSettled = engine.settleBlackjackIfResolved(state, playerId = 0)
        assertEquals(startCash + 150, doubleSettled.players[0].cash)
    }

    @Test
    fun animatingSessionBlocksActionsUntilRevealFinishes() {
        val engine = MonopolyGameEngine(Random(6))
        var state = engine.createNewGame(twoPlayerConfigs())

        val deck = listOf(
            card(CardRank.EIGHT, CardSuit.SPADES),
            card(CardRank.NINE, CardSuit.CLUBS),
            card(CardRank.EIGHT, CardSuit.HEARTS),
            card(CardRank.SEVEN, CardSuit.DIAMONDS),
            card(CardRank.FIVE, CardSuit.SPADES),
            card(CardRank.SIX, CardSuit.CLUBS),
        )

        state = engine.openBlackjack(state, playerId = 0)
        state = engine.startBlackjackRound(state, playerId = 0, betAmount = 50, customDeck = deck, settleImmediately = false)

        // Simulate face-down pause while isAnimating = true
        val animatingState = state.copy(
            activeBlackjackSession = state.activeBlackjackSession!!.copy(
                revealedCards = emptySet(),
                isAnimating = true,
            ),
        )
        val animatingSession = animatingState.activeBlackjackSession!!
        assertFalse(animatingSession.canDoubleActiveHand(animatingState.players[0].cash))
        assertFalse(animatingSession.canSplitActiveHand(animatingState.players[0].cash))
        assertFalse(animatingSession.canDismiss)
        assertEquals(animatingState, engine.blackjackHit(animatingState, playerId = 0, settleImmediately = false))
        assertEquals(animatingState, engine.blackjackStand(animatingState, playerId = 0, settleImmediately = false))
        assertEquals(animatingState, engine.blackjackDoubleDown(animatingState, playerId = 0, settleImmediately = false))
        assertEquals(animatingState, engine.blackjackSplit(animatingState, playerId = 0, settleImmediately = false))
        assertEquals(animatingState, engine.closeBlackjack(animatingState))
    }

    @Test
    fun blackjackResultIsIncludedInTurnSummaryAndTriggersSummaryOnItsOwn() {
        val engine = MonopolyGameEngine(Random(7))
        var state = engine.createNewGame(twoPlayerConfigs())

        // Opening and canceling before dealing does NOT trigger a turn summary
        state = engine.openBlackjack(state, playerId = 0)
        state = engine.closeBlackjack(state)
        assertNull(state.currentTurnSummary)

        // Split pair of 8s against Dealer 18: Hand 1 wins (+50), Hand 2 loses (-50) -> Push net 0 across 2 hands
        val splitDeck = listOf(
            card(CardRank.EIGHT, CardSuit.SPADES),
            card(CardRank.TEN, CardSuit.CLUBS),
            card(CardRank.EIGHT, CardSuit.HEARTS),
            card(CardRank.EIGHT, CardSuit.DIAMONDS),
            card(CardRank.ACE, CardSuit.SPADES), // Hand 1: 19 -> beats 18
            card(CardRank.NINE, CardSuit.HEARTS), // Hand 2: 17 -> loses to 18
        )
        state = engine.openBlackjack(state, playerId = 0)
        state = engine.startBlackjackRound(state, playerId = 0, betAmount = 50, customDeck = splitDeck, settleImmediately = false)
        state = engine.blackjackSplit(state, playerId = 0, settleImmediately = false)
        state = engine.blackjackStand(state, playerId = 0, settleImmediately = false)
        state = engine.blackjackStand(state, playerId = 0, settleImmediately = false)

        // Before settlement (while flipping), turn summary does not record Blackjack yet
        assertNull(state.currentTurnSummary)

        // Once settled, currentTurnSummary captures Blackjack result
        state = engine.settleBlackjackIfResolved(state, playerId = 0)
        state = engine.closeBlackjack(state)
        val recorded = assertNotNull(state.currentTurnSummary?.blackjackResult)
        assertEquals(100, recorded.totalWagered)
        assertEquals(100, recorded.totalPayout)
        assertEquals(0, recorded.netProfit)
        assertEquals(2, recorded.handsPlayed)
        assertTrue(state.currentTurnSummary.hasNotableActions)

        // Advancing turn without any other notable events promotes Blackjack into pendingTurnSummary
        val afterTurn = engine.advanceToNextPlayer(state)
        val pending = assertNotNull(afterTurn.pendingTurnSummary)
        val pendingBj = assertNotNull(pending.blackjackResult)
        assertEquals(recorded, pendingBj)
        assertEquals(0, pending.playerId)
        assertNull(afterTurn.currentTurnSummary)
    }

    @Test
    fun incrementBetStacksAdditivelyAndClampsToAvailableCash() {
        var bet = 0
        bet = BlackjackEngine.incrementBet(currentBet = bet, increment = 10, maxCash = 250)
        assertEquals(10, bet)

        bet = BlackjackEngine.incrementBet(currentBet = bet, increment = 50, maxCash = 250)
        assertEquals(60, bet)

        bet = BlackjackEngine.incrementBet(currentBet = bet, increment = 100, maxCash = 250)
        assertEquals(160, bet)

        // Adding 300 beyond maxCash clamps cleanly to available cash
        bet = BlackjackEngine.incrementBet(currentBet = bet, increment = 300, maxCash = 250)
        assertEquals(250, bet)

        // Zero or negative maxCash returns 0
        assertEquals(0, BlackjackEngine.incrementBet(currentBet = 50, increment = 10, maxCash = 0))
    }
}
