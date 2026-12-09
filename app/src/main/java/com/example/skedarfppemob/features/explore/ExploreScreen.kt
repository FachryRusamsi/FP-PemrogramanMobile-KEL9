package com.example.skedarfppemob.features.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.skedarfppemob.features.Nearby
import com.example.skedarfppemob.features.PlaceFilter
import com.example.skedarfppemob.features.SkenaViewModel
import com.example.skedarfppemob.features.map.MapStyle
import com.example.skedarfppemob.features.map.SkenaMap
import com.example.skedarfppemob.features.map.SkenaMapController
import com.example.skedarfppemob.model.DataSource
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceType
import com.example.skedarfppemob.ui.components.IconCircle
import com.example.skedarfppemob.ui.theme.Skena
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint
import java.util.Locale

fun Nearby.matches(filter: PlaceFilter, query: String): Boolean {
    val p = place
    val okFilter = when (filter) {
        PlaceFilter.ALL -> true
        PlaceFilter.CAFE -> p.type == PlaceType.COFFEE_SHOP
        PlaceFilter.GIGS -> p.type == PlaceType.GIGS
        PlaceFilter.OPEN_NOW -> p.isOpen == true
        PlaceFilter.TOP_RATED -> (p.rating ?: 0.0) >= 4.0
    }
    if (!okFilter) return false
    if (query.isBlank()) return true
    val q = query.trim().lowercase(Locale.ROOT)
    return p.name.lowercase().contains(q) ||
        (p.gig?.title?.lowercase()?.contains(q) == true) ||
        (p.gig?.lineup?.any { it.name.lowercase().contains(q) } == true) ||
        (p.category?.lowercase()?.contains(q) == true)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    vm: SkenaViewModel,
    onCompass: (Place) -> Unit,
    onMoment: (Place) -> Unit,
) {
    val location by vm.location.collectAsStateWithLifecycle()
    val nearby by vm.nearby.collectAsStateWithLifecycle()
    val loadState by vm.loadState.collectAsStateWithLifecycle()
    val moments by vm.moments.collectAsStateWithLifecycle()
    val bandInfo by vm.bandInfo.collectAsStateWithLifecycle()

    var filter by rememberSaveable { mutableStateOf(PlaceFilter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    var mapStyle by rememberSaveable { mutableStateOf(MapStyle.DARK) }
    var addAt by remember { mutableStateOf<GeoPoint?>(null) }

    val visible = remember(nearby, filter, query) {
        nearby.filter { it.matches(filter, query) }
            .let { list -> if (filter == PlaceFilter.TOP_RATED) list.sortedByDescending { it.place.rating } else list }
            .take(80)
    }
    val mapController = remember { SkenaMapController() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp

    LaunchedEffect(Unit) { vm.startLocationUpdates() }

    // Filter diganti -> peta di-zoom ke hasilnya & carousel balik ke awal.
    // (Juga saat hasil baru datang setelah filter dipilih duluan.)
    var lastFit by remember { mutableStateOf(filter to visible.isNotEmpty()) }
    LaunchedEffect(filter, visible.isNotEmpty()) {
        val key = filter to visible.isNotEmpty()
        val filterChanged = filter != lastFit.first
        val resultsArrived = !lastFit.second && key.second && filter != PlaceFilter.ALL
        lastFit = key
        if (!filterChanged && !resultsArrived) return@LaunchedEffect
        if (visible.isNotEmpty()) listState.scrollToItem(0)
        val pts = visible.take(15).map { GeoPoint(it.place.latitude, it.place.longitude) } +
            listOfNotNull(location?.let { GeoPoint(it.latitude, it.longitude) })
        mapController.fitTo(pts)
    }

    // Carousel digeser -> pilih tempat & arahkan peta ke sana.
    LaunchedEffect(listState, visible) {
        var wasScrolling = false
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (wasScrolling && !scrolling) {
                    val item = visible.getOrNull(listState.firstVisibleItemIndex)
                    if (item != null && selectedId != item.place.id) {
                        selectedId = item.place.id
                        mapController.animateTo(item.place.latitude, item.place.longitude)
                    }
                }
                wasScrolling = scrolling
            }
    }

    fun select(p: Place) {
        selectedId = p.id
        mapController.animateTo(p.latitude, p.longitude)
        val idx = visible.indexOfFirst { it.place.id == p.id }
        if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
    }

    Box(Modifier.fillMaxSize().background(Skena.Bg)) {
        SkenaMap(
            places = visible.map { it.place },
            selectedId = selectedId,
            userLocation = location,
            moments = moments,
            style = mapStyle,
            mapController = mapController,
            modifier = Modifier.fillMaxSize(),
            onPlaceClick = { p -> if (selectedId == p.id) detailId = p.id else select(p) },
            onMapTap = { },
            onLongPress = { addAt = it },
        )

        // Gradien atas supaya teks tetap terbaca di atas peta.
        Box(
            Modifier.fillMaxWidth().height(200.dp)
                .background(Brush.verticalGradient(listOf(Skena.Bg.copy(alpha = 0.95f), Color.Transparent)))
        )

        // ---------- Header ----------
        Column(Modifier.statusBarsPadding().padding(top = 8.dp)) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Jelajah skena", color = Skena.TextPrimary, style = MaterialTheme.typography.headlineMedium)
                    val cafes = nearby.count { it.place.type == PlaceType.COFFEE_SHOP }
                    val gigs = nearby.count { it.place.gig != null }
                    val venues = nearby.count { it.place.isVenueOnly }
                    Text(
                        if (location == null) "Mencari lokasi GPS…" else "$cafes cafe • $gigs gigs • $venues venue di sekitarmu",
                        color = Skena.TextSecondary, style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "Live: " + listOfNotNull(
                            if (vm.hasGooglePlaces) DataSource.GOOGLE.label else DataSource.OSM.label,
                            if (vm.hasTicketmaster) DataSource.TICKETMASTER.label else null,
                            "MusicBrainz",
                        ).joinToString(" + "),
                        color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                    )
                }
                if (loadState.loading) {
                    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Skena.Accent)
                    }
                } else {
                    IconCircle(Icons.Rounded.Refresh, Skena.TextPrimary, Skena.SurfaceHigh) { vm.refresh() }
                }
            }
            Spacer(Modifier.height(12.dp))
            SearchBar(query, onChange = { query = it }, modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(Modifier.height(10.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PlaceFilter.entries.toList()) { f ->
                    FilterPill(f.label, selected = filter == f) { filter = f; selectedId = null }
                }
            }
            filterHint(filter, nearby)?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    it, color = Skena.TextSecondary, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(12.dp))
                        .background(Skena.Surface.copy(alpha = 0.92f)).padding(10.dp, 6.dp),
                )
            }
            loadState.message?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    it, color = Color.White, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(12.dp))
                        .background(Skena.Danger.copy(alpha = 0.85f)).clickable { vm.refresh() }.padding(10.dp, 6.dp),
                )
            }
        }

        // ---------- Bawah: tombol peta + carousel ----------
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            Column(
                Modifier.align(Alignment.End).padding(end = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FloatingCircle(Icons.Rounded.Layers) { mapStyle = if (mapStyle == MapStyle.DARK) MapStyle.STREET else MapStyle.DARK }
                FloatingCircle(Icons.Rounded.MyLocation, tint = Skena.Accent) {
                    location?.let { mapController.animateTo(it.latitude, it.longitude, 16.0) }
                }
            }
            if (visible.isEmpty()) {
                EmptyCard(
                    loading = loadState.loading || location == null,
                    message = emptyMessage(filter, query, nearby, vm.hasGooglePlaces),
                )
            } else {
                LazyRow(
                    state = listState,
                    flingBehavior = rememberSnapFlingBehavior(listState),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(bottom = 28.dp),
                ) {
                    itemsIndexed(visible, key = { _, it -> it.place.id }) { _, item ->
                        PlaceCard(
                            item = item,
                            selected = item.place.id == selectedId,
                            modifier = Modifier.width(screenWidth * 0.8f).shadow(12.dp, RoundedCornerShape(20.dp)),
                        ) {
                            if (selectedId == item.place.id) detailId = item.place.id else select(item.place)
                        }
                    }
                }
            }
        }
    }

    // ---------- Sheet detail ----------
    val detail = nearby.firstOrNull { it.place.id == detailId }
    if (detail != null) {
        ModalBottomSheet(
            onDismissRequest = { detailId = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
            containerColor = Skena.Bg,
        ) {
            PlaceDetail(
                item = detail,
                bandInfo = bandInfo,
                onRequestBands = vm::enrichBands,
                onCompass = { detailId = null; onCompass(detail.place) },
                onMoment = { detailId = null; onMoment(detail.place) },
                onDelete = if (detail.place.source == DataSource.COMMUNITY) ({ vm.deleteCommunity(detail.place); detailId = null }) else null,
            )
        }
    }

    // ---------- Sheet tambah ----------
    addAt?.let { point ->
        ModalBottomSheet(
            onDismissRequest = { addAt = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Skena.Bg,
        ) {
            val nearestVenue = nearby.map { it.place }
                .filter { it.type == PlaceType.GIGS }
                .minByOrNull { SkenaViewModel.distance(point.latitude, point.longitude, it.latitude, it.longitude) }
                ?.takeIf { SkenaViewModel.distance(point.latitude, point.longitude, it.latitude, it.longitude) < 150 }
            AddPlaceSheet(
                point = point,
                suggestedVenue = nearestVenue?.name,
                onSaveSpot = { name, desc -> vm.addCommunitySpot(name, desc, point.latitude, point.longitude); addAt = null },
                onSaveGig = { title, venue, start, lineup, genre, price, link ->
                    vm.addCommunityGig(title, venue, point.latitude, point.longitude, start, lineup, genre, price, link)
                    addAt = null
                    filter = PlaceFilter.GIGS
                },
                onCancel = { addAt = null },
            )
        }
    }
}

@Composable
private fun SearchBar(query: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(16.dp))
            .background(Skena.Surface).border(1.dp, Skena.Outline, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = Skena.TextMuted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text("Cari cafe, venue, atau band…", color = Skena.TextMuted, style = MaterialTheme.typography.bodyMedium)
            BasicTextField(
                value = query, onValueChange = onChange, singleLine = true,
                textStyle = TextStyle(color = Skena.TextPrimary, fontSize = 14.sp),
                cursorBrush = SolidColor(Skena.Accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) Icon(Icons.Rounded.Close, null, tint = Skena.TextMuted, modifier = Modifier.size(18.dp).clickable { onChange("") })
    }
}

@Composable
fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Color.White else Skena.TextSecondary,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Skena.Accent else Skena.Surface)
            .border(1.dp, if (selected) Skena.Accent else Skena.Outline, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun FloatingCircle(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color = Skena.TextPrimary, onClick: () -> Unit) {
    Box(Modifier.shadow(8.dp, RoundedCornerShape(50))) {
        IconCircle(icon, tint, Skena.Surface, size = 46.dp, onClick = onClick)
    }
}

@Composable
private fun EmptyCard(loading: Boolean, message: String) {
    Row(
        Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Skena.Surface).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Skena.Accent)
            Spacer(Modifier.width(14.dp))
            Text("Mengambil cafe & gigs di sekitarmu secara live…", color = Skena.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        } else {
            Text(message, color = Skena.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Keterangan kecil di bawah filter, supaya jelas filter ini bergantung pada data apa. */
private fun filterHint(filter: PlaceFilter, nearby: List<Nearby>): String? = when (filter) {
    PlaceFilter.OPEN_NOW -> {
        val known = nearby.count { it.place.isOpen != null }
        val open = nearby.count { it.place.isOpen == true }
        "$open buka sekarang • hanya $known dari ${nearby.size} tempat punya data jam buka"
    }
    PlaceFilter.TOP_RATED -> {
        val rated = nearby.count { it.place.rating != null }
        if (rated == 0) null else "$rated tempat punya rating • diurutkan dari rating tertinggi"
    }
    else -> null
}

private fun emptyMessage(filter: PlaceFilter, query: String, nearby: List<Nearby>, hasGoogle: Boolean): String = when {
    query.isNotBlank() -> "Tidak ada yang cocok dengan \"${query.trim()}\". Coba kata lain."
    filter == PlaceFilter.TOP_RATED && nearby.none { it.place.rating != null } ->
        if (hasGoogle) "Belum ada tempat dengan rating di sekitar sini."
        else "Rating belum tersedia: OpenStreetMap tidak punya data rating. Isi GOOGLE_PLACES_API_KEY di local.properties untuk rating & ulasan dari Google Maps."
    filter == PlaceFilter.TOP_RATED -> "Belum ada tempat dengan rating 4 ke atas di sekitar sini."
    filter == PlaceFilter.OPEN_NOW ->
        "Belum ada tempat yang tercatat buka jam segini. Banyak cafe di OpenStreetMap belum mengisi jam bukanya."
    filter != PlaceFilter.ALL -> "Tidak ada yang cocok dengan filter ini. Coba filter lain."
    else -> "Belum ada spot di sekitar sini. Tahan lama peta untuk menambahkan."
}
