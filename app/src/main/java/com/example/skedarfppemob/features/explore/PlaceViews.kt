package com.example.skedarfppemob.features.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.skedarfppemob.data.Format
import com.example.skedarfppemob.data.GoogleExtras
import com.example.skedarfppemob.features.Nearby
import com.example.skedarfppemob.features.journal.JournalSection
import com.example.skedarfppemob.features.journal.LogChange
import com.example.skedarfppemob.model.PlaceLog
import com.example.skedarfppemob.model.Band
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceType
import com.example.skedarfppemob.ui.components.OpenBadge
import com.example.skedarfppemob.ui.components.RatingLine
import com.example.skedarfppemob.ui.components.SoftChip
import com.example.skedarfppemob.ui.components.Tag
import com.example.skedarfppemob.ui.components.accentColor
import com.example.skedarfppemob.ui.components.dial
import com.example.skedarfppemob.ui.components.emoji
import com.example.skedarfppemob.ui.components.openDirections
import com.example.skedarfppemob.ui.components.openUrl
import com.example.skedarfppemob.ui.components.typeLabel
import com.example.skedarfppemob.ui.theme.Skena
import java.util.Locale

/** Kartu ringkas untuk carousel di atas peta. */
@Composable
fun PlaceCard(item: Nearby, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = item.place
    val accent = p.accentColor()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Skena.Surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) accent else Skena.Outline, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Thumb(p, size = 44)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    p.gig?.title ?: p.name,
                    color = Skena.TextPrimary, style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (p.gig != null) "@ ${p.name}" else (p.category ?: p.typeLabel()),
                    color = Skena.TextSecondary, style = MaterialTheme.typography.bodySmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Tag(p.typeLabel(), accent)
            OpenBadge(p.isOpen)
            Spacer(Modifier.weight(1f))
            Text(Format.distance(item.distance), color = Skena.TextPrimary, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(8.dp))
        when {
            p.gig != null -> Text(
                "${p.gig.dateLabel} • ${p.gig.lineup.size} band",
                color = accent, style = MaterialTheme.typography.labelMedium, maxLines = 1,
            )
            p.rating != null -> RatingLine(p, compact = true)
            else -> Text(
                p.amenities.take(3).joinToString(" · "),
                color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1,
            )
        }
    }
}

@Composable
fun Thumb(p: Place, size: Int) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape((size / 3.5).dp)).background(p.accentColor().copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        if (p.photoUrl != null) {
            AsyncImage(model = p.photoUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(p.emoji(), style = MaterialTheme.typography.titleLarge)
        }
    }
}

