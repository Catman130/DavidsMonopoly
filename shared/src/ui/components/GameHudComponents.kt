package com.example.davidsmonopoly.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.davidsmonopoly.model.GameUiState
import com.example.davidsmonopoly.model.Player
import com.example.davidsmonopoly.model.PlayerStanding
import com.example.davidsmonopoly.ui.theme.NebulaColors
import com.example.davidsmonopoly.ui.theme.responsiveDialogWidth

/**
 * Determines whether the game HUD should use the compact mobile layout:
 * - On phones (both portrait and landscape), smallest screen dimension is < 600dp,
 *   so phones always use the exact same mobile HUD layout regardless of orientation.
 * - On Desktop/tablets/wide web, uses the wide layout unless resized very narrow.
 */
internal fun shouldUseMobileHudLayout(
    maxWidthDp: Float,
    maxHeightDp: Float,
    isDesktopPlatform: Boolean,
): Boolean {
    if (isDesktopPlatform) {
        return maxWidthDp < 720f || maxHeightDp < 480f
    }
    val smallestWidthDp = minOf(maxWidthDp, maxHeightDp)
    return smallestWidthDp < 600f || maxWidthDp < 720f
}

@Composable
fun CurrentPlayerTopBanner(
    state: GameUiState,
    onClick: (Player) -> Unit,
    modifier: Modifier = Modifier,
) {
    val player = state.currentPlayer ?: return
    val ownedCount = state.propertiesOwnedBy(player.id).size
    val isMoneyWarning = state.isMoneyBelowLowestOpponentRent(player.id)

    val statusTag: Pair<String, Color>? = when {
        player.isBankrupt -> "BANKRUPT" to NebulaColors.AlertRose
        player.inStasis -> "STASIS" to NebulaColors.AlertRose
        player.isAi -> "AI • ${player.aiPersonality.shortLabel}" to player.aiPersonality.accentColor
        state.onlineSession?.localPlayerId == player.id -> "YOU" to NebulaColors.CyanGlow
        state.isOnlineGame && player.id !in (state.onlineSession?.connectedPlayerIds ?: emptySet()) ->
            "OFFLINE" to NebulaColors.AlertRose
        else -> null
    }

    Surface(
        color = NebulaColors.SpaceSurfaceHigh.copy(alpha = 0.96f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = 1.75.dp,
            color = if (player.isBankrupt) NebulaColors.AlertRose.copy(alpha = 0.7f) else player.pawn.color,
        ),
        shadowElevation = 4.dp,
        modifier = modifier.clickable { onClick(player) },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PawnToken(pawn = player.pawn, size = 30.dp, highlighted = !player.isBankrupt)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = player.name,
                    color = if (player.isBankrupt) NebulaColors.TextMuted else NebulaColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (statusTag != null) {
                    Text(
                        text = statusTag.first,
                        color = statusTag.second,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Property count pill
            Surface(
                color = NebulaColors.SpaceSurface.copy(alpha = 0.9f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, NebulaColors.TileBorder),
            ) {
                Text(
                    text = "Props: $ownedCount",
                    color = NebulaColors.CyanGlow,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            // Money pill (highlighted in red if below lowest opponent rent)
            val moneyAlert = player.isBankrupt || isMoneyWarning
            Surface(
                color = if (moneyAlert) {
                    NebulaColors.AlertRose.copy(alpha = 0.22f)
                } else {
                    NebulaColors.GoldUpgrade.copy(alpha = 0.14f)
                },
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    width = if (moneyAlert) 1.25.dp else 1.dp,
                    color = if (moneyAlert) {
                        NebulaColors.AlertRose
                    } else {
                        NebulaColors.GoldUpgrade.copy(alpha = 0.45f)
                    },
                ),
            ) {
                Text(
                    text = if (player.isBankrupt) "BANKRUPT" else "₵${player.cash}",
                    color = if (moneyAlert) NebulaColors.AlertRose else NebulaColors.GoldUpgrade,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
fun PlayerRankingsPanel(
    state: GameUiState,
    standings: List<PlayerStanding>,
    onPlayerClick: (Player) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = NebulaColors.SpaceSurface.copy(alpha = 0.94f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, NebulaColors.TileBorder),
        shadowElevation = 6.dp,
        modifier = modifier.width(264.dp),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "STANDINGS",
                    color = NebulaColors.CyanGlow,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp,
                )
                Text(
                    text = "BY NET WORTH",
                    color = NebulaColors.TextMuted,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(NebulaColors.TileBorder.copy(alpha = 0.65f)),
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(standings, key = { it.player.id }) { standing ->
                    PlayerStandingRow(
                        standing = standing,
                        state = state,
                        onClick = { onPlayerClick(standing.player) },
                    )
                }
            }
        }
    }
}

@Composable
fun PlayerRankingsDialog(
    state: GameUiState,
    standings: List<PlayerStanding>,
    onPlayerClick: (Player) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = NebulaColors.SpaceSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, NebulaColors.GoldUpgrade.copy(alpha = 0.75f)),
            modifier = Modifier
                .responsiveDialogWidth(maxDesktopWidth = 480.dp)
                .heightIn(max = 540.dp),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PLAYER STANDINGS",
                            color = NebulaColors.GoldUpgrade,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                        )
                        Text(
                            text = "Ranked by net worth (money + properties & upgrades)",
                            color = NebulaColors.TextSecondary,
                            fontSize = 11.sp,
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = NebulaColors.CyanGlow, fontWeight = FontWeight.Bold)
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    items(standings, key = { it.player.id }) { standing ->
                        PlayerStandingRow(
                            standing = standing,
                            state = state,
                            onClick = {
                                onDismiss()
                                onPlayerClick(standing.player)
                            },
                        )
                    }
                }

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NebulaColors.CyanGlow,
                        contentColor = Color(0xFF041422),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Done", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun PlayerStandingRow(
    standing: PlayerStanding,
    state: GameUiState,
    onClick: () -> Unit,
) {
    val player = standing.player
    val rankColor = when {
        player.isBankrupt -> NebulaColors.TextMuted
        standing.rank == 1 -> NebulaColors.GoldUpgrade
        else -> NebulaColors.TextSecondary
    }
    val moneyAlert = player.isBankrupt || standing.isMoneyBelowLowestOpponentRent
    val badge: Pair<String, Color>? = when {
        player.isBankrupt -> "BANKRUPT" to NebulaColors.AlertRose
        player.inStasis -> "STASIS" to NebulaColors.AlertRose
        player.isAi -> "AI" to player.aiPersonality.accentColor
        state.onlineSession?.localPlayerId == player.id -> "YOU" to NebulaColors.CyanGlow
        state.isOnlineGame && player.id !in (state.onlineSession?.connectedPlayerIds ?: emptySet()) ->
            "OFFLINE" to NebulaColors.AlertRose
        else -> null
    }

    Surface(
        color = if (standing.isCurrentTurn) {
            NebulaColors.SpaceSurfaceHigh
        } else {
            NebulaColors.BoardDeck.copy(alpha = 0.88f)
        },
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (standing.isCurrentTurn) 1.5.dp else 1.dp,
            color = when {
                player.isBankrupt -> NebulaColors.TextMuted.copy(alpha = 0.35f)
                standing.isCurrentTurn -> player.pawn.color
                else -> NebulaColors.TileBorder.copy(alpha = 0.65f)
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Top line: Rank + Pawn + Name + Net Worth
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "#${standing.rank}",
                    color = rankColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                PawnToken(pawn = player.pawn, size = 22.dp, highlighted = standing.isCurrentTurn)
                Text(
                    text = player.name,
                    color = if (player.isBankrupt) NebulaColors.TextMuted else NebulaColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Net ₵${standing.netWorth}",
                    color = if (player.isBankrupt) NebulaColors.TextMuted else NebulaColors.SafeEmerald,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }

            // Bottom line: Property Count (+ optional badge) + Money
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Props: ${standing.propertyCount}",
                        color = NebulaColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    if (badge != null) {
                        Text(
                            text = badge.first,
                            color = badge.second,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )
                    }
                }

                Text(
                    text = if (player.isBankrupt) "₵0" else "Cash ₵${standing.cash}",
                    color = if (moneyAlert) NebulaColors.AlertRose else NebulaColors.GoldUpgrade,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}
