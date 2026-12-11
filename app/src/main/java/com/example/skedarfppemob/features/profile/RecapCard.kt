package com.example.skedarfppemob.features.profile

import com.example.skedarfppemob.ui.components.Backdrop
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.skedarfppemob.model.PlaceType
import com.example.skedarfppemob.model.VisitedPlace
import com.example.skedarfppemob.ui.components.RecapLabel
import com.example.skedarfppemob.ui.components.SkedarIcon
import com.example.skedarfppemob.ui.components.aurora
import com.example.skedarfppemob.ui.components.glass
import com.example.skedarfppemob.ui.components.rememberAuroraTime
import com.example.skedarfppemob.ui.theme.Skena
import com.example.skedarfppemob.ui.theme.SkenaBrush
import java.util.Calendar

private data class Persona(val emoji: String, val title: String, val line: String)

/** Julukan ala kartu recap akhir tahun, dihitung dari kebiasaan user. */
private fun persona(moments: Int, streak: Int, visited: List<VisitedPlace>, spills: Int): Persona {
    val cafe = visited.count { it.type == PlaceType.COFFEE_SHOP }
    val gigs = visited.count { it.type == PlaceType.GIGS }
    return when {
        moments == 0 && visited.isEmpty() && spills == 0 -> Persona("✨", "Skena Pemula", "Petualanganmu baru mulai.")
        gigs >= 2 && gigs > cafe -> Persona("🪩", "Paling Susah Diajak Pulang", "Gigs mana lagi minggu ini?")
        spills >= 3 && spills >= cafe -> Persona("📍", "Si Paling Spill", "Tempat rahasia? Udah kamu bocorin.")
        streak >= 3 -> Persona("⚡", "Pemburu Momen", "$streak hari berturut-turut.")
        cafe >= 3 -> Persona("☕", "Si Paling Ngopi", "Barista udah hafal pesananmu.")
        else -> Persona("🌙", "Anak Skena", "Masih banyak tempat buat dijelajah.")
    }
}

/** Kartu "recap" bergaya party: julukan, angka besar, dan tempat paling sering. */
@Composable
fun RecapCard(moments: Int, streak: Int, visited: List<VisitedPlace>, spills: Int) {
    val p = persona(moments, streak, visited, spills)
    val top = visited.maxWithOrNull(compareBy<VisitedPlace>({ it.momentCount }, { if (it.liked) 1 else 0 }, { it.lastVisit }))
    val year = Calendar.getInstance().get(Calendar.YEAR)
    val shape = RoundedCornerShape(30.dp)

    Column(
        Modifier.fillMaxWidth().glass(shape).aurora(rememberAuroraTime(), height = 340.dp, strength = 0.9f, style = Backdrop.WELCOME).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RecapLabel("skedar recap $year", Modifier.weight(1f))
            SkedarIcon(24.dp)
        }
        Spacer(Modifier.height(18.dp))
        Text(p.emoji, style = MaterialTheme.typography.displayMedium)
        Spacer(Modifier.height(8.dp))
        Text(p.title, color = Color.White, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text(p.line, color = Skena.TextSecondary, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))

        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigNumber(moments, "momen", Skena.Lime)
            BigNumber(visited.size, "tempat", Skena.Cafe)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigNumber(streak, "streak", Skena.Gigs)
            BigNumber(spills, "spill", Skena.Spill)
        }

        if (top != null) {
            Spacer(Modifier.height(16.dp))
            Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp), alpha = 0.5f).padding(14.dp)) {
                RecapLabel("paling sering", color = Skena.TextSecondary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${if (top.type == PlaceType.GIGS) "🎸" else "☕"} ${top.name}",
                    style = MaterialTheme.typography.titleLarge.copy(brush = SkenaBrush.Chrome),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RowScope.BigNumber(value: Int, label: String, color: Color) {
    Column(Modifier.weight(1f).glass(RoundedCornerShape(20.dp), alpha = 0.45f).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text("$value", color = color, style = MaterialTheme.typography.displaySmall)
        Text(label.uppercase(), color = Skena.TextSecondary, style = MaterialTheme.typography.labelSmall)
    }
}
