package com.example.skedarfppemob.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.skedarfppemob.R
import com.example.skedarfppemob.ui.theme.Skena
import com.example.skedarfppemob.ui.theme.SkenaBrush
import kotlin.math.PI

/** false = latar aurora diam (pengaturan "Animasi latar" dimatikan, hemat baterai). */
val LocalAuroraAnimated = compositionLocalOf { true }

/** Jam animasi aurora (0..2π, satu putaran ~20 detik). */
@Composable
fun rememberAuroraTime(): State<Float> {
    if (!LocalAuroraAnimated.current) return remember { mutableFloatStateOf(0.8f) }
    return rememberInfiniteTransition(label = "aurora").animateFloat(
        0f, (2 * PI).toFloat(), infiniteRepeatable(tween(20000, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
}

/** Kartu kaca: permukaan semi transparan + garis tepi berkilau. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(24.dp), alpha: Float = 0.72f): Modifier =
    this.clip(shape)
        .background(Skena.Surface.copy(alpha = alpha))
        .border(
            1.dp,
            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.04f), Skena.Accent.copy(alpha = 0.45f))),
            shape,
        )

/** Judul besar berwarna chrome, mis. "jelajah." */
@Composable
fun ChromeTitle(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.displaySmall) {
    Text(text, style = style.copy(brush = SkenaBrush.Chrome), modifier = modifier, maxLines = 1)
}

/** Ikon aplikasi (sama dengan launcher icon) dalam kotak membulat. */
@Composable
fun SkedarIcon(size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(RoundedCornerShape(size * 0.26f))) {
        Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.fillMaxSize())
        Image(painterResource(R.drawable.ic_launcher_foreground), "SKEDAR", Modifier.fillMaxSize())
    }
}

/** Logo lengkap: ikon + wordmark chrome. */
@Composable
fun SkedarLogo(modifier: Modifier = Modifier, iconSize: Dp = 52.dp) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        SkedarIcon(iconSize)
        Spacer(Modifier.width(iconSize * 0.28f))
        ChromeTitle("skedar", style = MaterialTheme.typography.displayMedium)
    }
}

/** Label kecil kapital dengan titik aurora di depannya, ala judul kartu recap. */
@Composable
fun RecapLabel(text: String, modifier: Modifier = Modifier, color: Color = Skena.Lime) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(RoundedCornerShape(50)).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text.uppercase(), color = color, style = MaterialTheme.typography.labelSmall)
    }
}
