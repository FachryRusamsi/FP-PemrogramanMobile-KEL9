package com.example.skedarfppemob.features.profile

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.skedarfppemob.core.rememberHaptics
import com.example.skedarfppemob.model.Profile
import com.example.skedarfppemob.ui.theme.Skena
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val RING = listOf(Skena.Accent, Skena.Gigs, Skena.Venue, Skena.Spill, Skena.Moment, Skena.Accent)

/**
 * Foto profil ala BeReal: foto utama bulat + foto kecil di pojok kanan bawah.
 * - [ring] menampilkan cincin gradien yang berputar pelan (lebih "hidup").
 * - [interactive] = ketuk foto kecil untuk menukar mana yang jadi foto utama.
 */
@Composable
fun DualAvatar(
    profile: Profile,
    size: Dp,
    modifier: Modifier = Modifier,
    ring: Boolean = false,
    interactive: Boolean = false,
) {
    val mainImg = rememberImage(profile.avatarMain, if (size < 64.dp) 8 else 2)
    val pipImg = rememberImage(profile.avatarPip, if (size < 64.dp) 8 else 4)
    AvatarCircles(mainImg, pipImg, profile.initials, size, modifier, ring, interactive, swapKey = profile.avatarUpdatedAt)
}

/** Foto profil user lain dari Firestore (thumbnail Base64). */
@Composable
fun CloudAvatar(
    main64: String?,
    pip64: String?,
    initials: String,
    size: Dp,
    modifier: Modifier = Modifier,
    ring: Boolean = false,
    interactive: Boolean = false,
) {
    val main = rememberBase64Image(main64)
    val pip = rememberBase64Image(pip64)
    AvatarCircles(main, pip, initials, size, modifier, ring, interactive, swapKey = main64.hashCode())
}

@Composable
private fun AvatarCircles(
    mainImg: ImageBitmap?,
    pipImg: ImageBitmap?,
    initials: String,
    size: Dp,
    modifier: Modifier,
    ring: Boolean,
    interactive: Boolean,
    swapKey: Any?,
) {
    var swapped by remember(swapKey) { mutableStateOf(false) }
    val haptics = rememberHaptics()
    val big = if (swapped && pipImg != null) pipImg else mainImg
    val small = if (swapped && pipImg != null) mainImg else pipImg
    val showPip = small != null && size >= 48.dp

    val angle by if (ring) {
        rememberInfiniteTransition(label = "ring").animateFloat(
            0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart), label = "angle",
        )
    } else remember { mutableStateOf(0f) }

    Box(modifier.size(size)) {
        val ringW = if (ring) (size.value * 0.035f).coerceAtLeast(2f).dp else 0.dp
        val gap = if (ring) (size.value * 0.03f).coerceAtLeast(2f).dp else 0.dp
        if (ring) {
            Box(Modifier.matchParentSize().rotate(angle).clip(CircleShape).background(Brush.sweepGradient(RING)))
        }
        Box(
            Modifier.matchParentSize().padding(ringW).clip(CircleShape).background(Skena.Bg).padding(gap).clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (big != null) {
                Image(big, "Foto profil", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(
                    Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Skena.Accent, Skena.Gigs))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        initials.ifBlank { "☕" }, color = Color.White,
                        fontSize = (size.value * 0.34f).sp, fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        if (showPip && small != null) {
            val pipSize = size * 0.38f
            Box(
                Modifier.align(Alignment.BottomEnd).size(pipSize)
                    .clip(CircleShape).border((size.value * 0.025f).coerceAtLeast(2f).dp, Skena.Bg, CircleShape)
                    .then(if (interactive) Modifier.clickable { haptics.tick(); swapped = !swapped } else Modifier),
            ) {
                Image(small, "Foto kecil", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(CircleShape))
            }
        }
    }
}

/** Decode thumbnail Base64 (dari Firestore) jadi gambar. */
@Composable
fun rememberBase64Image(b64: String?): ImageBitmap? = remember(b64) {
    if (b64.isNullOrBlank()) null else runCatching {
        val bytes = Base64.decode(b64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

/** Muat foto dari file di background thread. [sample] = pengecilan (2, 4, 8) supaya hemat memori. */
@Composable
fun rememberImage(path: String?, sample: Int): ImageBitmap? {
    val img by produceState<ImageBitmap?>(null, path, sample) {
        value = if (path == null) null else withContext(Dispatchers.IO) {
            runCatching {
                BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
            }.getOrNull()
        }
    }
    return img
}
