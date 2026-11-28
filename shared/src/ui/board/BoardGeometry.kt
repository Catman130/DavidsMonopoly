package com.example.davidsmonopoly.ui.board

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

enum class TileSide {
    BOTTOM,
    LEFT,
    TOP,
    RIGHT,
    CORNER,
}

data class TileBounds(
    val index: Int,
    val rect: Rect,
    val side: TileSide,
)

/**
 * Pure virtual coordinate geometry for the 40-tile 11x11 perimeter board.
 * Virtual size is 1430 x 1430 units:
 * - Corner tiles: 184 x 184
 * - 9 edge tiles per side: 118 x 184 (or 184 x 118 on left/right)
 * 184 + (9 * 118) + 184 = 1430.
 */
object BoardGeometry {
    const val CORNER_SIZE = 184f
    const val EDGE_BREADTH = 118f
    const val EDGE_DEPTH = 184f
    const val BOARD_SIZE = CORNER_SIZE + (9 * EDGE_BREADTH) + CORNER_SIZE // 1430f
    const val BOARD_CENTER = BOARD_SIZE / 2f

    const val MIN_ZOOM = 0.72f
    const val MAX_ZOOM = 3.10f
    const val DEFAULT_FIT_ZOOM = 1.0f
    const val FOLLOW_PLAYER_ZOOM = 1.90f

    val allTileBounds: List<TileBounds> = (0 until 40).map { computeTileBounds(it) }

    fun tileBounds(index: Int): TileBounds =
        allTileBounds[((index % 40) + 40) % 40]

    fun tileCenter(index: Int): Offset = tileBounds(index).rect.center

    /**
     * Deterministic small spread so multiple pawns on the same tile remain clearly visible.
     */
    fun pawnOffsetOnTile(tileIndex: Int, slotIndex: Int, totalOnTile: Int): Offset {
        val center = tileCenter(tileIndex)
        if (totalOnTile <= 1) return center
        val spread = 24f
        val delta = when (totalOnTile) {
            2 -> if (slotIndex == 0) Offset(-spread * 0.85f, 0f) else Offset(spread * 0.85f, 0f)
            3 -> when (slotIndex) {
                0 -> Offset(0f, -spread * 0.85f)
                1 -> Offset(-spread * 0.85f, spread * 0.65f)
                else -> Offset(spread * 0.85f, spread * 0.65f)
            }
            else -> when (slotIndex % 4) {
                0 -> Offset(-spread * 0.8f, -spread * 0.8f)
                1 -> Offset(spread * 0.8f, -spread * 0.8f)
                2 -> Offset(-spread * 0.8f, spread * 0.8f)
                else -> Offset(spread * 0.8f, spread * 0.8f)
            }
        }
        return center + delta
    }

    fun hitTestTile(boardPoint: Offset): Int? {
        return allTileBounds.firstOrNull { it.rect.contains(boardPoint) }?.index
    }

    fun clampCameraTarget(target: Offset): Offset = Offset(
        x = target.x.coerceIn(0f, BOARD_SIZE),
        y = target.y.coerceIn(0f, BOARD_SIZE),
    )

    fun clampZoom(zoom: Float): Float = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)

    private fun computeTileBounds(index: Int): TileBounds {
        val farStart = BOARD_SIZE - CORNER_SIZE // 1024f
        return when (index) {
            0 -> TileBounds(
                index = 0,
                rect = Rect(farStart, farStart, BOARD_SIZE, BOARD_SIZE),
                side = TileSide.CORNER,
            )

            in 1..9 -> {
                val left = farStart - index * EDGE_BREADTH
                TileBounds(
                    index = index,
                    rect = Rect(left, farStart, left + EDGE_BREADTH, BOARD_SIZE),
                    side = TileSide.BOTTOM,
                )
            }

            10 -> TileBounds(
                index = 10,
                rect = Rect(0f, farStart, CORNER_SIZE, BOARD_SIZE),
                side = TileSide.CORNER,
            )

            in 11..19 -> {
                val step = index - 10
                val top = farStart - step * EDGE_BREADTH
                TileBounds(
                    index = index,
                    rect = Rect(0f, top, EDGE_DEPTH, top + EDGE_BREADTH),
                    side = TileSide.LEFT,
                )
            }

            20 -> TileBounds(
                index = 20,
                rect = Rect(0f, 0f, CORNER_SIZE, CORNER_SIZE),
                side = TileSide.CORNER,
            )

            in 21..29 -> {
                val step = index - 21
                val left = CORNER_SIZE + step * EDGE_BREADTH
                TileBounds(
                    index = index,
                    rect = Rect(left, 0f, left + EDGE_BREADTH, EDGE_DEPTH),
                    side = TileSide.TOP,
                )
            }

            30 -> TileBounds(
                index = 30,
                rect = Rect(farStart, 0f, BOARD_SIZE, CORNER_SIZE),
                side = TileSide.CORNER,
            )

            else -> { // 31..39
                val step = index - 31
                val top = CORNER_SIZE + step * EDGE_BREADTH
                TileBounds(
                    index = index,
                    rect = Rect(farStart, top, BOARD_SIZE, top + EDGE_BREADTH),
                    side = TileSide.RIGHT,
                )
            }
        }
    }
}
