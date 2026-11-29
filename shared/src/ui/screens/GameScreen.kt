package com.example.davidsmonopoly.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.davidsmonopoly.data.BoardCatalog
import com.example.davidsmonopoly.game.MonopolyViewModel
import com.example.davidsmonopoly.model.BoardTile
import com.example.davidsmonopoly.model.EventCard
import com.example.davidsmonopoly.model.EventDeckType
import com.example.davidsmonopoly.model.GameUiState
import com.example.davidsmonopoly.model.OpponentRentRisk
import com.example.davidsmonopoly.model.Player
import com.example.davidsmonopoly.model.PropertyOwnership
import com.example.davidsmonopoly.model.TurnPhase
import com.example.davidsmonopoly.model.TurnSummary
import com.example.davidsmonopoly.multiplayer.ConnectionStatus
import com.example.davidsmonopoly.multiplayer.LobbyCodeGenerator
import com.example.davidsmonopoly.multiplayer.OnlineSessionState
import com.example.davidsmonopoly.storage.SAVE_SLOT_COUNT
import com.example.davidsmonopoly.ui.board.BoardCameraState
import com.example.davidsmonopoly.ui.board.MonopolyBoardView
import com.example.davidsmonopoly.ui.board.rememberBoardCameraState
import com.example.davidsmonopoly.ui.components.BlackjackDialog
import com.example.davidsmonopoly.ui.components.PawnToken
import com.example.davidsmonopoly.ui.components.PropertyIconArtwork
import com.example.davidsmonopoly.ui.components.QuantumDieView
import com.example.davidsmonopoly.ui.components.SafeAreaShieldIcon
import com.example.davidsmonopoly.ui.theme.NebulaColors
import com.example.davidsmonopoly.ui.theme.responsiveDialogWidth
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GameScreen(
    state: GameUiState,
    onRollDice: () -> Unit,
    onPayBail: () -> Unit,
    onUsePass: () -> Unit,
    onBuyProperty: () -> Unit,
    onDeclineProperty: () -> Unit,
    onConfirmEventCard: () -> Unit,
    onUpgradeProperty: (Int) -> Unit,
    onDowngradeProperty: (Int) -> Unit,
    onEndTurn: () -> Unit,
    onInspectTile: (Int?) -> Unit,
    onCenterPlayer: () -> Unit,
    onDismissTurnSummary: () -> Unit = {},
    onQuickSave: () -> Unit = {},
    onSaveSlot: (Int) -> Unit = {},
    onLoadSlot: (Int) -> Unit = {},
    onDeleteSlot: (Int) -> Unit = {},
    onSaveAndExit: () -> Unit = {},
    onReturnToSetup: () -> Unit,
    isDesktopPlatform: Boolean = false,
    onToggleForceBuyableRoll: () -> Unit = {},
    onOpenBlackjack: () -> Unit = {},
    onStartBlackjackHand: (Int) -> Unit = {},
    onBlackjackHit: () -> Unit = {},
    onBlackjackStand: () -> Unit = {},
    onBlackjackDoubleDown: () -> Unit = {},
    onBlackjackSplit: () -> Unit = {},
    onCloseBlackjack: () -> Unit = {},
    onReconnectOnline: () -> Unit = {},
    onLeaveOnlineMatch: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val cameraState = rememberBoardCameraState()
    var showUpgradeManager by remember { mutableStateOf(false) }
    var showLogDialog by remember { mutableStateOf(false) }
    var showSaveMenuDialog by remember { mutableStateOf(false) }
    var showTestScenariosDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NebulaColors.DeepSpace),
    ) {
        // 1. Full-bleed interactive zoomable/pannable Sci-Fi Board
        MonopolyBoardView(
            state = state,
            cameraState = cameraState,
            onTileTapped = { tileIdx -> onInspectTile(tileIdx) },
            modifier = Modifier.fillMaxSize(),
        )

        // 2. Safe-area HUD Overlay (Top player roster, Bottom camera controls & action dock)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            // Top Player Roster & Utility Bar
            TopHudBar(
                state = state,
                isDesktopPlatform = isDesktopPlatform,
                onPlayerChipClick = { player -> cameraState.focusTile(player.position) },
                onShowLog = { showLogDialog = true },
                onQuickSave = onQuickSave,
                onOpenMenu = { showSaveMenuDialog = true },
                onOpenTestScenarios = { showTestScenariosDialog = true },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )

            // Floating Event Notice Pill (e.g., "+₵200 Launchpad Bonus!" or "Safe Area — No Rent")
            AnimatedVisibility(
                visible = state.floatingNotice != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 74.dp),
            ) {
                state.floatingNotice?.let { notice ->
                    Surface(
                        color = NebulaColors.SpaceSurfaceHigh.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.5.dp, NebulaColors.CyanGlow),
                        shadowElevation = 6.dp,
                    ) {
                        Text(
                            text = notice,
                            color = NebulaColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            // Bottom Stack: Map Zoom/Pan Controls Pill + Bottom Command Dock (zero overlap with board tiles)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MapCameraControlPanel(
                    cameraState = cameraState,
                    isAutoFollowing = state.isMoving,
                    onCenterPlayer = {
                        onCenterPlayer()
                        state.currentPlayer?.let { cameraState.focusTile(it.position) }
                    },
                )

                BottomActionDock(
                    state = state,
                    onRollDice = onRollDice,
                    onPayBail = onPayBail,
                    onUsePass = onUsePass,
                    onEndTurn = onEndTurn,
                    onOpenUpgrades = { showUpgradeManager = true },
                    onOpenBlackjack = onOpenBlackjack,
                    isDesktopPlatform = isDesktopPlatform,
                    modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                )
            }
        }
    }

    // --- Contextual Dialogs ---

    val currentPlayer = state.currentPlayer

    // 1. Property Purchase Offer Dialog (only for the active local human player)
    val offeredIdx = state.offeredPropertyTileIndex
    if (state.turnPhase == TurnPhase.OFFER_PURCHASE && offeredIdx != null && currentPlayer != null && state.isLocalPlayersTurn) {
        val tile = state.tiles.getOrNull(offeredIdx) as? BoardTile.PropertyTile
        if (tile != null) {
            val opponentRents = remember(state.ownerships, state.players, currentPlayer.id, tile.purchasePrice) {
                state.opponentRentRisksAfterPurchase(currentPlayer.id, tile.purchasePrice)
            }
            PurchaseOfferDialog(
                tile = tile,
                player = currentPlayer,
                opponentRents = opponentRents,
                onBuy = onBuyProperty,
                onPass = onDeclineProperty,
            )
        }
    }

    // 2. Event Card Dialog (Signal / Anomaly — visible to all players, interactive only for active local player)
    val activeCard = state.activeEventCard
    if (state.turnPhase == TurnPhase.SHOWING_EVENT_CARD && activeCard != null && currentPlayer != null) {
        EventCardDialog(
            card = activeCard,
            player = currentPlayer,
            turnNumber = state.turnNumber,
            canConfirm = state.isLocalPlayersTurn,
            onContinue = onConfirmEventCard,
        )
    }

    // 3. Individual Property Upgrades Manager
    val sectorsOwner = state.localOnlinePlayer ?: currentPlayer
    if (showUpgradeManager && sectorsOwner != null) {
        PropertyUpgradeManagerDialog(
            state = state,
            player = sectorsOwner,
            canModify = state.isLocalPlayersTurn &&
                !state.isMoving &&
                state.activeBlackjackSession == null &&
                state.turnPhase != TurnPhase.GAME_OVER,
            onUpgrade = onUpgradeProperty,
            onDowngrade = onDowngradeProperty,
            onFocusTile = { tileIdx ->
                showUpgradeManager = false
                cameraState.focusTile(tileIdx)
            },
            onDismiss = { showUpgradeManager = false },
        )
    }

    // 4. Board Tile Inspector Dialog (tapping any tile on the board)
    val inspectIdx = state.selectedInspectTileIndex
    if (inspectIdx != null) {
        val tile = state.tiles.getOrNull(inspectIdx)
        if (tile != null) {
            TileInspectorDialog(
                tile = tile,
                state = state,
                onUpgrade = { onUpgradeProperty(tile.index) },
                onDowngrade = { onDowngradeProperty(tile.index) },
                onDismiss = { onInspectTile(null) },
            )
        }
    }

    // 5. Mission Log Dialog
    if (showLogDialog) {
        MissionLogDialog(
            state = state,
            onDismiss = { showLogDialog = false },
        )
    }

    // 6. Save Slots & Mission Menu Dialog (or Online Match Menu when online)
    if (showSaveMenuDialog) {
        val onlineSession = state.onlineSession
        if (onlineSession != null) {
            OnlineMatchMenuDialog(
                state = state,
                session = onlineSession,
                onReconnect = onReconnectOnline,
                onLeaveMatch = {
                    showSaveMenuDialog = false
                    onLeaveOnlineMatch()
                },
                onDismiss = { showSaveMenuDialog = false },
            )
        } else {
            SaveSlotsMenuDialog(
                state = state,
                onSaveSlot = { slotId -> onSaveSlot(slotId) },
                onLoadSlot = { slotId ->
                    showSaveMenuDialog = false
                    onLoadSlot(slotId)
                },
                onDeleteSlot = { slotId -> onDeleteSlot(slotId) },
                onSaveAndExit = {
                    showSaveMenuDialog = false
                    onSaveAndExit()
                },
                onExitWithoutSaving = {
                    showSaveMenuDialog = false
                    onReturnToSetup()
                },
                onDismiss = { showSaveMenuDialog = false },
            )
        }
    }

    // 7. After-Turn Summary Dialog (only shown when rent paid, property bought, chance card drawn, or upgrade occurred)
    val turnSummary = state.pendingTurnSummary
    if (turnSummary != null && state.turnPhase != TurnPhase.GAME_OVER) {
        TurnSummaryDialog(
            summary = turnSummary,
            nextPlayerName = state.currentPlayer?.name,
            onContinue = onDismissTurnSummary,
        )
    }

    // 8. Desktop-Only Test Scenarios Menu Dialog (offline only)
    if (isDesktopPlatform && !state.isOnlineGame && showTestScenariosDialog) {
        TestScenariosDialog(
            state = state,
            onToggleForceBuyableRoll = onToggleForceBuyableRoll,
            onDismiss = { showTestScenariosDialog = false },
        )
    }

    // 9. Orbital Blackjack Mini-Game Dialog (1 round per turn; live spectating for online players)
    val blackjackSession = state.activeBlackjackSession
    if (blackjackSession != null && currentPlayer != null) {
        BlackjackDialog(
            session = blackjackSession,
            player = currentPlayer,
            isInteractive = state.isLocalPlayersTurn,
            onDeal = onStartBlackjackHand,
            onHit = onBlackjackHit,
            onStand = onBlackjackStand,
            onDoubleDown = onBlackjackDoubleDown,
            onSplit = onBlackjackSplit,
            onClose = onCloseBlackjack,
        )
    }

    // 10. Victory Overlay
    val winner = state.winner
    if (state.turnPhase == TurnPhase.GAME_OVER && winner != null) {
        VictoryDialog(
            winner = winner,
            state = state,
            onNewGame = onReturnToSetup,
        )
    }
}

