package com.example.skedarfppemob.data

import android.content.Context
import com.example.skedarfppemob.model.AppSettings

/** Pengaturan aplikasi di SharedPreferences. [Haptics] juga membaca file ini langsung. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load() = AppSettings(
        privateAccount = prefs.getBoolean("private", false),
        haptics = prefs.getBoolean(KEY_HAPTICS, true),
        animatedBackground = prefs.getBoolean("aurora_anim", true),
        darkMap = prefs.getBoolean("dark_map", true),
        showOthersSpills = prefs.getBoolean("others_spills", true),
    )

    fun save(s: AppSettings) {
        prefs.edit()
            .putBoolean("private", s.privateAccount)
            .putBoolean(KEY_HAPTICS, s.haptics)
            .putBoolean("aurora_anim", s.animatedBackground)
            .putBoolean("dark_map", s.darkMap)
            .putBoolean("others_spills", s.showOthersSpills)
            .apply()
    }

    companion object {
        const val PREFS = "skedar_settings"
        const val KEY_HAPTICS = "haptics"
    }
}
