package com.example.davidsmonopoly

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.davidsmonopoly.ui.components.shouldUseMobileHudLayout
import com.example.davidsmonopoly.ui.theme.DesktopReadabilityDensity
import com.example.davidsmonopoly.ui.theme.computeDialogTargetWidthDp
import com.example.davidsmonopoly.ui.theme.scaleSmallDesktopSp
import com.example.davidsmonopoly.ui.theme.unscaleSmallDesktopSp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopReadabilityDensityTest {

    @Test
    fun boostsSmallDesktopFontsWhilePreservingLetterSpacingAndLargeHeaders() {
        val density = DesktopReadabilityDensity(Density(density = 1f, fontScale = 1f))

        with(density) {
            // Letter spacing stays untouched
            assertEquals(0.5f, 0.5.sp.toDp().value, 0.001f)
            assertEquals(1.5f, 1.5.sp.toDp().value, 0.001f)
            assertEquals(3f, 3.sp.toDp().value, 0.001f)

            // Small UI text (9sp..12sp) gets a clear readability lift
            assertEquals(13f, 9.sp.toDp().value, 0.001f)
            assertEquals(13.667f, 10.sp.toDp().value, 0.01f)
            assertEquals(14.333f, 11.sp.toDp().value, 0.01f)
            assertEquals(15f, 12.sp.toDp().value, 0.001f)

            // Medium text (13sp..19sp) tapers smoothly toward 20sp
            assertEquals(15.625f, 13.sp.toDp().value, 0.01f)
            assertEquals(16.25f, 14.sp.toDp().value, 0.01f)
            assertEquals(17.5f, 16.sp.toDp().value, 0.01f)

            // Large display headings and icons stay the exact same size
            assertEquals(20f, 20.sp.toDp().value, 0.001f)
            assertEquals(28f, 28.sp.toDp().value, 0.001f)
            assertEquals(52f, 52.sp.toDp().value, 0.001f)
        }
    }

    @Test
    fun scalingCurveIsStrictlyMonotonicAndRoundTripsWithToSp() {
        val density = DesktopReadabilityDensity(Density(density = 1.5f, fontScale = 1.25f))
        val samples = listOf(0.5f, 1f, 2f, 5f, 6f, 7f, 9f, 10f, 11f, 12f, 13f, 14f, 16f, 18f, 20f, 24f, 44f)

        var prev = -1f
        for (sp in samples) {
            val scaled = scaleSmallDesktopSp(sp)
            assertTrue(scaled > prev, "Curve must be strictly increasing at $sp (got $scaled after $prev)")
            prev = scaled

            val roundTripped = unscaleSmallDesktopSp(scaled)
            assertTrue(abs(roundTripped - sp) < 0.001f, "Expected $sp to round-trip, got $roundTripped")

            with(density) {
                val dp = sp.sp.toDp()
                val backSp = dp.toSp().value
                assertTrue(abs(backSp - sp) < 0.01f, "Expected density round-trip for $sp, got $backSp")
            }
        }
    }

    @Test
    fun desktopDialogsUseHalfWindowWidthWithinBoundsWhileMobileStaysFullWidth() {
        // Desktop 800dp window -> half width (400dp)
        assertEquals(400f, computeDialogTargetWidthDp(windowWidthDp = 800f, isDesktop = true), 0.01f)

        // Desktop 1000dp window -> half width (500dp)
        assertEquals(500f, computeDialogTargetWidthDp(windowWidthDp = 1000f, isDesktop = true), 0.01f)

        // Desktop 1600dp ultrawide -> capped at maxDesktopWidthDp (500dp)
        assertEquals(
            500f,
            computeDialogTargetWidthDp(windowWidthDp = 1600f, isDesktop = true, maxDesktopWidthDp = 500f),
            0.01f,
        )

        // Narrow desktop window -> respects minDesktopWidthDp (360dp) without overflowing
        assertEquals(360f, computeDialogTargetWidthDp(windowWidthDp = 500f, isDesktop = true), 0.01f)

        // Android phone (390dp) -> stays 94% width (366.6dp)
        assertEquals(366.6f, computeDialogTargetWidthDp(windowWidthDp = 390f, isDesktop = false), 0.1f)
    }

    @Test
    fun baseDpConversionIsUnchangedOnDesktop() {
        val density = DesktopReadabilityDensity(Density(density = 2f, fontScale = 1f))
        with(density) {
            assertEquals(24f, 12.dp.toPx(), 0.001f)
        }
    }

    @Test
    fun mobileHudLayoutMatchesForPhonePortraitAndLandscapeWhileDesktopShowsSidePanel() {
        // Phone portrait & landscape both use mobile layout
        assertTrue(shouldUseMobileHudLayout(maxWidthDp = 412f, maxHeightDp = 915f, isDesktopPlatform = false))
        assertTrue(shouldUseMobileHudLayout(maxWidthDp = 915f, maxHeightDp = 412f, isDesktopPlatform = false))

        // Large phone landscape (height < 600dp) still uses mobile layout
        assertTrue(shouldUseMobileHudLayout(maxWidthDp = 960f, maxHeightDp = 440f, isDesktopPlatform = false))

        // Desktop default (800x600) and wide desktop show the right-side ranking panel
        assertFalse(shouldUseMobileHudLayout(maxWidthDp = 800f, maxHeightDp = 600f, isDesktopPlatform = true))
        assertFalse(shouldUseMobileHudLayout(maxWidthDp = 1280f, maxHeightDp = 800f, isDesktopPlatform = true))

        // Very narrow desktop window collapses cleanly to mobile layout
        assertTrue(shouldUseMobileHudLayout(maxWidthDp = 640f, maxHeightDp = 700f, isDesktopPlatform = true))

        // Tablet / desktop web viewport shows the right-side ranking panel
        assertFalse(shouldUseMobileHudLayout(maxWidthDp = 1024f, maxHeightDp = 768f, isDesktopPlatform = false))
    }
}
