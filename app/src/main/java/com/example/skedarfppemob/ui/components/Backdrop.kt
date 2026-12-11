package com.example.skedarfppemob.ui.components

import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.skedarfppemob.ui.theme.Skena
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/** Tema latar per halaman — semuanya satu keluarga (gelap + cahaya), tapi tidak monoton. */
enum class Backdrop {
    /** Jelajah: lapisan gelap tipis di atas peta, kilau ungu & cyan. */
    EXPLORE,
    /** Gigs: lampu panggung — sorot cahaya pink/lavender dari atas. */
    GIGS,
    /** Momen: kilatan kamera — lime & kuning dengan kerlip bintang. */
    MOMENTS,
    /** Arsip: piringan hitam — biru malam dengan alur vinyl berputar. */
    ARCHIVE,
    /** Profil: aurora holografik dengan pita sutra. */
    PROFILE,
    /** Layar sambutan: aurora penuh + pita + kerlip. */
    WELCOME,
}

/** Satu sumber cahaya. Posisi & radius dalam pecahan lebar/tinggi area; bergerak melingkar pelan. */
private class Glow(
    val x: Float, val y: Float, val r: Float, val color: Color, val alpha: Float,
    val dx: Float = 0.06f, val dy: Float = 0.05f, val speed: Int = 1, val phase: Float = 0f,
)

private val VIOLET = Skena.Accent
private val BLUE = Color(0xFF2E5BFF)
private val CYAN = Color(0xFF3DD6FF)
private val YELLOW = Color(0xFFFFE45C)
private val PINK = Skena.Gigs
/** Hijau neon kebiruan: tetap "nyala" saat diredupkan (lime murni jadi olive di atas biru tua). */
private val NEON = Color(0xFF4DFF88)
private val FLASH = Color(0xFFFFF3B0)

private fun glowsOf(b: Backdrop): List<Glow> = when (b) {
    Backdrop.EXPLORE -> listOf(
        Glow(0.0f, 0.0f, 0.75f, VIOLET, 0.40f),
        Glow(1.0f, 0.05f, 0.65f, CYAN, 0.26f, phase = 2f),
    )
    Backdrop.GIGS -> listOf(
        Glow(0.5f, -0.05f, 0.95f, PINK, 0.42f, dx = 0.12f),
        Glow(0.0f, 0.35f, 0.75f, VIOLET, 0.45f, phase = 1.5f),
        Glow(1.0f, 0.42f, 0.70f, BLUE, 0.40f, phase = 3f),
        Glow(0.72f, 0.75f, 0.50f, PINK, 0.18f, speed = 2),
    )
    Backdrop.MOMENTS -> listOf(
        Glow(0.92f, 0.02f, 0.85f, NEON, 0.40f),
        Glow(0.08f, -0.02f, 0.45f, FLASH, 0.14f, phase = 2f),
        Glow(0.5f, 0.3f, 0.45f, YELLOW, 0.08f, speed = 2),
        Glow(0.0f, 0.55f, 0.65f, Skena.Spill, 0.22f, phase = 4f),
        Glow(1.0f, 0.78f, 0.60f, VIOLET, 0.26f, speed = 2),
    )
    Backdrop.ARCHIVE -> listOf(
        Glow(0.0f, 0.02f, 0.90f, BLUE, 0.50f),
        Glow(1.0f, 0.30f, 0.70f, CYAN, 0.24f, phase = 2.5f),
        Glow(0.40f, 0.82f, 0.80f, VIOLET, 0.32f, speed = 2),
    )
    Backdrop.PROFILE, Backdrop.WELCOME -> listOf(
        Glow(0.12f, 0.06f, 0.80f, NEON, 0.40f),
        Glow(0.95f, 0.55f, 0.90f, VIOLET, 0.52f, phase = 1.2f),
        Glow(0.85f, 0.0f, 0.65f, BLUE, 0.48f, speed = 2, phase = 2f),
        Glow(0.0f, 0.82f, 0.60f, Skena.Spill, 0.22f, phase = 3.5f),
    )
}

/** Kurva redup halus (mirip Gaussian) — banyak titik supaya tidak muncul "cincin" belang. */
private val FALLOFF: List<Pair<Float, Float>> = (0..12).map { i ->
    val t = i / 12f
    t to (exp(-3.2f * t * t) * (1f - t * t * t * t))
}

/** Masker pudar ke bawah memakai smoothstep, jadi tidak ada batas/garis yang terlihat. */
private val FADE: Array<Pair<Float, Color>> = (0..14).map { i ->
    val y = i / 14f
    val k = ((y - 0.28f) / 0.72f).coerceIn(0f, 1f)
    val a = 1f - k * k * (3f - 2f * k)
    y to Color.Black.copy(alpha = a)
}.toTypedArray()

/**
 * Latar halaman: tinta gelap + cahaya yang bergerak pelan, berbeda per [style].
 * Semua cahaya digambar di satu layer lalu dipudarkan dengan masker halus, sehingga tidak ada
 * cahaya yang "terpotong" di tengah layar.
 * [height] = tinggi area cahaya. [opaque] = false untuk dipasang di atas peta.
 */
