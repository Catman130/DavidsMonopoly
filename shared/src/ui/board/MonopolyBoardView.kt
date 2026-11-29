package com.example.davidsmonopoly.ui.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.davidsmonopoly.model.BoardTile
import com.example.davidsmonopoly.model.EventDeckType
import com.example.davidsmonopoly.model.GameUiState
import com.example.davidsmonopoly.model.Player
import com.example.davidsmonopoly.model.PropertyOwnership
import com.example.davidsmonopoly.ui.components.PawnToken
import com.example.davidsmonopoly.ui.components.PropertyIconArtwork
import com.example.davidsmonopoly.ui.components.SafeAreaShieldIcon
import com.example.davidsmonopoly.ui.theme.LocalBaseDensity
import com.example.davidsmonopoly.ui.theme.NebulaColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.min

@Stable
class BoardCameraState(
    private val scope: CoroutineScope,
) {
    val zoomAnim = Animatable(BoardGeometry.DEFAULT_FIT_ZOOM)
    val cameraXAnim = Animatable(BoardGeometry.BOARD_CENTER)
    val cameraYAnim = Animatable(BoardGeometry.BOARD_CENTER)

    val zoom: Float get() = zoomAnim.value
    val cameraX: Float get() = cameraXAnim.value
    val cameraY: Float get() = cameraYAnim.value

    fun zoomIn() {
        val target = BoardGeometry.clampZoom(zoomAnim.value * 1.32f)
        scope.launch {
            zoomAnim.animateTo(target, animationSpec = tween(220, easing = FastOutSlowInEasing))
        }
    }

    fun zoomOut() {
        val target = BoardGeometry.clampZoom(zoomAnim.value / 1.32f)
        scope.launch {
            zoomAnim.animateTo(target, animationSpec = tween(220, easing = FastOutSlowInEasing))
        }
    }

    fun fitBoard() {
        scope.launch {
            launch { zoomAnim.animateTo(BoardGeometry.DEFAULT_FIT_ZOOM, tween(340, easing = FastOutSlowInEasing)) }
            launch { cameraXAnim.animateTo(BoardGeometry.BOARD_CENTER, tween(340, easing = FastOutSlowInEasing)) }
            launch { cameraYAnim.animateTo(BoardGeometry.BOARD_CENTER, tween(340, easing = FastOutSlowInEasing)) }
        }
    }

    fun focusTile(tileIndex: Int, minZoom: Float? = null, durationMs: Int = 340) {
        val center = BoardGeometry.tileCenter(tileIndex)
        val targetZoom = minZoom?.let { BoardGeometry.clampZoom(maxOf(zoomAnim.value, it)) }
        scope.launch {
            if (targetZoom != null && zoomAnim.value < targetZoom - 0.02f) {
                launch { zoomAnim.animateTo(targetZoom, tween(durationMs, easing = FastOutSlowInEasing)) }
            }
            launch { cameraXAnim.animateTo(center.x, tween(durationMs, easing = FastOutSlowInEasing)) }
            launch { cameraYAnim.animateTo(center.y, tween(durationMs, easing = FastOutSlowInEasing)) }
        }
    }

    fun followStepTo(target: Offset, durationMs: Int = 220) {
        val clamped = BoardGeometry.clampCameraTarget(target)
        scope.launch {
            launch { cameraXAnim.animateTo(clamped.x, tween(durationMs, easing = FastOutSlowInEasing)) }
            launch { cameraYAnim.animateTo(clamped.y, tween(durationMs, easing = FastOutSlowInEasing)) }
        }
    }

    fun applyUserTransform(
        centroid: Offset,
        pan: Offset,
        zoomChange: Float,
        viewportSize: IntSize,
        baseScale: Float,
        unitToPx: Float,
    ) {
        if (viewportSize.width <= 0 || viewportSize.height <= 0 || baseScale <= 0f) return
        val oldZoom = zoomAnim.value
        val newZoom = BoardGeometry.clampZoom(oldZoom * zoomChange)
        val oldScalePx = baseScale * oldZoom * unitToPx
        val newScalePx = baseScale * newZoom * unitToPx

        val halfW = viewportSize.width / 2f
        val halfH = viewportSize.height / 2f

        // Keep the board coordinate beneath the gesture centroid stable during pinch-zoom
        val boardAtCentroidX = cameraXAnim.value + (centroid.x - halfW) / oldScalePx
        val boardAtCentroidY = cameraYAnim.value + (centroid.y - halfH) / oldScalePx

        val nextX = boardAtCentroidX - (centroid.x - halfW) / newScalePx - pan.x / newScalePx
        val nextY = boardAtCentroidY - (centroid.y - halfH) / newScalePx - pan.y / newScalePx
        val clamped = BoardGeometry.clampCameraTarget(Offset(nextX, nextY))

        scope.launch {
            zoomAnim.snapTo(newZoom)
            cameraXAnim.snapTo(clamped.x)
            cameraYAnim.snapTo(clamped.y)
        }
    }
}

