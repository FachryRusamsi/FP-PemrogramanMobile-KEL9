package com.example.skedarfppemob.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Palet "party recap": tinta ungu gelap, cahaya aurora (lime, violet, biru, mint) & chrome.
object Skena {
    val Bg = Color(0xFF07061A)
    val Surface = Color(0xFF13122F)
    val SurfaceHigh = Color(0xFF1E1C46)
    val Outline = Color(0xFF2E2B63)

    val TextPrimary = Color(0xFFF4F3FF)
    val TextSecondary = Color(0xFFB4B1D8)
    val TextMuted = Color(0xFF7672A6)

    val Accent = Color(0xFF8B5CFF)      // violet brand
    val AccentSoft = Color(0x338B5CFF)
    val Lime = Color(0xFFC8FF3D)        // cahaya hijau neon

    val Cafe = Color(0xFF4D8DFF)        // biru listrik untuk cafe
    val Gigs = Color(0xFFFF5FD2)        // pink untuk gigs
    val Venue = Color(0xFFB79CFF)       // lavender untuk venue tanpa jadwal
    val Moment = Color(0xFFD4FF3F)      // lime untuk momen
    val Spill = Color(0xFF3DFFC5)       // mint untuk tempat yang kamu spill sendiri

    val Star = Color(0xFFFFD84D)
    val Success = Color(0xFF3DFFB0)
    val Danger = Color(0xFFFF6B8B)
}

object SkenaBrush {
    /** Logam chrome mengilap — untuk judul & logo. */
    val Chrome = Brush.linearGradient(
        0f to Color(0xFFFFFFFF), 0.35f to Color(0xFFD9DCF5), 0.55f to Color(0xFF8E94C6),
        0.75f to Color(0xFFF2F3FF), 1f to Color(0xFFA9AED6),
    )
    /** Holografik ungu-biru-pink — untuk kartu utama. */
    val Holo = Brush.linearGradient(listOf(Color(0xFF6A3DFF), Color(0xFF3D63FF), Color(0xFFC04DFF)))
    /** Aurora hijau-mint-violet — untuk aksen tipis (garis, cincin). */
    val Aurora = Brush.linearGradient(listOf(Skena.Lime, Skena.Spill, Skena.Accent))
}
