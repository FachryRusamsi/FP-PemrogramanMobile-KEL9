package com.example.skedarfppemob.features.radar

import android.R
import android.location.Location
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceType
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.MapTileIndex
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadarScreen(
    onNavigateToCompass: (Place) -> Unit,
    onNavigateToCamera: (Place) -> Unit,
    onNavigateToAddPlace: () -> Unit,
    viewModel: RadarViewModel = viewModel()
) {
    val context = LocalContext.current
    val currentLocation by viewModel.currentLocation.collectAsStateWithLifecycle()
    val places by viewModel.places.collectAsStateWithLifecycle()

    var showAddBottomSheet by remember { mutableStateOf(false) }
    var selectedLatLng by remember { mutableStateOf<GeoPoint?>(null) }

    LaunchedEffect(Unit) {
        viewModel.startLocationUpdates()
    }

    if (showAddBottomSheet && selectedLatLng != null) {
        ModalBottomSheet(
            onDismissRequest = { showAddBottomSheet = false },
            containerColor = Color(0xFF1E1E1E)
        ) {
            AddPlaceForm(
                latLng = selectedLatLng!!,
                onSave = { name, desc, type ->
                    viewModel.addPlace(name, desc, type, selectedLatLng!!.latitude, selectedLatLng!!.longitude)
                    showAddBottomSheet = false
                },
                onCancel = { showAddBottomSheet = false }
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Map View (OSMDroid)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            OsmMap(
                currentLocation = currentLocation,
                places = places,
                onMapLongClick = { point ->
                    selectedLatLng = point
                    showAddBottomSheet = true
                },
                onSpillTempatClick = { point ->
                    selectedLatLng = point
                    showAddBottomSheet = true
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // List of Places
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF1E1E1E), Color(0xFF121212))
                    )
                )
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Text(
                        "Skena Terdekat",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                items(places) { place ->
                    PlaceCard(
                        place = place,
                        onCompassClick = { onNavigateToCompass(place) },
                        onCameraClick = { onNavigateToCamera(place) }
                    )
                }
            }
        }
    }
}

@Composable
fun PlaceCard(place: Place, onCompassClick: () -> Unit, onCameraClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCompassClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF252525)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = place.name,
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = place.description,
                        color = Color(0xFFAAAAAA),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                
                // Icon label (Cafe / Gigs)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (place.type == PlaceType.GIGS) Color(0xFFE25B2D) else Color(0xFF4A90E2))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (place.type == PlaceType.GIGS) "GIGS" else "COFFEE",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onCompassClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE25B2D)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cari Arah", fontWeight = FontWeight.Bold)
                }
                
                if (place.type == PlaceType.GIGS) {
                    Button(
                        onClick = onCameraClick,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF444444)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Abadikan", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private val ESRI_STREET = object : OnlineTileSourceBase(
    "EsriWorldStreetMap",
    0, 19, 256, ".png",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/"),
    "Tiles © Esri"
) {
    override fun getTileURLString(pMapTileIndex: Long): String =
        baseUrl + MapTileIndex.getZoom(pMapTileIndex) + "/" + MapTileIndex.getY(pMapTileIndex) + "/" + MapTileIndex.getX(pMapTileIndex)
}

@Composable
fun OsmMap(
    currentLocation: Location?,
    places: List<Place>,
    onMapLongClick: (GeoPoint) -> Unit,
    onNavigateToAddPlace: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val mapView = remember {
        MapView(context).apply {
            setTileSource(ESRI_STREET)
            tileProvider.clearTileCache()
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 3.0
            maxZoomLevel = 19.0
            controller.setZoom(15.0)
            val start = places.firstOrNull()?.let { GeoPoint(it.latitude, it.longitude) } ?: GeoPoint(-7.2820, 112.7950)
            controller.setCenter(start)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onResume()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onDetach()
        }
    }

    val placeMarkers = remember(places) {
        places.map { place ->
            Marker(mapView).apply {
                position = GeoPoint(place.latitude, place.longitude)
                title = place.name
                snippet = place.description
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            }
        }
    }

    val myMarker = remember {
        Marker(mapView).apply {
            title = "Kamu di sini"
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            icon = ContextCompat.getDrawable(context, R.drawable.ic_menu_mylocation)
        }
    }

    val copyrightOverlay = remember { CopyrightOverlay(context) }
    
    val mapEventsReceiver = remember(onMapLongClick) {
        object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean = false
            override fun longPressHelper(p: GeoPoint?): Boolean {
                p?.let { onMapLongClick(it) }
                return true
            }
        }
    }
    val eventsOverlay = remember(mapEventsReceiver) { MapEventsOverlay(mapEventsReceiver) }
    var hasCenteredOnUser by rememberSaveable { mutableStateOf(false) }

    Box(modifier = modifier) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            update = { map ->
                map.overlays.clear()
                map.overlays.add(eventsOverlay) // Catch touches first
                map.overlays.add(copyrightOverlay)
                map.overlays.addAll(placeMarkers)

                currentLocation?.let { loc ->
                    val point = GeoPoint(loc.latitude, loc.longitude)
                    myMarker.position = point
                    map.overlays.add(myMarker)
                    if (!hasCenteredOnUser) {
                        map.controller.animateTo(point, 16.0, 800L)
                        hasCenteredOnUser = true
                    }
                }
                map.invalidate()
            }
        )

        if (currentLocation == null) {
            Text(
                "Mencari lokasi GPS...",
                color = Color.White,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp).clip(RoundedCornerShape(50)).background(Color(0xCC000000)).padding(12.dp, 6.dp)
            )
        }

        // Kumpulan tombol di pojok kanan bawah peta
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Tombol 1: My Location
            SmallFloatingActionButton(
                onClick = {
                    currentLocation?.let { mapView.controller.animateTo(GeoPoint(it.latitude, it.longitude), 16.0, 600L) }
                },
                containerColor = Color(0xFF4A90E2) // Biru
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = "Lokasi Saya", tint = Color.White)
            }
            
            // Tombol 2: Spill Tempat
            ExtendedFloatingActionButton(
                onClick = onNavigateToAddPlace,
                containerColor = Color(0xFFE25B2D), // Oranye Skena
                icon = { Icon(Icons.Default.AddLocationAlt, contentDescription = "Spill Tempat", tint = Color.White) },
                text = { Text("Spill Tempat", color = Color.White, fontWeight = FontWeight.Bold) }
            )
        }
    }
}

@Composable
fun AddPlaceForm(
    latLng: GeoPoint,
    onSave: (String, String, PlaceType) -> Unit,
    onCancel: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(PlaceType.COFFEE_SHOP) }

    Column(modifier = Modifier.fillMaxWidth().padding(16.dp).padding(bottom = 32.dp)) {
        Text("Tambah Spot Skena Baru", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(16.dp))
        
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nama Tempat") },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color(0xFFE25B2D))
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Deskripsi / Vibes") },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color(0xFFE25B2D))
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text("Jenis Skena:", color = Color.White)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = type == PlaceType.COFFEE_SHOP,
                onClick = { type = PlaceType.COFFEE_SHOP },
                label = { Text("Coffee Shop", color = Color.White) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFF4A90E2))
            )
            FilterChip(
                selected = type == PlaceType.GIGS,
                onClick = { type = PlaceType.GIGS },
                label = { Text("Gigs / Live Music", color = Color.White) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFE25B2D))
            )
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel) { Text("Batal", color = Color.Gray) }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = { if (name.isNotBlank()) onSave(name, description, type) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE25B2D))
            ) { Text("Simpan", color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }
}
