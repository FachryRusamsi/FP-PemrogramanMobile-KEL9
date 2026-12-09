package com.example.skedarfppemob.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SkenaColorScheme = darkColorScheme(
    primary = Skena.Accent,
    onPrimary = Skena.TextPrimary,
    primaryContainer = Skena.AccentSoft,
    onPrimaryContainer = Skena.Accent,
    secondary = Skena.Cafe,
    tertiary = Skena.Gigs,
    background = Skena.Bg,
    onBackground = Skena.TextPrimary,
    surface = Skena.Surface,
    onSurface = Skena.TextPrimary,
    surfaceVariant = Skena.SurfaceHigh,
    onSurfaceVariant = Skena.TextSecondary,
    surfaceContainer = Skena.Surface,
    surfaceContainerHigh = Skena.SurfaceHigh,
    surfaceContainerLow = Skena.Surface,
    outline = Skena.Outline,
    outlineVariant = Skena.Outline,
    error = Skena.Danger,
)

/** Aplikasi sengaja selalu gelap — identitas visual "skena" tidak ikut dynamic color. */
@Composable
fun SKEDARFPPemobTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SkenaColorScheme,
        typography = Typography,
        content = content
    )
}
