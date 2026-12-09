package com.example.skedarfppemob.features.moment

import android.graphics.Bitmap
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.skedarfppemob.features.SkenaViewModel
import com.example.skedarfppemob.features.explore.fieldColors
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.ui.components.accentColor
import com.example.skedarfppemob.ui.theme.Skena
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Phase { FIRST, SECOND, REVIEW, SAVING }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MomentCaptureScreen(
    vm: SkenaViewModel,
    initialPlace: Place?,
    onClose: () -> Unit,
    onPosted: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val nearby by vm.nearby.collectAsStateWithLifecycle()

    // Kalau tidak dibuka dari tempat tertentu, tebak tempat terdekat (< 120 m).
    var place by remember {
        mutableStateOf(initialPlace ?: nearby.firstOrNull { (it.distance ?: Float.MAX_VALUE) < 120f }?.place)
    }
    var showPicker by remember { mutableStateOf(false) }

    var frontFirst by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf(Phase.FIRST) }
    var firstShot by remember { mutableStateOf<Bitmap?>(null) }
    var secondShot by remember { mutableStateOf<Bitmap?>(null) }
    var countdown by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var flashOn by remember { mutableStateOf(false) }
    var swapped by remember { mutableStateOf(false) }
    var caption by remember { mutableStateOf("") }

    val controller = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            imageCaptureMode = ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
        }
    }
    DisposableEffect(lifecycleOwner) {
        controller.bindToLifecycle(lifecycleOwner)
        onDispose { controller.unbind() }
    }

    // Cek kamera apa saja yang tersedia (emulator / HP tertentu cuma punya satu, atau tidak ada).
    var hasBack by remember { mutableStateOf(true) }
    var hasFront by remember { mutableStateOf(true) }
    var cameraChecked by remember { mutableStateOf(false) }
    DisposableEffect(controller) {
        controller.initializationFuture.addListener({
            hasBack = runCatching { controller.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false)
            hasFront = runCatching { controller.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false)
            if (!hasBack && hasFront) frontFirst = true
            if (hasBack && !hasFront) frontFirst = false
            cameraChecked = true
        }, ContextCompat.getMainExecutor(context))
        onDispose { }
    }
    val dualAvailable = hasBack && hasFront
    val noCamera = cameraChecked && !hasBack && !hasFront

    // Kamera mana yang aktif tergantung fase & pilihan urutan.
    val usingFront = when (phase) {
        Phase.FIRST -> frontFirst
        Phase.SECOND -> !frontFirst
        else -> frontFirst
    }
    LaunchedEffect(usingFront) {
        val sel = if (usingFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        try { controller.cameraSelector = sel } catch (e: Exception) { Log.w("Moment", "Ganti kamera gagal", e) }
    }
    LaunchedEffect(flashOn, usingFront) {
        controller.imageCaptureFlashMode = if (flashOn && !usingFront) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
    }

    fun reset() {
        firstShot = null; secondShot = null; swapped = false; countdown = 0; busy = false; phase = Phase.FIRST
    }

    suspend fun shoot(front: Boolean): Bitmap? {
        repeat(2) { attempt ->
            try {
                return controller.captureUpright(mirror = front)
            } catch (e: Exception) {
                Log.w("Moment", "Capture gagal (percobaan ${attempt + 1})", e)
                delay(600)
            }
        }
        return null
    }

    fun captureSecond() {
        if (busy) return
        busy = true
        scope.launch {
            countdown = 0
            secondShot = shoot(!frontFirst)
            busy = false
            phase = Phase.REVIEW
        }
    }

    fun captureFirst() {
        if (busy) return
        busy = true
        scope.launch {
            val bmp = shoot(frontFirst)
            if (bmp == null) {
                busy = false
                Toast.makeText(context, "Kamera belum siap, coba lagi", Toast.LENGTH_SHORT).show()
                return@launch
            }
            firstShot = bmp
            busy = false
            if (!dualAvailable) { phase = Phase.REVIEW; return@launch }
            phase = Phase.SECOND
            // BeReal-style: kamera kedua otomatis jepret setelah hitung mundur.
            for (i in 3 downTo 1) { countdown = i; delay(1000); if (phase != Phase.SECOND || busy) return@launch }
            captureSecond()
        }
    }

    BackHandler {
        if (phase == Phase.FIRST) onClose() else reset()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // ---------- Top bar ----------
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(Icons.Rounded.Close) { onClose() }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("SKEDAR.", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Text(
                        when (phase) {
                            Phase.FIRST -> if (frontFirst) "Kamera depan dulu" else "Kamera belakang dulu"
                            Phase.SECOND -> if (frontFirst) "Sekarang kamera belakang!" else "Sekarang senyum ke kamera depan!"
                            else -> "Cek dulu sebelum posting"
                        },
                        color = Skena.TextSecondary, style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (phase == Phase.FIRST || phase == Phase.SECOND) {
                    RoundIcon(if (flashOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff, tint = if (flashOn) Skena.Moment else Color.White) { flashOn = !flashOn }
                } else Spacer(Modifier.size(44.dp))
            }

            // ---------- Tempat ----------
            PlaceChip(place, Modifier.align(Alignment.CenterHorizontally)) { showPicker = true }
            Spacer(Modifier.height(10.dp))

            // ---------- Area foto ----------
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.aspectRatio(3f / 4f, matchHeightConstraintsFirst = true)
                        .clip(RoundedCornerShape(28.dp)).background(Skena.Surface)
                ) {
                    if (phase == Phase.REVIEW || phase == Phase.SAVING) {
                        ReviewComposite(
                            back = if (frontFirst) secondShot else firstShot,
                            front = if (frontFirst) firstShot else secondShot,
                            swapped = swapped,
                            onSwap = { swapped = !swapped },
                        )
                    } else {
                        AndroidView(
                            factory = { ctx ->
                                PreviewView(ctx).apply {
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                    this.controller = controller
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                        // Hasil jepretan pertama muncul kecil di pojok saat kamera kedua aktif.
                        firstShot?.let { shot ->
                            Image(
                                shot.asImageBitmap(), null, contentScale = ContentScale.Crop,
                                modifier = Modifier.padding(14.dp).width(110.dp).aspectRatio(3f / 4f)
                                    .clip(RoundedCornerShape(16.dp)).border(2.dp, Color.Black, RoundedCornerShape(16.dp)),
                            )
                        }
                        AnimatedContent(
                            targetState = countdown,
                            transitionSpec = { (scaleIn() + fadeIn()) togetherWith fadeOut() },
                            modifier = Modifier.align(Alignment.Center),
                            label = "countdown",
                        ) { n ->
                            if (n > 0) Text("$n", color = Color.White, fontSize = 96.sp, style = MaterialTheme.typography.displaySmall)
                        }
                        if (busy) {
                            Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.15f)))
                        }
                        if (noCamera) {
                            Text(
                                "Kamera tidak ditemukan di perangkat ini.",
                                color = Skena.TextSecondary, style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                            )
                        }
                    }
                }
            }

            // ---------- Kontrol bawah ----------
            when (phase) {
                Phase.FIRST, Phase.SECOND -> CaptureControls(
                    phase = phase,
                    frontFirst = frontFirst,
                    busy = busy,
                    onOrderChange = { if (dualAvailable) frontFirst = it },
                    onShutter = { if (phase == Phase.FIRST) captureFirst() else captureSecond() },
                )
                Phase.REVIEW, Phase.SAVING -> Column(Modifier.padding(16.dp).imePadding()) {
                    OutlinedTextField(
                        value = caption, onValueChange = { if (it.length <= 120) caption = it },
                        placeholder = { Text("Tulis caption… (opsional)") }, singleLine = true,
                        colors = fieldColors(), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { reset() }, enabled = phase == Phase.REVIEW, shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f).height(52.dp)) {
                            Text("Ulangi", color = Color.White)
                        }
                        Button(
                            onClick = {
                                val back = if (frontFirst) secondShot else firstShot
                                val front = if (frontFirst) firstShot else secondShot
                                val main = (if (swapped) front else back) ?: front ?: back
                                val pip = (if (swapped) back else front)?.takeIf { it !== main }
                                if (main != null) {
                                phase = Phase.SAVING
                                scope.launch {
                                    val ts = System.currentTimeMillis()
                                    val composed = withContext(Dispatchers.Default) { composeMoment(main, pip, place?.name, ts) }
                                    vm.saveMoment(composed, place, caption, frontFirst) {
                                        Toast.makeText(context, "Momen terposting 🔥", Toast.LENGTH_SHORT).show()
                                        onPosted()
                                    }
                                }
                                }
                            },
                            enabled = phase == Phase.REVIEW,
                            colors = ButtonDefaults.buttonColors(containerColor = Skena.Accent),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1.6f).height(52.dp),
                        ) {
                            if (phase == Phase.SAVING) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            else Text("Posting momen")
                        }
                    }
                }
            }
        }
    }

    if (showPicker) {
        ModalBottomSheet(
            onDismissRequest = { showPicker = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            sheetGesturesEnabled = false, // supaya geser peta mini tidak ikut menarik sheet
            containerColor = Skena.Bg,
        ) {
            PlacePicker(vm = vm, selected = place, onPick = { place = it; showPicker = false })
        }
    }
}

