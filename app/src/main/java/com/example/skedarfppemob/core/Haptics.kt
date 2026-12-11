package com.example.skedarfppemob.core

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.skedarfppemob.data.SettingsStore

/**
 * Umpan balik haptic (getar) lewat motor vibrator HP.
 *
 * - API 29+ memakai efek bawaan sistem (EFFECT_TICK / CLICK / HEAVY_CLICK) supaya terasa
 *   "renyah" seperti haptic keyboard.
 * - HP lama (API 24-28) memakai getaran one-shot pendek sebagai gantinya.
 */
class Haptics(context: Context) {
    private val prefs = context.getSharedPreferences(SettingsStore.PREFS, Context.MODE_PRIVATE)
    private val enabled: Boolean get() = prefs.getBoolean(SettingsStore.KEY_HAPTICS, true)
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    val available: Boolean get() = vibrator?.hasVibrator() == true

    /** Sangat ringan — ganti filter, geser pilihan. */
    fun tick() = predefined(EFFECT_TICK, fallbackMs = 10)

    /** Klik biasa — pilih marker, tombol penting. */
    fun click() = predefined(EFFECT_CLICK, fallbackMs = 20)

    /** Klik berat — tahan lama di peta, jepret kamera, hapus. */
    fun heavy() = predefined(EFFECT_HEAVY_CLICK, fallbackMs = 40)

    /** Dua ketukan — tempat berhasil di-spill / disimpan. */
    fun success() = waveform(longArrayOf(0, 25, 70, 45), intArrayOf(0, 160, 0, 255))

    /** Tiga ketukan cepat — input salah. */
    fun error() = waveform(longArrayOf(0, 30, 50, 30, 50, 30), intArrayOf(0, 200, 0, 200, 0, 200))

    @Suppress("DEPRECATION")
    private fun predefined(effectId: Int, fallbackMs: Long) {
        if (!enabled) return
        val v = vibrator?.takeIf { it.hasVibrator() } ?: return
        try {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                    v.vibrate(VibrationEffect.createPredefined(effectId))
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ->
                    v.vibrate(VibrationEffect.createOneShot(fallbackMs, VibrationEffect.DEFAULT_AMPLITUDE))
                else -> v.vibrate(fallbackMs)
            }
        } catch (_: Exception) { /* vibrator dimatikan / tidak diizinkan — abaikan */ }
    }

    @Suppress("DEPRECATION")
    private fun waveform(timings: LongArray, amplitudes: IntArray) {
        if (!enabled) return
        val v = vibrator?.takeIf { it.hasVibrator() } ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (v.hasAmplitudeControl()) VibrationEffect.createWaveform(timings, amplitudes, -1)
                else VibrationEffect.createWaveform(timings, -1)
                v.vibrate(effect)
            } else {
                v.vibrate(timings, -1)
            }
        } catch (_: Exception) { }
    }

    private companion object {
        // Nilai konstanta VibrationEffect.EFFECT_* (API 29). Ditulis langsung supaya kode
        // tetap compile/aman di minSdk 24; hanya dipakai saat SDK_INT >= Q.
        const val EFFECT_CLICK = 0
        const val EFFECT_TICK = 2
        const val EFFECT_HEAVY_CLICK = 5
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val ctx = LocalContext.current
    return remember(ctx) { Haptics(ctx.applicationContext) }
}
