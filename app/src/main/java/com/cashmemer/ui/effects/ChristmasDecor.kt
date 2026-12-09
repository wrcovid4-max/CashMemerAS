package com.cashmemer.ui.effects

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Height of the app's bottom tab bar plus a little air. The tree stops above it so no leaves overlap the tabs. */
private val BOTTOM_BAR_CLEARANCE = 88.dp

/**
 * Christmas scene: one tall tree hugging the bottom-left edge. Its centre line is on the screen edge, so only the right half
 * shows (about 26dp of foliage). The green part ends above the bottom tab bar; only the trunk continues down over the tab bar
 * to the very bottom of the screen. Plus the festive garland across the top.
 */
@Composable
fun ChristmasDecor() {
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { frame = it } }
    val density = LocalDensity.current
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)
    val clearancePx = with(density) { BOTTOM_BAR_CLEARANCE.toPx() }
    Canvas(Modifier.fillMaxSize()) {
        if (frame == Long.MIN_VALUE) return@Canvas
        val time = frame / 1_000_000_000f

        val bottom = size.height - navBottomPx - clearancePx
        val height = size.height * 0.62f
        drawSlimTree(centerX = 0f, topY = bottom - height, bottomY = bottom, trunkBottomY = size.height, halfWidth = 26.dp.toPx(), time = time)

        // Festive garland across the top.
        val garlandY = 14f
        val points = 12
        for (i in 0 until points) {
            val x = size.width * i / (points - 1)
            val y = garlandY + sin(i * 0.55f) * 5f + 5f
            if (i > 0) {
                val px = size.width * (i - 1) / (points - 1)
                val py = garlandY + sin((i - 1) * 0.55f) * 5f + 5f
                drawLine(Color(0xFF47734A).copy(alpha = 0.55f), Offset(px, py), Offset(x, y), 1.4f)
            }
            val bulb = festiveLights[i % festiveLights.size]
            val blink = 0.28f + 0.72f * ((sin(time * 2.7f + i * 1.35f) + 1f) / 2f)
            drawCircle(bulb.copy(alpha = blink * 0.22f), 7f, Offset(x, y + 4f))
            drawCircle(bulb.copy(alpha = blink), 3.8f, Offset(x, y + 4f))
        }
    }
}

private val festiveLights = listOf(
    Color(0xFFFFD166),
    Color(0xFFE34A4A),
    Color(0xFF75B8F0),
    Color(0xFF6CCB91),
    Color(0xFFFFF1A8)
)

private val bauble = listOf(Color(0xFFD64545), Color(0xFFE9B949), Color(0xFF4F8FD8), Color(0xFFC9D4E0))