@Composable
private fun CaptureControls(
    phase: Phase,
    frontFirst: Boolean,
    busy: Boolean,
    onOrderChange: (Boolean) -> Unit,
    onShutter: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // Pilihan urutan kamera — hanya bisa diubah sebelum jepretan pertama.
        AnimatedVisibility(phase == Phase.FIRST) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(Skena.SurfaceHigh).padding(4.dp),
            ) {
                OrderOption("Belakang dulu", selected = !frontFirst) { onOrderChange(false) }
                OrderOption("Depan dulu", selected = frontFirst) { onOrderChange(true) }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(48.dp))
            val scale by animateFloatAsState(if (busy) 0.88f else 1f, label = "shutter")
            Box(
                Modifier.size(84.dp).scale(scale).clip(CircleShape).border(5.dp, Color.White, CircleShape)
                    .padding(9.dp).clip(CircleShape)
                    .background(if (phase == Phase.SECOND) Skena.Accent else Color.White)
                    .clickable(enabled = !busy, onClick = onShutter),
            )
            if (phase == Phase.FIRST) RoundIcon(Icons.Rounded.FlipCameraAndroid, size = 48) { onOrderChange(!frontFirst) }
            else Spacer(Modifier.size(48.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (phase == Phase.FIRST) "Ketuk untuk jepret • kamera kedua otomatis menyusul" else "Ketuk sekarang atau tunggu hitung mundur",
            color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun OrderOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Color.Black else Skena.TextSecondary,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.clip(RoundedCornerShape(50))
            .background(if (selected) Color.White else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun ReviewComposite(back: Bitmap?, front: Bitmap?, swapped: Boolean, onSwap: () -> Unit) {
    val main = (if (swapped) front else back) ?: front ?: back
    val pip = (if (swapped) back else front)?.takeIf { it !== main }
    Box(Modifier.fillMaxSize()) {
        main?.let { Image(it.asImageBitmap(), "Foto utama", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        pip?.let {
            Box(Modifier.padding(14.dp).clickable(onClick = onSwap)) {
                Image(
                    it.asImageBitmap(), "Foto kecil — ketuk untuk tukar", contentScale = ContentScale.Crop,
                    modifier = Modifier.width(118.dp).aspectRatio(3f / 4f).clip(RoundedCornerShape(16.dp))
                        .border(2.dp, Color.Black, RoundedCornerShape(16.dp)),
                )
                Icon(
                    Icons.Rounded.SwapHoriz, null, tint = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).size(22.dp).clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)).padding(3.dp),
                )
            }
        }
        if (front == null || back == null) {
            Text(
                "Kamera kedua tidak tersedia di perangkat ini — momen disimpan satu foto.",
                color = Color.White, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp).clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.6f)).padding(8.dp),
            )
        }
    }
}

@Composable
private fun PlaceChip(place: Place?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(50)).background(Skena.SurfaceHigh).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Place, null, tint = place?.accentColor() ?: Skena.TextSecondary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            place?.let { it.gig?.title ?: it.name } ?: "Lagi di mana? Pilih tempat",
            color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 220.dp),
        )
        Text("  •  ganti", color = Skena.TextMuted, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color = Color.White, size: Int = 44, onClick: () -> Unit) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size((size * 0.5f).dp)) }
}
