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
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.sin

/** Santa's sleigh, led by a larger team of reindeer, glides across the app. */
@Composable
fun SantaReindeerFlyby() {
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) withFrameNanos { frame = it }
    }
    Canvas(Modifier.fillMaxSize()) {
        if (frame == Long.MIN_VALUE) return@Canvas
        val time = frame / 1_000_000_000f
        val cycle = 24f
        val phase = time % cycle
        if (phase > 10f) return@Canvas
        val progress = phase / 10f
        val unit = minOf(size.width, size.height)
        val scale = unit * 0.105f
        val x = -scale * 5.2f + (size.width + scale * 10.4f) * progress
        val y = size.height * 0.19f + sin(progress * Math.PI.toFloat() * 2f) * size.height * 0.045f
        val centre = Offset(x, y)

        // Four reindeer in two pairs, with a little spacing so each silhouette reads clearly.
        for (i in 0 until 4) {
            val pairOffset = i * 1.08f
            drawReindeer(
                Offset(x - scale * (2.45f + pairOffset), y + scale * (i % 2) * 0.08f),
                scale * 0.88f,
                time + i * 0.42f
            )
        }
        drawSleigh(centre, scale)
        drawSanta(Offset(x + scale * 0.85f, y - scale * 0.08f), scale, time)

        for (i in 0 until 9) {
            val trailX = x - scale * (5.0f + i * 0.42f)
            val trailY = y + sin(time * 2f + i) * scale * 0.55f
            drawCircle(
                Color(0xFFFFE9A8).copy(alpha = 0.72f - i * 0.055f),
                scale * 0.035f,
                Offset(trailX, trailY)
            )
        }
    }
}

private fun DrawScope.drawReindeer(c: Offset, s: Float, time: Float) {
    val brown = Color(0xFF8B542F)
    drawOval(brown, Offset(c.x - s * 0.5f, c.y - s * 0.18f), Size(s * 0.92f, s * 0.42f))
    drawCircle(brown, s * 0.19f, Offset(c.x + s * 0.42f, c.y - s * 0.23f))
    drawCircle(Color(0xFF24170F), s * 0.027f, Offset(c.x + s * 0.52f, c.y - s * 0.27f))
    drawCircle(Color(0xFFC83D35), s * 0.07f, Offset(c.x + s * 0.58f, c.y - s * 0.12f))
    val legSwing = sin(time * 9f) * s * 0.06f
    for (leg in 0..3) {
        val lx = c.x - s * 0.32f + leg * s * 0.22f
        drawLine(brown, Offset(lx, c.y + s * 0.12f), Offset(lx + legSwing, c.y + s * 0.43f), s * 0.055f)
    }
    val antlers = Path().apply {
        moveTo(c.x + s * 0.35f, c.y - s * 0.38f)
        lineTo(c.x + s * 0.25f, c.y - s * 0.62f)
        lineTo(c.x + s * 0.08f, c.y - s * 0.69f)
        moveTo(c.x + s * 0.25f, c.y - s * 0.62f)
        lineTo(c.x + s * 0.32f, c.y - s * 0.76f)
        moveTo(c.x + s * 0.35f, c.y - s * 0.38f)
        lineTo(c.x + s * 0.49f, c.y - s * 0.57f)
        lineTo(c.x + s * 0.62f, c.y - s * 0.59f)
    }
    drawPath(antlers, Color(0xFFD7B58A), style = Stroke(width = s * 0.055f))
}

private fun DrawScope.drawSleigh(c: Offset, s: Float) {
    val body = Path().apply {
        moveTo(c.x - s * 0.15f, c.y + s * 0.02f)
        quadraticTo(c.x + s * 0.48f, c.y + s * 0.13f, c.x + s * 0.95f, c.y + s * 0.02f)
        lineTo(c.x + s * 0.78f, c.y + s * 0.32f)
        lineTo(c.x + s * 0.02f, c.y + s * 0.32f)
        close()
    }
    drawPath(body, Color(0xFFC62828))
    drawLine(Color(0xFFE9C46A), Offset(c.x - s * 0.22f, c.y + s * 0.36f), Offset(c.x + s * 0.92f, c.y + s * 0.36f), s * 0.06f)
}

private fun DrawScope.drawSanta(c: Offset, s: Float, time: Float) {
    // Body and face
    drawOval(Color(0xFFC62828), Offset(c.x - s * 0.16f, c.y - s * 0.2f), Size(s * 0.55f, s * 0.62f))
    val face = Offset(c.x + s * 0.12f, c.y - s * 0.25f)
    drawCircle(Color(0xFFFFD7B5), s * 0.19f, face)
    drawCircle(Color.White, s * 0.15f, Offset(face.x, face.y + s * 0.13f))

    // Two clear eyes, a round nose and a friendly curved smile.
    drawCircle(Color(0xFF29201B), s * 0.018f, Offset(face.x + s * 0.045f, face.y - s * 0.045f))
    drawCircle(Color(0xFF29201B), s * 0.018f, Offset(face.x + s * 0.13f, face.y - s * 0.045f))
    drawCircle(Color(0xFFE58B72), s * 0.025f, Offset(face.x + s * 0.105f, face.y + s * 0.005f))
    val smile = Path().apply {
        moveTo(face.x + s * 0.055f, face.y + s * 0.075f)
        quadraticTo(face.x + s * 0.105f, face.y + s * 0.12f, face.x + s * 0.16f, face.y + s * 0.07f)
    }
    drawPath(smile, Color(0xFF743B32), style = Stroke(width = s * 0.014f))

    // Santa's raised arm swings side-to-side so he visibly waves during the flyby.
    val wave = sin(time * 8f) * 0.12f
    val shoulder = Offset(c.x + s * 0.26f, c.y - s * 0.13f)
    val elbow = Offset(c.x + s * (0.43f + wave), c.y - s * 0.39f)
    val hand = Offset(c.x + s * (0.48f + wave), c.y - s * 0.55f)
    drawLine(Color(0xFFC62828), shoulder, elbow, s * 0.105f)
    drawLine(Color(0xFFFFD7B5), elbow, hand, s * 0.075f)
    drawCircle(Color.White, s * 0.075f, hand)
    drawCircle(Color(0xFFFFD7B5), s * 0.045f, hand)

    // Santa hat and fluffy trim
    val hat = Path().apply {
        moveTo(c.x - s * 0.02f, c.y - s * 0.38f)
        lineTo(c.x + s * 0.32f, c.y - s * 0.36f)
        lineTo(c.x + s * 0.28f, c.y - s * 0.7f)
        close()
    }
    drawPath(hat, Color(0xFFC62828))
    drawCircle(Color.White, s * 0.07f, Offset(c.x + s * 0.29f, c.y - s * 0.69f))
    drawCircle(Color.White, s * 0.055f, Offset(c.x - s * 0.03f, c.y - s * 0.34f))
}