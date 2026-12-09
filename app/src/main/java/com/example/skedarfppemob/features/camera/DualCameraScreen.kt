package com.example.skedarfppemob.features.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Rect
import android.media.Image
import android.util.Log
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Composable
fun DualCameraScreen(
    locationName: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    var isCapturingFront by remember { mutableStateOf(false) }
    var finalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    
    var backBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Start with back camera
    var cameraSelector by remember { mutableStateOf(CameraSelector.DEFAULT_BACK_CAMERA) }

    LaunchedEffect(cameraSelector) {
        val cameraProvider = context.getCameraProvider()
        cameraProvider.unbindAll()

        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider(previewView?.surfaceProvider)
        }

        imageCapture = ImageCapture.Builder().build()

        try {
            cameraProvider.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                preview,
                imageCapture
            )
        } catch (exc: Exception) {
            Log.e("Camera", "Use case binding failed", exc)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (finalBitmap != null) {
            // Result view
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Image(
                    bitmap = finalBitmap!!.asImageBitmap(),
                    contentDescription = "Result",
                    modifier = Modifier.fillMaxSize()
                )
            }
            Row(modifier = Modifier.padding(16.dp)) {
                Button(onClick = {
                    finalBitmap = null
                    backBitmap = null
                    cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
                }) {
                    Text("Retake")
                }
                Spacer(modifier = Modifier.width(16.dp))
                Button(onClick = onBack) {
                    Text("Done")
                }
            }
        } else {
            // Camera Preview
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            this.scaleType = PreviewView.ScaleType.FILL_CENTER
                            previewView = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                
                // Top bar
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)) {
                        Text("Back")
                    }
                    Text(
                        if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) "Back Camera" else "Front Camera",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.background(Color.Black.copy(alpha = 0.5f)).padding(8.dp)
                    )
                }
            }

            // Capture button
            Box(
                modifier = Modifier.fillMaxWidth().padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Button(
                    onClick = {
                        val executor = ContextCompat.getMainExecutor(context)
                        imageCapture?.takePicture(
                            executor,
                            object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) {
                                    val bitmap = imageProxyToBitmap(image)
                                    image.close()

                                    if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
                                        backBitmap = bitmap
                                        // Switch to front camera automatically
                                        cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
                                    } else {
                                        // Combine images
                                        finalBitmap = combineBitmaps(backBitmap!!, bitmap, locationName)
                                    }
                                }
                            }
                        )
                    },
                    modifier = Modifier.size(80.dp)
                ) {
                    Text(if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) "Snap" else "Selfie")
                }
            }
        }
    }
}

// Helpers

suspend fun Context.getCameraProvider(): ProcessCameraProvider = suspendCoroutine { continuation ->
    ProcessCameraProvider.getInstance(this).also { cameraProvider ->
        cameraProvider.addListener({
            continuation.resume(cameraProvider.get())
        }, ContextCompat.getMainExecutor(this))
    }
}

fun imageProxyToBitmap(image: ImageProxy): Bitmap {
    val buffer = image.planes[0].buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, null)
}

fun combineBitmaps(back: Bitmap, front: Bitmap, locationName: String): Bitmap {
    val result = Bitmap.createBitmap(back.width, back.height, back.config ?: Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)

    // Draw back camera full screen
    canvas.drawBitmap(back, 0f, 0f, null)

    // Draw front camera in top-left corner (Picture in Picture)
    val pipWidth = back.width / 3
    val pipHeight = (pipWidth.toFloat() / front.width.toFloat() * front.height).toInt()
    
    val pipRect = Rect(50, 50, 50 + pipWidth, 50 + pipHeight)
    canvas.drawBitmap(front, null, pipRect, null)
    
    // Draw Watermark
    val paint = Paint().apply {
        color = AndroidColor.WHITE
        textSize = (back.width / 20).toFloat()
        setShadowLayer(5f, 2f, 2f, AndroidColor.BLACK)
    }
    
    val time = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
    val watermark = "$locationName - $time"
    
    canvas.drawText(watermark, 50f, (back.height - 50).toFloat(), paint)

    return result
}
