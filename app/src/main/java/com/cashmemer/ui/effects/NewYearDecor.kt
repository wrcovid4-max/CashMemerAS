package com.cashmemer.ui.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val Gold = Color(0xFFC9A24D)
private val Crimson = Color(0xFF9B0030)
private val Purple = Color(0xFF6A00A0)
private val BulbColours = listOf(Color(0xFFFF3B5C), Color(0xFFFFC83D), Color(0xFF4CD964), Color(0xFF3DDCFF), Color(0xFFD14BFF))
private val SparkColours = listOf(Gold, Color(0xFFFF4DA6), Color(0xFF3DDCFF), Color(0xFFFFFFFF), Color(0xFFFF9F43), Color(0xFFB6FF4D))

private const val FIREWORK_SECONDS = 5200
private const val FIREWORK_EVERY_MS = 120_000L

/**
 * New Year theme: gold line-art fireworks (a burst animation plays every two minutes), a vertical "2027" and a
 * tilted "Happy New Year", both with colour and twinkling lights. Laid out as a fraction of the screen so it
 * matches the reference artwork. It draws translucent, ignores touches, and never replaces any text.
 */
@Composable
fun NewYearDecor() {
    val measurer = rememberTextMeasurer()
    val progress = remember { Animatable(1f) } // 1 = settled artwork
    LaunchedEffect(Unit) {
        delay(1500)
        while (true) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(FIREWORK_SECONDS, easing = LinearEasing))
            delay(FIREWORK_EVERY_MS)
        }
    }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(450); tick++ } } // slow tick for the twinkling bulbs

    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val p = progress.value
        val twinkle = tick

        // ---- fireworks (positions and sizes read from the reference artwork) ----
        val bursts = listOf(
            Triple(Offset(0.500f * w, 0.193f * h), 0.174f * w, 36),
            Triple(Offset(0.400f * w, 0.361f * h), 0.105f * w, 30),
            Triple(Offset(0.637f * w, 0.327f * h), 0.068f * w, 24),
        )
        bursts.forEachIndexed { k, (c, r, rays) ->
            val t = ((p - k * 0.16f) / 0.68f).coerceIn(0f, 1f)
            drawBurst(c, r, rays, t, twinkle, k)
        }

        // ---- 2027: vertical, reading upwards, crimson to purple ----
        val digits = measurer.measure("2027", TextStyle(fontSize = (0.2f * w).toSp(), fontWeight = FontWeight.Black, fontFamily = FontFamily.SansSerif))
        val dw = digits.size.width.toFloat()
        val dh = digits.size.height.toFloat()
        val dc = Offset(0.113f * w, 0.508f * h)
        // soft colour glow behind the numerals
        for (i in 0..5) {
            val y = dc.y + (i - 2.5f) * dw / 6f
            drawCircle(
                Brush.radialGradient(listOf((if (i < 3) Crimson else Purple).copy(alpha = 0.20f), Color.Transparent), center = Offset(dc.x, y), radius = 0.13f * w),
                radius = 0.13f * w, center = Offset(dc.x, y),
            )
        }
        rotate(-90f, pivot = dc) {
            drawText(
                digits,
                brush = Brush.linearGradient(listOf(Purple, Crimson), start = Offset(dc.x - dw / 2, 0f), end = Offset(dc.x + dw / 2, 0f)),
                topLeft = Offset(dc.x - dw / 2, dc.y - dh / 2),
                alpha = 0.42f,
            )
        }
        // two strings of lights running down both sides of the numerals
        val capHalf = 0.075f * w
        for (side in listOf(-1f, 1f)) {
            val x = dc.x + side * (capHalf + 0.028f * w)
            drawBulbString(
                from = Offset(x, dc.y - dw / 2 - 0.02f * w), to = Offset(x, dc.y + dw / 2 + 0.02f * w),
                count = 15, sag = 0.007f * w, bulb = 0.0105f * w, phase = twinkle + if (side > 0) 2 else 0,
            )
        }

        // ---- Happy New Year: gold, tilted, with a string of lights underneath ----
        val hny = measurer.measure("Happy New Year", TextStyle(fontSize = (0.046f * w).toSp(), fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.SansSerif))
        val hw = hny.size.width.toFloat()
        val hh = hny.size.height.toFloat()
        val hc = Offset(0.147f * w, 0.105f * h)
        val tilt = -33f
        rotate(tilt, pivot = hc) {
            drawText(hny, color = Gold, topLeft = Offset(hc.x - hw / 2, hc.y - hh / 2), alpha = 0.85f, shadow = Shadow(Gold.copy(alpha = 0.55f), blurRadius = 16f))
            drawBulbString(
                from = Offset(hc.x - hw / 2, hc.y + hh / 2 + 0.012f * w), to = Offset(hc.x + hw / 2, hc.y + hh / 2 + 0.012f * w),
                count = 13, sag = 0.006f * w, bulb = 0.0095f * w, phase = twinkle + 1, horizontal = true,
            )
            drawSparkle(Offset(hc.x + hw / 2 + 0.03f * w, hc.y - hh / 2), 0.016f * w, Gold)
            drawSparkle(Offset(hc.x - hw / 2 - 0.025f * w, hc.y + hh / 2), 0.012f * w, Gold)
        }
    }
}