@Composable
fun rememberBoardCameraState(): BoardCameraState {
    val scope = rememberCoroutineScope()
    return remember(scope) { BoardCameraState(scope) }
}

@Composable
fun MonopolyBoardView(
    state: GameUiState,
    cameraState: BoardCameraState,
    onTileTapped: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val unitToPx = density.density
    val boardPx = BoardGeometry.BOARD_SIZE * unitToPx

    // Focus camera on explicit requests (e.g., Center on Player button or new turn), preserving current zoom
    LaunchedEffect(state.cameraFocusRequestId) {
        val targetTile = state.cameraFocusTileIndex ?: return@LaunchedEffect
        if (state.cameraFocusRequestId > 1L) {
            cameraState.focusTile(targetTile)
        }
    }

    // Keep the board centered on the active player at every step while they are moving
    val activePlayer = state.currentPlayer
    LaunchedEffect(state.isMoving, activePlayer?.id, activePlayer?.position) {
        if (state.isMoving && activePlayer != null) {
            val target = BoardGeometry.tileCenter(activePlayer.position)
            cameraState.followStepTo(target, durationMs = 215)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(NebulaColors.DeepSpace)
            .clipToBounds(),
        contentAlignment = Alignment.TopStart,
    ) {
        val viewportSize = IntSize(constraints.maxWidth, constraints.maxHeight)
        val baseScale = if (viewportSize.width <= 0 || viewportSize.height <= 0) {
            1f
        } else {
            (min(viewportSize.width, viewportSize.height) * 0.94f) / boardPx
        }

        val latestState by rememberUpdatedState(state)
        val latestBaseScale by rememberUpdatedState(baseScale)
        val latestViewport by rememberUpdatedState(viewportSize)

        // Subtle ambient starfield background + gesture receiver
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, zoomChange, _ ->
                        if (!latestState.isMoving) {
                            cameraState.applyUserTransform(
                                centroid = centroid,
                                pan = pan,
                                zoomChange = zoomChange,
                                viewportSize = latestViewport,
                                baseScale = latestBaseScale,
                                unitToPx = unitToPx,
                            )
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { tapOffset ->
                        if (latestViewport.width <= 0 || latestViewport.height <= 0) return@detectTapGestures
                        val totalScalePx = latestBaseScale * cameraState.zoom * unitToPx
                        if (totalScalePx <= 0f) return@detectTapGestures
                        val boardX = cameraState.cameraX + (tapOffset.x - latestViewport.width / 2f) / totalScalePx
                        val boardY = cameraState.cameraY + (tapOffset.y - latestViewport.height / 2f) / totalScalePx
                        val hitTile = BoardGeometry.hitTestTile(Offset(boardX, boardY))
                        if (hitTile != null) {
                            onTileTapped(hitTile)
                        }
                    }
                },
            contentAlignment = Alignment.TopStart,
        ) {
            StarfieldBackdrop(modifier = Modifier.fillMaxSize())

            val totalScale = baseScale * cameraState.zoom
            val translationX = viewportSize.width / 2f - (cameraState.cameraX * unitToPx) * totalScale
            val translationY = viewportSize.height / 2f - (cameraState.cameraY * unitToPx) * totalScale

            // Transformed virtual 1430dp x 1430dp sci-fi board anchored at TopStart (0,0)
            // Restore base unscaled density inside the fixed-dp zoomable board so tile headers never clip
            val boardDensity = LocalBaseDensity.current ?: LocalDensity.current
            CompositionLocalProvider(LocalDensity provides boardDensity) {
            Box(
                modifier = Modifier
                    .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = totalScale
                        scaleY = totalScale
                        this.translationX = translationX
                        this.translationY = translationY
                    }
                    .size(BoardGeometry.BOARD_SIZE.dp)
                    .background(NebulaColors.BoardDeck, RoundedCornerShape(16.dp))
                    .border(3.dp, NebulaColors.CyanGlow.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
            ) {
            // Center Command Deck
            BoardCenterDeck(
                state = state,
                modifier = Modifier
                    .offset(x = BoardGeometry.CORNER_SIZE.dp, y = BoardGeometry.CORNER_SIZE.dp)
                    .size((BoardGeometry.BOARD_SIZE - BoardGeometry.CORNER_SIZE * 2).dp),
            )

            // 40 Perimeter Tiles
            val playersByTile = remember(state.players) {
                state.players.filter { !it.isBankrupt }.groupBy { it.position }
            }
            val activePlayerPos = activePlayer?.position

            for (tile in state.tiles) {
                val bounds = BoardGeometry.tileBounds(tile.index)
                val ownership = state.ownershipOf(tile.index)
                val owner = ownership?.let { own -> state.players.firstOrNull { it.id == own.ownerId } }
                val isHighlighted = activePlayerPos == tile.index || state.selectedInspectTileIndex == tile.index

                BoardTileCard(
                    tile = tile,
                    side = bounds.side,
                    ownership = ownership,
                    owner = owner,
                    isHighlighted = isHighlighted,
                    modifier = Modifier
                        .offset(x = bounds.rect.left.dp, y = bounds.rect.top.dp)
                        .size(width = bounds.rect.width.dp, height = bounds.rect.height.dp),
                )
            }

            // Animated Player Pawns Layer
            for (player in state.players) {
                if (player.isBankrupt) continue
                val group = playersByTile[player.position].orEmpty()
                val slotIndex = group.indexOfFirst { it.id == player.id }.coerceAtLeast(0)
                val targetOffset = BoardGeometry.pawnOffsetOnTile(
                    tileIndex = player.position,
                    slotIndex = slotIndex,
                    totalOnTile = group.size,
                )
                AnimatedBoardPawn(
                    player = player,
                    targetBoardOffset = targetOffset,
                    isCurrentPlayer = activePlayer?.id == player.id,
                    isActivelyMoving = state.isMoving && activePlayer?.id == player.id,
                )
            }
        }
        }
        }
    }
}

