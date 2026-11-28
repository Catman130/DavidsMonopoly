package com.example.davidsmonopoly.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.davidsmonopoly.model.PropertyIconType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom Canvas-drawn sci-fi icon artwork rendered in the center of each property square
 * (and in purchase / inspector dialogs).
 */
@Composable
fun PropertyIconArtwork(
    iconType: PropertyIconType,
    accentColor: Color = iconType.defaultTint,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.44f

        // Subtle circular holo-pad behind every property icon for legibility
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accentColor.copy(alpha = 0.24f), Color.Transparent),
                center = Offset(cx, cy),
                radius = r * 1.15f,
            ),
            radius = r * 1.12f,
            center = Offset(cx, cy),
        )

        val strokeW = (r * 0.13f).coerceAtLeast(1.4f)
        val light = Color.White.copy(alpha = 0.9f)

        when (iconType) {
            PropertyIconType.SALVAGE_BELT -> drawSalvageBelt(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.MOON_OUTPOST -> drawMoonOutpost(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.REFINERY -> drawRefinery(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.ION_FOUNDRY -> drawIonFoundry(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.SOLAR_ARRAY -> drawSolarArray(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.CRATER_DOME -> drawCraterDome(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.HELIOS_SPIRE -> drawHeliosSpire(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.CRYO_LAB -> drawCryoLab(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.PLASMA_CONDUIT -> drawPlasmaConduit(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.BIODOME -> drawBioDome(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.PHOTON_MARKET -> drawPhotonMarket(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.COMET_RIDGE -> drawCometRidge(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.GRAVITY_WELL -> drawGravityWell(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.ORBITAL_RING -> drawOrbitalRing(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.SHIPYARD -> drawShipyard(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.PULSAR -> drawPulsar(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.CITADEL -> drawCitadel(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.QUANTUM_VAULT -> drawQuantumVault(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.CHRONO_NEXUS -> drawChronoNexus(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.ASTRAL_PAVILION -> drawAstralPavilion(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.SINGULARITY -> drawSingularity(cx, cy, r, accentColor, light, strokeW)
            PropertyIconType.CELESTIAL_PRIME -> drawCelestialPrime(cx, cy, r, accentColor, light, strokeW)
        }
    }
}

private fun DrawScope.drawSalvageBelt(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    val rock1 = Path().apply {
        moveTo(cx - r * 0.72f, cy - r * 0.12f)
        lineTo(cx - r * 0.35f, cy - r * 0.56f)
        lineTo(cx + r * 0.12f, cy - r * 0.42f)
        lineTo(cx + r * 0.18f, cy + r * 0.15f)
        lineTo(cx - r * 0.35f, cy + r * 0.38f)
        close()
    }
    drawPath(rock1, c.copy(alpha = 0.85f))
    drawPath(rock1, light, style = Stroke(sw * 0.85f))

    val rock2 = Path().apply {
        moveTo(cx + r * 0.15f, cy + r * 0.25f)
        lineTo(cx + r * 0.55f, cy - r * 0.08f)
        lineTo(cx + r * 0.78f, cy + r * 0.28f)
        lineTo(cx + r * 0.48f, cy + r * 0.65f)
        close()
    }
    drawPath(rock2, c.copy(alpha = 0.65f))
    drawPath(rock2, light, style = Stroke(sw * 0.8f))
    drawCircle(light, r * 0.12f, Offset(cx - r * 0.22f, cy - r * 0.12f))
}

private fun DrawScope.drawMoonOutpost(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Lunar crescent horizon + comms dish
    drawArc(
        color = c.copy(alpha = 0.35f),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(cx - r * 0.85f, cy + r * 0.1f),
        size = Size(r * 1.7f, r * 1.1f),
    )
    drawLine(light, Offset(cx - r * 0.75f, cy + r * 0.62f), Offset(cx + r * 0.75f, cy + r * 0.62f), sw)
    // Outpost dome + antenna
    drawArc(
        color = c,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(cx - r * 0.48f, cy - r * 0.08f),
        size = Size(r * 0.96f, r * 1.38f),
    )
    drawLine(light, Offset(cx, cy - r * 0.08f), Offset(cx, cy - r * 0.72f), sw)
    drawCircle(light, r * 0.14f, Offset(cx, cy - r * 0.72f))
    drawArc(
        color = c,
        startAngle = 215f,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(cx - r * 0.42f, cy - r * 0.95f),
        size = Size(r * 0.84f, r * 0.62f),
        style = Stroke(sw * 0.85f),
    )
}

private fun DrawScope.drawRefinery(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Twin industrial stacks + reactor tank
    drawRoundRect(
        color = c.copy(alpha = 0.9f),
        topLeft = Offset(cx - r * 0.65f, cy - r * 0.15f),
        size = Size(r * 0.42f, r * 0.8f),
        cornerRadius = CornerRadius(r * 0.08f),
    )
    drawRoundRect(
        color = c.copy(alpha = 0.75f),
        topLeft = Offset(cx - r * 0.12f, cy - r * 0.52f),
        size = Size(r * 0.34f, r * 1.17f),
        cornerRadius = CornerRadius(r * 0.08f),
    )
    drawRoundRect(
        color = c.copy(alpha = 0.85f),
        topLeft = Offset(cx + r * 0.32f, cy - r * 0.32f),
        size = Size(r * 0.34f, r * 0.97f),
        cornerRadius = CornerRadius(r * 0.08f),
    )
    drawLine(light, Offset(cx - r * 0.75f, cy + r * 0.65f), Offset(cx + r * 0.75f, cy + r * 0.65f), sw)
    drawCircle(light, r * 0.11f, Offset(cx + r * 0.05f, cy - r * 0.72f))
    drawCircle(light.copy(alpha = 0.7f), r * 0.08f, Offset(cx + r * 0.25f, cy - r * 0.84f))
}

private fun DrawScope.drawIonFoundry(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Crucible ring + lightning bolt spark
    drawCircle(c.copy(alpha = 0.28f), r * 0.72f, Offset(cx, cy))
    drawCircle(c, r * 0.72f, Offset(cx, cy), style = Stroke(sw))
    val bolt = Path().apply {
        moveTo(cx + r * 0.12f, cy - r * 0.56f)
        lineTo(cx - r * 0.26f, cy + r * 0.04f)
        lineTo(cx + r * 0.04f, cy + r * 0.04f)
        lineTo(cx - r * 0.14f, cy + r * 0.58f)
        lineTo(cx + r * 0.32f, cy - r * 0.08f)
        lineTo(cx + r * 0.02f, cy - r * 0.08f)
        close()
    }
    drawPath(bolt, light)
}

private fun DrawScope.drawSolarArray(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Wing solar panels + bright central collector
    drawRoundRect(
        color = c.copy(alpha = 0.85f),
        topLeft = Offset(cx - r * 0.88f, cy - r * 0.34f),
        size = Size(r * 0.58f, r * 0.68f),
        cornerRadius = CornerRadius(r * 0.06f),
    )
    drawRoundRect(
        color = c.copy(alpha = 0.85f),
        topLeft = Offset(cx + r * 0.30f, cy - r * 0.34f),
        size = Size(r * 0.58f, r * 0.68f),
        cornerRadius = CornerRadius(r * 0.06f),
    )
    drawLine(light, Offset(cx - r * 0.88f, cy), Offset(cx - r * 0.30f, cy), sw * 0.7f)
    drawLine(light, Offset(cx + r * 0.30f, cy), Offset(cx + r * 0.88f, cy), sw * 0.7f)
    drawCircle(light, r * 0.24f, Offset(cx, cy))
    drawCircle(c, r * 0.14f, Offset(cx, cy))
}

private fun DrawScope.drawCraterDome(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Geodesic dome with structural ribs
    drawArc(
        color = c.copy(alpha = 0.75f),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(cx - r * 0.78f, cy - r * 0.45f),
        size = Size(r * 1.56f, r * 1.56f),
    )
    drawArc(
        color = light,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - r * 0.78f, cy - r * 0.45f),
        size = Size(r * 1.56f, r * 1.56f),
        style = Stroke(sw),
    )
    drawArc(
        color = light.copy(alpha = 0.65f),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - r * 0.36f, cy - r * 0.45f),
        size = Size(r * 0.72f, r * 1.56f),
        style = Stroke(sw * 0.75f),
    )
    drawLine(light, Offset(cx - r * 0.82f, cy + r * 0.33f), Offset(cx + r * 0.82f, cy + r * 0.33f), sw)
}

private fun DrawScope.drawHeliosSpire(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Tall sun-crowned spire
    val spire = Path().apply {
        moveTo(cx, cy - r * 0.86f)
        lineTo(cx + r * 0.36f, cy + r * 0.72f)
        lineTo(cx - r * 0.36f, cy + r * 0.72f)
        close()
    }
    drawPath(spire, c)
    drawPath(spire, light, style = Stroke(sw * 0.8f))
    drawCircle(light, r * 0.2f, Offset(cx, cy - r * 0.38f))
    drawLine(light, Offset(cx - r * 0.56f, cy + r * 0.72f), Offset(cx + r * 0.56f, cy + r * 0.72f), sw)
}

private fun DrawScope.drawCryoLab(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // 6-point crystalline snowflake
    for (i in 0 until 6) {
        val angle = i * PI / 3.0
        val ex = cx + (r * 0.78f * cos(angle)).toFloat()
        val ey = cy + (r * 0.78f * sin(angle)).toFloat()
        drawLine(c, Offset(cx, cy), Offset(ex, ey), sw, cap = StrokeCap.Round)
        drawCircle(light, r * 0.1f, Offset(ex, ey))
    }
    drawCircle(light, r * 0.22f, Offset(cx, cy))
    drawCircle(c, r * 0.12f, Offset(cx, cy))
}

private fun DrawScope.drawPlasmaConduit(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Glowing energy coil with twin nodes
    drawLine(c, Offset(cx - r * 0.75f, cy), Offset(cx + r * 0.75f, cy), sw * 1.4f, cap = StrokeCap.Round)
    val wave = Path().apply {
        moveTo(cx - r * 0.65f, cy)
        lineTo(cx - r * 0.35f, cy - r * 0.45f)
        lineTo(cx, cy + r * 0.45f)
        lineTo(cx + r * 0.35f, cy - r * 0.45f)
        lineTo(cx + r * 0.65f, cy)
    }
    drawPath(wave, light, style = Stroke(sw, cap = StrokeCap.Round))
    drawCircle(c, r * 0.2f, Offset(cx - r * 0.72f, cy))
    drawCircle(c, r * 0.2f, Offset(cx + r * 0.72f, cy))
}

private fun DrawScope.drawBioDome(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Glass sphere with stylized glowing alien leaf/tree
    drawCircle(c.copy(alpha = 0.22f), r * 0.78f, Offset(cx, cy))
    drawCircle(light.copy(alpha = 0.85f), r * 0.78f, Offset(cx, cy), style = Stroke(sw * 0.9f))
    val leaf = Path().apply {
        moveTo(cx, cy - r * 0.52f)
        quadraticTo(cx + r * 0.46f, cy - r * 0.08f, cx, cy + r * 0.32f)
        quadraticTo(cx - r * 0.46f, cy - r * 0.08f, cx, cy - r * 0.52f)
        close()
    }
    drawPath(leaf, c)
    drawLine(light, Offset(cx, cy - r * 0.32f), Offset(cx, cy + r * 0.55f), sw * 0.85f, cap = StrokeCap.Round)
}

private fun DrawScope.drawPhotonMarket(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Trade diamond emblem with orbiting credit rings
    val diamond = Path().apply {
        moveTo(cx, cy - r * 0.68f)
        lineTo(cx + r * 0.56f, cy)
        lineTo(cx, cy + r * 0.68f)
        lineTo(cx - r * 0.56f, cy)
        close()
    }
    drawPath(diamond, c.copy(alpha = 0.85f))
    drawPath(diamond, light, style = Stroke(sw * 0.9f))
    drawLine(light, Offset(cx - r * 0.36f, cy - r * 0.14f), Offset(cx + r * 0.36f, cy - r * 0.14f), sw * 0.8f)
    drawLine(light, Offset(cx - r * 0.36f, cy + r * 0.14f), Offset(cx + r * 0.36f, cy + r * 0.14f), sw * 0.8f)
}

private fun DrawScope.drawCometRidge(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Streaking comet tail + glowing head
    val tail = Path().apply {
        moveTo(cx - r * 0.78f, cy + r * 0.65f)
        lineTo(cx + r * 0.25f, cy - r * 0.48f)
        lineTo(cx + r * 0.52f, cy - r * 0.18f)
        close()
    }
    drawPath(tail, c.copy(alpha = 0.65f))
    drawCircle(c, r * 0.32f, Offset(cx + r * 0.36f, cy - r * 0.32f))
    drawCircle(light, r * 0.16f, Offset(cx + r * 0.36f, cy - r * 0.32f))
    drawLine(light, Offset(cx - r * 0.72f, cy + r * 0.58f), Offset(cx + r * 0.2f, cy - r * 0.22f), sw * 0.8f)
}

private fun DrawScope.drawGravityWell(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Concentric warped gravity rings + dense core
    drawCircle(c.copy(alpha = 0.45f), r * 0.8f, Offset(cx, cy), style = Stroke(sw * 0.85f))
    drawCircle(c.copy(alpha = 0.78f), r * 0.52f, Offset(cx, cy), style = Stroke(sw))
    drawCircle(light, r * 0.22f, Offset(cx, cy))
}

private fun DrawScope.drawOrbitalRing(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Planet with tilted orbital station ring
    drawCircle(c.copy(alpha = 0.85f), r * 0.46f, Offset(cx, cy))
    drawOval(
        color = light,
        topLeft = Offset(cx - r * 0.88f, cy - r * 0.28f),
        size = Size(r * 1.76f, r * 0.56f),
        style = Stroke(sw),
    )
    drawCircle(light, r * 0.12f, Offset(cx + r * 0.78f, cy))
}

private fun DrawScope.drawShipyard(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Drydock gantry framing a sleek hull
    drawLine(c, Offset(cx - r * 0.72f, cy - r * 0.65f), Offset(cx - r * 0.72f, cy + r * 0.65f), sw)
    drawLine(c, Offset(cx + r * 0.72f, cy - r * 0.65f), Offset(cx + r * 0.72f, cy + r * 0.65f), sw)
    drawLine(c, Offset(cx - r * 0.72f, cy - r * 0.65f), Offset(cx + r * 0.72f, cy - r * 0.65f), sw)
    val hull = Path().apply {
        moveTo(cx, cy - r * 0.44f)
        lineTo(cx + r * 0.36f, cy + r * 0.48f)
        lineTo(cx, cy + r * 0.26f)
        lineTo(cx - r * 0.36f, cy + r * 0.48f)
        close()
    }
    drawPath(hull, light)
}

private fun DrawScope.drawPulsar(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // 4-point star flare with twin polar jets
    val star = Path().apply {
        moveTo(cx, cy - r * 0.84f)
        lineTo(cx + r * 0.22f, cy - r * 0.22f)
        lineTo(cx + r * 0.84f, cy)
        lineTo(cx + r * 0.22f, cy + r * 0.22f)
        lineTo(cx, cy + r * 0.84f)
        lineTo(cx - r * 0.22f, cy + r * 0.22f)
        lineTo(cx - r * 0.84f, cy)
        lineTo(cx - r * 0.22f, cy - r * 0.22f)
        close()
    }
    drawPath(star, c)
    drawCircle(light, r * 0.22f, Offset(cx, cy))
    drawCircle(c, r * 0.56f, Offset(cx, cy), style = Stroke(sw * 0.7f))
}

private fun DrawScope.drawCitadel(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Armored hexagonal bastion with battlements
    val hex = Path().apply {
        for (i in 0 until 6) {
            val angle = (i * 60.0 - 90.0) * PI / 180.0
            val px = cx + (r * 0.78f * cos(angle)).toFloat()
            val py = cy + (r * 0.78f * sin(angle)).toFloat()
            if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }
    drawPath(hex, c.copy(alpha = 0.85f))
    drawPath(hex, light, style = Stroke(sw))
    drawCircle(light, r * 0.24f, Offset(cx, cy))
}

private fun DrawScope.drawQuantumVault(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Reinforced vault door with locking wheel
    drawRoundRect(
        color = c.copy(alpha = 0.85f),
        topLeft = Offset(cx - r * 0.68f, cy - r * 0.68f),
        size = Size(r * 1.36f, r * 1.36f),
        cornerRadius = CornerRadius(r * 0.22f),
    )
    drawRoundRect(
        color = light,
        topLeft = Offset(cx - r * 0.68f, cy - r * 0.68f),
        size = Size(r * 1.36f, r * 1.36f),
        cornerRadius = CornerRadius(r * 0.22f),
        style = Stroke(sw),
    )
    drawCircle(light, r * 0.34f, Offset(cx, cy), style = Stroke(sw))
    drawLine(light, Offset(cx - r * 0.34f, cy), Offset(cx + r * 0.34f, cy), sw * 0.8f)
    drawLine(light, Offset(cx, cy - r * 0.34f), Offset(cx, cy + r * 0.34f), sw * 0.8f)
}

private fun DrawScope.drawChronoNexus(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Sci-fi hourglass / chrono dial
    drawCircle(c.copy(alpha = 0.25f), r * 0.78f, Offset(cx, cy))
    drawCircle(c, r * 0.78f, Offset(cx, cy), style = Stroke(sw))
    drawLine(light, Offset(cx, cy), Offset(cx, cy - r * 0.5f), sw, cap = StrokeCap.Round)
    drawLine(light, Offset(cx, cy), Offset(cx + r * 0.38f, cy + r * 0.24f), sw, cap = StrokeCap.Round)
    drawCircle(light, r * 0.14f, Offset(cx, cy))
}

private fun DrawScope.drawAstralPavilion(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Floating twin star-arches
    drawArc(
        color = c,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - r * 0.74f, cy - r * 0.55f),
        size = Size(r * 1.48f, r * 1.48f),
        style = Stroke(sw * 1.3f, cap = StrokeCap.Round),
    )
    drawArc(
        color = light,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - r * 0.44f, cy - r * 0.25f),
        size = Size(r * 0.88f, r * 0.88f),
        style = Stroke(sw, cap = StrokeCap.Round),
    )
    drawLine(light, Offset(cx - r * 0.78f, cy + r * 0.56f), Offset(cx + r * 0.78f, cy + r * 0.56f), sw)
    drawCircle(light, r * 0.16f, Offset(cx, cy + r * 0.12f))
}

private fun DrawScope.drawSingularity(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Event horizon black hole + glowing accretion ring
    drawOval(
        color = c,
        topLeft = Offset(cx - r * 0.88f, cy - r * 0.32f),
        size = Size(r * 1.76f, r * 0.64f),
        style = Stroke(sw * 1.25f),
    )
    drawCircle(Color(0xFF040710), r * 0.42f, Offset(cx, cy))
    drawCircle(light, r * 0.42f, Offset(cx, cy), style = Stroke(sw * 0.9f))
}

private fun DrawScope.drawCelestialPrime(cx: Float, cy: Float, r: Float, c: Color, light: Color, sw: Float) {
    // Sovereign star-crown emblem for the premier sector
    val crown = Path().apply {
        moveTo(cx - r * 0.68f, cy + r * 0.46f)
        lineTo(cx - r * 0.76f, cy - r * 0.26f)
        lineTo(cx - r * 0.28f, cy + r * 0.04f)
        lineTo(cx, cy - r * 0.66f)
        lineTo(cx + r * 0.28f, cy + r * 0.04f)
        lineTo(cx + r * 0.76f, cy - r * 0.26f)
        lineTo(cx + r * 0.68f, cy + r * 0.46f)
        close()
    }
    drawPath(crown, c)
    drawPath(crown, light, style = Stroke(sw * 0.9f))
    drawCircle(light, r * 0.14f, Offset(cx, cy - r * 0.66f))
    drawLine(light, Offset(cx - r * 0.62f, cy + r * 0.64f), Offset(cx + r * 0.62f, cy + r * 0.64f), sw)
}
