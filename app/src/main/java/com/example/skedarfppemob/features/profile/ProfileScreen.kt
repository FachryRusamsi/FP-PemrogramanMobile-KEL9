package com.example.skedarfppemob.features.profile

import com.example.skedarfppemob.ui.components.Backdrop
import com.example.skedarfppemob.ui.components.glass
import com.example.skedarfppemob.ui.components.ChromeTitle
import com.example.skedarfppemob.ui.components.rememberAuroraTime
import com.example.skedarfppemob.ui.components.aurora
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.skedarfppemob.data.Format
import com.example.skedarfppemob.features.SkenaViewModel
import com.example.skedarfppemob.features.community.CloudStatusChip
import com.example.skedarfppemob.features.community.ConnTab
import com.example.skedarfppemob.features.community.ConnectionsSheet
import com.example.skedarfppemob.features.community.SocialCounts
import com.example.skedarfppemob.features.settings.SettingsSheet
import com.example.skedarfppemob.model.CloudStatus
import com.example.skedarfppemob.features.community.PublicProfileSheet
import com.example.skedarfppemob.features.explore.fieldColors
import com.example.skedarfppemob.features.journal.RatingIcons
import com.example.skedarfppemob.model.DataSource
import com.example.skedarfppemob.model.Moment
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceType
import com.example.skedarfppemob.model.Profile
import com.example.skedarfppemob.model.VisitedPlace
import com.example.skedarfppemob.ui.theme.Skena
import com.example.skedarfppemob.ui.theme.SkenaBrush
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val ID = Locale.forLanguageTag("id-ID")

