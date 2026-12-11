package com.example.skedarfppemob.features.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.skedarfppemob.BuildConfig
import com.example.skedarfppemob.core.rememberHaptics
import com.example.skedarfppemob.features.SkenaViewModel
import com.example.skedarfppemob.model.AppSettings
import com.example.skedarfppemob.model.CloudStatus
import com.example.skedarfppemob.ui.components.ChromeTitle
import com.example.skedarfppemob.ui.components.RecapLabel
import com.example.skedarfppemob.ui.components.SkedarIcon
import com.example.skedarfppemob.ui.components.glass
import com.example.skedarfppemob.ui.theme.Skena

@Composable
fun SettingsSheet(vm: SkenaViewModel, onEditProfile: () -> Unit, onConnections: () -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val status by vm.cloudStatus.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    fun set(change: (AppSettings) -> AppSettings) { vm.updateSettings(change); haptics.tick() }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
            .padding(horizontal = 20.dp).padding(bottom = 24.dp)
    ) {
        ChromeTitle("pengaturan.", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))

        Section("akun") {
            NavRow(Icons.Rounded.Edit, "Edit profil", onEditProfile)
            Divider()
            if (vm.cloudEnabled) {
                NavRow(Icons.Rounded.Group, "Teman & pengikut", onConnections)
                Divider()
            }
            ToggleRow(Icons.Rounded.Lock, "Akun privat", s.privateAccount) { v -> set { it.copy(privateAccount = v) } }
        }

        Section("privasi") {
            ToggleRow(Icons.Rounded.Place, "Spill orang lain di peta", s.showOthersSpills) { v -> set { it.copy(showOthersSpills = v) } }
        }

        Section("umum") {
            ToggleRow(Icons.Rounded.Vibration, "Getar", s.haptics) { v -> vm.updateSettings { it.copy(haptics = v) } }
            Divider()
            ToggleRow(Icons.Rounded.AutoAwesome, "Animasi latar", s.animatedBackground) { v -> set { it.copy(animatedBackground = v) } }
            Divider()
            ToggleRow(Icons.Rounded.DarkMode, "Peta gelap", s.darkMap) { v -> set { it.copy(darkMap = v) } }
        }

        Section("tentang") {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                SkedarIcon(36.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("SKEDAR", color = Skena.TextPrimary, style = MaterialTheme.typography.titleSmall)
                    Text("Versi ${BuildConfig.VERSION_NAME}", color = Skena.TextMuted, style = MaterialTheme.typography.bodySmall)
                }
                val (color, label) = when (status) {
                    CloudStatus.Disabled -> Skena.TextMuted to "Offline"
                    CloudStatus.Connecting -> Skena.TextMuted to "Menyambung…"
                    is CloudStatus.Online -> Skena.Spill to "Online"
                    is CloudStatus.Error -> Skena.Danger to "Error"
                }
                Icon(Icons.Rounded.Cloud, null, tint = color, modifier = Modifier.size(16.dp))
                Text(" $label", color = color, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    RecapLabel(title, Modifier.padding(start = 4.dp, bottom = 8.dp), color = Skena.TextSecondary)
    Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp))) { content() }
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun Divider() = HorizontalDivider(Modifier.padding(start = 52.dp), color = Skena.Outline.copy(alpha = 0.6f))

@Composable
private fun NavRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon)
        Text(label, color = Skena.TextPrimary, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Skena.TextMuted)
    }
}

@Composable
private fun ToggleRow(icon: ImageVector, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon)
        Text(label, color = Skena.TextPrimary, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White, checkedTrackColor = Skena.Accent,
                uncheckedThumbColor = Skena.TextMuted, uncheckedTrackColor = Skena.SurfaceHigh, uncheckedBorderColor = Skena.Outline,
            ),
        )
    }
}

@Composable
private fun RowIcon(icon: ImageVector) {
    Icon(
        icon, null, tint = Skena.Lime,
        modifier = Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).padding(4.dp),
    )
    Spacer(Modifier.width(12.dp))
}
