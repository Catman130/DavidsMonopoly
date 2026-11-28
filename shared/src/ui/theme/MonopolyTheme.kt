package com.example.davidsmonopoly.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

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

@Composable
fun NebulaMonopolyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NebulaDarkColorScheme,
        content = content,
    )
}
