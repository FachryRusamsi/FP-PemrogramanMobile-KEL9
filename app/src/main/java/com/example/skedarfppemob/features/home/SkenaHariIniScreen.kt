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
    
    var backBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var finalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cameraSelector by remember { mutableStateOf(CameraSelector.DEFAULT_BACK_CAMERA) }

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
                Text(if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) "Tunjukin POV lo" else "Selfie time!", color = Color.Gray)
            }

            if (finalBitmap != null) {
                // Result Preview
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp))) {
                    Image(bitmap = finalBitmap!!.asImageBitmap(), contentDescription = "Result", modifier = Modifier.fillMaxSize())
                }
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Button(
                        onClick = { finalBitmap = null; backBitmap = null; cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA },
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
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Button(
                        onClick = {
                            val executor = ContextCompat.getMainExecutor(context)
                            imageCapture?.takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) {
                                    val bitmap = imageProxyToBitmap(image)
                                    image.close()

                                    if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
                                        backBitmap = bitmap
                                        cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA // flip to front
                                    } else {
                                        finalBitmap = combineBitmaps(backBitmap!!, bitmap, "SKEDAR")
                                    }
                                }
                            })
                        },
                        modifier = Modifier.size(72.dp),
                        shape = RoundedCornerShape(36.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White)
                    ) {}
                }
            }
        }
    }
}
