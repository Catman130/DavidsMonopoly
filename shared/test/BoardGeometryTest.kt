package com.example.davidsmonopoly

import androidx.compose.ui.geometry.Offset
import com.example.davidsmonopoly.ui.board.BoardGeometry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BoardGeometryTest {

    @Test
    fun all40TilesFitWithinVirtualBoardAndHitTestAccurately() {
        assertEquals(40, BoardGeometry.allTileBounds.size)

        for (i in 0 until 40) {
            val bounds = BoardGeometry.tileBounds(i)
            assertTrue(bounds.rect.left >= 0f && bounds.rect.right <= BoardGeometry.BOARD_SIZE)
            assertTrue(bounds.rect.top >= 0f && bounds.rect.bottom <= BoardGeometry.BOARD_SIZE)
            assertEquals(i, BoardGeometry.hitTestTile(bounds.rect.center))
        }
    }

    @Test
    fun cornersSitAtExpectedBoardExtremes() {
        val start = BoardGeometry.tileCenter(0)
        val stasis = BoardGeometry.tileCenter(10)
        val freeDrift = BoardGeometry.tileCenter(20)
        val goToStasis = BoardGeometry.tileCenter(30)

        // Start is bottom-right, Stasis is bottom-left, Free Drift is top-left, GoToStasis is top-right
        assertTrue(start.x > BoardGeometry.BOARD_CENTER && start.y > BoardGeometry.BOARD_CENTER)
        assertTrue(stasis.x < BoardGeometry.BOARD_CENTER && stasis.y > BoardGeometry.BOARD_CENTER)
        assertTrue(freeDrift.x < BoardGeometry.BOARD_CENTER && freeDrift.y < BoardGeometry.BOARD_CENTER)
        assertTrue(goToStasis.x > BoardGeometry.BOARD_CENTER && goToStasis.y < BoardGeometry.BOARD_CENTER)
    }

    @Test
    fun cameraClampingKeepsTargetsAndZoomInBounds() {
        assertEquals(Offset(0f, BoardGeometry.BOARD_SIZE), BoardGeometry.clampCameraTarget(Offset(-500f, 9999f)))
        assertEquals(BoardGeometry.MIN_ZOOM, BoardGeometry.clampZoom(0.1f))
        assertEquals(BoardGeometry.MAX_ZOOM, BoardGeometry.clampZoom(10f))
    }
}
