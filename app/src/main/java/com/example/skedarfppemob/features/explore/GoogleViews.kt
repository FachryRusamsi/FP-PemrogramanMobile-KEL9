package com.example.skedarfppemob.features.explore

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.skedarfppemob.data.GoogleExtras
import com.example.skedarfppemob.data.GooglePhoto
import com.example.skedarfppemob.data.GoogleReview
import com.example.skedarfppemob.ui.components.RatingStars
import com.example.skedarfppemob.ui.components.openUrl
import com.example.skedarfppemob.ui.theme.Skena
import java.util.Locale

/** Galeri foto Google yang bisa digeser. */
@Composable
fun PhotoGallery(photos: List<GooglePhoto>) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(photos) { ph ->
            Box(Modifier.size(width = 150.dp, height = 110.dp).clip(RoundedCornerShape(16.dp)).background(Skena.SurfaceHigh)) {
                AsyncImage(model = ph.url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                ph.author?.let {
                    Text(
                        "📷 $it", color = Color.White, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xAA000000)))).padding(6.dp),
                    )
                }
            }
        }
    }
}

/** Rating Google untuk tempat yang datanya dari OSM / hasil spill (dicocokkan otomatis). */
@Composable
fun GoogleRatingLine(g: GoogleExtras) {
    val r = g.rating ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(String.format(Locale.forLanguageTag("id"), "%.1f", r), color = Skena.TextPrimary, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.width(4.dp))
        RatingStars(r)
        Text(
            "  ${g.ratingCount?.let { "(${String.format(Locale.forLanguageTag("id"), "%,d", it)}) " } ?: ""}di Google",
            color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** Ulasan terbaru dari Google Maps + tautan ke halaman Google Maps-nya. */
@Composable
fun GoogleReviews(g: GoogleExtras) {
    val ctx = LocalContext.current
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("GOOGLE", color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            g.mapsUrl?.let { url ->
                Text(
                    "Maps ↗", color = Skena.Cafe, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { ctx.openUrl(url) }.padding(4.dp),
                )
            }
        }
        if (g.reviews.isEmpty()) {
            Text("Belum ada ulasan.", color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
        }
        g.reviews.forEachIndexed { i, r ->
            ReviewItem(r)
            if (i < g.reviews.lastIndex) HorizontalDivider(color = Skena.Outline)
        }
    }
}

@Composable
private fun ReviewItem(r: GoogleReview) {
    val ctx = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().animateContentSize().clickable { expanded = !expanded }.padding(vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(Skena.SurfaceHigh), contentAlignment = Alignment.Center) {
                if (r.authorPhoto != null) AsyncImage(model = r.authorPhoto, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Text(r.author.take(1).uppercase(), color = Skena.TextSecondary, style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    r.author, color = Skena.TextPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1,
                    modifier = if (r.authorUri != null) Modifier.clickable { ctx.openUrl(r.authorUri) } else Modifier,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (r.rating > 0) RatingStars(r.rating.toDouble(), 11.dp)
                    r.relativeTime?.let { Text("  $it", color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            r.text, color = Skena.TextSecondary, style = MaterialTheme.typography.bodySmall,
            maxLines = if (expanded) Int.MAX_VALUE else 4, overflow = TextOverflow.Ellipsis,
        )
    }
}