/** Isi bottom sheet detail tempat / acara. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaceDetail(
    item: Nearby,
    bandInfo: Map<String, Band>,
    onRequestBands: (List<Band>) -> Unit,
    onCompass: () -> Unit,
    onMoment: () -> Unit,
    onDelete: (() -> Unit)?,
    log: PlaceLog? = null,
    onLogChange: LogChange? = null,
    google: GoogleExtras? = null,
    onLoadGoogle: (() -> Unit)? = null,
    /** Slot ulasan komunitas (Firebase) — diisi oleh layar pemanggil. */
    community: (@Composable () -> Unit)? = null,
) {
    val p = item.place
    val ctx = LocalContext.current
    val accent = p.accentColor()

    LaunchedEffect(p.id) {
        p.gig?.lineup?.let(onRequestBands)
        onLoadGoogle?.invoke()
    }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    ) {
        // Hero
        Box(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(if (p.photoUrl != null) 190.dp else 110.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.55f), Skena.SurfaceHigh)))
        ) {
            if (p.photoUrl != null) {
                AsyncImage(model = p.photoUrl, contentDescription = p.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))))
            } else {
                Text(p.emoji(), style = MaterialTheme.typography.displaySmall, modifier = Modifier.align(Alignment.CenterEnd).padding(24.dp))
            }
            Row(Modifier.align(Alignment.BottomStart).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tag(p.typeLabel(), accent, filled = true)
                OpenBadge(p.isOpen)
            }
        }

        // Galeri foto Google (kalau fotonya lebih dari yang tampil di hero)
        google?.photos?.let { photos ->
            val extra = if (p.photoUrl != null) photos.drop(1) else photos
            if (extra.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                PhotoGallery(extra)
            }
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(16.dp))
            Text(p.gig?.title ?: p.name, color = Skena.TextPrimary, style = MaterialTheme.typography.headlineSmall)
            Text(
                listOfNotNull(if (p.gig != null) "@ ${p.name}" else null, p.category).joinToString(" • "),
                color = Skena.TextSecondary, style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (p.rating == null && google?.rating != null) {
                    GoogleRatingLine(google)
                } else if (p.type == PlaceType.COFFEE_SHOP || p.rating != null) {
                    RatingLine(p)
                    Format.price(p.priceLevel)?.let {
                        Text("  •  $it", color = Skena.TextSecondary, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                listOfNotNull(Format.distance(item.distance), Format.walkTime(item.distance)).joinToString(" • "),
                color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall,
            )

            // Aksi utama
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val pad = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                Button(
                    onClick = { ctx.openDirections(p) },
                    colors = ButtonDefaults.buttonColors(containerColor = Skena.Accent),
                    shape = RoundedCornerShape(14.dp), contentPadding = pad,
                    modifier = Modifier.weight(1f),
                ) { Icon(Icons.Rounded.Directions, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Rute", maxLines = 1) }
                OutlinedButton(onClick = onCompass, shape = RoundedCornerShape(14.dp), contentPadding = pad, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Explore, null, Modifier.size(18.dp), tint = Skena.TextPrimary); Spacer(Modifier.width(6.dp)); Text("Kompas", color = Skena.TextPrimary, maxLines = 1)
                }
                OutlinedButton(onClick = onMoment, shape = RoundedCornerShape(14.dp), contentPadding = pad, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.CameraAlt, null, Modifier.size(18.dp), tint = Skena.Moment); Spacer(Modifier.width(6.dp)); Text("Momen", color = Skena.TextPrimary, maxLines = 1)
                }
            }

            (p.description ?: google?.summary)?.let {
                Spacer(Modifier.height(16.dp))
                Text(it, color = Skena.TextSecondary, style = MaterialTheme.typography.bodyMedium)
            }

            // Jurnal pribadi: rating, ♥, menu favorit, ulasan
            if (onLogChange != null) {
                Spacer(Modifier.height(18.dp))
                JournalSection(placeId = p.id, log = log, onChange = onLogChange)
            }

            if (community != null) {
                Spacer(Modifier.height(18.dp))
                community()
            }

            // Gigs
            p.gig?.let { g ->
                Spacer(Modifier.height(20.dp))
                InfoRow(Icons.Rounded.Schedule, g.dateLabel, g.startEpochMillis?.let { Format.relativeDay(it) })
                g.priceLabel?.let { InfoRow(Icons.Rounded.ConfirmationNumber, it, "Harga tiket") }
                Spacer(Modifier.height(16.dp))
                Text("LINEUP", color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.height(8.dp))
                g.lineup.forEachIndexed { i, b ->
                    val band = bandInfo[b.name.lowercase(Locale.ROOT)] ?: b
                    BandRow(i + 1, band, loading = !bandInfo.containsKey(b.name.lowercase(Locale.ROOT)) && b.origin == null)
                    if (i < g.lineup.lastIndex) HorizontalDivider(color = Skena.Outline)
                }
                g.ticketUrl?.let { url ->
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { ctx.openUrl(url) },
                        colors = ButtonDefaults.buttonColors(containerColor = Skena.Gigs),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Icon(Icons.Rounded.ConfirmationNumber, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Tiket") }
                }
            }

            val amenities = (p.amenities + google?.amenities.orEmpty()).distinct()
            if (amenities.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    amenities.forEach { SoftChip(it) }
                }
            }

            if (google != null && (google.reviews.isNotEmpty() || google.mapsUrl != null)) {
                Spacer(Modifier.height(18.dp))
                GoogleReviews(google)
            }

            Spacer(Modifier.height(18.dp))
            p.address?.let { InfoRow(Icons.Rounded.Place, it, null) }
            if (p.openingHours.isNotEmpty()) HoursBlock(p.openingHours)
            p.phone?.let { phone -> InfoRow(Icons.Rounded.Call, phone, null) { ctx.dial(phone) } }
            if (p.gig == null) p.website?.let { url -> InfoRow(Icons.Rounded.Language, url.removePrefix("https://").removePrefix("http://").trimEnd('/'), null) { ctx.openUrl(url) } }

            if (onDelete != null) {
                Spacer(Modifier.height(14.dp))
                TextButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, null, tint = Skena.Danger, modifier = Modifier.size(16.dp))
                    Text(" Hapus", color = Skena.Danger)
                }
            }
        }
    }
}

@Composable
private fun BandRow(index: Int, band: Band, loading: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(Skena.Gigs.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Text("$index", color = Skena.Gigs, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(band.name, color = Skena.TextPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            val extra = listOfNotNull(band.genre, band.formedYear?.let { "sejak $it" }).joinToString(" • ")
            band.origin?.let { Text("📍 $it", color = Skena.TextSecondary, style = MaterialTheme.typography.bodySmall) }
            if (extra.isNotBlank()) Text(extra, color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall)
        }
        if (loading) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = Skena.TextMuted)
        else band.originSource?.let { Text(it, color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall) }
    }
}

@Composable
private fun InfoRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, sub: String?, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Skena.TextSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(text, color = if (onClick != null) Skena.Cafe else Skena.TextPrimary, style = MaterialTheme.typography.bodyMedium)
            sub?.let { Text(it, color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun HoursBlock(lines: List<String>) {
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { expanded = !expanded }.padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Schedule, null, tint = Skena.TextSecondary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text("Jam buka", color = Skena.TextPrimary, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Icon(if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null, tint = Skena.TextMuted)
        }
        if (expanded) lines.forEach {
            Text(it, color = Skena.TextSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 32.dp, top = 4.dp))
        }
    }
}
