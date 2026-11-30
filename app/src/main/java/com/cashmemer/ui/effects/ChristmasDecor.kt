package com.cashmemer.ui.effects

import android.graphics.Paint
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.sin

/** Christmas trees, lights and a looping Santa rope animation. */
@Composable
fun ChristmasDecor() {
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { frame = it } }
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

        // Santa descends, pauses, waves, then travels diagonally away. Rope follows him.
        val seconds = frame / 1_000_000_000f
        val phase = seconds % 120f
        if (phase in 2f..18f) {
            val progress = (phase - 2f) / 16f
            val descentEnd = 0.46f
            val pauseEnd = 0.76f
            val centreX = size.width * 0.5f
            val x: Float
            val y: Float
            if (progress < descentEnd) {
                val t = progress / descentEnd
                val eased = t * t * (3f - 2f * t)
                x = centreX
                y = -42f + (size.height * 0.60f + 42f) * eased
            } else if (progress < pauseEnd) {
                val t = (progress - descentEnd) / (pauseEnd - descentEnd)
                x = centreX + sin(t * Math.PI.toFloat() * 4f) * 2f
                y = size.height * 0.60f + sin(t * Math.PI.toFloat() * 6f) * 3f
            } else {
                val t = (progress - pauseEnd) / (1f - pauseEnd)
                val eased = t * t * (3f - 2f * t)
                x = centreX + size.width * 0.34f * eased
                y = size.height * 0.60f - size.height * 0.18f * sin(t * Math.PI.toFloat())
            }
            val alpha = if (progress > 0.96f) ((1f - progress) / 0.04f).coerceIn(0f, 1f) else 1f
            drawLine(Color(0xFFD0DCE8).copy(alpha = alpha), Offset(centreX, 0f), Offset(x, y - 25f), 2.2f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 76f
                this.alpha = (alpha * 255).toInt()
                textAlign = Paint.Align.CENTER
            }
            drawContext.canvas.nativeCanvas.drawText("🎅", x, y + 25f, paint)
            if (progress >= descentEnd && progress < pauseEnd) {
                paint.textSize = 28f
                drawContext.canvas.nativeCanvas.drawText("👋", x + 40f, y - 24f, paint)
            }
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