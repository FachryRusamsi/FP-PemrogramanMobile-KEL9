package com.example.skedarfppemob

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.skedarfppemob.features.camera.DualCameraScreen
import com.example.skedarfppemob.features.compass.CompassScreen
import com.example.skedarfppemob.features.radar.RadarScreen
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.ui.theme.SKEDARFPPemobTheme
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState

import org.osmdroid.config.Configuration

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalPermissionsApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // OSMDroid configuration
        // PENTING: load() dulu, baru set userAgent. load() menimpa userAgentValue dengan
        // package name (com.example.*), dan request tile dengan UA itu ditolak (403) oleh
        // server tile OpenStreetMap -> peta abu-abu/kosong.
        val osmConfig = Configuration.getInstance()
        osmConfig.load(this, getSharedPreferences("osmdroid", MODE_PRIVATE))
        osmConfig.userAgentValue = "id.ac.its.skedar/1.0 (FP Pemrograman Mobile Kel9)"
        
        enableEdgeToEdge()
        setContent {
            SKEDARFPPemobTheme {
                val permissionsState = rememberMultiplePermissionsState(
                    permissions = listOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.CAMERA
                    )
                )

                LaunchedEffect(Unit) {
                    permissionsState.launchMultiplePermissionRequest()
                }

                // Android 12+ mengizinkan user memilih lokasi "Perkiraan" saja (COARSE).
                // Jangan paksa FINE, cukup salah satu izin lokasi + kamera.
                val locationGranted = permissionsState.permissions.any {
                    (it.permission == Manifest.permission.ACCESS_FINE_LOCATION ||
                        it.permission == Manifest.permission.ACCESS_COARSE_LOCATION) &&
                        it.status.isGranted
                }
                val cameraGranted = permissionsState.permissions.any {
                    it.permission == Manifest.permission.CAMERA && it.status.isGranted
                }

                if (locationGranted && cameraGranted) {
                    SkedarApp()
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Please grant location and camera permissions to use the app.")
                    }
                }
            }
        }
    }
}

enum class Screen {
    RADAR, COMPASS, CAMERA
}

@Composable
fun SkedarApp() {
    var currentScreen by remember { mutableStateOf(Screen.RADAR) }
    var selectedPlace by remember { mutableStateOf<Place?>(null) }

    when (currentScreen) {
        Screen.RADAR -> {
            RadarScreen(
                onNavigateToCompass = { place ->
                    selectedPlace = place
                    currentScreen = Screen.COMPASS
                },
                onNavigateToCamera = { place ->
                    selectedPlace = place
                    currentScreen = Screen.CAMERA
                }
            )
        }
        Screen.COMPASS -> {
            selectedPlace?.let { place ->
                CompassScreen(
                    destLat = place.latitude,
                    destLng = place.longitude,
                    destName = place.name,
                    onBack = { currentScreen = Screen.RADAR }
                )
            }
        }
        Screen.CAMERA -> {
            selectedPlace?.let { place ->
                DualCameraScreen(
                    locationName = place.name,
                    onBack = { currentScreen = Screen.RADAR }
                )
            }
        }
    }
}
