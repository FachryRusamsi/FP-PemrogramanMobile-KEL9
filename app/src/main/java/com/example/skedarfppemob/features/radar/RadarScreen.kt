package com.example.skedarfppemob.features.radar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceType
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@Composable
fun RadarScreen(
    onNavigateToCompass: (Place) -> Unit,
    onNavigateToCamera: (Place) -> Unit,
    viewModel: RadarViewModel = viewModel()
) {
    val context = LocalContext.current
    val currentLocation by viewModel.currentLocation.collectAsStateWithLifecycle()
    val places by viewModel.places.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.startLocationUpdates()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Map View (OSMDroid)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                factory = { ctx ->
                    MapView(ctx).apply {
                        // Force clearing tile cache in case of 403 error tiles stuck in cache
                        tileProvider.clearTileCache() 
                        
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        controller.setZoom(15.0)
                    }
                },
                update = { mapView ->
                    mapView.overlays.clear()
                    
                    // Add current location marker
                    currentLocation?.let { loc ->
                        val currentPoint = GeoPoint(loc.latitude, loc.longitude)
                        mapView.controller.setCenter(currentPoint)
                        
                        val marker = Marker(mapView)
                        marker.position = currentPoint
                        marker.title = "You are here"
                        mapView.overlays.add(marker)
                    }

                    // Add place markers
                    places.forEach { place ->
                        val marker = Marker(mapView)
                        marker.position = GeoPoint(place.latitude, place.longitude)
                        marker.title = place.name
                        marker.snippet = place.description
                        mapView.overlays.add(marker)
                    }
                    mapView.invalidate()
                }
            )
        }

        // List of Places
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF1E1E1E)) // Dark mode aesthetic
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Text(
                        "Tempat Skena Terdekat",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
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
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2C2C2C))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                place.name,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                place.description,
                color = Color.Gray,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onCompassClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE25B2D)) // Orangeish
                ) {
                    Text("Radar")
                }
                
                if (place.type == PlaceType.GIGS) {
                    Button(
                        onClick = onCameraClick,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5A5A5A))
                    ) {
                        Text("Momen")
                    }
                }
            }
        }
    }
}
