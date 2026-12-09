package com.example.skedarfppemob.features.moment

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.skedarfppemob.data.Format
import com.example.skedarfppemob.features.PlaceFilter
import com.example.skedarfppemob.features.SkenaViewModel
import com.example.skedarfppemob.features.explore.FilterPill
import com.example.skedarfppemob.features.explore.Thumb
import com.example.skedarfppemob.features.explore.matches
import com.example.skedarfppemob.features.map.SkenaMap
import com.example.skedarfppemob.features.map.SkenaMapController
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.ui.components.RatingLine
import com.example.skedarfppemob.ui.components.accentColor
import com.example.skedarfppemob.ui.components.typeLabel
import com.example.skedarfppemob.ui.theme.Skena
import kotlinx.coroutines.launch

/**
 * Pilih tempat untuk momen: semua opsi terdekat tampil sekaligus di peta mini
 * dan di daftar. Ketuk marker atau baris untuk memilih.
 */
@Composable
fun PlacePicker(vm: SkenaViewModel, selected: Place?, onPick: (Place?) -> Unit) {
    val nearby by vm.nearby.collectAsStateWithLifecycle()
    val location by vm.location.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf(PlaceFilter.ALL) }
    var current by remember { mutableStateOf(selected) }
    val options = remember(nearby, filter) { nearby.filter { it.matches(filter, "") }.take(25) }
    val mapController = remember { SkenaMapController() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    fun choose(p: Place) {
        current = p
        mapController.animateTo(p.latitude, p.longitude)
        val idx = options.indexOfFirst { it.place.id == p.id }
        if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
    }

    Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
        Text("Lagi di mana?", color = Skena.TextPrimary, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 20.dp))
        Text(
            "${options.size} opsi terdekat — semuanya ada di peta",
            color = Skena.TextSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf(PlaceFilter.ALL, PlaceFilter.CAFE, PlaceFilter.GIGS)) { f ->
                FilterPill(f.label, filter == f) { filter = f }
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(230.dp)
                .clip(RoundedCornerShape(22.dp)).border(1.dp, Skena.Outline, RoundedCornerShape(22.dp))
        ) {
            SkenaMap(
                places = options.map { it.place },
                selectedId = current?.id,
                userLocation = location,
                mapController = mapController,
                initialZoom = 15.5,
                modifier = Modifier.fillMaxWidth().height(230.dp),
                onPlaceClick = { choose(it) },
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            state = listState,
            modifier = Modifier.heightIn(max = 300.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(options, key = { it.place.id }) { item ->
                val p = item.place
                val isSel = current?.id == p.id
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(if (isSel) p.accentColor().copy(alpha = 0.14f) else Skena.Surface)
                        .border(1.dp, if (isSel) p.accentColor() else Skena.Outline, RoundedCornerShape(16.dp))
                        .clickable { choose(p) }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Thumb(p, 40)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.gig?.title ?: p.name, color = Skena.TextPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (p.rating != null) RatingLine(p, compact = true)
                        else Text("${p.typeLabel()} • ${p.category ?: p.source.label}", color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                    Text(Format.distance(item.distance), color = Skena.TextSecondary, style = MaterialTheme.typography.labelLarge)
                    if (isSel) {
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Rounded.CheckCircle, null, tint = p.accentColor(), modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Tanpa tempat",
                color = Skena.TextSecondary, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).border(1.dp, Skena.Outline, RoundedCornerShape(14.dp))
                    .clickable { onPick(null) }.padding(horizontal = 16.dp, vertical = 14.dp),
            )
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .background(if (current != null) Skena.Accent else Skena.SurfaceHigh)
                    .clickable(enabled = current != null) { onPick(current) }.padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    current?.let { "Pilih ${it.gig?.title ?: it.name}" } ?: "Pilih salah satu",
                    color = Skena.TextPrimary, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        }
    }
}
