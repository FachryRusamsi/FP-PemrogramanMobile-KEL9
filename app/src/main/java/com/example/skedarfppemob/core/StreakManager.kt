package com.example.skedarfppemob.core

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.*

class StreakManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("skedar_streak_prefs", Context.MODE_PRIVATE)
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    fun getStreakCount(): Int = prefs.getInt("streak_count", 0)

    fun hasUploadedToday(): Boolean {
        val lastDate = prefs.getString("last_upload_date", "")
        val today = dateFormat.format(Date())
        return lastDate == today
    }

    fun recordUpload() {
        val todayDate = Date()
        val todayStr = dateFormat.format(todayDate)
        val lastDateStr = prefs.getString("last_upload_date", "")

        if (lastDateStr == todayStr) return // Already uploaded today

        var currentStreak = prefs.getInt("streak_count", 0)

        if (lastDateStr.isNullOrEmpty()) {
            currentStreak = 1
        } else {
            // Calculate difference
            try {
                val lastDate = dateFormat.parse(lastDateStr)
                if (lastDate != null) {
                    // Reset to 00:00:00 for accurate day diff
                    val todayCal = Calendar.getInstance().apply { time = todayDate; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
                    val lastCal = Calendar.getInstance().apply { time = lastDate; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
                    
                    val diff = todayCal.timeInMillis - lastCal.timeInMillis
                    val diffDays = diff / (1000 * 60 * 60 * 24)

                    if (diffDays == 1L) {
                        currentStreak += 1
                    } else if (diffDays > 1L) {
                        currentStreak = 1 // Streak broken
                    }
                } else {
                    currentStreak = 1
                }
            } catch (e: Exception) {
                currentStreak = 1
            }
        }

        prefs.edit()
            .putString("last_upload_date", todayStr)
            .putInt("streak_count", currentStreak)
            .apply()
    }
}
