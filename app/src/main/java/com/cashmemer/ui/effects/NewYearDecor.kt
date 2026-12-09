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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import com.cashmemer.R
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private val Gold = Color(0xFFC9A24D)
private val Champagne = Color(0xFFFFE9A8)
private val RoseGold = Color(0xFFFF7BAC)
private val Crimson = Color(0xFF9B0030)
private val Purple = Color(0xFF6A00A0)
private val BulbColours = listOf(Color(0xFFFF3B5C), Color(0xFFFFC83D), Color(0xFF4CD964), Color(0xFF3DDCFF), Color(0xFFD14BFF))

/** Each firework picks one of these colour sets. */
private val Palettes = listOf(
    listOf(Color(0xFFFF3B5C), Color(0xFFFFC83D), Color(0xFFFFFFFF)),
    listOf(Color(0xFF3DDCFF), Color(0xFF7B61FF), Color(0xFFFFFFFF)),
    listOf(Color(0xFFFF4DA6), Color(0xFFFF9F43), Color(0xFFFFE9A8)),
    listOf(Color(0xFF4CD964), Color(0xFFB6FF4D), Color(0xFFFFFFFF)),
    listOf(Color(0xFFD14BFF), Color(0xFFFF4DA6), Color(0xFF3DDCFF)),
)
private val WillowGold = listOf(Color(0xFFFFD36B), Color(0xFFFFB02E), Color(0xFFFFF2C2))

/** Script face for "Happy New Year" (Great Vibes, SIL Open Font License) and display face for the digits (Cinzel Decorative Black, OFL). */
val GreatVibes = FontFamily(Font(R.font.greatvibes))
val CinzelDecorative = FontFamily(Font(R.font.cinzel_decorative_black, FontWeight.Black))

private const val RISE = 0.55f      // seconds the rocket climbs
private const val LIFE = 2.9f       // seconds the burst lasts
private const val SHOW_PAUSE_MIN_MS = 14_000L
private const val SHOW_PAUSE_MAX_MS = 26_000L

private data class BurstSpec(
    val cx: Float, val cy: Float, val r: Float, val start: Float,
    val kind: Int, val seed: Int, val palette: List<Color>,
)

private fun newShow(): List<BurstSpec> {
    val rnd = Random(System.nanoTime())
    val n = 3 + rnd.nextInt(2)
    return List(n) { i ->
        val kind = (i + rnd.nextInt(3)) % 3
        BurstSpec(
            cx = 0.22f + 0.56f * rnd.nextFloat(),
            cy = 0.15f + 0.30f * rnd.nextFloat(),
            r = 0.40f + 0.22f * rnd.nextFloat(),        // fraction of screen width: big
            start = i * 0.75f + 0.3f * rnd.nextFloat(),
            kind = kind,
            seed = rnd.nextInt(),
            palette = if (kind == 1) WillowGold else Palettes[rnd.nextInt(Palettes.size)],
        )
    }
}

/**
 * New Year theme. Fireworks are NOT permanent: every so often a short show launches (rockets rise, then big
 * bursts throw glowing, trailing sparks right across the screen) and everything fades away again. "2027"
 * runs the whole height of the left side, and "Happy New Year" is a gold-to-rose script with twinkling stars.
 * Draws translucent, ignores touches, and never replaces any text.
 */
