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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.sin

/** Tablet-only Santa easter egg: he slides down a rope, pauses, waves and exits. */
@Composable
fun SantaRopeDrop() {
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) withFrameNanos { frame = it }
    }
    Canvas(Modifier.fillMaxSize()) {
        if (frame == Long.MIN_VALUE) return@Canvas
        val seconds = frame / 1_000_000_000.0
        val cycle = seconds % 120.0
        if (cycle !in 2.0..15.0) return@Canvas
        val w = size.width
        val h = size.height
        val centreX = w * 0.5f
        val progress = ((cycle - 2.0) / 13.0).toFloat()
        val y = when {
            progress < 0.62f -> -30f + (h * 0.62f + 30f) * (progress / 0.62f)
            else -> h * 0.62f + sin((progress - 0.62f) * 12f) * 7f
        }
        val x = if (progress < 0.78f) centreX else centreX + w * 0.25f * ((progress - 0.78f) / 0.22f)
        val alpha = if (progress > 0.94f) ((1f - progress) / 0.06f).coerceIn(0f, 1f) else 1f
        drawLine(Color(0xFFB9C8D8).copy(alpha = 0.85f), Offset(centreX, 0f), Offset(centreX, y - 20f), 2f)
        drawSantaOnRope(Offset(x, y), minOf(w, h) * 0.12f, alpha)
    }
}

private fun DrawScope.drawSantaOnRope(c: Offset, s: Float, alpha: Float) {
    val red = Color(0xFFC62828).copy(alpha = alpha)
    val white = Color.White.copy(alpha = alpha)
    drawOval(red, Offset(c.x - s * 0.28f, c.y - s * 0.08f), Size(s * 0.56f, s * 0.66f))
    drawCircle(Color(0xFFFFD8B7).copy(alpha = alpha), s * 0.22f, Offset(c.x, c.y - s * 0.2f))
    drawCircle(white, s * 0.18f, Offset(c.x, c.y - s * 0.05f))
    val hat = Path().apply {
        moveTo(c.x - s * 0.23f, c.y - s * 0.34f)
        lineTo(c.x + s * 0.22f, c.y - s * 0.34f)
        lineTo(c.x + s * 0.08f, c.y - s * 0.72f)
        close()
    }
    drawPath(hat, red)
    drawCircle(white, s * 0.075f, Offset(c.x + s * 0.08f, c.y - s * 0.72f))
    drawLine(white, Offset(c.x + s * 0.24f, c.y + s * 0.02f), Offset(c.x + s * 0.43f, c.y - s * 0.15f), s * 0.07f)
    drawLine(white, Offset(c.x - s * 0.2f, c.y + s * 0.48f), Offset(c.x + s * 0.2f, c.y + s * 0.48f), s * 0.07f)
}