@Composable
private fun AnimatedBoardPawn(
    player: Player,
    targetBoardOffset: Offset,
    isCurrentPlayer: Boolean,
    isActivelyMoving: Boolean,
) {
    val xAnim = remember(player.id) { Animatable(targetBoardOffset.x) }
    val yAnim = remember(player.id) { Animatable(targetBoardOffset.y) }
    val hopScale = remember(player.id) { Animatable(1f) }

    LaunchedEffect(targetBoardOffset) {
        launch { xAnim.animateTo(targetBoardOffset.x, tween(215, easing = FastOutSlowInEasing)) }
        launch { yAnim.animateTo(targetBoardOffset.y, tween(215, easing = FastOutSlowInEasing)) }
        if (isActivelyMoving) {
            hopScale.animateTo(1.24f, tween(95, easing = FastOutSlowInEasing))
            hopScale.animateTo(1.0f, tween(115, easing = FastOutSlowInEasing))
        }
    }

    val tokenSize = if (isCurrentPlayer) 54.dp else 44.dp
    val halfToken = tokenSize / 2

    Box(
        modifier = Modifier
            .offset(
                x = xAnim.value.dp - halfToken,
                y = yAnim.value.dp - halfToken,
            )
            .graphicsLayer {
                scaleX = hopScale.value
                scaleY = hopScale.value
            },
        contentAlignment = Alignment.Center,
    ) {
        PawnToken(
            pawn = player.pawn,
            size = tokenSize,
            highlighted = isCurrentPlayer,
        )
    }
}