@Composable
fun NewYearDecor() {
    val measurer = rememberTextMeasurer()
    val clock = remember { Animatable(0f) }                      // seconds into the current show
    var show by remember { mutableStateOf<List<BurstSpec>>(emptyList()) }
    LaunchedEffect(Unit) {
        delay(2500)
        while (true) {
            val s = newShow()
            show = s
            val total = s.maxOf { it.start } + RISE + LIFE
            clock.snapTo(0f)
            clock.animateTo(total, tween((total * 1000).toInt(), easing = LinearEasing))
            show = emptyList()                                    // gone from the screen until the next show
            delay(Random.nextLong(SHOW_PAUSE_MIN_MS, SHOW_PAUSE_MAX_MS))
        }
    }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(450); tick++ } } // slow tick for the twinkling

    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val twinkle = tick

        // ---- fireworks (only while a show is running) ----
        val now = clock.value
        for (b in show) {
            val local = now - b.start
            if (local < 0f) continue
            val c = Offset(b.cx * w, b.cy * h)
            if (local < RISE) drawRocket(c, h, local / RISE, w)
            else {
                val t = (local - RISE) / LIFE
                if (t < 1f) drawFirework(c, b.r * w, b.kind, t, b.seed, b.palette, twinkle)
            }
        }

        // ---- 2027: compact vertical lettering positioned just above the bottom tab bar ----
        val digitStyle = TextStyle(fontSize = (0.41f * w).toSp(), fontWeight = FontWeight.Black, fontFamily = CinzelDecorative)
        val cx = 0.165f * w
        "2027".forEachIndexed { i, ch ->
            val d = measurer.measure(ch.toString(), digitStyle)
            val dw = d.size.width.toFloat()
            val dh = d.size.height.toFloat()
            val cy = h * (0.84f - i * 0.045f)                    // compact stack, 2 at the bottom, reading upwards
            val colour = if (i < 2) Crimson else Purple
            drawCircle(
                Brush.radialGradient(listOf(colour.copy(alpha = 0.28f), Color.Transparent), center = Offset(cx, cy), radius = 0.12f * w),
                radius = 0.12f * w, center = Offset(cx, cy),
            )
            rotate(-90f, pivot = Offset(cx, cy)) {
                scale(1.45f, 1f, pivot = Offset(cx, cy)) {          // stretch along the reading direction
                    val tl = Offset(cx - dw / 2, cy - dh / 2)
                    drawText(d, color = Gold, topLeft = tl, alpha = 0.7f, drawStyle = Stroke(width = 0.0025f * w))
                    drawText(
                        d,
                        brush = Brush.linearGradient(listOf(Purple, Crimson, Purple), start = Offset(0f, tl.y), end = Offset(0f, tl.y + dh)),
                        topLeft = tl, alpha = 0.5f,
                    )
                }
            }
        }
        // two strings of lights down the whole left side
        for (x in listOf(0.018f * w, 0.335f * w)) {
            drawBulbString(
                from = Offset(x, 0.04f * h), to = Offset(x, 0.96f * h),
                count = 34, sag = 0.007f * w, bulb = 0.0105f * w, phase = twinkle + if (x > w * 0.1f) 2 else 0,
            )
        }

        // ---- Happy New Year: script, gold to rose, glowing, with twinkling stars ----
        val hny = measurer.measure("Happy New Year", TextStyle(fontSize = (0.118f * w).toSp(), fontFamily = GreatVibes))
        val hw = hny.size.width.toFloat()
        val hh = hny.size.height.toFloat()
        val hc = Offset(0.40f * w, 0.092f * h)
        rotate(-9f, pivot = hc) {
            val tl = Offset(hc.x - hw / 2, hc.y - hh / 2)
            drawText(
                hny,
                brush = Brush.linearGradient(listOf(Champagne, Gold, RoseGold), start = Offset(tl.x, 0f), end = Offset(tl.x + hw, 0f)),
                topLeft = tl, alpha = 0.95f,
                shadow = Shadow(Gold.copy(alpha = 0.7f), blurRadius = 22f),
            )
            for (k in 0 until 6) {
                val f = (k + 0.5f) / 6f
                val big = (k + twinkle) % 3 == 0
                drawSparkle(Offset(tl.x + hw * f, tl.y + hh * (0.95f + 0.05f * sin(k * 2.3f))), (if (big) 0.016f else 0.009f) * w, (if (k % 2 == 0) Champagne else RoseGold))
            }
            drawSparkle(Offset(tl.x + hw + 0.035f * w, tl.y + hh * 0.2f), 0.022f * w, Champagne)
            drawSparkle(Offset(tl.x - 0.03f * w, tl.y + hh * 0.75f), 0.016f * w, RoseGold)
        }
    }
}

private fun easeOut(t: Float): Float = 1f - (1f - t) * (1f - t) * (1f - t)

/** The rocket climbing from the bottom of the screen to where it will burst. */
private fun DrawScope.drawRocket(target: Offset, h: Float, q: Float, w: Float) {
    val e = easeOut(q)
    val y = h - (h - target.y) * e
    val x = target.x + sin(q * 7f) * 0.008f * w
    val tail = 0.10f * h * (1f - q * 0.4f)
    drawLine(
        Brush.verticalGradient(listOf(Color.Transparent, Champagne.copy(alpha = 0.9f)), startY = y + tail, endY = y),
        Offset(x, y + tail), Offset(x, y), strokeWidth = 0.007f * w, cap = StrokeCap.Round,
    )
    drawCircle(Color.White, radius = 0.007f * w, center = Offset(x, y))
    drawCircle(Gold.copy(alpha = 0.35f), radius = 0.02f * w, center = Offset(x, y))
}

