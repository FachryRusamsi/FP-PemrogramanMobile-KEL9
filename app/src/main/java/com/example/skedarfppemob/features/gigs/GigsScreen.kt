package com.example.skedarfppemob.features.gigs

import com.example.skedarfppemob.ui.components.Backdrop
import com.example.skedarfppemob.ui.components.glass
import com.example.skedarfppemob.ui.components.ChromeTitle
import com.example.skedarfppemob.ui.components.rememberAuroraTime
import com.example.skedarfppemob.ui.components.aurora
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.skedarfppemob.data.Format
import com.example.skedarfppemob.features.Nearby
import com.example.skedarfppemob.features.SkenaViewModel
import com.example.skedarfppemob.features.community.CommunitySection
import com.example.skedarfppemob.features.community.PublicProfileSheet
import com.example.skedarfppemob.features.explore.PlaceDetail
import com.example.skedarfppemob.features.explore.Thumb
import com.example.skedarfppemob.model.Band
import com.example.skedarfppemob.model.DataSource
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.ui.components.EmptyState
import com.example.skedarfppemob.ui.components.SectionTitle
import com.example.skedarfppemob.ui.components.Tag
import com.example.skedarfppemob.ui.theme.Skena
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GigsScreen(
    vm: SkenaViewModel,
    onCompass: (Place) -> Unit,
    onMoment: (Place) -> Unit,
) {
    val gigs by vm.upcomingGigs.collectAsStateWithLifecycle()
    val nearby by vm.nearby.collectAsStateWithLifecycle()
    val bandInfo by vm.bandInfo.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    var profileUid by remember { mutableStateOf<String?>(null) }
    val googleData by vm.google.collectAsStateWithLifecycle()
    val loadState by vm.loadState.collectAsStateWithLifecycle()
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }

    val venues = nearby.filter { it.place.isVenueOnly }.take(15)

    LazyColumn(
        Modifier.fillMaxSize().aurora(rememberAuroraTime(), height = 520.dp, style = Backdrop.GIGS),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.statusBarsPadding().padding(top = 8.dp, bottom = 4.dp)) {
                ChromeTitle("gigs.")
            }
        }

        if (gigs.isEmpty()) {
            item {
                if (loadState.loading) {
                    Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), color = Skena.Gigs, strokeWidth = 2.dp)
                    }
                } else {
                    EmptyState("🎸", "Belum ada gigs")
                }
            }
        } else {
            val grouped = gigs.groupBy { g -> g.place.gig?.startEpochMillis?.let { dayKey(it) } ?: "Tanggal menyusul" }
            grouped.forEach { (day, list) ->
                item(key = "h$day") {
                    Text(day.uppercase(), color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp))
                }
                items(list, key = { it.place.id }) { item ->
                    GigCard(item, bandInfo) { detailId = item.place.id }
                }
            }
        }

        if (venues.isNotEmpty()) {
            item { Spacer(Modifier.height(8.dp)); SectionTitle("Venue") }
            items(venues, key = { "v" + it.place.id }) { v ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Skena.Surface)
                        .clickable { detailId = v.place.id }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Thumb(v.place, 40)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(v.place.name, color = Skena.TextPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(v.place.category ?: "Venue", color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(Format.distance(v.distance), color = Skena.TextSecondary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    val detail = nearby.firstOrNull { it.place.id == detailId }
    if (detail != null) {
        ModalBottomSheet(onDismissRequest = { detailId = null }, containerColor = Skena.Bg) {
            PlaceDetail(
                item = detail, bandInfo = bandInfo, onRequestBands = vm::enrichBands,
                onCompass = { detailId = null; onCompass(detail.place) },
                onMoment = { detailId = null; onMoment(detail.place) },
                onDelete = if (vm.canDelete(detail.place)) ({ vm.deleteCommunity(detail.place); detailId = null }) else null,
                community = { CommunitySection(vm, detail.place) { profileUid = it } },
                log = logs[detail.place.id],
                onLogChange = { change -> vm.updateLog(detail.place, change) },
                google = googleData[detail.place.id],
                onLoadGoogle = { vm.loadGoogle(detail.place) },
            )
        }
    }

    profileUid?.let { uid ->
        ModalBottomSheet(onDismissRequest = { profileUid = null }, containerColor = Skena.Bg) {
            PublicProfileSheet(vm, uid)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GigCard(item: Nearby, bandInfo: Map<String, Band>, onClick: () -> Unit) {
    val p = item.place
    val g = p.gig ?: return
    Row(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(20.dp)).clickable(onClick = onClick).padding(14.dp)
    ) {
        // Blok tanggal
        Column(
            Modifier.width(54.dp).clip(RoundedCornerShape(14.dp)).background(Skena.Gigs.copy(alpha = 0.14f)).padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val e = g.startEpochMillis
            Text(e?.let { fmt("MMM", it).uppercase() } ?: "TBA", color = Skena.Gigs, style = MaterialTheme.typography.labelSmall)
            Text(e?.let { fmt("d", it) } ?: "—", color = Skena.TextPrimary, style = MaterialTheme.typography.headlineSmall)
            Text(e?.let { Format.clock(it) } ?: "", color = Skena.TextSecondary, style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(g.title, color = Skena.TextPrimary, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("@ ${p.name} • ${Format.distance(item.distance)}", color = Skena.TextSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                g.lineup.take(4).forEach { b ->
                    val band = bandInfo[b.name.lowercase(Locale.ROOT)] ?: b
                    val city = band.origin?.substringBefore(',')
                    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Skena.SurfaceHigh).padding(horizontal = 8.dp, vertical = 4.dp)) {
                        Text(
                            if (city != null) "${band.name} · $city" else band.name,
                            color = Skena.TextPrimary, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                        )
                    }
                }
                if (g.lineup.size > 4) Text("+${g.lineup.size - 4}", color = Skena.TextMuted, style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                g.startEpochMillis?.let { Tag(Format.relativeDay(it).uppercase(), Skena.Gigs) }
                g.priceLabel?.let { Tag(it, Skena.Success) }
                if (p.source == DataSource.COMMUNITY) Tag("KOMUNITAS", Skena.Venue)
            }
        }
    }
}

private fun fmt(pattern: String, epoch: Long) = SimpleDateFormat(pattern, Locale.forLanguageTag("id")).format(Date(epoch))
private fun dayKey(epoch: Long): String {
    val rel = Format.relativeDay(epoch)
    val full = fmt("EEEE, d MMMM", epoch)
    return if (rel.any { it.isDigit() } && !rel.contains("hari")) full else "$rel • $full"
}
