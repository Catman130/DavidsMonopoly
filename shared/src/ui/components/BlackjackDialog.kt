package com.example.davidsmonopoly.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.davidsmonopoly.game.BlackjackEngine
import com.example.davidsmonopoly.game.BlackjackHand
import com.example.davidsmonopoly.game.BlackjackHandOutcome
import com.example.davidsmonopoly.game.BlackjackPhase
import com.example.davidsmonopoly.game.BlackjackSession
import com.example.davidsmonopoly.game.MonopolyViewModel
import com.example.davidsmonopoly.game.PlayingCard
import com.example.davidsmonopoly.model.Player
import com.example.davidsmonopoly.ui.theme.NebulaColors
import com.example.davidsmonopoly.ui.theme.responsiveDialogWidth
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun BlackjackDialog(
    session: BlackjackSession,
    player: Player,
    isInteractive: Boolean = true,
    onDeal: (Int) -> Unit,
    onHit: () -> Unit,
    onStand: () -> Unit,
    onDoubleDown: () -> Unit,
    onSplit: () -> Unit,
    onClose: () -> Unit,
) {
    val canDismiss = isInteractive && session.canDismiss

    Dialog(
        onDismissRequest = { if (canDismiss) onClose() },
        properties = DialogProperties(
            dismissOnBackPress = canDismiss,
            dismissOnClickOutside = canDismiss,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Surface(
            color = NebulaColors.SpaceSurface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(2.dp, NebulaColors.AnomalyViolet),
            modifier = Modifier
                .responsiveDialogWidth(maxDesktopWidth = 540.dp, maxMobileWidth = 520.dp)
                .heightIn(max = 700.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isInteractive) {
                                "NEBULA CASINO • 1 ROUND / TURN"
                            } else {
                                "LIVE TABLE • WATCHING ${player.name.uppercase()}"
                            },
                            color = if (isInteractive) NebulaColors.AnomalyViolet else NebulaColors.CyanGlow,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.3.sp,
                        )
                        Text(
                            text = "Orbital Blackjack",
                            color = NebulaColors.TextPrimary,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    Surface(
                        color = NebulaColors.SpaceSurfaceHigh,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NebulaColors.GoldUpgrade.copy(alpha = 0.55f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.End,
                        ) {
                            Text(
                                text = if (isInteractive) "CREDITS" else player.name.uppercase(),
                                color = NebulaColors.TextSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "₵${player.cash}",
                                color = NebulaColors.GoldUpgrade,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }

                when (session.phase) {
                    BlackjackPhase.BETTING -> if (isInteractive) {
                        BlackjackBettingContent(
                            availableCash = player.cash,
                            onDeal = onDeal,
                            onCancel = onClose,
                        )
                    } else {
                        BlackjackSpectatorWaitingContent(playerName = player.name)
                    }

                    BlackjackPhase.PLAYER_TURN, BlackjackPhase.RESOLVED -> BlackjackTableContent(
                        session = session,
                        playerName = player.name,
                        availableCash = player.cash,
                        isInteractive = isInteractive,
                        onHit = onHit,
                        onStand = onStand,
                        onDoubleDown = onDoubleDown,
                        onSplit = onSplit,
                        onClose = onClose,
                    )
                }
            }
        }
    }
}

@Composable
private fun BlackjackSpectatorWaitingContent(playerName: String) {
    Surface(
        color = NebulaColors.SpaceSurfaceHigh,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, NebulaColors.CyanGlow.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "PLACING WAGER...",
                color = NebulaColors.CyanGlow,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.4.sp,
            )
            Text(
                text = "$playerName is choosing a bet at Orbital Blackjack.",
                color = NebulaColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Cards will deal and flip live here once the wager is locked in.",
                color = NebulaColors.TextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun BlackjackBettingContent(
    availableCash: Int,
    onDeal: (Int) -> Unit,
    onCancel: () -> Unit,
) {
    var betText by remember(availableCash) { mutableStateOf("") }
    val parsedBet = betText.toIntOrNull()
    val currentBet = (parsedBet ?: 0).coerceAtLeast(0)
    val isValidBet = parsedBet != null && parsedBet in 1..availableCash

    Surface(
        color = NebulaColors.SpaceSurfaceHigh,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, NebulaColors.TileBorder),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "PLACE YOUR WAGER",
                color = NebulaColors.CyanGlow,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
            )
            Text(
                text = "Tap chip buttons to add to your wager • Blackjack pays 3:2 • Dealer stands on 17.",
                color = NebulaColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )

            // Incremental chip buttons: +10, +50, +100, +300
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (increment in BlackjackEngine.PRESET_BETS) {
                    val canAdd = availableCash > 0 && currentBet + increment <= availableCash
                    OutlinedButton(
                        onClick = {
                            val updated = BlackjackEngine.incrementBet(
                                currentBet = currentBet,
                                increment = increment,
                                maxCash = availableCash,
                            )
                            betText = if (updated > 0) updated.toString() else ""
                        },
                        enabled = canAdd,
                        modifier = Modifier.weight(1f).height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (canAdd) {
                                NebulaColors.GoldUpgrade.copy(alpha = 0.14f)
                            } else {
                                Color.Transparent
                            },
                            contentColor = NebulaColors.GoldUpgrade,
                            disabledContentColor = NebulaColors.TextMuted,
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (canAdd) NebulaColors.GoldUpgrade.copy(alpha = 0.7f) else NebulaColors.TileBorder.copy(alpha = 0.45f),
                        ),
                    ) {
                        Text(
                            text = "+₵$increment",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Custom bet input + Clear / Max quick buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(
                    value = betText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(6)
                        betText = digits
                    },
                    label = { Text("Wager (₵1 – ₵$availableCash)") },
                    placeholder = { Text("0", color = NebulaColors.TextMuted) },
                    prefix = { Text("₵", color = NebulaColors.GoldUpgrade, fontWeight = FontWeight.Bold) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = betText.isNotEmpty() && !isValidBet,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NebulaColors.CyanGlow,
                        unfocusedBorderColor = NebulaColors.TileBorder,
                        focusedLabelColor = NebulaColors.CyanGlow,
                        focusedTextColor = NebulaColors.TextPrimary,
                        unfocusedTextColor = NebulaColors.TextPrimary,
                    ),
                )
                OutlinedButton(
                    onClick = { betText = "" },
                    enabled = betText.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (betText.isNotEmpty()) NebulaColors.TileBorder else NebulaColors.TileBorder.copy(alpha = 0.4f),
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = "Clear",
                        color = if (betText.isNotEmpty()) NebulaColors.TextSecondary else NebulaColors.TextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                OutlinedButton(
                    onClick = { betText = availableCash.toString() },
                    enabled = availableCash > 0,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, NebulaColors.AlertRose.copy(alpha = 0.7f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
                ) {
                    Text("Max", color = NebulaColors.AlertRose, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (betText.isNotEmpty() && !isValidBet) {
                Text(
                    text = if ((parsedBet ?: 0) > availableCash) {
                        "Bet cannot exceed your ₵$availableCash credits."
                    } else {
                        "Enter a bet of at least ₵1."
                    },
                    color = NebulaColors.AlertRose,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier.weight(1f).height(44.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("Cancel", color = NebulaColors.TextSecondary, fontWeight = FontWeight.Bold)
        }
        Button(
            onClick = { parsedBet?.let(onDeal) },
            enabled = isValidBet,
            modifier = Modifier.weight(1.3f).height(44.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = NebulaColors.GoldUpgrade,
                contentColor = Color(0xFF1F1300),
            ),
        ) {
            Text(
                text = if (isValidBet) "Deal ₵$parsedBet" else "Deal Cards",
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun BlackjackTableContent(
    session: BlackjackSession,
    playerName: String,
    availableCash: Int,
    isInteractive: Boolean,
    onHit: () -> Unit,
    onStand: () -> Unit,
    onDoubleDown: () -> Unit,
    onSplit: () -> Unit,
    onClose: () -> Unit,
) {
    val showFinalResults = session.phase == BlackjackPhase.RESOLVED && session.isSettled && !session.isAnimating
    val displayedDealerCards = session.dealerCards.take(session.visibleDealerCardCount)
    val revealedDealerCards = displayedDealerCards.filter { it in session.revealedCards }
    val hasHiddenDealerCard = displayedDealerCards.any { it !in session.revealedCards }
    val dealerEval = if (revealedDealerCards.isNotEmpty()) {
        BlackjackEngine.evaluateHand(revealedDealerCards)
    } else {
        null
    }
    val dealerScoreLabel = when {
        dealerEval == null -> "?"
        hasHiddenDealerCard -> "${dealerEval.total} + ?"
        else -> dealerEval.displayLabel
    }

    // Dealer area
    Surface(
        color = Color(0xFF0A1426),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, NebulaColors.TileBorder),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "DEALER",
                    color = NebulaColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                )
                ScorePill(
                    text = dealerScoreLabel,
                    accent = if (!hasHiddenDealerCard && (dealerEval?.total ?: 0) > 21) {
                        NebulaColors.SafeEmerald
                    } else {
                        NebulaColors.TextSecondary
                    },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (card in displayedDealerCards) {
                    key(card) {
                        PlayingCardView(
                            card = card,
                            faceDown = card !in session.revealedCards,
                        )
                    }
                }
            }
        }
    }

    // Player hands area (supports 1 to 4 split hands cleanly)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        session.hands.forEachIndexed { idx, hand ->
            val isActive = !showFinalResults && idx == session.activeHandIndex
            PlayerHandCardTray(
                handIndex = idx,
                totalHands = session.hands.size,
                hand = hand,
                revealedCards = session.revealedCards,
                showFinalOutcomes = showFinalResults,
                isActive = isActive,
            )
        }
    }

    if (!showFinalResults) {
        if (!isInteractive) {
            Surface(
                color = NebulaColors.CyanGlow.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, NebulaColors.CyanGlow.copy(alpha = 0.5f)),
            ) {
                Text(
                    text = when {
                        session.isAnimating && session.phase == BlackjackPhase.RESOLVED -> "Dealer revealing cards..."
                        session.isAnimating -> "Revealing cards live..."
                        else -> "Waiting for $playerName's move..."
                    },
                    color = NebulaColors.CyanGlow,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                )
            }
        } else {
            val controlsEnabled = session.phase == BlackjackPhase.PLAYER_TURN && !session.isAnimating
            val activeHand = session.activeHand
            val canDouble = controlsEnabled && session.canDoubleActiveHand(availableCash)
            val canSplit = controlsEnabled && session.canSplitActiveHand(availableCash)
            val extraCost = activeHand?.wager ?: 0

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (session.isAnimating) {
                    Surface(
                        color = NebulaColors.AnomalyViolet.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NebulaColors.AnomalyViolet.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = if (session.phase == BlackjackPhase.RESOLVED) {
                                "Dealer revealing card..."
                            } else {
                                "Revealing cards..."
                            },
                            color = NebulaColors.AnomalyViolet,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onHit,
                        enabled = controlsEnabled,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NebulaColors.CyanGlow,
                            contentColor = Color(0xFF041422),
                            disabledContainerColor = NebulaColors.SpaceSurfaceHigh,
                            disabledContentColor = NebulaColors.TextMuted,
                        ),
                    ) {
                        Text("Hit", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                    Button(
                        onClick = onStand,
                        enabled = controlsEnabled,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NebulaColors.SafeEmerald,
                            contentColor = Color(0xFF032117),
                            disabledContainerColor = NebulaColors.SpaceSurfaceHigh,
                            disabledContentColor = NebulaColors.TextMuted,
                        ),
                    ) {
                        Text("Stand", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                }

                // Double Down & Split controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onDoubleDown,
                        enabled = canDouble,
                        modifier = Modifier.weight(1f).height(40.dp),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(
                            1.dp,
                            if (canDouble) NebulaColors.GoldUpgrade else NebulaColors.TileBorder.copy(alpha = 0.45f),
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (canDouble) "Double (+₵$extraCost)" else "Double",
                            color = if (canDouble) NebulaColors.GoldUpgrade else NebulaColors.TextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    OutlinedButton(
                        onClick = onSplit,
                        enabled = canSplit,
                        modifier = Modifier.weight(1f).height(40.dp),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(
                            1.dp,
                            if (canSplit) NebulaColors.AnomalyViolet else NebulaColors.TileBorder.copy(alpha = 0.45f),
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (canSplit) "Split (+₵$extraCost)" else "Split",
                            color = if (canSplit) NebulaColors.AnomalyViolet else NebulaColors.TextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    } else {
        // Resolved Outcome Banner + Back to Board button
        val net = session.netProfit
        val bannerColor = when {
            net > 0 -> NebulaColors.SafeEmerald
            net < 0 -> NebulaColors.AlertRose
            else -> NebulaColors.CyanGlow
        }
        Surface(
            color = bannerColor.copy(alpha = 0.14f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.5.dp, bannerColor),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = session.summaryText,
                    color = bannerColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Wagered ₵${session.totalWagered} • Returned ₵${session.totalPayout}",
                    color = NebulaColors.TextSecondary,
                    fontSize = 11.sp,
                )
            }
        }

        if (isInteractive) {
            Button(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NebulaColors.CyanGlow,
                    contentColor = Color(0xFF041422),
                ),
            ) {
                Text("Back to Board", fontWeight = FontWeight.ExtraBold)
            }
        } else {
            Surface(
                color = NebulaColors.SpaceSurfaceHigh,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, NebulaColors.TileBorder),
            ) {
                Text(
                    text = "Waiting for $playerName to return to board...",
                    color = NebulaColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun PlayerHandCardTray(
    handIndex: Int,
    totalHands: Int,
    hand: BlackjackHand,
    revealedCards: Set<PlayingCard>,
    showFinalOutcomes: Boolean,
    isActive: Boolean,
) {
    val revealedHandCards = hand.cards.filter { it in revealedCards }
    val hasHiddenCard = hand.cards.any { it !in revealedCards }
    val revealedEval = if (revealedHandCards.isNotEmpty()) {
        BlackjackEngine.evaluateHand(revealedHandCards)
    } else {
        null
    }
    val scoreLabel = when {
        revealedEval == null -> "?"
        hasHiddenCard -> "${revealedEval.total} + ?"
        else -> revealedEval.displayLabel
    }
    val visibleOutcome = when {
        showFinalOutcomes -> hand.outcome
        hand.outcome == BlackjackHandOutcome.BUST && !hasHiddenCard -> BlackjackHandOutcome.BUST
        else -> null
    }
    val outcomeColor = when (visibleOutcome) {
        BlackjackHandOutcome.BLACKJACK -> NebulaColors.GoldUpgrade
        BlackjackHandOutcome.WIN -> NebulaColors.SafeEmerald
        BlackjackHandOutcome.PUSH -> NebulaColors.CyanGlow
        BlackjackHandOutcome.BUST, BlackjackHandOutcome.LOSE -> NebulaColors.AlertRose
        null -> if (isActive) NebulaColors.CyanGlow else NebulaColors.TileBorder
    }

    Surface(
        color = if (isActive) Color(0xFF132445) else NebulaColors.SpaceSurfaceHigh,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (isActive) 2.dp else 1.dp, outcomeColor),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (totalHands > 1) "HAND ${handIndex + 1}" else "YOUR HAND",
                        color = if (isActive) NebulaColors.CyanGlow else NebulaColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                    )
                    Text(
                        text = buildString {
                            append("₵${hand.wager}")
                            if (hand.isDoubled) append(" (2×)")
                        },
                        color = NebulaColors.GoldUpgrade,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    visibleOutcome?.let { out ->
                        ScorePill(text = out.label, accent = outcomeColor)
                    }
                    ScorePill(
                        text = scoreLabel,
                        accent = if (!hasHiddenCard && (revealedEval?.total ?: 0) > 21) {
                            NebulaColors.AlertRose
                        } else {
                            NebulaColors.CyanGlow
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (card in hand.cards) {
                    key(card) {
                        PlayingCardView(
                            card = card,
                            faceDown = card !in revealedCards,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayingCardView(
    card: PlayingCard,
    faceDown: Boolean,
) {
    val rotation by animateFloatAsState(
        targetValue = if (faceDown) 0f else 180f,
        animationSpec = tween(
            durationMillis = MonopolyViewModel.CARD_FLIP_ANIM_MS.toInt(),
            easing = FastOutSlowInEasing,
        ),
        label = "playingCardFlip",
    )
    val flipLiftScale = 1f + 0.08f * sin(rotation * PI / 180.0).toFloat()
    val showingBack = rotation <= 90f

    Box(
        modifier = Modifier
            .size(width = 56.dp, height = 78.dp)
            .graphicsLayer {
                rotationY = rotation
                scaleX = flipLiftScale
                scaleY = flipLiftScale
                cameraDistance = 12f * density
            },
    ) {
        if (showingBack) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.5.dp, NebulaColors.AnomalyViolet),
                color = Color(0xFF1A163B),
                shadowElevation = 3.dp,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF281C59), Color(0xFF0E1B38)),
                            ),
                        )
                        .padding(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, NebulaColors.AnomalyViolet.copy(alpha = 0.45f)),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "✦",
                                color = NebulaColors.AnomalyViolet,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        } else {
            val suitColor = if (card.suit.isRed) Color(0xFFE11D48) else Color(0xFF0F172A)
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationY = 180f },
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.5.dp, NebulaColors.CyanGlow.copy(alpha = 0.7f)),
                color = Color(0xFFF8FAFC),
                shadowElevation = 3.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = card.rank.label,
                        color = suitColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 14.sp,
                    )
                    Text(
                        text = card.suit.symbol,
                        color = suitColor,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
    }
}

@Composable
private fun ScorePill(
    text: String,
    accent: Color,
) {
    Surface(
        color = accent.copy(alpha = 0.16f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}