/**
 * One big firework. kind 0 = round peony, 1 = golden willow (long drooping trails), 2 = ring with an inner burst.
 * Sparks are thrown far (up to ~1.5 x r) so the splash reaches across the screen, each with a glowing head and a
 * fading trail, then they fall, flicker and vanish. t: 0 = bang, 1 = gone.
 */
private fun DrawScope.drawFirework(c: Offset, r: Float, kind: Int, t: Float, seed: Int, palette: List<Color>, twinkle: Int) {
    val rnd = Random(seed)
    val fade = (1f - t).pow(1.25f)
    // the bang: a white-hot flash and a soft halo
    if (t < 0.2f) {
        val f = 1f - t / 0.2f
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.85f * f), palette[0].copy(alpha = 0.35f * f), Color.Transparent), center = c, radius = r * (0.35f + 0.9f * t)), radius = r * (0.35f + 0.9f * t), center = c)
    }
    val count = when (kind) { 1 -> 75; 2 -> 100; else -> 110 }
    val gravity = if (kind == 1) 0.95f else 0.38f
    val trail = if (kind == 1) 0.2f else 0.08f
    val head = max(2f, r * 0.017f)
    for (n in 0 until count) {
        val ring = kind == 2 && n < 60
        val a: Float
        val speed: Float
        var squash = 1f
        if (kind == 2) {
            if (ring) { a = (2.0 * PI * n / 60).toFloat() + 0.5f; speed = 1.15f; squash = 0.45f }
            else { a = rnd.nextFloat() * 2f * PI.toFloat(); speed = 0.35f + 0.5f * rnd.nextFloat() }
        } else {
            a = rnd.nextFloat() * 2f * PI.toFloat()
            speed = 0.45f + 1.05f * rnd.nextFloat()                // some sparks fly far
        }
        val colour = palette[n % palette.size]
        fun at(tt: Float): Offset {
            val d = speed * r * easeOut(tt.coerceIn(0f, 1f))
            return c + Offset(cos(a) * d, sin(a) * d * squash + gravity * r * tt * tt)
        }
        val pos = at(t)
        val prev = at(max(0f, t - trail))
        var alpha = fade
        if (t > 0.55f && (n + twinkle) % 3 == 0) alpha *= 0.35f   // late flicker
        drawLine(colour.copy(alpha = alpha * 0.55f), prev, pos, strokeWidth = head * 0.9f, cap = StrokeCap.Round)
        drawCircle(colour.copy(alpha = alpha * 0.25f), radius = head * 2.6f, center = pos)
        drawCircle(colour.copy(alpha = alpha), radius = head, center = pos)
    }
    // glittering crackle near the end
    if (t in 0.45f..0.95f) {
        val g = sin(((t - 0.45f) / 0.5f) * PI.toFloat())
        for (j in 0 until 14) {
            val a = rnd.nextFloat() * 2f * PI.toFloat()
            val d = r * (0.5f + 0.9f * rnd.nextFloat()) * easeOut(t)
            val p = c + Offset(cos(a) * d, sin(a) * d + gravity * r * t * t)
            if ((j + twinkle) % 2 == 0) drawSparkle(p, r * 0.035f * g, Color.White.copy(alpha = 0.9f * g))
        }
    }
}

/** A four-point sparkle star. */
private fun DrawScope.drawSparkle(c: Offset, s: Float, color: Color) {
    if (s <= 0f) return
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
    drawPath(wire, Color(0x66555555), style = Stroke(width = max(1f, bulb * 0.16f)))
    for (i in 0..count) {
        val f = i / count.toFloat()
        val bend = sin(f * PI.toFloat() * count / 2f) * sag
        val p = if (horizontal) Offset(from.x + dx * f, from.y + dy * f + bend) else Offset(from.x + dx * f + bend, from.y + dy * f)
        val lit = (i + phase) % 3 != 0
        val colour = BulbColours[(i + phase / 3) % BulbColours.size]
        drawCircle(colour.copy(alpha = if (lit) 0.28f else 0.08f), radius = bulb * 2.3f, center = p)
        drawCircle(colour.copy(alpha = if (lit) 0.95f else 0.35f), radius = bulb, center = p)
    }
}
