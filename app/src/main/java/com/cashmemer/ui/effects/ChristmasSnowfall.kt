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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.sin

/** Kept as a no-op compatibility modifier for existing card surfaces. */
fun Modifier.leafPerch(): Modifier = this

/** Kept for source compatibility; snowfall does not land on or alter UI surfaces. */
object LeafPerches {
    fun report(key: Int, rect: Rect, seconds: Float) = Unit
    fun active(seconds: Float): List<Rect> = emptyList()
}

/** Light, non-interactive snowfall across every screen. */
@Composable
fun ChristmasSnowfall() {
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) withFrameNanos { frame = it }
    }
    Canvas(Modifier.fillMaxSize()) {
        if (frame == Long.MIN_VALUE) return@Canvas
        val time = frame / 1_000_000_000f
        for (i in 0 until 46) {
            val seed = i.toFloat()
            val baseX = (i * 83.17f + 23f) % size.width.coerceAtLeast(1f)
            val speed = 24f + (i % 7) * 8f
            val y = (time * speed + i * 67f) % (size.height + 48f) - 24f
            val x = baseX + sin(time * (0.55f + (i % 4) * 0.13f) + seed) * (10f + (i % 5) * 3f)
            val radius = 2f + (i % 4) * 0.8f
            val alpha = 0.42f + (i % 5) * 0.09f
            drawSnowflake(Offset(x, y), radius, time * (0.18f + (i % 3) * 0.08f), alpha)
        }
    }
}

private fun DrawScope.drawSnowflake(center: Offset, radius: Float, angle: Float, alpha: Float) {
    rotate(angle * 57.2958f, center) {
        val colour = Color(0xFFEAF5FF).copy(alpha = alpha.coerceIn(0.35f, 0.9f))
        for (arm in 0 until 6) {
            val a = arm * (Math.PI.toFloat() / 3f)
            val dx = cos(a) * radius
            val dy = sin(a) * radius
            drawLine(colour, center, Offset(center.x + dx, center.y + dy), strokeWidth = 1.25f)
            val branchLength = radius * 0.38f
            val branchX = center.x + dx * 0.62f
            val branchY = center.y + dy * 0.62f
            for (side in listOf(-1f, 1f)) {
                val branchAngle = a + side * 0.78f
                drawLine(
                    colour,
                    Offset(branchX, branchY),
                    Offset(branchX - cos(branchAngle) * branchLength, branchY - sin(branchAngle) * branchLength),
                    strokeWidth = 1.05f,
                )
            }
        }
    }
}