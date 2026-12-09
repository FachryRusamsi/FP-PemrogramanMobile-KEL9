package com.example.skedarfppemob

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.skedarfppemob.features.SkenaViewModel
import com.example.skedarfppemob.features.compass.CompassScreen
import com.example.skedarfppemob.features.explore.ExploreScreen
import com.example.skedarfppemob.features.gigs.GigsScreen
import com.example.skedarfppemob.features.moment.MomentCaptureScreen
import com.example.skedarfppemob.features.moment.MomentsScreen
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.ui.theme.SKEDARFPPemobTheme
import com.example.skedarfppemob.ui.theme.Skena
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.accompanist.permissions.shouldShowRationale
import org.osmdroid.config.Configuration

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // PENTING: load() dulu, baru set userAgent. load() menimpa userAgentValue dengan
        // package name (com.example.*), dan request tile dengan UA itu ditolak (403) oleh
        // server tile -> peta abu-abu/kosong.
        val osmConfig = Configuration.getInstance()
        osmConfig.load(this, getSharedPreferences("osmdroid", MODE_PRIVATE))
        osmConfig.userAgentValue = "id.ac.its.skedar/1.0 (FP Pemrograman Mobile Kel9)"

        enableEdgeToEdge()
        setContent {
            SKEDARFPPemobTheme {
                PermissionGate { SkedarApp() }
            }
        }
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
private fun PermissionGate(content: @Composable () -> Unit) {
    val state = rememberMultiplePermissionsState(
        listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.CAMERA,
        )
    )
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!state.allPermissionsGranted) { state.launchMultiplePermissionRequest(); asked = true }
    }

    // Android 12+ boleh pilih lokasi "Perkiraan" saja (COARSE) — itu sudah cukup.
    val locationOk = state.permissions.any {
        (it.permission == Manifest.permission.ACCESS_FINE_LOCATION || it.permission == Manifest.permission.ACCESS_COARSE_LOCATION) && it.status.isGranted
    }
    val cameraOk = state.permissions.any { it.permission == Manifest.permission.CAMERA && it.status.isGranted }

    if (locationOk && cameraOk) {
        content()
        return
    }

    val ctx = LocalContext.current
    // Setelah ditolak dua kali, Android tidak lagi menampilkan dialog -> arahkan ke Pengaturan.
    val permanentlyDenied = asked && state.permissions.none { it.status.shouldShowRationale } && !state.allPermissionsGranted
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Skena.AccentSoft, Skena.Bg, Skena.Bg)))
            .navigationBarsPadding().padding(28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("SKEDAR.", color = Skena.Accent, style = MaterialTheme.typography.displaySmall)
        Text("Skena di sekitarmu, real-time.", color = Skena.TextPrimary, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(28.dp))
        PermissionRow(Icons.Rounded.LocationOn, "Lokasi", "Cari cafe & gigs terdekat, tampilkan di peta, dan arahkan kompas.", locationOk)
        Spacer(Modifier.height(14.dp))
        PermissionRow(Icons.Rounded.PhotoCamera, "Kamera", "Abadikan momen dengan kamera depan & belakang sekaligus.", cameraOk)
        Spacer(Modifier.height(32.dp))
        Button(
            onClick = {
                if (permanentlyDenied) {
                    ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)))
                } else {
                    state.launchMultiplePermissionRequest(); asked = true
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Skena.Accent),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(54.dp),
        ) { Text(if (permanentlyDenied) "Buka pengaturan izin" else "Izinkan & mulai") }
        if (permanentlyDenied) {
            TextButton(onClick = { state.launchMultiplePermissionRequest() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Coba minta lagi", color = Skena.TextSecondary)
            }
        }
    }
}

@Composable
private fun PermissionRow(icon: ImageVector, title: String, body: String, granted: Boolean) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Skena.Surface).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Skena.AccentSoft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Skena.Accent)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Skena.TextPrimary, style = MaterialTheme.typography.titleSmall)
            Text(body, color = Skena.TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
        if (granted) Text("✓", color = Skena.Success, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.End)
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    EXPLORE("Jelajah", Icons.Rounded.Map),
    GIGS("Gigs", Icons.Rounded.MusicNote),
    MOMENTS("Momen", Icons.Rounded.CameraAlt),
}

private sealed interface Overlay {
    data class Compass(val place: Place) : Overlay
    data class Capture(val place: Place?) : Overlay
}

@Composable
fun SkedarApp() {
    // Satu ViewModel untuk semua tab (scope Activity) -> data tempat cukup diambil sekali.
    val vm: SkenaViewModel = viewModel()
    var tab by rememberSaveable { mutableStateOf(Tab.EXPLORE) }
    var overlay by remember { mutableStateOf<Overlay?>(null) }

    LaunchedEffect(Unit) { vm.startLocationUpdates() }

    val openCompass: (Place) -> Unit = { overlay = Overlay.Compass(it) }
    val openCapture: (Place?) -> Unit = { overlay = Overlay.Capture(it) }

    when (val o = overlay) {
        is Overlay.Compass -> CompassScreen(place = o.place, onBack = { overlay = null })
        is Overlay.Capture -> MomentCaptureScreen(
            vm = vm,
            initialPlace = o.place,
            onClose = { overlay = null },
            onPosted = { overlay = null; tab = Tab.MOMENTS },
        )
        null -> Scaffold(
            containerColor = Skena.Bg,
            bottomBar = {
                NavigationBar(containerColor = Skena.Surface, tonalElevation = 0.dp) {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = { Icon(t.icon, contentDescription = t.label) },
                            label = { Text(t.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Skena.Accent,
                                selectedTextColor = Skena.Accent,
                                indicatorColor = Skena.AccentSoft,
                                unselectedIconColor = Skena.TextMuted,
                                unselectedTextColor = Skena.TextMuted,
                            ),
                        )
                    }
                }
            },
        ) { inner ->
            Box(Modifier.fillMaxSize().padding(bottom = inner.calculateBottomPadding())) {
                AnimatedContent(targetState = tab, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tab") { t ->
                    when (t) {
                        Tab.EXPLORE -> ExploreScreen(vm, onCompass = openCompass, onMoment = openCapture)
                        Tab.GIGS -> GigsScreen(vm, onCompass = openCompass, onMoment = openCapture)
                        Tab.MOMENTS -> MomentsScreen(vm, onCapture = { openCapture(null) })
                    }
                }
            }
        }
    }
}
