package com.cashmemer.ui.effects

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.sin

/** Christmas trees and a restrained string of lights on every screen. */
@Composable
fun ChristmasDecor() {
    Canvas(Modifier.fillMaxSize()) {
        val unit = minOf(size.width, size.height)
        val smallTreeSize = (unit * 0.16f).coerceIn(48f, 96f)
        val largeTreeSize = (size.height * 0.56f).coerceIn(260f, size.height * 0.70f)
        drawTree(Offset(largeTreeSize * 0.34f, size.height - largeTreeSize * 0.48f), largeTreeSize)
        drawTree(Offset(size.width - smallTreeSize * 0.72f, size.height - smallTreeSize * 0.62f), smallTreeSize)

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
            val bulb = when (i % 4) {
                0 -> Color(0xFFE34A4A)
                1 -> Color(0xFFFFD166)
                2 -> Color(0xFF6CCB91)
                else -> Color(0xFF75B8F0)
            }
            drawCircle(bulb.copy(alpha = 0.85f), 3.2f, Offset(x, y + 4f))
        }
    }
}

private fun DrawScope.drawTree(c: Offset, s: Float) {
    val green = Color(0xFF1F7045)
    val tiers = listOf(
        Triple(0.0f, 0.28f, 0.48f),
        Triple(0.18f, 0.48f, 0.72f),
        Triple(0.38f, 0.7f, 0.98f),
    )
    tiers.forEach { (top, halfWidth, bottom) ->
        val path = Path().apply {
            moveTo(c.x, c.y - s * 0.5f + s * top)
            lineTo(c.x - s * halfWidth, c.y - s * 0.5f + s * bottom)
            lineTo(c.x + s * halfWidth, c.y - s * 0.5f + s * bottom)
            close()
        }
        drawPath(path, green)
    }
    drawRect(Color(0xFF8B5A35), Offset(c.x - s * 0.07f, c.y + s * 0.42f), androidx.compose.ui.geometry.Size(s * 0.14f, s * 0.16f))
    val lights = listOf(Color(0xFFFFD166), Color(0xFFE34A4A), Color(0xFF75B8F0), Color(0xFF6CCB91))
    for (i in 0 until (s / 16f).toInt().coerceAtLeast(5)) {
        val y = c.y - s * 0.25f + i * s * 0.13f
        val x = c.x + if (i % 2 == 0) s * 0.13f else -s * 0.15f
        drawCircle(lights[i % lights.size], s * 0.035f, Offset(x, y))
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