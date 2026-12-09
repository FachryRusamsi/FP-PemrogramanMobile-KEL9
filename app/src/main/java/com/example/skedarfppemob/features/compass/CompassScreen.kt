package com.example.skedarfppemob.features.compass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.roundToInt

@Composable
fun CompassScreen(
    destLat: Double,
    destLng: Double,
    destName: String,
    onBack: () -> Unit,
    viewModel: CompassViewModel = viewModel()
) {
    val azimuth by viewModel.azimuth.collectAsStateWithLifecycle()
    val bearing by viewModel.bearing.collectAsStateWithLifecycle()
    val distance by viewModel.distance.collectAsStateWithLifecycle()

    LaunchedEffect(destLat, destLng) {
        viewModel.startTracking(destLat, destLng)
    }

    // Direction arrow should point to (bearing - azimuth)
    val directionAngle = (bearing - azimuth + 360) % 360

    // Animate rotation for smooth compass movement
    val animatedAngle by animateFloatAsState(
        targetValue = directionAngle,
        animationSpec = tween(durationMillis = 300),
        label = "compassRotation"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)) {
                Text("Back")
            }
        }
        
        Spacer(modifier = Modifier.height(32.dp))
        
        Text(
            "Menuju: $destName",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(
            "${distance.roundToInt()} meter",
            color = Color(0xFFE25B2D),
            fontSize = 48.sp,
            fontWeight = FontWeight.ExtraBold
        )
        
        Spacer(modifier = Modifier.height(64.dp))
        
        // Compass UI
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(300.dp)
        ) {
            // Outer Ring
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color.DarkGray,
                    radius = size.minDimension / 2,
                    style = Stroke(width = 8.dp.toPx())
                )
            }
            
            // Pointer Arrow
            Canvas(modifier = Modifier.fillMaxSize()) {
                rotate(degrees = animatedAngle) {
                    val path = Path().apply {
                        moveTo(size.width / 2, size.height * 0.1f) // Top tip
                        lineTo(size.width * 0.6f, size.height * 0.5f) // Right bottom
                        lineTo(size.width / 2, size.height * 0.4f) // Inner center
                        lineTo(size.width * 0.4f, size.height * 0.5f) // Left bottom
                        close()
                    }
                    drawPath(
                        path = path,
                        color = Color(0xFFE25B2D)
                    )
                }
            }
        }
    }
}
