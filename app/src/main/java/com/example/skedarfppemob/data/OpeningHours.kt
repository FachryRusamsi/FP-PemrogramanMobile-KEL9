package com.example.skedarfppemob.data

import java.util.Calendar

/**
 * Parser ringan untuk tag `opening_hours` OSM yang paling umum, mis.
 * "Mo-Fr 08:00-22:00; Sa,Su 10:00-23:00", "24/7", "Mo-Su 16:00-02:00".
 * Mengembalikan null kalau format terlalu rumit — UI lalu cukup menampilkan teks aslinya.
 */
object OpeningHours {
    private val DAYS = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
    private val DAY_ID = mapOf(
        "Mo" to "Senin", "Tu" to "Selasa", "We" to "Rabu", "Th" to "Kamis",
        "Fr" to "Jumat", "Sa" to "Sabtu", "Su" to "Minggu", "PH" to "Libur nasional",
    )

    fun isOpenNow(spec: String?, now: Calendar = Calendar.getInstance()): Boolean? {
        if (spec.isNullOrBlank()) return null
        val s = spec.trim()
        if (s == "24/7") return true
        val today = (now.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Senin = 0
        val minutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        var result: Boolean? = null
        var matched = false
        for (rawRule in s.split(';')) {
            val rule = rawRule.trim()
            if (rule.isEmpty()) continue
            val firstSpace = rule.indexOf(' ')
            val head = if (firstSpace > 0) rule.substring(0, firstSpace) else rule
            val (daysPart, timesPart) = if (head.first().isDigit()) null to rule
            else if (firstSpace > 0) head to rule.substring(firstSpace + 1).trim()
            else return null
            if (daysPart != null) {
                val days = parseDays(daysPart) ?: return null
                if (days.isEmpty()) continue // hanya PH
                if (today !in days) continue
            }
            matched = true
            if (timesPart == "off" || timesPart == "closed") { result = false; continue }
            var open = false
            for (range in timesPart.split(',')) {
                val (a, b) = range.trim().split('-').takeIf { it.size == 2 } ?: return null
                val start = toMinutes(a) ?: return null
                val end = toMinutes(b) ?: return null
                open = open || if (end > start) minutes in start until end else minutes >= start || minutes < end
            }
            result = open
        }
        return if (matched) result else false
    }

    /** Ubah spec OSM jadi baris-baris yang lebih ramah dibaca. */
    fun humanize(spec: String?): List<String> {
        if (spec.isNullOrBlank()) return emptyList()
        if (spec.trim() == "24/7") return listOf("Buka 24 jam, setiap hari")
        return spec.split(';').map { it.trim() }.filter { it.isNotEmpty() }.map { rule ->
            var r = rule
            DAY_ID.forEach { (k, v) -> r = r.replace(Regex("\\b$k\\b"), v) }
            r.replace("off", "tutup").replace("-", "–")
        }
    }

    private fun parseDays(part: String): Set<Int>? {
        val out = HashSet<Int>()
        for (token in part.split(',')) {
            val t = token.trim()
            if (t == "PH" || t == "SH") continue
            if ('-' in t) {
                val (a, b) = t.split('-')
                val i = DAYS.indexOf(a); val j = DAYS.indexOf(b)
                if (i < 0 || j < 0) return null
                var k = i
                while (true) { out += k; if (k == j) break; k = (k + 1) % 7 }
            } else {
                val i = DAYS.indexOf(t)
                if (i < 0) return null
                out += i
            }
        }
        return out
    }

    private fun toMinutes(hhmm: String): Int? {
        val p = hhmm.trim().split(':')
        if (p.size != 2) return null
        val h = p[0].toIntOrNull() ?: return null
        val m = p[1].toIntOrNull() ?: return null
        return (h % 24) * 60 + m
    }
}