@Composable
private fun TopHudBar(
    state: GameUiState,
    isDesktopPlatform: Boolean,
    onPlayerChipClick: (Player) -> Unit,
    onShowLog: () -> Unit,
    onQuickSave: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenTestScenarios: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Scrollable player chips
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            state.players.forEachIndexed { idx, player ->
                val isCurrent = idx == state.currentPlayerIndex
                val ownedCount = state.ownerships.values.count { it.ownerId == player.id }
                Surface(
                    color = if (isCurrent) {
                        NebulaColors.SpaceSurfaceHigh.copy(alpha = 0.96f)
                    } else {
                        NebulaColors.SpaceSurface.copy(alpha = 0.88f)
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = if (isCurrent) 2.dp else 1.dp,
                        color = when {
                            player.isBankrupt -> NebulaColors.TextMuted.copy(alpha = 0.4f)
                            isCurrent -> player.pawn.color
                            else -> NebulaColors.TileBorder
                        },
                    ),
                    modifier = Modifier.clickable { onPlayerChipClick(player) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        PawnToken(pawn = player.pawn, size = 28.dp, highlighted = isCurrent)
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = player.name,
                                    color = if (player.isBankrupt) NebulaColors.TextMuted else NebulaColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (player.isAi) {
                                    Text(
                                        text = "AI • ${player.aiPersonality.shortLabel}",
                                        color = player.aiPersonality.accentColor,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                } else if (state.onlineSession?.localPlayerId == player.id) {
                                    Text(
                                        text = "YOU",
                                        color = NebulaColors.CyanGlow,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                } else if (state.isOnlineGame && player.id !in (state.onlineSession?.connectedPlayerIds ?: emptySet())) {
                                    Text(
                                        text = "OFFLINE",
                                        color = NebulaColors.AlertRose,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                            Text(
                                text = when {
                                    player.isBankrupt -> "BANKRUPT"
                                    player.inStasis -> "₵${player.cash} • STASIS"
                                    else -> "₵${player.cash} • ${ownedCount}S"
                                },
                                color = when {
                                    player.isBankrupt -> NebulaColors.AlertRose
                                    player.inStasis -> NebulaColors.AlertRose
                                    else -> NebulaColors.GoldUpgrade
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        // Log button
        HudMiniButton(label = "LOG", onClick = onShowLog)
        if (state.isOnlineGame) {
            val online = state.onlineSession
            val statusColor = when (online?.connectionStatus) {
                ConnectionStatus.CONNECTED -> NebulaColors.SafeEmerald
                ConnectionStatus.RECONNECTING, ConnectionStatus.CONNECTING -> NebulaColors.GoldUpgrade
                else -> NebulaColors.AlertRose
            }
            val codeTag = online?.roomCode?.takeIf { it.isNotEmpty() }
                ?.let { LobbyCodeGenerator.formatDisplay(it) }
                ?: "ONLINE"
            HudMiniButton(
                label = codeTag,
                accent = statusColor,
                onClick = onOpenMenu,
            )
        } else {
            // Quick-Save button (appears once saved to or loaded from a slot)
            val activeSlotId = state.activeSaveSlotId
            if (activeSlotId != null) {
                HudMiniButton(
                    label = "SAVE S$activeSlotId",
                    accent = NebulaColors.SafeEmerald,
                    enabled = !state.isMoving,
                    onClick = onQuickSave,
                )
            }
            // Save Slots & Mission Menu button
            HudMiniButton(
                label = "MENU",
                accent = NebulaColors.CyanGlow,
                onClick = onOpenMenu,
            )
            // Desktop-only Test Scenarios menu button
            if (isDesktopPlatform) {
                val isArmed = state.forceNextHumanRollToBuyableProperty
                HudMiniButton(
                    label = if (isArmed) "TEST*" else "TEST",
                    accent = if (isArmed) NebulaColors.GoldUpgrade else NebulaColors.AnomalyViolet,
                    onClick = onOpenTestScenarios,
                )
            }
        }
    }
}

@Composable
private fun HudMiniButton(
    label: String,
    accent: Color = NebulaColors.CyanGlow,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val effectiveAccent = if (enabled) accent else accent.copy(alpha = 0.4f)
    Surface(
        color = NebulaColors.SpaceSurface.copy(alpha = 0.92f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, effectiveAccent.copy(alpha = 0.55f)),
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick),
    ) {
        Text(
            text = label,
            color = effectiveAccent,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun MapCameraControlPanel(
    cameraState: BoardCameraState,
    isAutoFollowing: Boolean,
    onCenterPlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val zoomPercent = (cameraState.zoom * 100f).roundToInt()
    Surface(
        color = NebulaColors.SpaceSurface.copy(alpha = 0.92f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, NebulaColors.TileBorder),
        shadowElevation = 4.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CameraControlButton(
                label = "−",
                enabled = !isAutoFollowing,
                onClick = { cameraState.zoomOut() },
            )
            Text(
                text = "${zoomPercent}%",
                color = NebulaColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.widthIn(min = 38.dp),
                textAlign = TextAlign.Center,
            )
            CameraControlButton(
                label = "+",
                enabled = !isAutoFollowing,
                onClick = { cameraState.zoomIn() },
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(NebulaColors.TileBorder),
            )
            CameraControlButton(
                label = "FIT",
                fontSize = 10,
                enabled = !isAutoFollowing,
                onClick = { cameraState.fitBoard() },
            )
            CameraControlButton(
                label = "◎",
                accent = NebulaColors.CyanGlow,
                enabled = !isAutoFollowing,
                onClick = onCenterPlayer,
            )
        }
    }
}

@Composable
private fun CameraControlButton(
    label: String,
    fontSize: Int = 18,
    accent: Color = NebulaColors.TextPrimary,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Surface(
        color = if (enabled) NebulaColors.SpaceSurfaceHigh else NebulaColors.DeepSpace.copy(alpha = 0.5f),
        shape = CircleShape,
        border = BorderStroke(1.dp, if (enabled) NebulaColors.TileBorder else NebulaColors.TileBorder.copy(alpha = 0.3f)),
        modifier = Modifier
            .height(38.dp)
            .widthIn(min = 38.dp)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = if (label.length > 1) 8.dp else 0.dp),
        ) {
            Text(
                text = label,
                color = if (enabled) accent else NebulaColors.TextMuted,
                fontSize = fontSize.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BottomActionDock(
    state: GameUiState,
    onRollDice: () -> Unit,
    onPayBail: () -> Unit,
    onUsePass: () -> Unit,
    onEndTurn: () -> Unit,
    onOpenUpgrades: () -> Unit,
    onOpenBlackjack: () -> Unit,
    isDesktopPlatform: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val active = state.currentPlayer ?: return
    val sectorsOwner = state.localOnlinePlayer ?: active
    val ownedCount = state.propertiesOwnedBy(sectorsOwner.id).size
    val isHumanTurn = state.isLocalPlayersTurn && state.turnPhase != TurnPhase.GAME_OVER
    val actionButtonHeight = if (isDesktopPlatform) 46.dp else 42.dp
    val canPlayBlackjack = isHumanTurn &&
        !state.isMoving &&
        !state.hasPlayedBlackjackThisTurn &&
        state.activeBlackjackSession == null &&
        active.cash >= 1 &&
        (state.turnPhase == TurnPhase.AWAITING_ROLL || state.turnPhase == TurnPhase.TURN_COMPLETE)

    Surface(
        color = NebulaColors.SpaceSurface.copy(alpha = 0.95f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, active.pawn.color.copy(alpha = 0.65f)),
        shadowElevation = 8.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Status line + Dice display
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.isMoving) {
                            "TRACKING ${active.name.uppercase()}..."
                        } else if (state.isOnlineGame && state.isLocalPlayersTurn) {
                            "YOUR TURN • ${active.name.uppercase()}"
                        } else {
                            "${active.name.uppercase()}'S COMMAND"
                        },
                        color = active.pawn.accentColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = state.statusBanner,
                        color = NebulaColors.TextPrimary,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.width(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuantumDieView(value = state.lastDice.first, size = 34.dp, accentColor = active.pawn.color)
                    QuantumDieView(value = state.lastDice.second, size = 34.dp, accentColor = active.pawn.color)
                }
            }

            // Action Buttons Row (compact Roll button, once-per-turn Blackjack button, Sectors button)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Stasis escape helpers for human player
                if (isHumanTurn && active.inStasis && state.turnPhase == TurnPhase.AWAITING_ROLL) {
                    if (active.stasisPassCount > 0) {
                        OutlinedButton(
                            onClick = onUsePass,
                            shape = RoundedCornerShape(11.dp),
                            border = BorderStroke(1.dp, NebulaColors.CyanGlow),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.height(actionButtonHeight),
                        ) {
                            Text("Pass (${active.stasisPassCount})", color = NebulaColors.CyanGlow, fontSize = 11.sp, maxLines = 1)
                        }
                    } else if (active.cash >= BoardCatalog.STASIS_BAIL_AMOUNT) {
                        OutlinedButton(
                            onClick = onPayBail,
                            shape = RoundedCornerShape(11.dp),
                            border = BorderStroke(1.dp, NebulaColors.AlertRose),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.height(actionButtonHeight),
                        ) {
                            Text("Bail ₵${BoardCatalog.STASIS_BAIL_AMOUNT}", color = NebulaColors.AlertRose, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }

                // Compact Primary Turn Action Button (Roll / End Turn)
                val (primaryLabel, primaryEnabled, primaryColor, primaryAction) = when {
                    active.isAi -> Quad("AI Turn...", false, NebulaColors.AnomalyViolet) {}
                    state.isOnlineGame && !state.isLocalPlayersTurn -> Quad("${active.name}'s Turn", false, NebulaColors.SpaceSurfaceHigh) {}
                    state.isMoving -> Quad("Moving...", false, NebulaColors.CyanGlow) {}
                    state.turnPhase == TurnPhase.AWAITING_ROLL -> {
                        val label = if (active.inStasis) "Roll 2×" else "Roll Dice"
                        Quad(label, true, NebulaColors.CyanGlow, onRollDice)
                    }
                    state.turnPhase == TurnPhase.TURN_COMPLETE -> Quad("End Turn", true, NebulaColors.SafeEmerald, onEndTurn)
                    else -> Quad("Resolve", false, NebulaColors.SpaceSurfaceHigh) {}
                }

                Button(
                    onClick = primaryAction,
                    enabled = primaryEnabled,
                    shape = RoundedCornerShape(11.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor,
                        contentColor = Color(0xFF041422),
                        disabledContainerColor = NebulaColors.SpaceSurfaceHigh,
                        disabledContentColor = NebulaColors.TextSecondary,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(actionButtonHeight),
                ) {
                    Text(
                        text = primaryLabel,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                }

                // Once-per-turn Orbital Blackjack button
                OutlinedButton(
                    onClick = onOpenBlackjack,
                    enabled = canPlayBlackjack,
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(
                        1.2.dp,
                        if (canPlayBlackjack) NebulaColors.AnomalyViolet else NebulaColors.TileBorder.copy(alpha = 0.45f),
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(0.85f)
                        .height(actionButtonHeight),
                ) {
                    Text(
                        text = if (state.hasPlayedBlackjackThisTurn) "Blackjack ✓" else "Blackjack",
                        color = if (canPlayBlackjack) NebulaColors.AnomalyViolet else NebulaColors.TextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Individual Property Upgrade Manager button
                OutlinedButton(
                    onClick = onOpenUpgrades,
                    enabled = !state.isMoving,
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(1.dp, NebulaColors.GoldUpgrade.copy(alpha = 0.7f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.height(actionButtonHeight),
                ) {
                    Text(
                        text = "Sectors ($ownedCount)",
                        color = NebulaColors.GoldUpgrade,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private data class Quad(
    val label: String,
    val enabled: Boolean,
    val color: Color,
    val action: () -> Unit,
)

@Composable
private fun PurchaseOfferDialog(
    tile: BoardTile.PropertyTile,
    player: Player,
    opponentRents: List<OpponentRentRisk>,
    onBuy: () -> Unit,
    onPass: () -> Unit,
) {
    var showOpponentRents by remember(tile.index) { mutableStateOf(false) }
    val creditsAfterBuy = player.cash - tile.purchasePrice

    if (showOpponentRents) {
        OpponentRentRiskDialog(
            offeredTileName = tile.name,
            creditsAfterPurchase = creditsAfterBuy,
            opponentRents = opponentRents,
            onBack = { showOpponentRents = false },
        )
        return
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = NebulaColors.SpaceSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(2.dp, NebulaColors.CyanGlow),
            modifier = Modifier.responsiveDialogWidth(maxDesktopWidth = 480.dp),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        color = NebulaColors.SpaceSurfaceHigh,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, tile.iconType.defaultTint.copy(alpha = 0.55f)),
                    ) {
                        Box(
                            modifier = Modifier.padding(8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            PropertyIconArtwork(
                                iconType = tile.iconType,
                                accentColor = tile.iconType.defaultTint,
                                size = 48.dp,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "UNCLAIMED SECTOR • ${tile.sectorCode}",
                            color = NebulaColors.CyanGlow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                        )
                        Text(
                            text = tile.name,
                            color = NebulaColors.TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
                Text(
                    text = "Standalone sector — upgrade individually anytime after purchase without needing any color set!",
                    color = NebulaColors.TextSecondary,
                    fontSize = 12.sp,
                )

                Surface(
                    color = NebulaColors.SpaceSurfaceHigh,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        StatRow("Acquisition Cost", "₵${tile.purchasePrice}", NebulaColors.CyanGlow)
                        StatRow("Individual Upgrade Cost", "₵${tile.upgradeCost} / level", NebulaColors.GoldUpgrade)
                        StatRow("Base Rent (Lv.0)", "₵${tile.rentForLevel(0)}", NebulaColors.TextPrimary)
                        StatRow("Max Rent (Lv.5 Star Citadel)", "₵${tile.rentForLevel(5)}", NebulaColors.SafeEmerald)
                        StatRow("Your Credits After", "₵$creditsAfterBuy", NebulaColors.TextSecondary)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onPass,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Skip", color = NebulaColors.TextSecondary)
                    }
                    Button(
                        onClick = onBuy,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NebulaColors.CyanGlow,
                            contentColor = Color(0xFF041422),
                        ),
                    ) {
                        Text("Buy ₵${tile.purchasePrice}", fontWeight = FontWeight.ExtraBold)
                    }
                }

                OutlinedButton(
                    onClick = { showOpponentRents = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NebulaColors.GoldUpgrade.copy(alpha = 0.7f)),
                ) {
                    Text(
                        text = "Opponent Rents (${opponentRents.size})",
                        color = NebulaColors.GoldUpgrade,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun OpponentRentRiskDialog(
    offeredTileName: String,
    creditsAfterPurchase: Int,
    opponentRents: List<OpponentRentRisk>,
    onBack: () -> Unit,
) {
    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = NebulaColors.SpaceSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, NebulaColors.GoldUpgrade.copy(alpha = 0.85f)),
            modifier = Modifier
                .responsiveDialogWidth(maxDesktopWidth = 500.dp)
                .heightIn(max = 560.dp),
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
                            text = "OPPONENT RENT EXPOSURE",
                            color = NebulaColors.GoldUpgrade,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                        )
                        Text(
                            text = "If you buy $offeredTileName (₵$creditsAfterPurchase left)",
                            color = NebulaColors.TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = onBack) {
                        Text("Back", color = NebulaColors.CyanGlow, fontWeight = FontWeight.Bold)
                    }
                }

                if (opponentRents.isEmpty()) {
                    Surface(
                        color = NebulaColors.SpaceSurfaceHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "No opponents own any properties yet.",
                            color = NebulaColors.TextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                } else {
                    Text(
                        text = "Sorted highest to lowest rent • Shows credits remaining after paying:",
                        color = NebulaColors.TextMuted,
                        fontSize = 11.sp,
                    )
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        items(opponentRents, key = { it.tileIndex }) { risk ->
                            val isDeficit = risk.creditsLeftAfterPurchase < 0
                            val leftColor = when {
                                isDeficit -> NebulaColors.AlertRose
                                risk.creditsLeftAfterPurchase < 150 -> NebulaColors.GoldUpgrade
                                else -> NebulaColors.SafeEmerald
                            }
                            Surface(
                                color = NebulaColors.SpaceSurfaceHigh,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isDeficit) NebulaColors.AlertRose.copy(alpha = 0.7f) else NebulaColors.TileBorder,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    PawnToken(pawn = risk.ownerPawn, size = 28.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${risk.tileName} (Lv.${risk.upgradeLevel})",
                                            color = NebulaColors.TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${risk.ownerName} • ${risk.sectorCode}",
                                            color = NebulaColors.TextSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "Rent ₵${risk.rentAmount}",
                                            color = NebulaColors.AlertRose,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                        Text(
                                            text = if (isDeficit) {
                                                "Short ₵${-risk.creditsLeftAfterPurchase}"
                                            } else {
                                                "Left ₵${risk.creditsLeftAfterPurchase}"
                                            },
                                            color = leftColor,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onBack,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NebulaColors.CyanGlow,
                        contentColor = Color(0xFF041422),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Back to Purchase Decision", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun TestScenariosDialog(
    state: GameUiState,
    onToggleForceBuyableRoll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isArmed = state.forceNextHumanRollToBuyableProperty

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = NebulaColors.SpaceSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, NebulaColors.AnomalyViolet.copy(alpha = 0.85f)),
            modifier = Modifier.responsiveDialogWidth(maxDesktopWidth = 480.dp),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "TEST SCENARIOS (DESKTOP)",
                            color = NebulaColors.AnomalyViolet,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                        )
                        Text(
                            text = "Developer tools for testing game flows",
                            color = NebulaColors.TextSecondary,
                            fontSize = 11.sp,
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = NebulaColors.CyanGlow, fontWeight = FontWeight.Bold)
                    }
                }

                Surface(
                    color = NebulaColors.SpaceSurfaceHigh,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = if (isArmed) 1.5.dp else 1.dp,
                        color = if (isArmed) NebulaColors.GoldUpgrade else NebulaColors.TileBorder,
                    ),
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
                                text = "Force Roll -> Buyable Property",
                                color = NebulaColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            if (isArmed) {
                                Text(
                                    text = "ARMED",
                                    color = Color(0xFF211400),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier
                                        .background(NebulaColors.GoldUpgrade, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = "Forces the human player's next dice roll on their turn to land on an unowned property they can buy (if one exists 2–12 tiles ahead).",
                            color = NebulaColors.TextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                        )
                        Button(
                            onClick = {
                                onToggleForceBuyableRoll()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isArmed) NebulaColors.AlertRose else NebulaColors.GoldUpgrade,
                                contentColor = Color(0xFF140D00),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (isArmed) "Cancel Forced Roll" else "Arm for Next Player Roll",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventCardDialog(
    card: EventCard,
    player: Player,
    turnNumber: Int,
    canConfirm: Boolean,
    onContinue: () -> Unit,
) {
    val accent = when (card.deckType) {
        EventDeckType.SIGNAL -> NebulaColors.SignalBlue
        EventDeckType.ANOMALY -> NebulaColors.AnomalyViolet
    }
    val backGradient = when (card.deckType) {
        EventDeckType.SIGNAL -> listOf(Color(0xFF0E254D), Color(0xFF09132B))
        EventDeckType.ANOMALY -> listOf(Color(0xFF281854), Color(0xFF0D112B))
    }
    val deckEmblem = when (card.deckType) {
        EventDeckType.SIGNAL -> "◎"
        EventDeckType.ANOMALY -> "✦"
    }
    val decodingLabel = when (card.deckType) {
        EventDeckType.SIGNAL -> "DECRYPTING TRANSMISSION..."
        EventDeckType.ANOMALY -> "SCANNING ANOMALY..."
    }

    var isFlipped by remember(card.id, turnNumber) { mutableStateOf(false) }
    var isRevealComplete by remember(card.id, turnNumber) { mutableStateOf(false) }

    LaunchedEffect(card.id, turnNumber) {
        isFlipped = false
        isRevealComplete = false
        delay(MonopolyViewModel.CARD_BACK_PAUSE_MS)
        isFlipped = true
        delay(MonopolyViewModel.CARD_FLIP_ANIM_MS)
        isRevealComplete = true
    }

    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(
            durationMillis = MonopolyViewModel.CARD_FLIP_ANIM_MS.toInt(),
            easing = FastOutSlowInEasing,
        ),
        label = "eventCardFlip",
    )
    val flipLiftScale = 1f + 0.05f * sin(rotation * PI / 180.0).toFloat()
    val showingBack = rotation <= 90f

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = NebulaColors.SpaceSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(2.dp, accent),
            shadowElevation = 10.dp,
            modifier = Modifier
                .responsiveDialogWidth(maxDesktopWidth = 460.dp)
                .heightIn(min = 240.dp)
                .graphicsLayer {
                    rotationY = rotation
                    scaleX = flipLiftScale
                    scaleY = flipLiftScale
                    cameraDistance = 12f * density
                },
        ) {
            if (showingBack) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp)
                        .background(Brush.linearGradient(colors = backGradient))
                        .padding(14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 212.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                        ) {
                            Text(
                                text = card.deckType.displayName.uppercase(),
                                color = accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.8.sp,
                            )
                            Text(
                                text = deckEmblem,
                                color = accent,
                                fontSize = 52.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = decodingLabel,
                                color = NebulaColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp)
                        .graphicsLayer { rotationY = 180f }
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                ) {
                    Text(
                        text = card.deckType.displayName.uppercase(),
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp,
                    )
                    Text(
                        text = card.title,
                        color = NebulaColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = card.description,
                        color = NebulaColors.TextSecondary,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                    )
                    if (canConfirm) {
                        Button(
                            onClick = onContinue,
                            enabled = isRevealComplete,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = Color(0xFF0A0D1A),
                                disabledContainerColor = NebulaColors.SpaceSurfaceHigh,
                                disabledContentColor = NebulaColors.TextMuted,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Execute Directive", fontWeight = FontWeight.ExtraBold)
                        }
                    } else {
                        Text(
                            text = "${player.name} is processing transmission...",
                            color = NebulaColors.TextMuted,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PropertyUpgradeManagerDialog(
    state: GameUiState,
    player: Player,
    canModify: Boolean,
    onUpgrade: (Int) -> Unit,
    onDowngrade: (Int) -> Unit,
    onFocusTile: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val ownedList = state.propertiesOwnedBy(player.id)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = NebulaColors.SpaceSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, NebulaColors.GoldUpgrade.copy(alpha = 0.7f)),
            modifier = Modifier
                .responsiveDialogWidth(maxDesktopWidth = 500.dp, maxMobileWidth = 480.dp)
                .heightIn(max = 640.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${player.name.uppercase()}'S SECTORS",
                            color = NebulaColors.GoldUpgrade,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Credits: ₵${player.cash} • Individual Upgrades",
                            color = NebulaColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = NebulaColors.CyanGlow)
                    }
                }

                if (ownedList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No sectors owned yet.\nLand on an unclaimed sector to acquire and upgrade it individually!",
                            color = NebulaColors.TextSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        items(ownedList, key = { it.first.index }) { (tile, ownership) ->
                            UpgradePropertyRow(
                                tile = tile,
                                ownership = ownership,
                                playerCash = player.cash,
                                canModify = canModify,
                                onUpgrade = { onUpgrade(tile.index) },
                                onDowngrade = { onDowngrade(tile.index) },
                                onFocus = { onFocusTile(tile.index) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpgradePropertyRow(
    tile: BoardTile.PropertyTile,
    ownership: PropertyOwnership,
    playerCash: Int,
    canModify: Boolean,
    onUpgrade: () -> Unit,
    onDowngrade: () -> Unit,
    onFocus: () -> Unit,
) {
    val level = ownership.upgradeLevel
    val isMax = level >= BoardTile.PropertyTile.MAX_UPGRADE_LEVEL
    val canUpgrade = canModify && !isMax && playerCash >= tile.upgradeCost
    val canDowngrade = canModify && level > 0
    val currentRent = tile.rentForLevel(level)
    val nextLevel = (level + 1).coerceAtMost(BoardTile.PropertyTile.MAX_UPGRADE_LEVEL)
    val nextRent = tile.rentForLevel(nextLevel)
    val rentGain = nextRent - currentRent

    Surface(
        color = NebulaColors.SpaceSurfaceHigh,
        shape = RoundedCornerShape(12.dp),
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
                Column(modifier = Modifier.weight(1f).clickable(onClick = onFocus)) {
                    Text(
                        text = "${tile.name} (${tile.sectorCode})",
                        color = NebulaColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Lv.$level ${BoardTile.PropertyTile.levelTitle(level)} • Rent: ₵$currentRent",
                        color = NebulaColors.GoldUpgrade,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = "Locate ◎",
                    color = NebulaColors.CyanGlow,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onFocus).padding(4.dp),
                )
            }

            // Dedicated full-width preview of the new rent opponents will pay after upgrading
            if (!isMax) {
                Surface(
                    color = NebulaColors.SafeEmeraldBg,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, NebulaColors.SafeEmerald.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Next: Lv.$nextLevel ${BoardTile.PropertyTile.levelTitle(nextLevel)}",
                            color = NebulaColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Rent ₵$nextRent (+₵$rentGain)",
                            color = NebulaColors.SafeEmerald,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (canDowngrade) {
                    OutlinedButton(
                        onClick = onDowngrade,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "Sell +₵${tile.upgradeCost / 2}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NebulaColors.AlertRose,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                Button(
                    onClick = onUpgrade,
                    enabled = canUpgrade,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NebulaColors.GoldUpgrade,
                        contentColor = Color(0xFF211400),
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    val text = if (isMax) {
                        "MAX: Star Citadel"
                    } else {
                        "Upgrade • ₵${tile.upgradeCost}"
                    }
                    Text(
                        text = text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun TileInspectorDialog(
    tile: BoardTile,
    state: GameUiState,
    onUpgrade: () -> Unit,
    onDowngrade: () -> Unit,
    onDismiss: () -> Unit,
) {
    val active = state.currentPlayer
    val canModify = active != null &&
        state.isLocalPlayersTurn &&
        !state.isMoving &&
        state.activeBlackjackSession == null &&
        state.turnPhase != TurnPhase.GAME_OVER

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = NebulaColors.SpaceSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(
                1.5.dp,
                when (tile) {
                    is BoardTile.SafeAreaTile -> NebulaColors.SafeEmerald
                    else -> NebulaColors.CyanGlow
                },
            ),
            modifier = Modifier
                .responsiveDialogWidth(maxDesktopWidth = 480.dp, maxMobileWidth = 460.dp)
                .heightIn(max = 640.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tile.name,
                        color = NebulaColors.TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = NebulaColors.CyanGlow)
                    }
                }

                when (tile) {
                    is BoardTile.SafeAreaTile -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SafeAreaShieldIcon(size = 30.dp)
                            Text(
                                text = "SAFE AREA — ${tile.description}",
                                color = NebulaColors.SafeEmerald,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    is BoardTile.PropertyTile -> {
                        val ownership = state.ownershipOf(tile.index)
                        val owner = ownership?.let { own -> state.players.firstOrNull { it.id == own.ownerId } }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                color = NebulaColors.SpaceSurfaceHigh,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, tile.iconType.defaultTint.copy(alpha = 0.55f)),
                            ) {
                                Box(
                                    modifier = Modifier.padding(6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    PropertyIconArtwork(
                                        iconType = tile.iconType,
                                        accentColor = tile.iconType.defaultTint,
                                        size = 44.dp,
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = if (owner != null) {
                                        "Owner: ${owner.name} • Lv.${ownership.upgradeLevel} ${BoardTile.PropertyTile.levelTitle(ownership.upgradeLevel)}"
                                    } else {
                                        "Unclaimed Sector • Price: ₵${tile.purchasePrice}"
                                    },
                                    color = owner?.pawn?.accentColor ?: NebulaColors.CyanGlow,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Upgrade individually for ₵${tile.upgradeCost} per level (no color set needed):",
                                    color = NebulaColors.TextSecondary,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        Surface(
                            color = NebulaColors.SpaceSurfaceHigh,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                for (lvl in 0..BoardTile.PropertyTile.MAX_UPGRADE_LEVEL) {
                                    val isCurrentLvl = ownership?.upgradeLevel == lvl
                                    val isNextLvl = ownership != null &&
                                        ownership.upgradeLevel < BoardTile.PropertyTile.MAX_UPGRADE_LEVEL &&
                                        lvl == ownership.upgradeLevel + 1
                                    val suffix = when {
                                        isCurrentLvl -> " (Current)"
                                        isNextLvl -> " (Next)"
                                        else -> ""
                                    }
                                    val rowColor = when {
                                        isCurrentLvl -> NebulaColors.GoldUpgrade
                                        isNextLvl -> NebulaColors.SafeEmerald
                                        else -> NebulaColors.TextPrimary
                                    }
                                    StatRow(
                                        label = "Lv.$lvl ${BoardTile.PropertyTile.levelTitle(lvl)}$suffix",
                                        value = "₵${tile.rentForLevel(lvl)}",
                                        valueColor = rowColor,
                                    )
                                }
                            }
                        }

                        if (canModify && ownership != null && ownership.ownerId == active.id) {
                            val isMax = ownership.upgradeLevel >= BoardTile.PropertyTile.MAX_UPGRADE_LEVEL
                            if (!isMax) {
                                val nextLevel = ownership.upgradeLevel + 1
                                val currentRent = tile.rentForLevel(ownership.upgradeLevel)
                                val nextRent = tile.rentForLevel(nextLevel)
                                val rentGain = nextRent - currentRent
                                Surface(
                                    color = NebulaColors.SafeEmeraldBg,
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(1.dp, NebulaColors.SafeEmerald.copy(alpha = 0.5f)),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Next Lv.$nextLevel Opponent Rent",
                                            color = NebulaColors.TextPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "₵$nextRent (+₵$rentGain)",
                                            color = NebulaColors.SafeEmerald,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (ownership.upgradeLevel > 0) {
                                    OutlinedButton(
                                        onClick = onDowngrade,
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = "Sell +₵${tile.upgradeCost / 2}",
                                            color = NebulaColors.AlertRose,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                                Button(
                                    onClick = onUpgrade,
                                    enabled = !isMax && active.cash >= tile.upgradeCost,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NebulaColors.GoldUpgrade,
                                        contentColor = Color(0xFF211400),
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = if (isMax) "Max Upgraded" else "Upgrade • ₵${tile.upgradeCost}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    is BoardTile.StartTile -> Text(
                        "Cross or land on Launchpad Alpha to collect ₵${tile.passReward} in mission credits.",
                        color = NebulaColors.TextSecondary,
                        fontSize = 13.sp,
                    )

                    is BoardTile.EventTile -> Text(
                        "Draw a ${tile.deckType.displayName} transmission card when landing here.",
                        color = NebulaColors.TextSecondary,
                        fontSize = 13.sp,
                    )

                    is BoardTile.TaxTile -> Text(
                        "Mandatory galactic fee of ₵${tile.amount} upon arrival.",
                        color = NebulaColors.AlertRose,
                        fontSize = 13.sp,
                    )

                    is BoardTile.StasisBayTile -> Text(
                        "Just visiting is safe. Detained pilots may roll doubles, use an Override Pass, or pay ₵${tile.bailAmount} bail.",
                        color = NebulaColors.TextSecondary,
                        fontSize = 13.sp,
                    )

                    is BoardTile.FreeDriftTile -> Text(
                        "Calm open-space drift corridor. Safe resting corner with no charges.",
                        color = NebulaColors.SafeEmerald,
                        fontSize = 13.sp,
                    )

                    is BoardTile.GoToStasisTile -> Text(
                        "Triggers containment lockdown — sends your craft directly to Stasis Bay.",
                        color = NebulaColors.AlertRose,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun MissionLogDialog(
    state: GameUiState,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = NebulaColors.SpaceSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, NebulaColors.CyanGlow.copy(alpha = 0.6f)),
            modifier = Modifier
                .responsiveDialogWidth(maxDesktopWidth = 500.dp)
                .heightIn(max = 480.dp),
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
                    Text(
                        text = "MISSION TELEMETRY LOG",
                        color = NebulaColors.CyanGlow,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                    )
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = NebulaColors.CyanGlow)
                    }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(state.logs, key = { it.id }) { entry ->
                        Surface(
                            color = NebulaColors.SpaceSurfaceHigh,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = entry.message,
                                color = entry.accentColor ?: NebulaColors.TextPrimary,
                                fontSize = 12.sp,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VictoryDialog(
    winner: Player,
    state: GameUiState,
    onNewGame: () -> Unit,
) {
    val ownedCount = state.propertiesOwnedBy(winner.id).size
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = NebulaColors.SpaceSurface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(2.dp, NebulaColors.GoldUpgrade),
            modifier = Modifier.responsiveDialogWidth(maxDesktopWidth = 460.dp),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "MISSION VICTORY",
                    color = NebulaColors.GoldUpgrade,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp,
                )
                PawnToken(pawn = winner.pawn, size = 64.dp, highlighted = true)
                Text(
                    text = "${winner.name} Wins!",
                    color = NebulaColors.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = "Final Credits: ₵${winner.cash} • Sectors Controlled: $ownedCount",
                    color = NebulaColors.TextSecondary,
                    fontSize = 13.sp,
                )
                Button(
                    onClick = onNewGame,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NebulaColors.CyanGlow,
                        contentColor = Color(0xFF041422),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Play Again", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun SaveSlotsMenuDialog(
    state: GameUiState,
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onDeleteSlot: (Int) -> Unit,
    onSaveAndExit: () -> Unit,
    onExitWithoutSaving: () -> Unit,
    onDismiss: () -> Unit,
) {
    val activeSlot = state.activeSaveSlotId

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = NebulaColors.SpaceSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, NebulaColors.CyanGlow.copy(alpha = 0.7f)),
            modifier = Modifier
                .responsiveDialogWidth(maxDesktopWidth = 480.dp, maxMobileWidth = 460.dp)
                .heightIn(max = 660.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SAVE SLOTS & MISSION MENU",
                            color = NebulaColors.CyanGlow,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Turn ${state.turnNumber}",
                            color = NebulaColors.TextSecondary,
                            fontSize = 11.sp,
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Resume", color = NebulaColors.CyanGlow, fontWeight = FontWeight.Bold)
                    }
                }

                // Scrollable middle area so Exit Controls stay pinned and visible on phone screens
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Active slot status indicator
                    Surface(
                        color = if (activeSlot != null) NebulaColors.SafeEmeraldBg else NebulaColors.SpaceSurfaceHigh,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (activeSlot != null) NebulaColors.SafeEmerald.copy(alpha = 0.7f) else NebulaColors.TileBorder,
                        ),
                    ) {
                        Text(
                            text = if (activeSlot != null) {
                                "Active slot: Slot $activeSlot. Use SAVE S$activeSlot next to LOG for one-tap quick saving."
                            } else {
                                "Not saved to a slot yet. Save to any slot below to enable the quick-save button."
                            },
                            color = if (activeSlot != null) NebulaColors.SafeEmerald else NebulaColors.TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }

                    // 3 Manual Save Slots
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (slotId in 1..SAVE_SLOT_COUNT) {
                            val summary = state.saveSlots[slotId]
                            val isLinked = activeSlot == slotId

                            Surface(
                                color = NebulaColors.SpaceSurfaceHigh,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (isLinked) 2.dp else 1.dp,
                                    color = if (isLinked) NebulaColors.SafeEmerald else NebulaColors.TileBorder,
                                ),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        if (summary != null) {
                                            PawnToken(pawn = summary.activePlayerPawn, size = 30.dp, highlighted = isLinked)
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = "Slot $slotId",
                                                    color = NebulaColors.TextPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                if (isLinked) {
                                                    Text(
                                                        text = "ACTIVE",
                                                        color = Color(0xFF032117),
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier
                                                            .background(NebulaColors.SafeEmerald, RoundedCornerShape(4.dp))
                                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                            Text(
                                                text = if (summary != null) {
                                                    "Turn ${summary.turnNumber} • ${summary.activePlayerName} • ${summary.playerCount}P • ${summary.ownedSectorsCount} sectors"
                                                } else {
                                                    "Empty Slot"
                                                },
                                                color = NebulaColors.TextSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Button(
                                            onClick = { onSaveSlot(slotId) },
                                            enabled = !state.isMoving,
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = NebulaColors.CyanGlow,
                                                contentColor = Color(0xFF041422),
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text(
                                                text = if (summary == null) "Save Here" else "Save",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                            )
                                        }

                                        if (summary != null) {
                                            OutlinedButton(
                                                onClick = { onLoadSlot(slotId) },
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, NebulaColors.SafeEmerald.copy(alpha = 0.7f)),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Text(
                                                    text = "Load",
                                                    color = NebulaColors.SafeEmerald,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                )
                                            }

                                            OutlinedButton(
                                                onClick = { onDeleteSlot(slotId) },
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, NebulaColors.AlertRose.copy(alpha = 0.6f)),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                            ) {
                                                Text(
                                                    text = "Del",
                                                    color = NebulaColors.AlertRose,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Exit Controls (pinned cleanly at bottom with compact horizontal padding for phone screens)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (activeSlot != null) {
                        Button(
                            onClick = onSaveAndExit,
                            enabled = !state.isMoving,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NebulaColors.SafeEmerald,
                                contentColor = Color(0xFF032117),
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "Save S$activeSlot & Exit",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onExitWithoutSaving,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NebulaColors.TileBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = if (activeSlot != null) "Exit to Setup" else "Exit Without Saving",
                            color = NebulaColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TurnSummaryDialog(
    summary: TurnSummary,
    nextPlayerName: String?,
    onContinue: () -> Unit,
) {
    Dialog(
        onDismissRequest = onContinue,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = NebulaColors.SpaceSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, summary.playerPawn.color.copy(alpha = 0.85f)),
            modifier = Modifier
                .responsiveDialogWidth(maxDesktopWidth = 500.dp)
                .heightIn(max = 560.dp),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PawnToken(pawn = summary.playerPawn, size = 40.dp, highlighted = true)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TURN ${summary.turnNumber} SUMMARY",
                            color = summary.playerPawn.accentColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp,
                        )
                        Text(
                            text = summary.playerName,
                            color = NebulaColors.TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Scrollable Event Categories
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (summary.rentPaid.isNotEmpty()) {
                        TurnSummarySection(
                            title = "RENT PAID",
                            accent = NebulaColors.AlertRose,
                        ) {
                            summary.rentPaid.forEach { rent ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${rent.tileName} (Lv.${rent.upgradeLevel})",
                                            color = NebulaColors.TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = "-₵${rent.amountPaid}",
                                            color = NebulaColors.AlertRose,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                    val suffix = if (rent.causedBankruptcy) " • Bankrupt!" else ""
                                    Text(
                                        text = "Paid to ${rent.ownerName}$suffix",
                                        color = NebulaColors.TextSecondary,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                        }
                    }

                    if (summary.propertiesBought.isNotEmpty()) {
                        TurnSummarySection(
                            title = "PROPERTIES BOUGHT",
                            accent = NebulaColors.CyanGlow,
                        ) {
                            summary.propertiesBought.forEach { bought ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${bought.tileName} (${bought.sectorCode})",
                                        color = NebulaColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "₵${bought.price}",
                                        color = NebulaColors.CyanGlow,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }
                    }

                    if (summary.chanceCards.isNotEmpty()) {
                        TurnSummarySection(
                            title = "CHANCE CARDS",
                            accent = NebulaColors.AnomalyViolet,
                        ) {
                            summary.chanceCards.forEach { card ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${card.deckName}: ${card.title}",
                                        color = NebulaColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = card.description,
                                        color = NebulaColors.TextSecondary,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                    )
                                }
                            }
                        }
                    }

                    if (summary.propertiesUpgraded.isNotEmpty()) {
                        TurnSummarySection(
                            title = "UPGRADED PROPERTIES",
                            accent = NebulaColors.GoldUpgrade,
                        ) {
                            summary.propertiesUpgraded.forEach { upgrade ->
                                val title = BoardTile.PropertyTile.levelTitle(upgrade.toLevel)
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${upgrade.tileName} (${upgrade.sectorCode})",
                                            color = NebulaColors.TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = "Lv.${upgrade.fromLevel} → Lv.${upgrade.toLevel}",
                                            color = NebulaColors.GoldUpgrade,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                    Text(
                                        text = "$title • New Rent: ₵${upgrade.newRent}",
                                        color = NebulaColors.TextSecondary,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                        }
                    }

                    summary.blackjackResult?.let { blackjack ->
                        val net = blackjack.netProfit
                        val accent = when {
                            net > 0 -> NebulaColors.SafeEmerald
                            net < 0 -> NebulaColors.AlertRose
                            else -> NebulaColors.CyanGlow
                        }
                        val netLabel = when {
                            net > 0 -> "+₵$net"
                            net < 0 -> "-₵${-net}"
                            else -> "₵0"
                        }
                        val handsSuffix = if (blackjack.handsPlayed > 1) {
                            " • ${blackjack.handsPlayed} hands"
                        } else {
                            ""
                        }
                        TurnSummarySection(
                            title = "ORBITAL BLACKJACK",
                            accent = accent,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = blackjack.summaryText,
                                        color = NebulaColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = netLabel,
                                        color = accent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                                Text(
                                    text = "Wagered ₵${blackjack.totalWagered} • Returned ₵${blackjack.totalPayout}$handsSuffix",
                                    color = NebulaColors.TextSecondary,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onContinue,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NebulaColors.CyanGlow,
                        contentColor = Color(0xFF041422),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val buttonText = if (nextPlayerName != null) {
                        "Continue to $nextPlayerName"
                    } else {
                        "Continue"
                    }
                    Text(buttonText, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun TurnSummarySection(
    title: String,
    accent: Color,
    content: @Composable () -> Unit,
) {
    Surface(
        color = NebulaColors.SpaceSurfaceHigh,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                color = accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.2.sp,
            )
            content()
        }
    }
}

@Composable
private fun StatRow(
    label: String,
    value: String,
    valueColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = NebulaColors.TextSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun OnlineMatchMenuDialog(
    state: GameUiState,
    session: OnlineSessionState,
    onReconnect: () -> Unit,
    onLeaveMatch: () -> Unit,
    onDismiss: () -> Unit,
) {
    val displayCode = LobbyCodeGenerator.formatDisplay(session.roomCode)
    val statusColor = when (session.connectionStatus) {
        ConnectionStatus.CONNECTED -> NebulaColors.SafeEmerald
        ConnectionStatus.CONNECTING, ConnectionStatus.RECONNECTING -> NebulaColors.GoldUpgrade
        ConnectionStatus.DISCONNECTED, ConnectionStatus.ERROR -> NebulaColors.AlertRose
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = NebulaColors.SpaceSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, NebulaColors.CyanGlow.copy(alpha = 0.75f)),
            modifier = Modifier
                .responsiveDialogWidth(maxDesktopWidth = 480.dp, maxMobileWidth = 460.dp)
                .heightIn(max = 600.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "ONLINE MATCH",
                            color = NebulaColors.CyanGlow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp,
                        )
                        Text(
                            text = "Lobby $displayCode",
                            color = NebulaColors.TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = NebulaColors.CyanGlow, fontWeight = FontWeight.Bold)
                    }
                }

                Surface(
                    color = NebulaColors.SpaceSurfaceHigh,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        StatRow("Connection", session.connectionStatus.name, statusColor)
                        StatRow("Turn", "#${state.turnNumber}", NebulaColors.TextPrimary)
                        StatRow("Cloud Relay", "Firebase Cloud Firestore", NebulaColors.TextSecondary)
                    }
                }

                if (session.errorMessage != null) {
                    Text(
                        text = session.errorMessage,
                        color = NebulaColors.AlertRose,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "CREW ROSTER",
                        color = NebulaColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                    )
                    state.players.forEach { player ->
                        val isOnline = player.isAi || player.id in session.connectedPlayerIds
                        val isLocal = session.localPlayerId == player.id
                        Surface(
                            color = NebulaColors.SpaceSurfaceHigh,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, NebulaColors.TileBorder),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PawnToken(pawn = player.pawn, size = 26.dp)
                                Text(
                                    text = buildString {
                                        append(player.name)
                                        if (isLocal) append(" (You)")
                                        if (player.isAi) append(" [AI]")
                                    },
                                    color = NebulaColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (player.isAi) "BOT" else if (isOnline) "ONLINE" else "OFFLINE",
                                    color = if (player.isAi) NebulaColors.AnomalyViolet else if (isOnline) NebulaColors.SafeEmerald else NebulaColors.AlertRose,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }

                if (session.connectionStatus != ConnectionStatus.CONNECTED) {
                    Button(
                        onClick = onReconnect,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NebulaColors.CyanGlow,
                            contentColor = Color(0xFF041422),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Reconnect to Match", fontWeight = FontWeight.ExtraBold)
                    }
                }

                OutlinedButton(
                    onClick = onLeaveMatch,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NebulaColors.AlertRose.copy(alpha = 0.75f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Leave Online Match", color = NebulaColors.AlertRose, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
