package com.example.davidsmonopoly.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.davidsmonopoly.model.PawnType
import com.example.davidsmonopoly.ui.theme.NebulaColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PawnToken(
    pawn: PawnType,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    highlighted: Boolean = false,
) {
    Canvas(modifier = modifier.size(size)) {
        val radius = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        if (highlighted) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(pawn.color.copy(alpha = 0.55f), Color.Transparent),
                    center = center,
                    radius = radius * 1.35f,
                ),
                radius = radius * 1.35f,
                center = center,
            )
        }

        // Token base disc
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF1F2D4D), Color(0xFF0B1222)),
                center = center,
                radius = radius,
            ),
            radius = radius * 0.94f,
            center = center,
        )

        // Glowing colored rim
        drawCircle(
            color = pawn.color,
            radius = radius * 0.90f,
            center = center,
            style = Stroke(width = radius * 0.14f),
        )

        // Inner custom sci-fi silhouette
        drawPawnGlyph(pawn = pawn, center = center, r = radius * 0.58f)
    }
}

private fun DrawScope.drawPawnGlyph(pawn: PawnType, center: Offset, r: Float) {
    val fill = pawn.accentColor
    val core = Color.White

    when (pawn) {
        PawnType.STARFIGHTER -> {
            // Delta-wing starfighter nose pointing up
            val ship = Path().apply {
                moveTo(center.x, center.y - r * 1.05f)
                lineTo(center.x + r * 0.92f, center.y + r * 0.72f)
                lineTo(center.x + r * 0.25f, center.y + r * 0.45f)
                lineTo(center.x, center.y + r * 0.85f)
                lineTo(center.x - r * 0.25f, center.y + r * 0.45f)
                lineTo(center.x - r * 0.92f, center.y + r * 0.72f)
                close()
            }
            drawPath(ship, color = fill)
            drawCircle(core, radius = r * 0.2f, center = Offset(center.x, center.y - r * 0.18f))
        }

        PawnType.HOVER_DRONE -> {
            // Sleek circular orbital drone with 4 thruster pods
            drawCircle(
                color = fill,
                radius = r * 0.78f,
                center = center,
                style = Stroke(width = r * 0.22f),
            )
            drawCircle(color = core, radius = r * 0.30f, center = center)
            for (angleDeg in listOf(45f, 135f, 225f, 315f)) {
                val rad = angleDeg * (PI / 180.0)
                val px = center.x + (cos(rad) * r * 0.82f).toFloat()
                val py = center.y + (sin(rad) * r * 0.82f).toFloat()
                drawCircle(color = core, radius = r * 0.16f, center = Offset(px, py))
            }
        }

        PawnType.QUANTUM_CORE -> {
            // Faceted octahedron crystal + orbital ring
            val crystal = Path().apply {
                moveTo(center.x, center.y - r * 1.0f)
                lineTo(center.x + r * 0.65f, center.y)
                lineTo(center.x, center.y + r * 1.0f)
                lineTo(center.x - r * 0.65f, center.y)
                close()
            }
            drawPath(crystal, color = fill)
            drawLine(
                color = core,
                start = Offset(center.x - r * 0.65f, center.y),
                end = Offset(center.x + r * 0.65f, center.y),
                strokeWidth = r * 0.14f,
            )
            drawCircle(core, radius = r * 0.22f, center = center)
        }

        PawnType.MECH_WALKER -> {
            // Armored mech head + bipedal legs
            drawRoundRect(
                color = fill,
                topLeft = Offset(center.x - r * 0.68f, center.y - r * 0.75f),
                size = Size(r * 1.36f, r * 0.92f),
                cornerRadius = CornerRadius(r * 0.22f, r * 0.22f),
            )
            // Glowing visor
            drawRoundRect(
                color = core,
                topLeft = Offset(center.x - r * 0.45f, center.y - r * 0.45f),
                size = Size(r * 0.90f, r * 0.26f),
                cornerRadius = CornerRadius(r * 0.12f, r * 0.12f),
            )
            // Legs
            drawLine(
                color = fill,
                start = Offset(center.x - r * 0.35f, center.y + r * 0.18f),
                end = Offset(center.x - r * 0.55f, center.y + r * 0.90f),
                strokeWidth = r * 0.26f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = fill,
                start = Offset(center.x + r * 0.35f, center.y + r * 0.18f),
                end = Offset(center.x + r * 0.55f, center.y + r * 0.90f),
                strokeWidth = r * 0.26f,
                cap = StrokeCap.Round,
            )
        }

        PawnType.LUNAR_ROVER -> {
            // Chassis + dish + 3 wheels
            drawRoundRect(
                color = fill,
                topLeft = Offset(center.x - r * 0.85f, center.y - r * 0.18f),
                size = Size(r * 1.70f, r * 0.56f),
                cornerRadius = CornerRadius(r * 0.18f, r * 0.18f),
            )
            // Antenna & dish
            drawLine(
                color = core,
                start = Offset(center.x - r * 0.25f, center.y - r * 0.18f),
                end = Offset(center.x - r * 0.25f, center.y - r * 0.72f),
                strokeWidth = r * 0.16f,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = core,
                radius = r * 0.22f,
                center = Offset(center.x - r * 0.25f, center.y - r * 0.78f),
            )
            // 3 wheels
            for (wx in listOf(-0.62f, 0f, 0.62f)) {
                drawCircle(
                    color = core,
                    radius = r * 0.25f,
                    center = Offset(center.x + r * wx, center.y + r * 0.58f),
                )
            }
        }

        PawnType.WARP_COMET -> {
            // Swept comet streaks + bright 4-point warp star
            drawLine(
                color = fill.copy(alpha = 0.75f),
                start = Offset(center.x - r * 0.92f, center.y + r * 0.72f),
                end = Offset(center.x + r * 0.15f, center.y - r * 0.22f),
                strokeWidth = r * 0.28f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = fill.copy(alpha = 0.45f),
                start = Offset(center.x - r * 0.72f, center.y + r * 0.92f),
                end = Offset(center.x + r * 0.05f, center.y + r * 0.15f),
                strokeWidth = r * 0.18f,
                cap = StrokeCap.Round,
            )
            val starCenter = Offset(center.x + r * 0.25f, center.y - r * 0.25f)
            val sr = r * 0.65f
            val star = Path().apply {
                moveTo(starCenter.x, starCenter.y - sr)
                lineTo(starCenter.x + sr * 0.30f, starCenter.y - sr * 0.30f)
                lineTo(starCenter.x + sr, starCenter.y)
                lineTo(starCenter.x + sr * 0.30f, starCenter.y + sr * 0.30f)
                lineTo(starCenter.x, starCenter.y + sr)
                lineTo(starCenter.x - sr * 0.30f, starCenter.y + sr * 0.30f)
                lineTo(starCenter.x - sr, starCenter.y)
                lineTo(starCenter.x - sr * 0.30f, starCenter.y - sr * 0.30f)
                close()
            }
            drawPath(star, color = core)
        }
    }
}

