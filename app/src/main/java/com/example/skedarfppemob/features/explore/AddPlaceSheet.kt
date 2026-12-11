package com.example.skedarfppemob.features.explore

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.skedarfppemob.data.Format
import com.example.skedarfppemob.model.Band
import com.example.skedarfppemob.ui.theme.Skena
import org.osmdroid.util.GeoPoint
import java.util.Calendar

private class LineupEntry(name: String = "", origin: String = "") {
    var name by mutableStateOf(name)
    var origin by mutableStateOf(origin)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddPlaceSheet(
    point: GeoPoint,
    suggestedVenue: String?,
    onSaveSpot: (name: String, desc: String) -> Unit,
    onSaveGig: (title: String, venue: String, start: Long, lineup: List<Band>, genre: String?, price: String?, link: String?) -> Unit,
    onCancel: () -> Unit,
    /** Nama tempat dari Google Maps di sekitar titik (kosong kalau belum ada API key). */
    suggestions: List<String> = emptyList(),
) {
    val ctx = LocalContext.current
    var isGig by remember { mutableStateOf(suggestedVenue != null) }

    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }

    var title by remember { mutableStateOf("") }
    var venue by remember { mutableStateOf(suggestedVenue ?: "") }
    var start by remember {
        mutableLongStateOf(Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 19); set(Calendar.MINUTE, 30); set(Calendar.SECOND, 0)
            if (timeInMillis < System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis)
    }
    val lineup = remember { mutableStateListOf(LineupEntry()) }
    var genre by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()
            .padding(horizontal = 20.dp).padding(bottom = 20.dp)
    ) {
        Text("Spill tempat", color = Skena.TextPrimary, style = MaterialTheme.typography.headlineSmall)
        Text(
            String.format("%.5f, %.5f", point.latitude, point.longitude),
            color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("☕  Cafe", selected = !isGig) { isGig = false }
            FilterPill("🎸  Gigs", selected = isGig) { isGig = true }
        }
        Spacer(Modifier.height(16.dp))

        if (suggestions.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                suggestions.take(6).forEach { s ->
                    Text(
                        "📍 $s", color = Skena.TextPrimary, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Skena.SurfaceHigh)
                            .clickable { if (isGig) venue = s else name = s }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        if (!isGig) {
            Field(name, { name = it }, "Nama tempat")
            Field(desc, { desc = it }, "Deskripsi", singleLine = false)
        } else {
            Field(title, { title = it }, "Nama acara")
            Field(venue, { venue = it }, "Venue")
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    .clickable {
                        val cal = Calendar.getInstance().apply { timeInMillis = start }
                        DatePickerDialog(ctx, { _, y, m, d ->
                            TimePickerDialog(ctx, { _, h, min ->
                                start = Calendar.getInstance().apply { set(y, m, d, h, min, 0) }.timeInMillis
                            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
                        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                    }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.CalendarMonth, null, tint = Skena.Gigs)
                Spacer(Modifier.width(10.dp))
                Text(Format.eventDate(start), color = Skena.TextPrimary, style = MaterialTheme.typography.titleSmall)
            }

            Spacer(Modifier.height(8.dp))
            Text("LINEUP", color = Skena.TextMuted, style = MaterialTheme.typography.labelSmall)
            lineup.forEachIndexed { i, entry ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = entry.name, onValueChange = { entry.name = it },
                        label = { Text("Band ${i + 1}") }, singleLine = true,
                        colors = fieldColors(), modifier = Modifier.weight(1.2f).padding(end = 6.dp, top = 4.dp),
                    )
                    OutlinedTextField(
                        value = entry.origin, onValueChange = { entry.origin = it },
                        label = { Text("Asal") }, singleLine = true,
                        colors = fieldColors(), modifier = Modifier.weight(1f).padding(top = 4.dp),
                    )
                    if (lineup.size > 1) {
                        Icon(
                            Icons.Rounded.RemoveCircleOutline, "Hapus", tint = Skena.TextMuted,
                            modifier = Modifier.padding(start = 6.dp).size(22.dp).clickable { lineup.removeAt(i) },
                        )
                    }
                }
            }
            TextButton(onClick = { lineup.add(LineupEntry()) }) {
                Icon(Icons.Rounded.Add, null, tint = Skena.Gigs); Text(" Tambah band", color = Skena.Gigs)
            }
            Field(genre, { genre = it }, "Genre")
            Field(price, { price = it }, "Harga")
            Field(link, { link = it }, "Link")
        }

        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancel) { Text("Batal", color = Skena.TextSecondary) }
            Spacer(Modifier.width(8.dp))
            val bands = lineup.filter { it.name.isNotBlank() }.map {
                val o = it.origin.trim().ifBlank { null }
                Band(it.name.trim(), origin = o, originSource = o?.let { "Input komunitas" })
            }
            val valid = if (isGig) title.isNotBlank() && venue.isNotBlank() && bands.isNotEmpty() else name.isNotBlank()
            Button(
                enabled = valid,
                onClick = {
                    if (isGig) onSaveGig(
                        title.trim(), venue.trim(), start, bands,
                        genre.trim().ifBlank { null }, price.trim().ifBlank { null },
                        link.trim().ifBlank { null }?.let { if (it.startsWith("http")) it else "https://$it" },
                    ) else onSaveSpot(name.trim(), desc.trim())
                },
                colors = ButtonDefaults.buttonColors(containerColor = if (isGig) Skena.Gigs else Skena.Cafe),
                shape = RoundedCornerShape(14.dp),
            ) { Text("Simpan") }
        }
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: String, singleLine: Boolean = true) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = singleLine,
        colors = fieldColors(), shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    )
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Skena.TextPrimary,
    unfocusedTextColor = Skena.TextPrimary,
    focusedBorderColor = Skena.Accent,
    unfocusedBorderColor = Skena.Outline,
    focusedLabelColor = Skena.Accent,
    unfocusedLabelColor = Skena.TextMuted,
    cursorColor = Skena.Accent,
)
