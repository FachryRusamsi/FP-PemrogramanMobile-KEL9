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

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import com.example.skedarfppemob.features.home.SkenaHariIniScreen
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.Color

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
    RADAR, COMPASS, CAMERA, ADD_PLACE
}

enum class MainTab { SKENA_HARI_INI, SKENA_TERDEKAT }

@Composable
fun SkedarApp() {
    var currentTab by remember { mutableStateOf(MainTab.SKENA_HARI_INI) }
    var currentScreen by remember { mutableStateOf(Screen.RADAR) }
    var selectedPlace by remember { mutableStateOf<Place?>(null) }

    when (currentScreen) {
        Screen.RADAR -> {
            Scaffold(
                bottomBar = {
                    NavigationBar(containerColor = Color(0xFF1E1E1E)) {
                        NavigationBarItem(
                            selected = currentTab == MainTab.SKENA_HARI_INI,
                            onClick = { currentTab = MainTab.SKENA_HARI_INI },
                            icon = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                            label = { Text("Hari Ini") },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = Color(0xFFE25B2D),
                                indicatorColor = Color(0xFFE25B2D)
                            )
                        )
                        NavigationBarItem(
                            selected = currentTab == MainTab.SKENA_TERDEKAT,
                            onClick = { currentTab = MainTab.SKENA_TERDEKAT },
                            icon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                            label = { Text("Terdekat") },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = Color(0xFFE25B2D),
                                indicatorColor = Color(0xFFE25B2D)
                            )
                        )
                    }
                }
            ) { padding ->
                Box(modifier = Modifier.padding(padding).fillMaxSize()) {
                    if (currentTab == MainTab.SKENA_HARI_INI) {
                        SkenaHariIniScreen()
                    } else {
                        RadarScreen(
                            onNavigateToCompass = { place ->
                                selectedPlace = place
                                currentScreen = Screen.COMPASS
                            },
                            onNavigateToCamera = { place ->
                                selectedPlace = place
                                currentTab = MainTab.SKENA_HARI_INI
                            },
                            onNavigateToAddPlace = {
                                currentScreen = Screen.ADD_PLACE
                            }
                        )
                    }
                }
            }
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
        Screen.ADD_PLACE -> {
            com.example.skedarfppemob.features.radar.SpillTempatScreen(
                onBack = { currentScreen = Screen.RADAR },
                onSaveComplete = { currentScreen = Screen.RADAR }
            )
        }
        Screen.CAMERA -> {
            currentScreen = Screen.RADAR
            currentTab = MainTab.SKENA_HARI_INI
        }
    }
}
