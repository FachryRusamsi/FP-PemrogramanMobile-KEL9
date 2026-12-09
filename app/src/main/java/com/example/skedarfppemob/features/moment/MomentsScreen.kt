package com.example.skedarfppemob.features.moment

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.skedarfppemob.data.Format
import com.example.skedarfppemob.features.SkenaViewModel
import com.example.skedarfppemob.model.Moment
import com.example.skedarfppemob.model.PlaceType
import com.example.skedarfppemob.ui.components.EmptyState
import com.example.skedarfppemob.ui.components.Tag
import com.example.skedarfppemob.ui.theme.Skena
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

@Composable
fun MomentsScreen(vm: SkenaViewModel, onCapture: () -> Unit) {
    val moments by vm.moments.collectAsStateWithLifecycle()
    val streak by vm.streakCount.collectAsStateWithLifecycle()
    val postedToday by vm.postedToday.collectAsStateWithLifecycle()
    var toDelete by remember { mutableStateOf<Moment?>(null) }
    val ctx = LocalContext.current

    LaunchedEffect(Unit) { vm.startLocationUpdates() }

    Box(Modifier.fillMaxSize().background(Skena.Bg)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(Modifier.statusBarsPadding().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("skena hari ini.", color = Skena.TextPrimary, style = MaterialTheme.typography.headlineMedium)
                        Text(Format.fullDate(System.currentTimeMillis()), color = Skena.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(
                        Modifier.clip(RoundedCornerShape(50)).background(if (streak > 0) Skena.AccentSoft else Skena.Surface)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.LocalFireDepartment, null, tint = if (streak > 0) Skena.Accent else Skena.TextMuted, modifier = Modifier.size(18.dp))
                        Text(" $streak hari", color = if (streak > 0) Skena.Accent else Skena.TextMuted, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            item { TodayCard(postedToday, onCapture) }

            if (moments.isEmpty()) {
                item {
                    EmptyState(
                        "📸", "Belum ada momen",
                        "Jepret kamera depan & belakang sekaligus di cafe atau gigs favoritmu. Momen tersimpan lengkap dengan lokasinya dan muncul di peta.",
                    )
                }
            } else {
                items(moments, key = { it.id }) { m ->
                    MomentCard(
                        m,
                        onDelete = { toDelete = m },
                        onSave = {
                            vm.exportMoment(m) { ok ->
                                Toast.makeText(ctx, if (ok) "Tersimpan di Galeri › Pictures/SKEDAR" else "Gagal menyimpan ke galeri", Toast.LENGTH_SHORT).show()
                            }
                        },
                    )
                }
            }
        }
    }

    toDelete?.let { m ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            containerColor = Skena.Surface,
            title = { Text("Hapus momen?", color = Skena.TextPrimary) },
            text = { Text("Foto momen ini akan dihapus permanen dari aplikasi.", color = Skena.TextSecondary) },
            confirmButton = { TextButton(onClick = { vm.deleteMoment(m); toDelete = null }) { Text("Hapus", color = Skena.Danger) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Batal", color = Skena.TextSecondary) } },
        )
    }
}

@Composable
private fun TodayCard(postedToday: Boolean, onCapture: () -> Unit) {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) {
        in 4..10 -> "Ngopi pagi dulu?"
        in 11..14 -> "Makan siang di mana nih?"
        in 15..17 -> "Sore-sore enaknya nongkrong."
        else -> "Malam ini nonton gigs?"
    }
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Skena.Accent, Skena.Gigs)))
            .clickable(onClick = onCapture).padding(20.dp)
    ) {
        Column {
            Text(if (postedToday) "Momen lagi? ⚡" else "⚡ Waktunya momen!", color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                if (postedToday) "Streak hari ini aman. Tambah momen lain kapan aja." else "$greeting Jepret depan + belakang buat jaga streak.",
                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.3f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.CameraAlt, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(18.dp))
                Text("  Buka kamera", color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun MomentCard(m: Moment, onDelete: () -> Unit, onSave: () -> Unit) {
    val image by produceState<ImageBitmap?>(null, m.filePath) {
        value = withContext(Dispatchers.IO) {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeFile(m.filePath, opts)?.asImageBitmap()
        }
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Skena.Surface)
            .border(1.dp, Skena.Outline, RoundedCornerShape(24.dp))
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(Skena.AccentSoft),
                contentAlignment = Alignment.Center,
            ) { Text(if (m.placeType == PlaceType.GIGS) "🎸" else if (m.placeType == PlaceType.COFFEE_SHOP) "☕" else "📍") }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(m.placeName ?: "Tanpa tempat", color = Skena.TextPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${Format.timeAgo(m.timestamp)} • ${Format.clock(m.timestamp)}", color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall)
            }
            Tag(if (m.frontFirst) "DEPAN DULU" else "BELAKANG DULU", Skena.Moment)
        }
        Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f).background(Skena.SurfaceHigh)) {
            image?.let { Image(it, m.caption ?: "Momen", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        }
        Row(Modifier.padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                m.caption ?: "",
                color = Skena.TextPrimary, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
            TextButton(onClick = onSave) { Icon(Icons.Rounded.Download, "Simpan ke galeri", tint = Skena.TextSecondary) }
            TextButton(onClick = onDelete) { Icon(Icons.Rounded.DeleteOutline, "Hapus", tint = Skena.TextSecondary) }
        }
    }
}