fun Modifier.aurora(
    time: State<Float>? = null,
    height: Dp = 460.dp,
    strength: Float = 1f,
    style: Backdrop = Backdrop.PROFILE,
    opaque: Boolean = true,
): Modifier = drawBehind {
    if (opaque) drawRect(Skena.Bg)
    val w = size.width
    val h = height.toPx().coerceAtMost(size.height)
    if (w <= 0f || h <= 0f) return@drawBehind
    val t = time?.value ?: 0.8f

    drawContext.canvas.saveLayer(Rect(0f, 0f, w, h), Paint())
    if (style == Backdrop.EXPLORE) drawRect(Skena.Bg.copy(alpha = 0.9f), size = Size(w, h))

    glowsOf(style).forEach { g ->
        val a = t * g.speed + g.phase
        val c = Offset(w * (g.x + g.dx * sin(a)), h * (g.y + g.dy * cos(a)))
        val r = w * g.r
        val stops = FALLOFF.map { (pos, k) -> pos to g.color.copy(alpha = (g.alpha * strength * k).coerceIn(0f, 1f)) }
        drawCircle(Brush.radialGradient(*stops.toTypedArray(), center = c, radius = r), radius = r, center = c)
    }

    when (style) {
        Backdrop.GIGS -> stageBeams(t, w, h)
        Backdrop.MOMENTS -> sparkles(t, w, h)
        Backdrop.ARCHIVE -> vinyl(t, w, h)
        Backdrop.PROFILE -> silkRibbon(t, w, h * 0.6f, h * 0.08f)
        Backdrop.WELCOME -> { silkRibbon(t, w, h * 0.62f, h * 0.07f); sparkles(t, w, h) }
        Backdrop.EXPLORE -> Unit
    }

    drawRect(Brush.verticalGradient(*FADE, startY = 0f, endY = h), size = Size(w, h), blendMode = BlendMode.DstIn)
    drawContext.canvas.restore()
}

/** Pita sutra: hanya lapisan cahaya lembut, tanpa garis keras di tengah. */
private fun DrawScope.silkRibbon(t: Float, w: Float, baseY: Float, amp: Float) {
    val path = Path()
    var x = -40f
    fun y(px: Float) = baseY + amp * sin(px / w * 4.5f + t) + amp * 0.3f * cos(px / w * 8f - t * 2)
    path.moveTo(x, y(x))
    while (x <= w + 40f) { x += 10f; path.lineTo(x, y(x)) }
    val brush = Brush.horizontalGradient(listOf(Skena.Lime, Skena.Spill, Color(0xFF9AB8FF), VIOLET))
    listOf(90f to 0.035f, 46f to 0.06f, 20f to 0.10f, 7f to 0.16f, 2.5f to 0.22f).forEach { (width, alpha) ->
        drawPath(path, brush, alpha = alpha, style = Stroke(width = width, cap = StrokeCap.Round))
    }
}

/** Tiga sorot lampu panggung yang bergoyang pelan. */
private fun DrawScope.stageBeams(t: Float, w: Float, h: Float) {
    val colors = listOf(PINK, Skena.Venue, Color.White)
    colors.forEachIndexed { i, color ->
        val topX = w * (0.18f + 0.32f * i)
        val sway = w * 0.16f * sin(t + i * 2.1f)
        val half = w * 0.22f
        val path = Path().apply {
            moveTo(topX - 6f, -h * 0.05f)
            lineTo(topX + 6f, -h * 0.05f)
            lineTo(topX + sway + half, h)
            lineTo(topX + sway - half, h)
            close()
        }
        val a = if (color == Color.White) 0.07f else 0.14f
        drawPath(path, Brush.verticalGradient(0f to color.copy(alpha = a), 0.6f to color.copy(alpha = a * 0.35f), 1f to Color.Transparent, startY = 0f, endY = h))
    }
}

/** Kerlip bintang 4 sisi di posisi tetap, menyala bergantian. */
private fun DrawScope.sparkles(t: Float, w: Float, h: Float) {
    val spots = listOf(
        0.12f to 0.18f, 0.82f to 0.12f, 0.64f to 0.34f, 0.28f to 0.46f,
        0.9f to 0.5f, 0.46f to 0.08f, 0.06f to 0.62f, 0.72f to 0.66f,
    )
    spots.forEachIndexed { i, (fx, fy) ->
        val glow = (sin(t * 3 + i * 1.7f) + 1f) / 2f
        val r = (5f + (i % 3) * 3f) * density * (0.6f + 0.4f * glow)
        val cx = w * fx; val cy = h * fy; val q = r * 0.22f
        val star = Path().apply {
            moveTo(cx, cy - r); lineTo(cx + q, cy - q); lineTo(cx + r, cy); lineTo(cx + q, cy + q)
            lineTo(cx, cy + r); lineTo(cx - q, cy + q); lineTo(cx - r, cy); lineTo(cx - q, cy - q); close()
        }
        drawPath(star, Color.White.copy(alpha = 0.15f + 0.6f * glow))
    }
}

/** Alur piringan hitam + kilap yang berputar. */
private fun DrawScope.vinyl(t: Float, w: Float, h: Float) {
    val center = Offset(w * 0.95f, h * 0.1f)
    val step = 14.dp.toPx()
    var r = step * 2
    while (r < w * 1.2f) {
        drawCircle(Color.White.copy(alpha = 0.035f), radius = r, center = center, style = Stroke(width = 1.dp.toPx()))
        r += step
    }
    rotate(degrees = t * 57.2958f, pivot = center) {
        drawCircle(
            Brush.sweepGradient(
                0f to Color.Transparent, 0.08f to Color.White.copy(alpha = 0.07f), 0.16f to Color.Transparent,
                0.5f to Color.Transparent, 0.58f to CYAN.copy(alpha = 0.06f), 0.66f to Color.Transparent,
                center = center,
            ),
            radius = w * 1.2f, center = center,
        )
    }
}
