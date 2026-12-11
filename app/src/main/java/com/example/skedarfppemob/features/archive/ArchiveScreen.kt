package com.example.skedarfppemob.features.archive

import com.example.skedarfppemob.ui.components.Backdrop
import com.example.skedarfppemob.ui.components.glass
import com.example.skedarfppemob.ui.components.ChromeTitle
import com.example.skedarfppemob.ui.components.rememberAuroraTime
import com.example.skedarfppemob.ui.components.aurora
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.skedarfppemob.core.rememberHaptics
import com.example.skedarfppemob.data.Format
import com.example.skedarfppemob.features.SkenaViewModel
import com.example.skedarfppemob.features.community.CommunitySection
import com.example.skedarfppemob.features.community.PublicProfileSheet
import com.example.skedarfppemob.features.explore.FilterPill
import com.example.skedarfppemob.features.journal.JournalSection
import com.example.skedarfppemob.features.journal.MenuChip
import com.example.skedarfppemob.features.journal.RatingIcons
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceLog
import com.example.skedarfppemob.model.PlaceType
import com.example.skedarfppemob.ui.components.EmptyState
import com.example.skedarfppemob.ui.components.Tag
import com.example.skedarfppemob.ui.components.accentColor
import com.example.skedarfppemob.ui.components.emoji
import com.example.skedarfppemob.ui.components.isSpilled
import com.example.skedarfppemob.ui.components.openDirections
import com.example.skedarfppemob.ui.components.typeLabel
import com.example.skedarfppemob.ui.theme.Skena
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class Shelf(val label: String) {
    SPILL("📍 Spill-anku"), DIARY("📓 Diary"), LIKED("♥ Favorit"), WANT("🔖 Mau dicoba")
}

