package com.example.skedarfppemob.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.automirrored.rounded.StarHalf
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.skedarfppemob.model.DataSource
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceType
import com.example.skedarfppemob.ui.theme.Skena
import java.util.Locale

/** Tempat yang di-spill user sendiri (sumber: komunitas / input manual). */
val Place.isSpilled: Boolean get() = source == DataSource.COMMUNITY

fun Place.accentColor(): Color = when {
    isSpilled -> Skena.Spill
    type == PlaceType.COFFEE_SHOP -> Skena.Cafe
    isVenueOnly -> Skena.Venue
    else -> Skena.Gigs
}

fun Place.typeLabel(): String {
    val base = when {
        type == PlaceType.COFFEE_SHOP -> "CAFE"
        isVenueOnly -> "VENUE"
        else -> "GIGS"
    }
    return if (isSpilled) "SPILL • $base" else base
}

fun Place.emoji(): String = when {
    type == PlaceType.COFFEE_SHOP -> "☕"
    isVenueOnly -> "🎵"
    else -> "🎸"
}

@Composable
fun Tag(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    icon: ImageVector? = null,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (filled) color else color.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (filled) Color.White else color, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, color = if (filled) Color.White else color, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun SoftChip(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        color = Skena.TextSecondary,
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, Skena.Outline, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
fun RatingStars(rating: Double, size: Dp = 14.dp) {
    Row {
        for (i in 1..5) {
            val icon = when {
                rating >= i - 0.25 -> Icons.Rounded.Star
                rating >= i - 0.75 -> Icons.AutoMirrored.Rounded.StarHalf
                else -> Icons.Rounded.StarOutline
            }
            Icon(icon, null, tint = Skena.Star, modifier = Modifier.size(size))
        }
    }
}

/** "4,6 ★★★★½ (1.203)" atau keterangan bila rating tidak tersedia. */
@Composable
fun RatingLine(place: Place, compact: Boolean = false) {
    if (place.rating != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                String.format(Locale.forLanguageTag("id"), "%.1f", place.rating),
                color = Skena.TextPrimary,
                style = MaterialTheme.typography.labelLarge,
            )
            Spacer(Modifier.width(4.dp))
            RatingStars(place.rating, if (compact) 12.dp else 14.dp)
            place.ratingCount?.let {
                Spacer(Modifier.width(4.dp))
                Text("(${String.format(Locale.forLanguageTag("id"), "%,d", it)})", color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun OpenBadge(openNow: Boolean?) {
    when (openNow) {
        true -> Tag("BUKA", Skena.Success)
        false -> Tag("TUTUP", Skena.Danger)
        null -> {}
    }
}

@Composable
fun IconCircle(icon: ImageVector, tint: Color, bg: Color, size: Dp = 40.dp, onClick: (() -> Unit)? = null) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.5f)) }
}

@Composable
fun EmptyState(emoji: String, title: String, body: String? = null, modifier: Modifier = Modifier, action: @Composable (() -> Unit)? = null) {
    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(emoji, style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(12.dp))
        Text(title, color = Skena.TextPrimary, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (body != null) {
            Spacer(Modifier.height(6.dp))
            Text(body, color = Skena.TextSecondary, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
        if (action != null) { Spacer(Modifier.height(16.dp)); action() }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = Skena.TextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

// ---------- Intent helper ----------

fun Context.openUrl(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "Tidak ada aplikasi untuk membuka tautan", Toast.LENGTH_SHORT).show()
    }
}

/** Buka rute ke tempat di Google Maps (atau aplikasi peta lain). */
fun Context.openDirections(place: Place) {
    val nav = Uri.parse("google.navigation:q=${place.latitude},${place.longitude}&mode=w")
    val intent = Intent(Intent.ACTION_VIEW, nav).setPackage("com.google.android.apps.maps")
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        openUrl("https://www.google.com/maps/dir/?api=1&destination=${place.latitude},${place.longitude}&travelmode=walking")
    }
}

fun Context.dial(phone: String) {
    try { startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${phone.replace(" ", "")}"))) } catch (_: Exception) {}
}