@Composable
private fun BoardTileCard(
    tile: BoardTile,
    side: TileSide,
    ownership: PropertyOwnership?,
    owner: Player?,
    isHighlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    val bgColor = when (tile) {
        is BoardTile.SafeAreaTile -> NebulaColors.SafeEmeraldBg
        is BoardTile.FreeDriftTile -> Color(0xFF102A33)
        is BoardTile.StartTile -> Color(0xFF0E2B42)
        is BoardTile.GoToStasisTile -> Color(0xFF331424)
        is BoardTile.StasisBayTile -> Color(0xFF281C2E)
        is BoardTile.TaxTile -> Color(0xFF2A1622)
        is BoardTile.EventTile -> when (tile.deckType) {
            EventDeckType.SIGNAL -> Color(0xFF132245)
            EventDeckType.ANOMALY -> Color(0xFF231842)
        }
        is BoardTile.PropertyTile -> NebulaColors.TileFill
    }

    val borderColor = when {
        isHighlighted -> NebulaColors.CyanGlow
        tile is BoardTile.SafeAreaTile -> NebulaColors.SafeEmerald.copy(alpha = 0.75f)
        owner != null -> owner.pawn.color.copy(alpha = 0.85f)
        else -> NebulaColors.TileBorder
    }

    val borderWidth = if (isHighlighted || owner != null) 2.5.dp else 1.2.dp

    Surface(
        modifier = modifier.padding(1.5.dp),
        color = bgColor,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(borderWidth, borderColor),
    ) {
        when (tile) {
            is BoardTile.PropertyTile -> PropertyTileContent(tile, side, ownership, owner)
            is BoardTile.SafeAreaTile -> SafeAreaTileContent(tile)
            is BoardTile.StartTile -> CornerTileContent(
                badge = "START",
                title = tile.name,
                footer = "+₵${tile.passReward}",
                accent = NebulaColors.CyanGlow,
            )
            is BoardTile.StasisBayTile -> CornerTileContent(
                badge = "STASIS",
                title = tile.name,
                footer = "BAIL ₵${tile.bailAmount}",
                accent = NebulaColors.AlertRose,
            )
            is BoardTile.FreeDriftTile -> CornerTileContent(
                badge = "REST",
                title = tile.name,
                footer = "SAFE ZONE",
                accent = NebulaColors.SafeEmerald,
            )
            is BoardTile.GoToStasisTile -> CornerTileContent(
                badge = "ALERT",
                title = tile.name,
                footer = "TO STASIS",
                accent = NebulaColors.AlertRose,
            )
            is BoardTile.EventTile -> EventTileContent(tile)
            is BoardTile.TaxTile -> TaxTileContent(tile)
        }
    }
}

@Composable
private fun PropertyTileContent(
    tile: BoardTile.PropertyTile,
    side: TileSide,
    ownership: PropertyOwnership?,
    owner: Player?,
) {
    val isWideTile = side == TileSide.LEFT || side == TileSide.RIGHT
    val headerHeight = if (isWideTile) 20.dp else 24.dp
    val iconSize = if (isWideTile) 44.dp else 54.dp

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Individual property header (shows owner's pawn color once claimed; NO color sets!)
        val headerColor = owner?.pawn?.color ?: Color(0xFF233252)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(headerHeight)
                .background(headerColor.copy(alpha = if (owner != null) 0.9f else 0.7f)),
            contentAlignment = Alignment.Center,
        ) {
            if (ownership != null) {
                UpgradePipsRow(level = ownership.upgradeLevel)
            } else {
                Text(
                    text = tile.sectorCode,
                    color = NebulaColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                )
            }
        }

        // Property Name
        Text(
            text = tile.shortName,
            color = NebulaColors.TextPrimary,
            fontSize = if (isWideTile) 11.sp else 12.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = if (isWideTile) 1 else 2,
            lineHeight = if (isWideTile) 13.sp else 14.sp,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 5.dp),
        )

        // Centered custom sci-fi property icon artwork
        PropertyIconArtwork(
            iconType = tile.iconType,
            accentColor = tile.iconType.defaultTint,
            size = iconSize,
        )

        // Price or current Rent footer
        val footerText = if (ownership != null) {
            "RENT ₵${tile.rentForLevel(ownership.upgradeLevel)}"
        } else {
            "₵${tile.purchasePrice}"
        }
        val footerColor = if (ownership != null) NebulaColors.GoldUpgrade else NebulaColors.CyanGlow

        Text(
            text = footerText,
            color = footerColor,
            fontSize = if (isWideTile) 11.sp else 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(bottom = if (isWideTile) 4.dp else 6.dp),
        )
    }
}

@Composable
private fun UpgradePipsRow(level: Int) {
    if (level == 0) {
        Text(
            text = "OWNED",
            color = Color.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.5.sp,
        )
    } else if (level >= BoardTile.PropertyTile.MAX_UPGRADE_LEVEL) {
        Text(
            text = "★ CITADEL ★",
            color = Color(0xFF1F1300),
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier
                .background(NebulaColors.GoldUpgrade, RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 1.dp),
        )
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(level) {
                Box(
                    modifier = Modifier
                        .size(width = 10.dp, height = 8.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(NebulaColors.GoldUpgrade)
                        .border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(2.dp)),
                )
            }
        }
    }
}