/**
 * Arsip ala Letterboxd versi cafe: semua tempat yang kamu spill, diary kunjungan,
 * tempat favorit, dan daftar "mau dicoba". Data tersimpan permanen di HP.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveScreen(
    vm: SkenaViewModel,
    onCompass: (Place) -> Unit,
    onShowMap: () -> Unit,
) {
    val spilled by vm.spilledPlaces.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    val nearby by vm.nearby.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()

    var shelf by rememberSaveable { mutableStateOf(Shelf.SPILL) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var profileUid by remember { mutableStateOf<String?>(null) }

    val all = logs.values.toList()
    val diary = remember(logs) { all.filter { it.inDiary }.sortedByDescending { it.visitedAt ?: it.updatedAt } }
    val liked = remember(logs) { all.filter { it.liked }.sortedByDescending { it.rating ?: 0f } }
    val want = remember(logs) { all.filter { it.wantToGo }.sortedByDescending { it.updatedAt } }

    LazyColumn(
        Modifier.fillMaxSize().aurora(rememberAuroraTime(), style = Backdrop.ARCHIVE),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(Modifier.statusBarsPadding().padding(top = 8.dp)) {
                ChromeTitle("arsip.")
                Spacer(Modifier.height(12.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Shelf.entries.forEach { s -> FilterPill(s.label, selected = shelf == s) { shelf = s } }
                }
                Spacer(Modifier.height(4.dp))
            }
        }

        when (shelf) {
            Shelf.SPILL -> if (spilled.isEmpty()) item {
                EmptyState("📍", "Kosong")
            } else items(spilled, key = { it.id }) { p ->
                SpillRow(p, logs[p.id]) { openId = p.id }
            }

            Shelf.DIARY -> if (diary.isEmpty()) item {
                EmptyState("📓", "Kosong")
            } else {
                diary.groupBy { monthLabel(it.visitedAt ?: it.updatedAt) }.forEach { (month, entries) ->
                    item(key = "m-$month") {
                        Text(month, color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp))
                    }
                    items(entries, key = { "d-" + it.placeId }) { l -> DiaryRow(l) { openId = l.placeId } }
                }
            }

            Shelf.LIKED -> if (liked.isEmpty()) item {
                EmptyState("♥", "Kosong")
            } else items(liked, key = { "l-" + it.placeId }) { l -> LogRow(l) { openId = l.placeId } }

            Shelf.WANT -> if (want.isEmpty()) item {
                EmptyState("🔖", "Kosong")
            } else items(want, key = { "w-" + it.placeId }) { l -> LogRow(l) { openId = l.placeId } }
        }
    }

    // ---------- Sheet detail ----------
    val id = openId
    if (id != null) {
        val place = spilled.firstOrNull { it.id == id }
            ?: nearby.firstOrNull { it.place.id == id }?.place
            ?: logs[id]?.toPlace()
        if (place != null) {
            ModalBottomSheet(
                onDismissRequest = { openId = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Skena.Bg,
            ) {
                ArchiveSheet(
                    place = place,
                    log = logs[id],
                    onLogChange = { change -> vm.updateLog(place, change) },
                    onShowMap = { openId = null; vm.requestFocus(place); onShowMap() },
                    onCompass = { openId = null; onCompass(place) },
                    onDelete = {
                        haptics.heavy()
                        if (vm.canDelete(place)) vm.deleteCommunity(place) else vm.deleteLog(place.id)
                        openId = null
                    },
                    ownSpill = vm.canDelete(place),
                    community = { CommunitySection(vm, place) { profileUid = it } },
                )
            }
        }
    }

    profileUid?.let { uid ->
        ModalBottomSheet(onDismissRequest = { profileUid = null }, containerColor = Skena.Bg) {
            PublicProfileSheet(vm, uid)
        }
    }
}

@Composable
private fun ArchiveSheet(
    place: Place,
    log: PlaceLog?,
    onLogChange: ((PlaceLog) -> PlaceLog) -> Unit,
    onShowMap: () -> Unit,
    onCompass: () -> Unit,
    onDelete: () -> Unit,
    ownSpill: Boolean,
    community: @Composable () -> Unit,
) {
    val ctx = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    val accent = place.accentColor()

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
            .padding(horizontal = 20.dp).padding(bottom = 20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EmojiBox(place.emoji(), accent, 52)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(place.gig?.title ?: place.name, color = Skena.TextPrimary, style = MaterialTheme.typography.titleLarge)
                Text(
                    listOfNotNull(if (place.gig != null) "@ ${place.name}" else null, place.category).joinToString(" • ").ifBlank { place.typeLabel() },
                    color = Skena.TextSecondary, style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Tag(place.typeLabel(), accent)
            place.createdAt?.let { Text("di-spill ${Format.timeAgo(it)}", color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall) }
            place.gig?.let { Text(it.dateLabel, color = Skena.Gigs, style = MaterialTheme.typography.bodySmall) }
        }
        place.description?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, color = Skena.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val pad = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
            Button(
                onClick = onShowMap, colors = ButtonDefaults.buttonColors(containerColor = Skena.Accent),
                shape = RoundedCornerShape(14.dp), contentPadding = pad, modifier = Modifier.weight(1f),
            ) { Icon(Icons.Rounded.Map, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Peta", maxLines = 1) }
            OutlinedButton(onClick = { ctx.openDirections(place) }, shape = RoundedCornerShape(14.dp), contentPadding = pad, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Directions, null, Modifier.size(18.dp), tint = Skena.TextPrimary); Spacer(Modifier.width(6.dp)); Text("Rute", color = Skena.TextPrimary, maxLines = 1)
            }
            OutlinedButton(onClick = onCompass, shape = RoundedCornerShape(14.dp), contentPadding = pad, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Explore, null, Modifier.size(18.dp), tint = Skena.TextPrimary); Spacer(Modifier.width(6.dp)); Text("Kompas", color = Skena.TextPrimary, maxLines = 1)
            }
        }

        Spacer(Modifier.height(16.dp))
        JournalSection(placeId = place.id, log = log, onChange = onLogChange)
        Spacer(Modifier.height(16.dp))
        community()

        if (ownSpill || log != null) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { confirmDelete = true }, modifier = Modifier.align(Alignment.End)) {
                Icon(Icons.Rounded.DeleteOutline, null, tint = Skena.Danger, modifier = Modifier.size(16.dp))
                Text(if (ownSpill) " Hapus spill" else " Hapus dari jurnal", color = Skena.Danger)
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Skena.Surface,
            title = { Text(if (ownSpill) "Hapus spill ini?" else "Hapus dari jurnal?", color = Skena.TextPrimary) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Hapus", color = Skena.Danger) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Batal", color = Skena.TextSecondary) } },
        )
    }
}

// ---------- Baris daftar ----------


@Composable
private fun SpillRow(p: Place, log: PlaceLog?, onClick: () -> Unit) {
    RowCard(onClick) {
        EmojiBox(p.emoji(), Skena.Spill, 46)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(p.gig?.title ?: p.name, color = Skena.TextPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    p.gig?.dateLabel ?: p.category,
                    p.createdAt?.let { "di-spill ${Format.timeAgo(it)}" },
                ).joinToString(" • "),
                color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            LogSummary(log)
        }
    }
}

/** Gaya diary Letterboxd: tanggal besar di kiri. */
@Composable
private fun DiaryRow(l: PlaceLog, onClick: () -> Unit) {
    val date = l.visitedAt ?: l.updatedAt
    RowCard(onClick) {
        Column(Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(SimpleDateFormat("d", ID).format(Date(date)), color = Skena.TextPrimary, style = MaterialTheme.typography.headlineSmall)
            Text(SimpleDateFormat("EEE", ID).format(Date(date)).uppercase(ID), color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("${typeEmoji(l)} ${l.placeName}", color = Skena.TextPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            LogSummary(l)
            l.review?.let {
                Text("“$it”", color = Skena.TextSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun LogRow(l: PlaceLog, onClick: () -> Unit) {
    RowCard(onClick) {
        EmojiBox(typeEmoji(l), logAccent(l), 46)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(l.placeName, color = Skena.TextPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            l.category?.let { Text(it, color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
            LogSummary(l)
        }
    }
}

/** Bintang + ♥ + menu favorit pertama, dalam satu baris kecil. */
@Composable
private fun LogSummary(l: PlaceLog?) {
    if (l == null) return
    if (l.rating == null && !l.liked && l.favMenu.isEmpty()) return
    Spacer(Modifier.height(4.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        l.rating?.let { RatingIcons(it, 13.dp) }
        if (l.liked) Icon(Icons.Rounded.Favorite, "Favorit", tint = Skena.Gigs, modifier = Modifier.size(13.dp))
        l.favMenu.firstOrNull()?.let { MenuChip(if (l.favMenu.size > 1) "$it +${l.favMenu.size - 1}" else it) }
    }
}

@Composable
private fun RowCard(onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun EmojiBox(emoji: String, color: Color, size: Int) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape((size / 3.5).dp)).background(color.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) { Text(emoji, style = MaterialTheme.typography.titleLarge) }
}

private val ID = Locale.forLanguageTag("id-ID")
private fun monthLabel(epoch: Long) = SimpleDateFormat("MMMM yyyy", ID).format(Date(epoch)).uppercase(ID)
private fun typeEmoji(l: PlaceLog) = if (l.placeType == PlaceType.COFFEE_SHOP) "☕" else "🎸"
private fun logAccent(l: PlaceLog) = when {
    l.spilled -> Skena.Spill
    l.placeType == PlaceType.COFFEE_SHOP -> Skena.Cafe
    else -> Skena.Gigs
}
