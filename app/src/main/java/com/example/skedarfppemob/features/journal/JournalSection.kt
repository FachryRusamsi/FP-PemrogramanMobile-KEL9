package com.example.skedarfppemob.features.journal

import com.example.skedarfppemob.ui.components.glass
import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.StarHalf
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.skedarfppemob.core.rememberHaptics
import com.example.skedarfppemob.data.Format
import com.example.skedarfppemob.features.explore.fieldColors
import com.example.skedarfppemob.model.PlaceLog
import com.example.skedarfppemob.ui.theme.Skena
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil

typealias LogChange = ((PlaceLog) -> PlaceLog) -> Unit

/**
 * Bagian "Jurnal kamu" di detail tempat — ala Letterboxd:
 * rating bintang (bisa setengah), ♥ favorit, 🔖 mau dicoba, tanggal kunjungan,
 * menu favorit, dan ulasan singkat. Semua tersimpan otomatis kecuali ulasan (tombol Simpan).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JournalSection(placeId: String, log: PlaceLog?, onChange: LogChange) {
    val haptics = rememberHaptics()
    val ctx = LocalContext.current

    Column(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(20.dp)).padding(16.dp)
    ) {
        Text("JURNAL", color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(8.dp))

        // ---- Rating + ♥ + 🔖 ----
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                StarRatingInput(
                    rating = log?.rating,
                    onRate = { r -> haptics.tick(); onChange { it.copy(rating = r) } },
                )
                log?.rating?.let {
                    Text("${formatRating(it)} • ${ratingWord(it)}", color = Skena.Star, style = MaterialTheme.typography.bodySmall)
                }
            }
            ToggleIcon(
                on = log?.liked == true, onIcon = Icons.Rounded.Favorite, offIcon = Icons.Rounded.FavoriteBorder,
                color = Skena.Gigs, label = "Suka",
            ) { haptics.click(); onChange { it.copy(liked = !it.liked) } }
            Spacer(Modifier.width(4.dp))
            ToggleIcon(
                on = log?.wantToGo == true, onIcon = Icons.Rounded.Bookmark, offIcon = Icons.Rounded.BookmarkBorder,
                color = Skena.Moment, label = "Mau",
            ) { haptics.click(); onChange { it.copy(wantToGo = !it.wantToGo) } }
        }

        // ---- Tanggal kunjungan ----
        Spacer(Modifier.height(12.dp))
        val visited = log?.visitedAt
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Skena.SurfaceHigh)
                .clickable {
                    if (visited == null) {
                        haptics.click()
                        // Sudah ke sini -> otomatis keluar dari "mau dicoba".
                        onChange { it.copy(visitedAt = System.currentTimeMillis(), wantToGo = false) }
                    } else {
                        val cal = Calendar.getInstance().apply { timeInMillis = visited }
                        DatePickerDialog(ctx, { _, y, m, d ->
                            val t = Calendar.getInstance().apply { set(y, m, d, 12, 0, 0) }.timeInMillis
                            onChange { it.copy(visitedAt = t) }
                        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).apply {
                            datePicker.maxDate = System.currentTimeMillis()
                        }.show()
                    }
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.CalendarMonth, null, tint = if (visited != null) Skena.Spill else Skena.TextMuted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                if (visited != null) Format.eventDate(visited, hasTime = false) else "Sudah ke sini?",
                color = if (visited != null) Skena.TextPrimary else Skena.TextSecondary,
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
            )
            if (visited != null) Icon(
                Icons.Rounded.Close, "Hapus tanggal", tint = Skena.TextMuted,
                modifier = Modifier.size(18.dp).clickable { onChange { it.copy(visitedAt = null) } },
            )
        }

        // ---- Menu favorit ----
        Spacer(Modifier.height(14.dp))
        Text("MENU FAV", color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(6.dp))
        val menu = log?.favMenu.orEmpty()
        if (menu.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                menu.forEach { item ->
                    MenuChip(item) { onChange { it.copy(favMenu = it.favMenu - item) } }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        var newItem by remember(placeId) { mutableStateOf("") }
        fun addItem() {
            val t = newItem.trim().take(40)
            if (t.isEmpty() || menu.any { it.equals(t, ignoreCase = true) } || menu.size >= 10) return
            haptics.tick()
            onChange { it.copy(favMenu = it.favMenu + t) }
            newItem = ""
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newItem, onValueChange = { newItem = it },
                placeholder = { Text("Tambah menu", color = Skena.TextMuted) },
                singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { addItem() }),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.Rounded.Add, "Tambah menu", tint = Color.White,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (newItem.isNotBlank()) Skena.Spill else Skena.SurfaceHigh)
                    .clickable { addItem() }.padding(10.dp),
            )
        }

        // ---- Ulasan ----
        Spacer(Modifier.height(14.dp))
        Text("ULASAN", color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(6.dp))
        val saved = log?.review.orEmpty()
        var review by remember(placeId, saved) { mutableStateOf(saved) }
        OutlinedTextField(
            value = review, onValueChange = { review = it.take(500) },
            placeholder = { Text("Tulis ulasan", color = Skena.TextMuted) },
            minLines = 2, colors = fieldColors(), shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        if (review.trim() != saved) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    haptics.success()
                    val text = review.trim().ifBlank { null }
                    onChange { it.copy(review = text) }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Skena.Spill, contentColor = Color.Black),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.align(Alignment.End),
            ) { Text("Simpan") }
        }
    }
}

/** 5 bintang yang bisa diketuk atau digeser. Ketuk bagian kiri bintang = setengah. Ketuk nilai yang sama = hapus. */
@Composable
fun StarRatingInput(rating: Float?, onRate: (Float?) -> Unit, starSize: Dp = 34.dp) {
    val current by rememberUpdatedState(rating)
    val rate by rememberUpdatedState(onRate)
    var dragValue by remember { mutableStateOf<Float?>(null) }
    val shown = dragValue ?: rating ?: 0f

    fun valueAt(x: Float, width: Int): Float {
        val raw = x / (width / 5f)
        return (ceil(raw * 2f) / 2f).coerceIn(0.5f, 5f)
    }

    Row(
        Modifier
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val v = valueAt(pos.x, size.width)
                    rate(if (v == current) null else v)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { pos -> dragValue = valueAt(pos.x, size.width) },
                    onHorizontalDrag = { change, _ ->
                        val v = valueAt(change.position.x, size.width)
                        if (v != dragValue) dragValue = v
                    },
                    onDragEnd = { dragValue?.let { rate(it) }; dragValue = null },
                    onDragCancel = { dragValue = null },
                )
            }
    ) {
        RatingIcons(shown, starSize, Skena.Star, Skena.TextMuted)
    }
}