@Composable
private fun SafeAreaTileContent(tile: BoardTile.SafeAreaTile) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "SAFE AREA",
            color = Color(0xFF04261B),
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier
                .background(NebulaColors.SafeEmerald, RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 1.dp),
        )

        SafeAreaShieldIcon(size = 24.dp, color = NebulaColors.SafeEmerald)

        Text(
            text = tile.shortName,
            color = Color(0xFFD1FAE5),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            lineHeight = 13.sp,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EventTileContent(tile: BoardTile.EventTile) {
    val accent = when (tile.deckType) {
        EventDeckType.SIGNAL -> NebulaColors.SignalBlue
        EventDeckType.ANOMALY -> NebulaColors.AnomalyViolet
    }
    val glyph = when (tile.deckType) {
        EventDeckType.SIGNAL -> "◎"
        EventDeckType.ANOMALY -> "✦"
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        Text(
            text = tile.subtitle,
            color = accent,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
        )
        Text(
            text = glyph,
            color = accent,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = tile.shortName,
            color = NebulaColors.TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun TaxTileContent(tile: BoardTile.TaxTile) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        Text(
            text = "TARIFF",
            color = NebulaColors.AlertRose,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = tile.shortName,
            color = NebulaColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
        Text(
            text = "-₵${tile.amount}",
            color = NebulaColors.AlertRose,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun CornerTileContent(
    badge: String,
    title: String,
    footer: String,
    accent: Color,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = badge,
            color = Color(0xFF07111E),
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp,
            modifier = Modifier
                .background(accent, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
        Text(
            text = title,
            color = NebulaColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp,
        )
        Text(
            text = footer,
            color = accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun BoardCenterDeck(
    state: GameUiState,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF132242), NebulaColors.BoardDeck),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Decorative orbital rings
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = NebulaColors.CyanGlow.copy(alpha = 0.12f),
                radius = size.minDimension * 0.42f,
                center = c,
                style = Stroke(width = 2.dp.toPx()),
            )
            drawCircle(
                color = NebulaColors.AnomalyViolet.copy(alpha = 0.10f),
                radius = size.minDimension * 0.30f,
                center = c,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.padding(48.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "NEBULA FRONTIER",
                    color = NebulaColors.CyanGlow,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 5.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "INDIVIDUAL SECTOR UPGRADES  •  6 SAFE AREAS",
                    color = NebulaColors.TextSecondary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 2.sp,
                )
            }

            // Stylized Signal & Anomaly Card Decks
            Row(
                horizontalArrangement = Arrangement.spacedBy(42.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CenterDeckCard(
                    title = "STARLIGHT",
                    subtitle = "SIGNAL DECK",
                    glyph = "◎",
                    accent = NebulaColors.SignalBlue,
                )
                CenterDeckCard(
                    title = "QUANTUM",
                    subtitle = "ANOMALY DECK",
                    glyph = "✦",
                    accent = NebulaColors.AnomalyViolet,
                )
            }

            // Live turn telemetry readout on the center deck
            state.currentPlayer?.let { active ->
                Surface(
                    color = NebulaColors.SpaceSurface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(2.dp, active.pawn.color.copy(alpha = 0.7f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        PawnToken(pawn = active.pawn, size = 44.dp, highlighted = true)
                        Column {
                            Text(
                                text = "ACTIVE PILOT: ${active.name.uppercase()}",
                                color = active.pawn.accentColor,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp,
                            )
                            Text(
                                text = state.statusBanner,
                                color = NebulaColors.TextPrimary,
                                fontSize = 16.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CenterDeckCard(
    title: String,
    subtitle: String,
    glyph: String,
    accent: Color,
) {
    Surface(
        modifier = Modifier.size(width = 200.dp, height = 130.dp),
        color = NebulaColors.SpaceSurfaceHigh,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(2.dp, accent.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            Text(text = glyph, color = accent, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(text = title, color = NebulaColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
            Text(text = subtitle, color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
        }
    }
}

@Composable
private fun StarfieldBackdrop(modifier: Modifier = Modifier) {
    val stars = remember {
        listOf(
            Triple(0.08f, 0.12f, 2.2f),
            Triple(0.18f, 0.28f, 1.5f),
            Triple(0.32f, 0.09f, 2.5f),
            Triple(0.47f, 0.21f, 1.4f),
            Triple(0.64f, 0.11f, 2.0f),
            Triple(0.81f, 0.19f, 2.4f),
            Triple(0.92f, 0.34f, 1.6f),
            Triple(0.11f, 0.56f, 2.0f),
            Triple(0.24f, 0.78f, 1.7f),
            Triple(0.41f, 0.89f, 2.2f),
            Triple(0.58f, 0.74f, 1.5f),
            Triple(0.76f, 0.84f, 2.5f),
            Triple(0.88f, 0.67f, 1.8f),
            Triple(0.95f, 0.91f, 2.0f),
            Triple(0.05f, 0.88f, 1.5f),
        )
    }
    Canvas(modifier = modifier) {
        for ((rx, ry, radius) in stars) {
            drawCircle(
                color = Color.White.copy(alpha = 0.28f),
                radius = radius,
                center = Offset(size.width * rx, size.height * ry),
            )
        }
    }
}