@Composable
fun SafeAreaShieldIcon(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = NebulaColors.SafeEmerald,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val shield = Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.88f, h * 0.24f)
            lineTo(w * 0.84f, h * 0.58f)
            lineTo(w * 0.50f, h * 0.92f)
            lineTo(w * 0.16f, h * 0.58f)
            lineTo(w * 0.12f, h * 0.24f)
            close()
        }
        drawPath(shield, color = color.copy(alpha = 0.25f))
        drawPath(
            shield,
            color = color,
            style = Stroke(width = w * 0.10f, join = StrokeJoin.Round),
        )
        // Checkmark inside shield
        val check = Path().apply {
            moveTo(w * 0.32f, h * 0.52f)
            lineTo(w * 0.46f, h * 0.66f)
            lineTo(w * 0.70f, h * 0.36f)
        }
        drawPath(
            check,
            color = Color.White,
            style = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun QuantumDieView(
    value: Int,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    accentColor: Color = NebulaColors.CyanGlow,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val corner = CornerRadius(w * 0.22f, h * 0.22f)

        drawRoundRect(
            color = Color(0xFF15223B),
            cornerRadius = corner,
        )
        drawRoundRect(
            color = accentColor,
            cornerRadius = corner,
            style = Stroke(width = w * 0.07f),
        )

        val pipRadius = w * 0.085f
        val left = w * 0.28f
        val midX = w * 0.50f
        val right = w * 0.72f
        val top = h * 0.28f
        val midY = h * 0.50f
        val bottom = h * 0.72f

        val pips = when (value.coerceIn(1, 6)) {
            1 -> listOf(Offset(midX, midY))
            2 -> listOf(Offset(left, top), Offset(right, bottom))
            3 -> listOf(Offset(left, top), Offset(midX, midY), Offset(right, bottom))
            4 -> listOf(Offset(left, top), Offset(right, top), Offset(left, bottom), Offset(right, bottom))
            5 -> listOf(
                Offset(left, top),
                Offset(right, top),
                Offset(midX, midY),
                Offset(left, bottom),
                Offset(right, bottom),
            )
            else -> listOf(
                Offset(left, top),
                Offset(right, top),
                Offset(left, midY),
                Offset(right, midY),
                Offset(left, bottom),
                Offset(right, bottom),
            )
        }

        for (pip in pips) {
            drawCircle(color = Color.White, radius = pipRadius, center = pip)
        }
    }
}

/**
 * Responsive pawn picker that shows all 6 pawns in a 3×2 grid on phone widths
 * (so every pawn fits on-screen without clipping or hidden scrolling) and a
 * single 6-column row on wide tablet/desktop layouts.
 */
@Composable
fun PawnPickerGrid(
    selectedPawn: PawnType,
    takenPawns: Set<PawnType>,
    onSelectPawn: (PawnType) -> Unit,
    modifier: Modifier = Modifier,
    allowReselectSelected: Boolean = true,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns = if (maxWidth < 460.dp) 3 else PawnType.entries.size
        val rows = PawnType.entries.chunked(columns)

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (rowPawns in rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (pawn in rowPawns) {
                        val isSelected = selectedPawn == pawn
                        val isTaken = pawn in takenPawns
                        val clickable = !isTaken && (allowReselectSelected || !isSelected)
                        Surface(
                            color = when {
                                isSelected -> pawn.color.copy(alpha = 0.24f)
                                isTaken -> NebulaColors.DeepSpace.copy(alpha = 0.42f)
                                else -> NebulaColors.SpaceSurfaceHigh
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = when {
                                    isSelected -> pawn.color
                                    isTaken -> NebulaColors.TileBorder.copy(alpha = 0.35f)
                                    else -> NebulaColors.TileBorder
                                },
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = clickable) { onSelectPawn(pawn) },
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 7.dp),
                            ) {
                                PawnToken(
                                    pawn = pawn,
                                    size = 30.dp,
                                    highlighted = isSelected,
                                )
                                Text(
                                    text = if (columns == 3) {
                                        pawn.displayName
                                    } else {
                                        pawn.displayName.substringBefore(" ")
                                    },
                                    color = when {
                                        isSelected -> pawn.accentColor
                                        isTaken -> NebulaColors.TextMuted
                                        else -> NebulaColors.TextSecondary
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    repeat(columns - rowPawns.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
