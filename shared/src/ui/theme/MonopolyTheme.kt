package com.example.davidsmonopoly.ui.theme

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.davidsmonopoly.getPlatform

object NebulaColors {
    val DeepSpace = Color(0xFF070B16)
    val SpaceSurface = Color(0xFF10182C)
    val SpaceSurfaceHigh = Color(0xFF1A2540)
    val BoardDeck = Color(0xFF0D1528)
    val TileFill = Color(0xFF152039)
    val TileBorder = Color(0xFF2B3F6B)
    val CyanGlow = Color(0xFF38BDF8)
    val SafeEmerald = Color(0xFF34D399)
    val SafeEmeraldBg = Color(0xFF0F2E28)
    val GoldUpgrade = Color(0xFFFBBF24)
    val AnomalyViolet = Color(0xFFA78BFA)
    val SignalBlue = Color(0xFF60A5FA)
    val AlertRose = Color(0xFFFB7185)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

private val NebulaDarkColorScheme = darkColorScheme(
    primary = NebulaColors.CyanGlow,
    onPrimary = Color(0xFF031524),
    primaryContainer = Color(0xFF0E3A5C),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = NebulaColors.SafeEmerald,
    onSecondary = Color(0xFF032117),
    secondaryContainer = Color(0xFF103E32),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = NebulaColors.GoldUpgrade,
    onTertiary = Color(0xFF291800),
    background = NebulaColors.DeepSpace,
    onBackground = NebulaColors.TextPrimary,
    surface = NebulaColors.SpaceSurface,
    onSurface = NebulaColors.TextPrimary,
    surfaceVariant = NebulaColors.SpaceSurfaceHigh,
    onSurfaceVariant = NebulaColors.TextSecondary,
    outline = NebulaColors.TileBorder,
    error = NebulaColors.AlertRose,
    onError = Color(0xFF2B060D),
)

/**
 * Holds the unscaled platform [Density] so fixed-geometry canvases like the zoomable
 * Monopoly board can opt out of desktop small-font readability scaling.
 */
val LocalBaseDensity = staticCompositionLocalOf<Density?> { null }

/**
 * Non-linear small-font readability curve used on Desktop so compact mobile-sized
 * labels (9sp–13sp) read comfortably on monitors while keeping letter spacing (<= 5sp)
 * and large display text (>= 20sp) unchanged.
 */
internal fun scaleSmallDesktopSp(spValue: Float): Float = when {
    spValue <= 5f -> spValue
    spValue < 9f -> 5f + (spValue - 5f) * 2f
    spValue <= 12f -> 13f + (spValue - 9f) * (2f / 3f)
    spValue < 20f -> 15f + (spValue - 12f) * (5f / 8f)
    else -> spValue
}

internal fun unscaleSmallDesktopSp(scaledSpValue: Float): Float = when {
    scaledSpValue <= 5f -> scaledSpValue
    scaledSpValue < 13f -> 5f + (scaledSpValue - 5f) / 2f
    scaledSpValue <= 15f -> 9f + (scaledSpValue - 13f) * (3f / 2f)
    scaledSpValue < 20f -> 12f + (scaledSpValue - 15f) * (8f / 5f)
    else -> scaledSpValue
}

/**
 * Computes a modal dialog's target width in dp:
 * - On Desktop: half the current window width, bounded to a comfortable readable range.
 * - On Mobile / Web: 94% of the viewport width up to [maxMobileWidthDp].
 */
internal fun computeDialogTargetWidthDp(
    windowWidthDp: Float,
    isDesktop: Boolean,
    maxDesktopWidthDp: Float = 520f,
    minDesktopWidthDp: Float = 360f,
    maxMobileWidthDp: Float = 480f,
): Float {
    if (!isDesktop) {
        if (windowWidthDp <= 0f) return maxMobileWidthDp
        val mobileTarget = (windowWidthDp * 0.94f).coerceAtMost(maxMobileWidthDp)
        return mobileTarget.coerceAtLeast(minOf(280f, windowWidthDp * 0.94f))
    }
    if (windowWidthDp <= 0f) return maxDesktopWidthDp
    val halfWidth = windowWidthDp * 0.5f
    val ceiling = minOf(maxDesktopWidthDp, windowWidthDp * 0.92f)
    return halfWidth.coerceIn(minOf(minDesktopWidthDp, ceiling), ceiling)
}

@Composable
fun Modifier.responsiveDialogWidth(
    maxDesktopWidth: Dp = 520.dp,
    minDesktopWidth: Dp = 360.dp,
    maxMobileWidth: Dp = 480.dp,
    isDesktop: Boolean = getPlatform().isDesktop,
): Modifier {
    val density = LocalBaseDensity.current ?: LocalDensity.current
    val containerWidthPx = LocalWindowInfo.current.containerSize.width
    return if (containerWidthPx > 0) {
        val windowWidthDp = with(density) { containerWidthPx.toDp().value }
        val targetWidth = computeDialogTargetWidthDp(
            windowWidthDp = windowWidthDp,
            isDesktop = isDesktop,
            maxDesktopWidthDp = maxDesktopWidth.value,
            minDesktopWidthDp = minDesktopWidth.value,
            maxMobileWidthDp = maxMobileWidth.value,
        ).dp
        this.widthIn(max = targetWidth).fillMaxWidth()
    } else {
        val fallbackMax = if (isDesktop) maxDesktopWidth else maxMobileWidth
        this.widthIn(max = fallbackMax).fillMaxWidth(if (isDesktop) 0.5f else 0.94f)
    }
}

@Immutable
internal class DesktopReadabilityDensity(
    private val base: Density,
) : Density {
    override val density: Float get() = base.density
    override val fontScale: Float get() = base.fontScale

    override fun TextUnit.toDp(): Dp {
        if (type != TextUnitType.Sp) {
            return base.run { toDp() }
        }
        val scaledSp = scaleSmallDesktopSp(value).sp
        return base.run { scaledSp.toDp() }
    }

    override fun Dp.toSp(): TextUnit {
        val baseSp = base.run { toSp() }
        return unscaleSmallDesktopSp(baseSp.value).sp
    }

    override fun equals(other: Any?): Boolean =
        other is DesktopReadabilityDensity && other.base == base

    override fun hashCode(): Int = base.hashCode() * 31 + 17
}

@Composable
fun NebulaMonopolyTheme(
    isDesktop: Boolean = getPlatform().isDesktop,
    content: @Composable () -> Unit,
) {
    val baseDensity = LocalDensity.current
    val effectiveDensity = remember(baseDensity, isDesktop) {
        if (isDesktop) DesktopReadabilityDensity(baseDensity) else baseDensity
    }

    CompositionLocalProvider(
        LocalBaseDensity provides baseDensity,
        LocalDensity provides effectiveDensity,
    ) {
        MaterialTheme(
            colorScheme = NebulaDarkColorScheme,
            content = content,
        )
    }
}
