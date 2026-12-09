package com.example.skedarfppemob.data

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Currency
import java.util.Date
import java.util.Locale

object Format {
    private val ID = Locale.forLanguageTag("id-ID")

    fun distance(meters: Float?): String = when {
        meters == null -> "—"
        meters < 1000 -> "${meters.toInt()} m"
        meters < 10_000 -> String.format(ID, "%.1f km", meters / 1000)
        else -> "${(meters / 1000).toInt()} km"
    }

    /** Perkiraan waktu jalan kaki (~4,8 km/jam). */
    fun walkTime(meters: Float?): String? {
        if (meters == null) return null
        val min = (meters / 80f).toInt().coerceAtLeast(1)
        return if (min < 60) "$min mnt jalan" else "${min / 60} j ${min % 60} mnt jalan"
    }

    fun price(level: Int?): String? = level?.let { "Rp".repeat(it.coerceIn(1, 4)) }

    fun money(amount: Double, currency: String): String = try {
        NumberFormat.getCurrencyInstance(ID).apply {
            this.currency = Currency.getInstance(currency)
            maximumFractionDigits = 0
        }.format(amount)
    } catch (_: Exception) { "$currency ${amount.toLong()}" }

    fun eventDate(epoch: Long, hasTime: Boolean = true): String {
        val pattern = if (hasTime) "EEE, d MMM • HH.mm" else "EEE, d MMM yyyy"
        return SimpleDateFormat(pattern, ID).format(Date(epoch))
    }

    /** "Hari ini", "Besok", "3 hari lagi", ... */
    fun relativeDay(epoch: Long): String {
        val today = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        val days = ((epoch - today.timeInMillis) / 86_400_000L).toInt()
        return when {
            epoch < today.timeInMillis -> "Sudah lewat"
            days == 0 -> "Hari ini"
            days == 1 -> "Besok"
            days < 7 -> "$days hari lagi"
            else -> SimpleDateFormat("d MMM", ID).format(Date(epoch))
        }
    }

    fun timeAgo(epoch: Long): String {
        val diff = (System.currentTimeMillis() - epoch) / 1000
        return when {
            diff < 60 -> "baru saja"
            diff < 3600 -> "${diff / 60} mnt lalu"
            diff < 86_400 -> "${diff / 3600} jam lalu"
            diff < 7 * 86_400 -> "${diff / 86_400} hari lalu"
            else -> SimpleDateFormat("d MMM yyyy", ID).format(Date(epoch))
        }
    }

    fun clock(epoch: Long): String = SimpleDateFormat("HH.mm", ID).format(Date(epoch))
    fun fullDate(epoch: Long): String = SimpleDateFormat("EEEE, d MMMM yyyy", ID).format(Date(epoch))
}
