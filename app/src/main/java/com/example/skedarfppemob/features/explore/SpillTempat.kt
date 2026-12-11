package com.example.skedarfppemob.features.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.skedarfppemob.core.rememberHaptics
import com.example.skedarfppemob.ui.components.IconCircle
import com.example.skedarfppemob.ui.theme.Skena
import org.osmdroid.util.GeoPoint
import java.util.Locale

/**
 * Panel ringkas saat mode "Spill Tempat" aktif. Titik dipilih dengan mengetuk peta,
 * memakai lokasi GPS, atau mengetik koordinat — lalu ✓ untuk isi detail tempat.
 */
@Composable
fun SpillPanel(
    draft: GeoPoint?,
    onUseCoordinates: () -> Unit,
    onUseMyLocation: () -> Unit,
    onContinue: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.padding(horizontal = 16.dp).fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp)).background(Skena.Surface)
            .border(1.dp, Skena.Spill.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.AddLocationAlt, null, tint = Skena.Spill, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            draft?.let(::formatLatLng) ?: "Ketuk peta",
            color = if (draft != null) Skena.Spill else Skena.TextMuted,
            style = MaterialTheme.typography.bodySmall, maxLines = 1, modifier = Modifier.weight(1f),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconCircle(Icons.Rounded.EditLocationAlt, Skena.TextPrimary, Skena.SurfaceHigh, size = 38.dp, onClick = onUseCoordinates)
            IconCircle(Icons.Rounded.MyLocation, Skena.Accent, Skena.SurfaceHigh, size = 38.dp, onClick = onUseMyLocation)
            IconCircle(
                Icons.Rounded.Check,
                if (draft != null) Color.White else Skena.TextMuted,
                if (draft != null) Skena.Spill else Skena.SurfaceHigh,
                size = 38.dp,
                onClick = if (draft != null) onContinue else null,
            )
            IconCircle(Icons.Rounded.Close, Skena.TextSecondary, Color.Transparent, size = 38.dp, onClick = onClose)
        }
    }
}

/** Dialog input koordinat manual. Bisa isi lat & lng terpisah, atau tempel "lat, lng" dari Google Maps. */
@Composable
fun CoordinateDialog(
    initial: GeoPoint?,
    onConfirm: (GeoPoint) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberHaptics()
    var lat by remember { mutableStateOf(initial?.let { "%.6f".format(Locale.US, it.latitude) } ?: "") }
    var lng by remember { mutableStateOf(initial?.let { "%.6f".format(Locale.US, it.longitude) } ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    // Kalau user menempelkan "lat, lng" sekaligus ke salah satu kolom, pecah otomatis.
    fun onPaste(text: String, intoLat: Boolean) {
        val pair = parseLatLngPair(text)
        if (pair != null) {
            lat = pair.first.toString(); lng = pair.second.toString()
        } else if (intoLat) lat = text else lng = text
        error = null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Skena.Surface,
        title = { Text("Koordinat", color = Skena.TextPrimary) },
        text = {
            Column {
                OutlinedTextField(
                    value = lat, onValueChange = { onPaste(it, intoLat = true) },
                    label = { Text("Latitude") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    colors = fieldColors(), shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = lng, onValueChange = { onPaste(it, intoLat = false) },
                    label = { Text("Longitude") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    colors = fieldColors(), shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = Skena.Danger, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val la = parseNumber(lat)
                val lo = parseNumber(lng)
                val msg = when {
                    la == null || lo == null -> "Tidak valid"
                    la < -90.0 || la > 90.0 -> "Latitude -90…90"
                    lo < -180.0 || lo > 180.0 -> "Longitude -180…180"
                    else -> null
                }
                error = msg
                if (msg == null && la != null && lo != null) onConfirm(GeoPoint(la, lo)) else haptics.error()
            }) { Text("OK", color = Skena.Accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Skena.TextSecondary) } },
    )
}

fun formatLatLng(p: GeoPoint): String = String.format(Locale.US, "%.6f, %.6f", p.latitude, p.longitude)

/** "-7,2820" (koma desimal) juga diterima. */
private fun parseNumber(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

private val PAIR = Regex("""^\s*\(?\s*(-?\d+(?:\.\d+)?)\s*[,;\s]\s*(-?\d+(?:\.\d+)?)\s*\)?\s*$""")

/** Kenali teks seperti "-7.2820, 112.7950" atau "-7.2820 112.7950". */
internal fun parseLatLngPair(text: String): Pair<Double, Double>? {
    val m = PAIR.matchEntire(text) ?: return null
    val la = m.groupValues[1].toDoubleOrNull() ?: return null
    val lo = m.groupValues[2].toDoubleOrNull() ?: return null
    return la to lo
}
