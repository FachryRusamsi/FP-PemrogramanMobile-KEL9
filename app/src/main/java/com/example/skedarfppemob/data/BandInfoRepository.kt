package com.example.skedarfppemob.data

import android.content.Context
import android.util.Log
import com.example.skedarfppemob.model.Band
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.util.Locale

/**
 * Mencari asal band (kota/negara), genre, dan tahun berdiri secara live dari MusicBrainz
 * (database musik terbuka, gratis, tanpa key). Hasil di-cache di SharedPreferences.
 * MusicBrainz membatasi 1 request/detik, jadi semua request diantrekan.
 */
class BandInfoRepository(context: Context) {
    private val prefs = context.getSharedPreferences("skedar_band_cache", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private var lastRequest = 0L

    data class Info(val origin: String?, val genre: String?, val formed: String?)

    /** true kalau band ini sudah pernah dicari dengan sukses (ketemu atau memang tidak ada). */
    fun isResolved(name: String): Boolean = prefs.contains(name.trim().lowercase(Locale.ROOT))

    suspend fun enrich(band: Band): Band {
        if (band.origin != null && band.genre != null) return band
        val info = lookup(band.name) ?: return band
        return band.copy(
            origin = band.origin ?: info.origin,
            genre = band.genre ?: info.genre,
            formedYear = band.formedYear ?: info.formed,
            originSource = band.originSource ?: if (info.origin != null) "MusicBrainz" else null,
        )
    }

    suspend fun lookup(name: String): Info? {
        val key = name.trim().lowercase(Locale.ROOT)
        if (key.isEmpty()) return null
        prefs.getString(key, null)?.let { cached ->
            return if (cached == NOT_FOUND) null else fromJson(JSONObject(cached))
        }
        return mutex.withLock {
            try {
                val q = Http.enc("artist:\"${name.replace("\"", "")}\"")
                // MusicBrainz kadang membalas 503 saat sibuk -> coba ulang dengan jeda makin panjang.
                var text: String? = null
                var attempt = 0
                while (text == null) {
                    val wait = 1100 - (System.currentTimeMillis() - lastRequest)
                    if (wait > 0) delay(wait)
                    lastRequest = System.currentTimeMillis()
                    try {
                        text = Http.get("https://musicbrainz.org/ws/2/artist/?query=$q&fmt=json&limit=3")
                    } catch (e: java.io.IOException) {
                        if (++attempt >= 3) throw e
                        delay(1500L * attempt)
                    }
                }
                val artists = JSONObject(text).optJSONArray("artists")
                var best: JSONObject? = null
                if (artists != null) for (i in 0 until artists.length()) {
                    val a = artists.getJSONObject(i)
                    val sameName = a.optString("name").equals(name.trim(), ignoreCase = true) ||
                        a.optJSONArray("aliases")?.let { al -> (0 until al.length()).any { al.getJSONObject(it).optString("name").equals(name.trim(), true) } } == true
                    if (a.optInt("score") >= 90 && sameName) { best = a; break }
                }
                val info = best?.let { parse(it) }
                prefs.edit().putString(key, info?.let { toJson(it).toString() } ?: NOT_FOUND).apply()
                info
            } catch (e: Exception) {
                Log.w("BandInfo", "Lookup '$name' gagal: ${e.message}")
                null // jangan di-cache, coba lagi nanti
            }
        }
    }

    private fun parse(a: JSONObject): Info {
        val begin = a.optJSONObject("begin-area")?.optString("name")?.ifBlank { null }
        val area = a.optJSONObject("area")?.optString("name")?.ifBlank { null }
        val country = a.optString("country").ifBlank { null }?.let { Locale.Builder().setRegion(it).build().getDisplayCountry(Locale.forLanguageTag("id")) }
        val origin = listOfNotNull(begin, area, country).distinct().take(2).joinToString(", ").ifBlank { null }
        val tags = a.optJSONArray("tags")?.let { t ->
            (0 until t.length()).map { t.getJSONObject(it) }
                .sortedByDescending { it.optInt("count") }
                .map { it.optString("name") }
                .filter { it.isNotBlank() && it.lowercase() !in NON_GENRE_TAGS }
                .take(2)
        }.orEmpty()
        val formed = a.optJSONObject("life-span")?.optString("begin")?.take(4)?.ifBlank { null }
        return Info(origin, tags.joinToString(" / ").ifBlank { null }, formed)
    }

    private fun toJson(i: Info) = JSONObject().put("o", i.origin ?: "").put("g", i.genre ?: "").put("f", i.formed ?: "")
    private fun fromJson(o: JSONObject) = Info(
        o.optString("o").ifBlank { null }, o.optString("g").ifBlank { null }, o.optString("f").ifBlank { null }
    )

    companion object {
        private const val NOT_FOUND = "__none__"
        private val NON_GENRE_TAGS = setOf("indonesia", "indonesian", "jakarta", "bandung", "seen live", "male vocalists", "female vocalists")
    }
}