/** A layered fir with a glowing star, a blinking light garland and baubles. Drawn full-width; the screen edge crops it. */
private fun DrawScope.drawSlimTree(centerX: Float, topY: Float, bottomY: Float, trunkBottomY: Float, halfWidth: Float, time: Float) {
    val total = bottomY - topY
    val foliageTop = topY + total * 0.05f          // room above for the star
    val foliageBottom = bottomY                    // the green part stops here; only the trunk goes lower
    val foliageH = foliageBottom - foliageTop
    val tiers = 9

    val dark = Color(0xFF0A4631)
    val mid = Color(0xFF13704A)
    val light = Color(0xFF45AD72)

    // Trunk.
    val trunkW = halfWidth * 0.30f
    drawRoundRect(
        Brush.horizontalGradient(listOf(Color(0xFF8A5A33), Color(0xFF5B3920)), startX = centerX, endX = centerX + trunkW),
        topLeft = Offset(centerX - trunkW, foliageBottom - 6f),
        size = Size(trunkW * 2f, trunkBottomY - foliageBottom + 6f),
        cornerRadius = CornerRadius(trunkW * 0.25f)
    )

    // Foliage tiers, lowest first so each upper tier overlaps the one below.
    for (k in tiers - 1 downTo 0) {
        val y0 = foliageTop + foliageH * (k.toFloat() / tiers) * 0.93f
        val y1 = (foliageTop + foliageH * ((k + 1.9f) / (tiers + 0.9f))).coerceAtMost(foliageBottom)
        val hw = halfWidth * (0.30f + 0.70f * (k + 1f) / tiers)
        val h = y1 - y0
        val tier = Path().apply {
            moveTo(centerX, y0)
            quadraticBezierTo(centerX + hw * 0.35f, y0 + h * 0.45f, centerX + hw, y1)
            quadraticBezierTo(centerX + hw * 0.5f, y1 - h * 0.14f, centerX, y1 - h * 0.06f)
            quadraticBezierTo(centerX - hw * 0.5f, y1 - h * 0.14f, centerX - hw, y1)
            quadraticBezierTo(centerX - hw * 0.35f, y0 + h * 0.45f, centerX, y0)
            close()
        }
        drawPath(tier, Brush.linearGradient(listOf(light, mid, dark), start = Offset(centerX, y0), end = Offset(centerX + hw, y1)))
        // Snow resting on the branch tips.
        val snow = Path().apply {
            moveTo(centerX + hw * 0.18f, y0 + h * 0.2f)
            quadraticBezierTo(centerX + hw * 0.4f, y0 + h * 0.42f, centerX + hw * 0.9f, y1 - h * 0.1f)
        }
        drawPath(snow, Color.White.copy(alpha = 0.55f), style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
    }

    // Light garland winding down the tree, bulbs blinking out of step.
    val bulbs = 26
    var prev: Offset? = null
    for (j in 0..bulbs) {
        val t = j.toFloat() / bulbs
        val y = foliageTop + foliageH * (0.05f + 0.9f * t)
        val widthHere = halfWidth * (0.30f + 0.70f * (0.05f + 0.9f * t)) * 0.9f
        val x = centerX + widthHere * sin(t * 2f * PI.toFloat() * 3.5f)
        val p = Offset(x, y)
        prev?.let { drawLine(Color(0xFFF5E6B3).copy(alpha = 0.55f), it, p, 1.dp.toPx()) }
        prev = p
        val c = festiveLights[j % festiveLights.size]
        val blink = 0.3f + 0.7f * ((sin(time * 2.4f + j * 1.1f) + 1f) / 2f)
        drawCircle(c.copy(alpha = blink * 0.25f), 6.dp.toPx(), p)
        drawCircle(c.copy(alpha = blink), 2.4.dp.toPx(), p)
    }

    // Baubles hanging at the tier corners.
    for (k in 1 until tiers step 2) {
        val y1 = (foliageTop + foliageH * ((k + 1.9f) / (tiers + 0.9f))).coerceAtMost(foliageBottom)
        val hw = halfWidth * (0.30f + 0.70f * (k + 1f) / tiers)
        val p = Offset(centerX + hw * 0.72f, y1 - 5.dp.toPx())
        val color = bauble[(k / 2) % bauble.size]
        drawCircle(color, 3.4.dp.toPx(), p)
        drawCircle(Color.White.copy(alpha = 0.7f), 1.1.dp.toPx(), Offset(p.x - 1.1.dp.toPx(), p.y - 1.2.dp.toPx()))
    }

    // Star on top: a rounded five-point star with a soft pulsing glow.
    val starCenter = Offset(centerX, topY + total * 0.022f)
    val outer = 10.dp.toPx()
    val inner = outer * 0.44f
    val glow = 0.20f + 0.10f * sin(time * 2f)
    drawCircle(Color(0xFFFFE08A).copy(alpha = glow), outer * 2.1f, starCenter)
    val star = Path().apply {
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outer else inner
            val a = -PI.toFloat() / 2f + i * PI.toFloat() / 5f
            val x = starCenter.x + cos(a) * r
            val y = starCenter.y + sin(a) * r
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    drawPath(star, Brush.radialGradient(listOf(Color(0xFFFFF4B8), Color(0xFFFFC93C)), center = starCenter, radius = outer))
    drawPath(star, Color(0xFFE8A81C), style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round))
}
