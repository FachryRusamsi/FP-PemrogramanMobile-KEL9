package com.example.skedarfppemob.features.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.Log
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.skedarfppemob.core.StreakManager
import com.example.skedarfppemob.features.camera.combineBitmaps
import com.example.skedarfppemob.features.camera.getCameraProvider
import com.example.skedarfppemob.features.camera.imageProxyToBitmap

@Composable
fun SkenaHariIniScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val streakManager = remember { StreakManager(context) }
    
    var hasUploadedToday by remember { mutableStateOf(streakManager.hasUploadedToday()) }
    var currentStreak by remember { mutableStateOf(streakManager.getStreakCount()) }
    
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    
    // Perbaikan: gunakan firstBitmap dan secondBitmap untuk generalisasi
    var firstBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var finalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    
    // Mode awal (front atau back)
    var initialCameraSelector by remember { mutableStateOf(CameraSelector.DEFAULT_BACK_CAMERA) }
    var cameraSelector by remember { mutableStateOf(initialCameraSelector) }

    if (hasUploadedToday) {
        // Feed view if already uploaded
        Column(modifier = Modifier.fillMaxSize().background(Color(0xFF121212)).padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("skena hari ini.", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp)
                Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFE25B2D)).padding(8.dp, 4.dp)) {
                    Text("\uD83D\uDD25 Streak: $currentStreak", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            Box(modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.DarkGray), contentAlignment = Alignment.Center) {
                Text("Kamu sudah unggah hari ini.\nTunggu skena besok!", color = Color.White)
            }
        }
    } else {
        // Camera Capture View
        LaunchedEffect(cameraSelector) {
            val cameraProvider = context.getCameraProvider()
            cameraProvider.unbindAll()

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView?.surfaceProvider)
            }
            imageCapture = ImageCapture.Builder().build()

            try {
                cameraProvider.bindToLifecycle(lifecycleOwner, cameraSelector, preview, imageCapture)
            } catch (exc: Exception) {
                Log.e("Camera", "Use case binding failed", exc)
            }
        }

        Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            // Header
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("skena hari ini.", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
                
                if (firstBitmap == null) {
                    // Tombol Flip Kamera
                    IconButton(onClick = {
                        initialCameraSelector = if (initialCameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        } else {
                            CameraSelector.DEFAULT_BACK_CAMERA
                        }
                        cameraSelector = initialCameraSelector
                    }) {
                        Icon(Icons.Default.FlipCameraAndroid, contentDescription = "Flip Camera", tint = Color.White)
                    }
                } else {
                    Text(if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) "Tunjukin POV lo" else "Selfie time!", color = Color.Gray)
                }
            }

            if (finalBitmap != null) {
                // Result Preview
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp))) {
                    Image(bitmap = finalBitmap!!.asImageBitmap(), contentDescription = "Result", modifier = Modifier.fillMaxSize())
                }
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Button(
                        onClick = { 
                            finalBitmap = null
                            firstBitmap = null
                            initialCameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
                            cameraSelector = initialCameraSelector 
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)
                    ) { Text("Ulangi") }
                    
                    Button(
                        onClick = {
                            streakManager.recordUpload()
                            hasUploadedToday = streakManager.hasUploadedToday()
                            currentStreak = streakManager.getStreakCount()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE25B2D))
                    ) { Text("Unggah ke Skena") }
                }
            } else {
                // Live Camera
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp))) {
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).apply {
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                previewView = this
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Capture Button
                Box(modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp, top = 16.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (firstBitmap == null) "Foto 1 dari 2" else "Foto 2 dari 2",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                        Button(
                            onClick = {
                                val executor = ContextCompat.getMainExecutor(context)
                                imageCapture?.takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        val bitmap = imageProxyToBitmap(image)
                                        image.close()

                                        if (firstBitmap == null) {
                                            firstBitmap = bitmap
                                            // Secara otomatis ganti kamera untuk foto kedua
                                            cameraSelector = if (initialCameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
                                                CameraSelector.DEFAULT_FRONT_CAMERA
                                            } else {
                                                CameraSelector.DEFAULT_BACK_CAMERA
                                            }
                                        } else {
                                            // Posisikan yang diambil PERTAMA sebagai MAIN (fullscreen), KEDUA sebagai PIP (pojok)
                                            finalBitmap = combineBitmaps(firstBitmap!!, bitmap, "SKEDAR")
                                        }
                                    }
                                })
                            },
                            modifier = Modifier.size(80.dp),
                            shape = RoundedCornerShape(40.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE25B2D)),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(RoundedCornerShape(34.dp))
                                    .background(Color.White)
                                    .padding(4.dp)
                            ) {
                                Icon(Icons.Default.Camera, contentDescription = "Capture", tint = Color.Black, modifier = Modifier.align(Alignment.Center).size(32.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
