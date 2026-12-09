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
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.cos
import kotlin.math.sin

fun Modifier.leafPerch(): Modifier = this
object LeafPerches {
    fun report(key: Int, rect: Rect, seconds: Float) = Unit
    fun active(seconds: Float): List<Rect> = emptyList()
}

/** Larger, denser snowfall with softly falling snowballs (not footballs). */
@Composable
fun ChristmasSnowfall() {
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { frame = it } }
    Canvas(Modifier.fillMaxSize()) {
        if (frame == Long.MIN_VALUE) return@Canvas
        val time = frame / 1_000_000_000f
        for (i in 0 until 104) {
            val seed = i.toFloat()
            val baseX = (i * 83.17f + 23f) % size.width.coerceAtLeast(1f)
            val speed = 22f + (i % 8) * 7f
            val y = (time * speed + i * 67f) % (size.height + 64f) - 32f
            val x = baseX + sin(time * (0.48f + (i % 5) * 0.11f) + seed) * (12f + (i % 6) * 3f)
            if (i % 4 == 0) {
                drawSnowball(Offset(x, y), 11f + (i % 4) * 2.2f, 0.76f + (i % 3) * 0.08f)
            } else {
                val radius = 16f + (i % 4) * 2.8f
                drawSnowflake(Offset(x, y), radius, time * (0.18f + (i % 3) * 0.08f), 0.66f + (i % 5) * 0.065f)
            }
        }
    }
}

private fun DrawScope.drawSnowball(center: Offset, radius: Float, alpha: Float) {
    drawCircle(Color(0xFFDCEBFA).copy(alpha = alpha), radius, Offset(center.x + 1.2f, center.y + 1.8f))
    drawCircle(Color.White.copy(alpha = alpha), radius * 0.88f, center)
    drawCircle(Color(0xFFB9D8F2).copy(alpha = alpha * 0.58f), radius * 0.22f,
        Offset(center.x + radius * 0.28f, center.y + radius * 0.24f))
    drawCircle(Color.White.copy(alpha = alpha * 0.9f), radius * 0.17f,
        Offset(center.x - radius * 0.3f, center.y - radius * 0.32f))
}

private fun DrawScope.drawSnowflake(center: Offset, radius: Float, angle: Float, alpha: Float) {
    rotate(angle * 57.2958f, center) {
        val colour = Color(0xFFEAF5FF).copy(alpha = alpha.coerceIn(0.45f, 0.98f))
        for (arm in 0 until 6) {
            val a = arm * (Math.PI.toFloat() / 3f)
            val dx = cos(a) * radius
            val dy = sin(a) * radius
            drawLine(colour, center, Offset(center.x + dx, center.y + dy), strokeWidth = 3.5f)
            val branchLength = radius * 0.38f
            val branchX = center.x + dx * 0.62f
            val branchY = center.y + dy * 0.62f
            for (side in listOf(-1f, 1f)) {
                val branchAngle = a + side * 0.78f
                drawLine(colour, Offset(branchX, branchY),
                    Offset(branchX - cos(branchAngle) * branchLength, branchY - sin(branchAngle) * branchLength),
                    strokeWidth = 2.8f)
            }
        }
        drawCircle(Color.White.copy(alpha = alpha), radius = 3f, center = center)
    }
}
