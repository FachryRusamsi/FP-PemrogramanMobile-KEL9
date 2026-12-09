package com.example.skedarfppemob.data

import android.util.Log
import org.json.JSONObject
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Query OpenStreetMap secara live lewat Overpass API (gratis, tanpa API key).
 * Server publik sering penuh, jadi dicoba beberapa mirror berurutan.
 */
object Overpass {
    private val ENDPOINTS = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
        "https://overpass.private.coffee/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter",
    )

    data class Element(val id: String, val lat: Double, val lon: Double, val tags: Map<String, String>)

    suspend fun query(body: String): List<Element> {
        val ql = "[out:json][timeout:15];($body);out center tags 120;"
        var lastError: Exception? = null
        for (ep in ENDPOINTS) {
            try {
                val text = Http.postForm(ep, mapOf("data" to ql), readTimeoutMs = 20_000)
                if (!text.trimStart().startsWith("{")) throw IOException("Respon bukan JSON dari $ep")
                return parse(text)
            } catch (e: CancellationException) {
                throw e // refresh dibatalkan (mis. lokasi berubah) — jangan lanjut ke mirror lain
            } catch (e: Exception) {
                Log.w("Overpass", "Gagal di $ep: ${e.message?.lineSequence()?.firstOrNull()}")
                lastError = e
            }
        }
        throw lastError ?: IOException("Semua server Overpass gagal")
    }

    private fun parse(text: String): List<Element> {
        val arr = JSONObject(text).optJSONArray("elements") ?: return emptyList()
        val out = ArrayList<Element>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val lat = if (o.has("lat")) o.getDouble("lat") else o.optJSONObject("center")?.optDouble("lat") ?: continue
            val lon = if (o.has("lon")) o.getDouble("lon") else o.optJSONObject("center")?.optDouble("lon") ?: continue
            val tagsJson = o.optJSONObject("tags") ?: continue
            val tags = HashMap<String, String>()
            tagsJson.keys().forEach { k -> tags[k] = tagsJson.getString(k) }
            if (tags["name"].isNullOrBlank()) continue
            out += Element("${o.optString("type")}/${o.optLong("id")}", lat, lon, tags)
        }
        return out
    }

    // ---- Helper tag OSM -> data tampilan ----

    fun address(tags: Map<String, String>): String? {
        val street = tags["addr:street"]
        val number = tags["addr:housenumber"]
        val city = tags["addr:city"] ?: tags["addr:district"] ?: tags["addr:subdistrict"]
        val first = listOfNotNull(street, number).joinToString(" ").ifBlank { null }
        return listOfNotNull(first, city).joinToString(", ").ifBlank { tags["addr:full"] }
    }

    fun website(tags: Map<String, String>): String? {
        tags["website"]?.let { return it }
        tags["contact:website"]?.let { return it }
        val ig = tags["contact:instagram"] ?: tags["instagram"] ?: return null
        return if (ig.startsWith("http")) ig else "https://instagram.com/${ig.removePrefix("@")}"
    }

    fun phone(tags: Map<String, String>): String? = tags["phone"] ?: tags["contact:phone"]
}