/** Profil: foto, statistik, kalender momen, dan tempat yang pernah dikunjungi. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    vm: SkenaViewModel,
    onShowMap: () -> Unit,
) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val moments by vm.moments.collectAsStateWithLifecycle()
    val streak by vm.streakCount.collectAsStateWithLifecycle()
    val visited by vm.visitedPlaces.collectAsStateWithLifecycle()
    val spilled by vm.spilledPlaces.collectAsStateWithLifecycle()
    val ctx = LocalContext.current

    var editing by rememberSaveable { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<List<Moment>?>(null) }
    var publicUid by remember { mutableStateOf<String?>(null) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var connTab by remember { mutableStateOf<ConnTab?>(null) }
    val social by vm.social.collectAsStateWithLifecycle()
    val cloudStatus by vm.cloudStatus.collectAsStateWithLifecycle()
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.setAvatarFromUri(uri) { ok ->
            if (!ok) Toast.makeText(ctx, "Foto gagal dibuka", Toast.LENGTH_SHORT).show()
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().aurora(rememberAuroraTime(), height = 560.dp, style = Backdrop.PROFILE),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ---------- Header + avatar ----------
        item {
            Column(
                Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    ChromeTitle("profil.", Modifier.weight(1f))
                    Icon(
                        Icons.Rounded.Settings, "Pengaturan", tint = Skena.TextSecondary,
                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(50)).background(Skena.Surface)
                            .clickable { settingsOpen = true }.padding(10.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                val pick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                Box {
                    DualAvatar(profile, 120.dp, Modifier.clip(CircleShape).border(3.dp, SkenaBrush.Aurora, CircleShape).clickable { pick() })
                    Icon(
                        Icons.Rounded.PhotoCamera, "Ganti foto profil", tint = Color.White,
                        modifier = Modifier.align(Alignment.BottomEnd).size(34.dp).clip(CircleShape)
                            .background(Skena.Accent).border(3.dp, Skena.Bg, CircleShape)
                            .clickable { pick() }.padding(7.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(profile.displayName, color = Skena.TextPrimary, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "@${profile.handle}", color = Skena.TextPrimary, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.glass(RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 5.dp),
                )
                if (profile.bio.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(profile.bio, color = Skena.TextSecondary, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                }
                if (cloudStatus is CloudStatus.Online) {
                    Spacer(Modifier.height(14.dp))
                    SocialCounts(
                        followers = social.followers.size, following = social.following.size,
                        friends = social.friends.size, requests = social.requests.size,
                    ) { connTab = it }
                }
                Spacer(Modifier.height(10.dp))
                CloudStatusChip(
                    status = cloudStatus,
                    onRetry = { vm.connectCloud() },
                    onOpenPublic = { publicUid = vm.myUid },
                )
            }
        }

        // ---------- Recap ala kartu party ----------
        item { RecapCard(moments = moments.size, streak = streak, visited = visited, spills = spilled.size) }

        // ---------- Kalender kenangan ----------
        item { MemoriesCalendar(moments) { viewing = it } }

        // ---------- Tempat yang pernah dikunjungi ----------
        if (visited.isNotEmpty()) {
            item {
                Text("DIKUNJUNGI", color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp))
            }
            items(visited, key = { it.key }) { v ->
                VisitedRow(v) {
                    val lat = v.latitude; val lng = v.longitude
                    if (lat != null && lng != null) {
                        vm.requestFocus(
                            Place(
                                id = v.placeId ?: v.key, name = v.name, type = v.type ?: PlaceType.COFFEE_SHOP,
                                latitude = lat, longitude = lng,
                                source = if (v.spilled) DataSource.COMMUNITY else DataSource.OSM,
                            )
                        )
                        onShowMap()
                    }
                }
            }
        }
    }

    if (editing) {
        ModalBottomSheet(
            onDismissRequest = { editing = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Skena.Bg,
        ) {
            EditProfileSheet(profile) { name, user, bio ->
                vm.updateProfile(name, user, bio)
                editing = false
            }
        }
    }

    publicUid?.let { uid ->
        ModalBottomSheet(onDismissRequest = { publicUid = null }, containerColor = Skena.Bg) {
            PublicProfileSheet(vm, uid) { tab -> publicUid = null; connTab = tab }
        }
    }

    connTab?.let { tab ->
        ModalBottomSheet(
            onDismissRequest = { connTab = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Skena.Bg,
        ) {
            ConnectionsSheet(vm, tab) { uid -> connTab = null; publicUid = uid }
        }
    }

    if (settingsOpen) {
        ModalBottomSheet(
            onDismissRequest = { settingsOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Skena.Bg,
        ) {
            SettingsSheet(
                vm,
                onEditProfile = { settingsOpen = false; editing = true },
                onConnections = { settingsOpen = false; connTab = ConnTab.FRIENDS },
            )
        }
    }

    viewing?.let { list ->
        MomentViewer(
            moments = list,
            onDismiss = { viewing = null },
            onUseAsAvatar = { m ->
                vm.setAvatarFromMoment(m) {}
                viewing = null
            },
        )
    }
}

// ---------- Kalender "Kenangan" ala BeReal Memories ----------

@Composable
private fun MemoriesCalendar(moments: List<Moment>, onOpen: (List<Moment>) -> Unit) {
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val month = Calendar.getInstance().apply { add(Calendar.MONTH, offset); set(Calendar.DAY_OF_MONTH, 1) }
    val y = month.get(Calendar.YEAR)
    val mo = month.get(Calendar.MONTH)
    val days = month.getActualMaximum(Calendar.DAY_OF_MONTH)
    val lead = (month.get(Calendar.DAY_OF_WEEK) + 5) % 7      // Senin = kolom pertama
    val today = Calendar.getInstance()
    val todayDay = if (today.get(Calendar.YEAR) == y && today.get(Calendar.MONTH) == mo) today.get(Calendar.DAY_OF_MONTH) else -1

    val byDay = remember(moments, y, mo) {
        val c = Calendar.getInstance()
        moments.filter { c.timeInMillis = it.timestamp; c.get(Calendar.YEAR) == y && c.get(Calendar.MONTH) == mo }
            .groupBy { c.timeInMillis = it.timestamp; c.get(Calendar.DAY_OF_MONTH) }
    }

    Column(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(20.dp)).padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                SimpleDateFormat("MMMM yyyy", ID).format(month.time), color = Skena.TextPrimary,
                style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f),
            )
            NavArrow(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, enabled = true) { offset-- }
            NavArrow(Icons.AutoMirrored.Rounded.KeyboardArrowRight, enabled = offset < 0) { offset++ }
        }
        Spacer(Modifier.height(8.dp))
        Row {
            listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").forEach {
                Text(it, color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(4.dp))
        val cells: List<Int?> = List(lead) { null } + (1..days).toList()
        cells.chunked(7).forEach { week ->
            Row {
                week.forEach { day -> DayCell(day, byDay[day], day == todayDay, onOpen) }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun RowScope.DayCell(day: Int?, list: List<Moment>?, isToday: Boolean, onOpen: (List<Moment>) -> Unit) {
    Box(
        Modifier.weight(1f).aspectRatio(0.78f).padding(2.dp).clip(RoundedCornerShape(10.dp))
            .then(if (isToday) Modifier.border(1.5.dp, Skena.Accent, RoundedCornerShape(10.dp)) else Modifier)
            .then(if (!list.isNullOrEmpty()) Modifier.clickable { onOpen(list.sortedBy { it.timestamp }) } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (day == null) return@Box
        val latest = list?.maxByOrNull { it.timestamp }
        if (list != null && latest != null) {
            val img = rememberImage(latest.filePath, 8)
            Box(Modifier.fillMaxSize().background(Skena.SurfaceHigh))
            img?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000)))))
            Text("$day", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.BottomStart).padding(4.dp))
            if (list.size > 1) Text(
                "${list.size}", color = Color.Black, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.TopEnd).padding(3.dp).clip(RoundedCornerShape(50)).background(Skena.Moment).padding(horizontal = 4.dp),
            )
        } else {
            Text("$day", color = if (isToday) Skena.Accent else Skena.TextMuted, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun NavArrow(icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Icon(
        icon, null, tint = if (enabled) Skena.TextPrimary else Skena.Outline,
        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(50))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier).padding(6.dp),
    )
}

// ---------- Tempat dikunjungi ----------

@Composable
private fun VisitedRow(v: VisitedPlace, onClick: () -> Unit) {
    val accent = when {
        v.spilled -> Skena.Spill
        v.type == PlaceType.GIGS -> Skena.Gigs
        else -> Skena.Cafe
    }
    Row(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp))
            .clickable(enabled = v.latitude != null, onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            val cover = rememberImage(v.coverMoment, 8)
            if (cover != null) Image(cover, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Text(if (v.type == PlaceType.GIGS) "🎸" else "☕", style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(v.name, color = Skena.TextPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    if (v.momentCount > 0) "${v.momentCount} momen" else null,
                    "terakhir ${Format.timeAgo(v.lastVisit)}",
                ).joinToString(" • "),
                color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1,
            )
            if (v.rating != null || v.liked) {
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    v.rating?.let { RatingIcons(it, 12.dp) }
                    if (v.liked) Icon(Icons.Rounded.Favorite, null, tint = Skena.Gigs, modifier = Modifier.size(12.dp))
                }
            }
        }
        if (v.spilled) Text("SPILL", color = Skena.Spill, style = MaterialTheme.typography.labelSmall)
    }
}

// ---------- Edit profil ----------

@Composable
private fun EditProfileSheet(profile: Profile, onSave: (String, String, String) -> Unit) {
    var name by remember { mutableStateOf(profile.name) }
    var user by remember { mutableStateOf(profile.username) }
    var bio by remember { mutableStateOf(profile.bio) }
    Column(
        Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp)
    ) {
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            name, { name = it.take(40) }, label = { Text("Nama") }, singleLine = true,
            colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            user, { user = it.take(24) }, label = { Text("Username") }, singleLine = true,
            prefix = { Text("@", color = Skena.TextMuted) },
            colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            bio, { bio = it.take(150) }, label = { Text("Bio") }, minLines = 2,
            colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = { onSave(name, user, bio) },
            colors = ButtonDefaults.buttonColors(containerColor = Skena.Accent),
            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp),
        ) { Text("Simpan") }
    }
}

// ---------- Lihat momen dari kalender ----------

@Composable
private fun MomentViewer(moments: List<Moment>, onDismiss: () -> Unit, onUseAsAvatar: (Moment) -> Unit) {
    var index by remember(moments) { mutableIntStateOf(0) }
    val m = moments[index.coerceIn(0, moments.lastIndex)]
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Skena.Surface)) {
            Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f).background(Skena.SurfaceHigh)) {
                rememberImage(m.filePath, 2)?.let { Image(it, m.caption, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                if (moments.size > 1) {
                    Text(
                        "${index + 1}/${moments.size}", color = Color.White, style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.5f)).padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Column(Modifier.padding(14.dp)) {
                Text(m.placeName ?: "Tanpa tempat", color = Skena.TextPrimary, style = MaterialTheme.typography.titleSmall)
                Text(Format.fullDate(m.timestamp) + " • " + Format.clock(m.timestamp), color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall)
                m.caption?.let { Text(it, color = Skena.TextSecondary, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp)) }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onUseAsAvatar(m) }) {
                        Icon(Icons.Rounded.AccountCircle, null, tint = Skena.Accent, modifier = Modifier.size(18.dp))
                        Text(" Foto profil", color = Skena.Accent)
                    }
                    Spacer(Modifier.weight(1f))
                    if (moments.size > 1) {
                        NavArrow(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, enabled = index > 0) { index-- }
                        NavArrow(Icons.AutoMirrored.Rounded.KeyboardArrowRight, enabled = index < moments.lastIndex) { index++ }
                    }
                }
            }
        }
    }
}
