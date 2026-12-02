package com.cashmemer.ui.effects

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.sin

/** Bottom-left Christmas scene: one oversized cropped tree followed by smaller trees. */
@Composable
fun ChristmasDecor() {
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { frame = it } }
    Canvas(Modifier.fillMaxSize()) {
        if (frame == Long.MIN_VALUE) return@Canvas
        val time = frame / 1_000_000_000f
        val unit = minOf(size.width, size.height)
        val largeTreeSize = (size.height * 0.72f).coerceAtLeast(280f)
        val smallTreeSize = (unit * 0.17f).coerceIn(54f, 112f)

        // The hero tree is deliberately anchored on the bottom-left corner.
        // Its centre sits on the screen edges, leaving roughly half outside
        // the visible canvas horizontally and vertically.
        drawTree(
            Offset(0f, size.height + largeTreeSize * 0.015f),
            largeTreeSize,
            time,
            large = true
        )

        // Smaller trees continue the little forest along the bottom edge,
        // immediately to the right of the oversized cropped tree.
        drawTree(
            Offset(largeTreeSize * 0.67f, size.height - smallTreeSize * 0.40f),
            smallTreeSize,
            time,
            large = false
        )
        drawTree(
            Offset(largeTreeSize * 0.91f, size.height - smallTreeSize * 0.36f),
            smallTreeSize * 0.82f,
            time + 0.8f,
            large = false
        )

        // Keep the existing animated festive garland across the top.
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

private fun DrawScope.drawTree(c: Offset, s: Float, time: Float, large: Boolean) {
    val green = Color(0xFF1F7045)
    val shadowGreen = Color(0xFF185B38)
    val tiers = listOf(
        Triple(0.0f, 0.28f, 0.48f),
        Triple(0.18f, 0.48f, 0.72f),
        Triple(0.38f, 0.7f, 0.98f),
    )
    tiers.forEachIndexed { index, (top, halfWidth, bottom) ->
        val path = Path().apply {
            moveTo(c.x, c.y - s * 0.5f + s * top)
            lineTo(c.x - s * halfWidth, c.y - s * 0.5f + s * bottom)
            lineTo(c.x + s * halfWidth, c.y - s * 0.5f + s * bottom)
            close()
        }
        drawPath(path, if (index == 2) shadowGreen else green)
    }

    val trunkTop = c.y + s * 0.34f
    drawRect(
        Color(0xFF8B5A35),
        Offset(c.x - s * 0.07f, trunkTop),
        androidx.compose.ui.geometry.Size(s * 0.14f, s * 0.22f)
    )

    val count = if (large) 15 else 7
    for (i in 0 until count) {
        val progress = (i + 1f) / (count + 1f)
        val y = c.y - s * 0.30f + progress * s * 0.66f
        val halfWidthAtY = s * (0.12f + progress * 0.54f)
        val x = c.x + if (i % 2 == 0) halfWidthAtY * 0.48f else -halfWidthAtY * 0.48f
        val bulb = festiveLights[i % festiveLights.size]
        val pulse = 0.18f + 0.82f * ((sin(time * 3.1f + i * 1.7f) + 1f) / 2f)
        val radius = if (large) s * 0.012f else s * 0.035f
        drawCircle(bulb.copy(alpha = pulse * 0.24f), radius * 2.4f, Offset(x, y))
        drawCircle(bulb.copy(alpha = pulse), radius, Offset(x, y))
    }

    val star = Path().apply {
        moveTo(c.x, c.y - s * 0.57f)
        lineTo(c.x + s * 0.055f, c.y - s * 0.48f)
        lineTo(c.x + s * 0.15f, c.y - s * 0.47f)
        lineTo(c.x + s * 0.075f, c.y - s * 0.41f)
        lineTo(c.x + s * 0.1f, c.y - s * 0.32f)
        lineTo(c.x, c.y - s * 0.37f)
        lineTo(c.x - s * 0.1f, c.y - s * 0.32f)
        lineTo(c.x - s * 0.075f, c.y - s * 0.41f)
        lineTo(c.x - s * 0.15f, c.y - s * 0.47f)
        lineTo(c.x - s * 0.055f, c.y - s * 0.48f)
        close()
    }
    drawPath(star, Color(0xFFFFD166))
}
