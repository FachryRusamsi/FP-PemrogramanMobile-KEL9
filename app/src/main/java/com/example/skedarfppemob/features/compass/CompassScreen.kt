package com.example.skedarfppemob.features.compass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.skedarfppemob.core.rememberHaptics
import com.example.skedarfppemob.data.Format
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.ui.components.IconCircle
import com.example.skedarfppemob.ui.components.Tag
import com.example.skedarfppemob.ui.components.accentColor
import com.example.skedarfppemob.ui.components.openDirections
import com.example.skedarfppemob.ui.components.typeLabel
import com.example.skedarfppemob.ui.theme.Skena
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CompassScreen(
    place: Place,
    onBack: () -> Unit,
    viewModel: CompassViewModel = viewModel(),
) {
    val ctx = LocalContext.current
    val azimuth by viewModel.azimuth.collectAsStateWithLifecycle()
    val bearing by viewModel.bearing.collectAsStateWithLifecycle()
    val distance by viewModel.distance.collectAsStateWithLifecycle()
    val accent = place.accentColor()

    LaunchedEffect(place.id) { viewModel.startTracking(place.latitude, place.longitude) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { viewModel.stopTracking() } }
    BackHandler(onBack = onBack)

    // Animasi rotasi lewat jalur terpendek (hindari putar 359° saat lewat utara).
    val dialTarget = unwrap(-azimuth, remember { floatArrayOf(0f) })
    val arrowTarget = unwrap(bearing - azimuth, remember { floatArrayOf(0f) })
    val dial by animateFloatAsState(dialTarget, tween(250), label = "dial")
    val arrow by animateFloatAsState(arrowTarget, tween(250), label = "arrow")
    val relative = ((bearing - azimuth) % 360 + 360) % 360
    val onTarget = relative < 12 || relative > 348
    val textMeasurer = rememberTextMeasurer()
    val arrived = distance in 0.1f..30f

    // Haptic: getar saat panah pas mengarah ke tujuan, dan getar "sukses" saat sudah sampai.
    // Jeda minimal 1,5 detik supaya tidak getar terus kalau sensor goyang di batas sudut.
    val haptics = rememberHaptics()
    val lastBuzz = remember { longArrayOf(0L) }
    LaunchedEffect(onTarget) {
        val now = System.currentTimeMillis()
        if (onTarget && !arrived && now - lastBuzz[0] > 1500) { haptics.click(); lastBuzz[0] = now }
    }
    LaunchedEffect(arrived) { if (arrived) haptics.success() }

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.18f), Skena.Bg, Skena.Bg)))
            .statusBarsPadding().navigationBarsPadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconCircle(Icons.AutoMirrored.Rounded.ArrowBack, Skena.TextPrimary, Skena.SurfaceHigh, onClick = onBack)
            Spacer(Modifier.weight(1f))
            Tag(place.typeLabel(), accent)
        }
        Spacer(Modifier.height(24.dp))
        Text("MENUJU", color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall)
        Text(place.gig?.title ?: place.name, color = Skena.TextPrimary, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        place.address?.let { Text(it, color = Skena.TextSecondary, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }

        Spacer(Modifier.height(20.dp))
        Text(
            if (distance > 0f) Format.distance(distance) else "…",
            color = if (onTarget) Skena.Success else accent,
            fontSize = 56.sp, style = MaterialTheme.typography.displaySmall,
        )
        Text(
            when {
                arrived -> "Kamu sudah sampai! 🎉"
                onTarget -> "Lurus terus ke depan"
                relative < 180 -> "Belok ke kanan ${relative.toInt()}°"
                else -> "Belok ke kiri ${(360 - relative).toInt()}°"
            },
            color = Skena.TextSecondary, style = MaterialTheme.typography.titleSmall,
        )
        Format.walkTime(distance.takeIf { it > 0 })?.let { Text(it, color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall) }

        Spacer(Modifier.weight(1f))
        Box(Modifier.size(300.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2
                val c = center
                drawCircle(Skena.Surface, r)
                drawCircle(if (onTarget) Skena.Success else Skena.Outline, r, style = Stroke(3.dp.toPx()))
                rotate(dial) {
                    for (i in 0 until 72) {
                        val deg = i * 5f
                        val rad = Math.toRadians(deg.toDouble() - 90)
                        val major = i % 6 == 0
                        val len = if (major) 14.dp.toPx() else 7.dp.toPx()
                        val start = Offset(c.x + (r - 8.dp.toPx() - len) * cos(rad).toFloat(), c.y + (r - 8.dp.toPx() - len) * sin(rad).toFloat())
                        val end = Offset(c.x + (r - 8.dp.toPx()) * cos(rad).toFloat(), c.y + (r - 8.dp.toPx()) * sin(rad).toFloat())
                        drawLine(if (major) Skena.TextSecondary else Skena.TextMuted, start, end, if (major) 2.dp.toPx() else 1.dp.toPx())
                    }
                    listOf("U" to 0f, "T" to 90f, "S" to 180f, "B" to 270f).forEach { (label, deg) ->
                        val rad = Math.toRadians(deg.toDouble() - 90)
                        val layout = textMeasurer.measure(label, TextStyle(color = if (label == "U") Skena.Danger else Skena.TextPrimary, fontSize = 16.sp))
                        val pos = Offset(
                            c.x + (r - 44.dp.toPx()) * cos(rad).toFloat() - layout.size.width / 2,
                            c.y + (r - 44.dp.toPx()) * sin(rad).toFloat() - layout.size.height / 2,
                        )
                        drawText(layout, topLeft = pos)
                    }
                }
                rotate(arrow) {
                    val path = Path().apply {
                        moveTo(c.x, c.y - r * 0.62f)
                        lineTo(c.x + r * 0.2f, c.y + r * 0.18f)
                        lineTo(c.x, c.y + r * 0.04f)
                        lineTo(c.x - r * 0.2f, c.y + r * 0.18f)
                        close()
                    }
                    drawPath(path, if (onTarget) Skena.Success else accent)
                }
                drawCircle(Skena.TextPrimary, 6.dp.toPx())
            }
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = { ctx.openDirections(place) },
            colors = ButtonDefaults.buttonColors(containerColor = Skena.Accent),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Icon(Icons.Rounded.Directions, null)
            Spacer(Modifier.width(8.dp))
            Text("Rute")
        }
    }
}

/** Ubah sudut 0..360 menjadi nilai kontinu supaya animasi tidak "loncat" saat melewati 0°. */
private fun unwrap(target: Float, last: FloatArray): Float {
    var t = target
    while (t - last[0] > 180f) t -= 360f
    while (t - last[0] < -180f) t += 360f
    last[0] = t
    return t
}