/** Bintang statis (untuk daftar di Arsip). */
@Composable
fun RatingIcons(rating: Float, size: Dp, color: Color = Skena.Star, emptyColor: Color = Color.Transparent) {
    Row {
        for (i in 1..5) {
            val icon = when {
                rating >= i -> Icons.Rounded.Star
                rating >= i - 0.5f -> Icons.AutoMirrored.Rounded.StarHalf
                else -> Icons.Rounded.StarOutline
            }
            val tint = if (rating >= i - 0.5f) color else emptyColor
            if (tint != Color.Transparent) Icon(icon, null, tint = tint, modifier = Modifier.size(size))
        }
    }
}

@Composable
private fun ToggleIcon(
    on: Boolean,
    onIcon: androidx.compose.ui.graphics.vector.ImageVector,
    offIcon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    label: String,
    onClick: () -> Unit,
) {
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(if (on) onIcon else offIcon, label, tint = if (on) color else Skena.TextSecondary, modifier = Modifier.size(26.dp))
        Text(label, color = if (on) color else Skena.TextMuted, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun MenuChip(text: String, onRemove: (() -> Unit)? = null) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Skena.Spill.copy(alpha = 0.14f))
            .padding(start = 10.dp, end = if (onRemove != null) 6.dp else 10.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🍽 $text", color = Skena.Spill, style = MaterialTheme.typography.labelMedium)
        if (onRemove != null) {
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.Close, "Hapus", tint = Skena.Spill, modifier = Modifier.size(14.dp).clickable(onClick = onRemove))
        }
    }
}

fun formatRating(r: Float): String = String.format(Locale.forLanguageTag("id"), "%.1f", r)

fun ratingWord(r: Float): String = when {
    r <= 1f -> "Zonk"
    r <= 2f -> "Kurang"
    r <= 3f -> "Lumayan"
    r <= 4f -> "Enak"
    else -> "Wajib balik!"
}