private fun easeOut(t: Float): Float = 1f - (1f - t) * (1f - t) * (1f - t)

/** One gold starburst. t: 0 = about to explode, 1 = settled artwork. */
private fun DrawScope.drawBurst(c: Offset, r: Float, rays: Int, t: Float, twinkle: Int, seed: Int) {
    val stroke = max(1.5f, r * 0.016f)
    val grow = easeOut(min(1f, t * 2f))
    val inner = r * 0.2f
    val alpha = 0.75f
    // a flash while it bursts
    if (t in 0.001f..0.7f) {
        drawCircle(Color.White.copy(alpha = 0.35f * (1f - t / 0.7f)), radius = r * (0.4f + 1.1f * t), center = c)
        drawCircle(Gold.copy(alpha = 0.18f * (1f - t / 0.7f)), radius = r * (0.7f + 1.6f * t), center = c)
    }
    for (i in 0 until rays) {
        val a = (2.0 * PI * i / rays).toFloat()
        val dir = Offset(cos(a), sin(a))
        val long = i % 2 == 0
        val outer = r * (if (long) 1.0f else 0.74f) * (0.93f + 0.07f * sin(i * 2.1f))
        val end = inner + (outer - inner) * grow
        if (end <= inner) continue
        drawLine(
            Gold.copy(alpha = alpha), c + dir * inner, c + dir * end, strokeWidth = stroke, cap = StrokeCap.Round,
            pathEffect = if (long) null else PathEffect.dashPathEffect(floatArrayOf(r * 0.07f, r * 0.05f)),
        )
        if (i % 3 == 0) drawCircle(Gold.copy(alpha = alpha), radius = stroke * 1.2f, center = c + dir * (r * 0.9f * grow + inner * 0.2f))
    }
    // little sparkles that twinkle
    for (j in 0 until 5) {
        val a = (2.0 * PI * (j + seed * 0.37) / 5.0 + 0.4).toFloat()
        val dist = r * (0.55f + 0.18f * j) * (0.6f + 0.4f * grow)
        val s = r * (0.07f + 0.015f * ((j + twinkle) % 3))
        drawSparkle(c + Offset(cos(a), sin(a)) * dist, s, Gold.copy(alpha = alpha))
    }
    // coloured sparks thrown outwards while it explodes
    if (t < 0.95f) {
        for (n in 0 until 26) {
            val a = (2.0 * PI * n / 26 + seed).toFloat()
            val speed = 1.05f + 0.55f * ((n * 7) % 5) / 4f
            val pos = c + Offset(cos(a), sin(a)) * (r * speed * easeOut(t)) + Offset(0f, r * 0.35f * t * t)
            drawCircle(SparkColours[n % SparkColours.size].copy(alpha = (1f - t) * 0.9f), radius = r * 0.022f, center = pos)
        }
    }
}

/** A four-point sparkle star. */
private fun DrawScope.drawSparkle(c: Offset, s: Float, color: Color) {
    val k = 0.2f * s
    val path = Path().apply {
        moveTo(c.x, c.y - s); lineTo(c.x + k, c.y - k); lineTo(c.x + s, c.y); lineTo(c.x + k, c.y + k)
        lineTo(c.x, c.y + s); lineTo(c.x - k, c.y + k); lineTo(c.x - s, c.y); lineTo(c.x - k, c.y - k); close()
    }
    drawPath(path, color)
}

/** Coloured bulbs on a gently sagging wire; they take turns to glow. */
private fun DrawScope.drawBulbString(from: Offset, to: Offset, count: Int, sag: Float, bulb: Float, phase: Int, horizontal: Boolean = false) {
    val dx = to.x - from.x
    val dy = to.y - from.y
    val wire = Path()
    for (i in 0..count) {
        val f = i / count.toFloat()
        val bend = sin(f * PI.toFloat() * count / 2f) * sag
        val p = if (horizontal) Offset(from.x + dx * f, from.y + dy * f + bend) else Offset(from.x + dx * f + bend, from.y + dy * f)
        if (i == 0) wire.moveTo(p.x, p.y) else wire.lineTo(p.x, p.y)
    }
    drawPath(wire, Color(0x66555555), style = androidx.compose.ui.graphics.drawscope.Stroke(width = max(1f, bulb * 0.16f)))
    for (i in 0..count) {
        val f = i / count.toFloat()
        val bend = sin(f * PI.toFloat() * count / 2f) * sag
        val p = if (horizontal) Offset(from.x + dx * f, from.y + dy * f + bend) else Offset(from.x + dx * f + bend, from.y + dy * f)
        val lit = (i + phase) % 3 != 0
        val colour = BulbColours[(i + phase / 3) % BulbColours.size]
        drawCircle(colour.copy(alpha = if (lit) 0.28f else 0.08f), radius = bulb * 2.3f, center = p) // glow
        drawCircle(colour.copy(alpha = if (lit) 0.95f else 0.35f), radius = bulb, center = p)
    }
}
