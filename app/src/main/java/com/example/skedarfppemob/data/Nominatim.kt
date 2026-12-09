package com.example.skedarfppemob.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import kotlin.math.cos

/**
 * Fallback pencarian POI OpenStreetMap lewat Nominatim, dipakai kalau semua server Overpass
 * sedang penuh. Kebijakan Nominatim: maksimal 1 request/detik, jadi request diantrekan.
 */
object Nominatim {
    private val mutex = Mutex()
    private var last = 0L

    suspend fun amenity(amenity: String, lat: Double, lng: Double, radiusMeters: Int): List<Overpass.Element> {
        val dLat = radiusMeters / 111_320.0
        val dLng = radiusMeters / (111_320.0 * cos(Math.toRadians(lat)).coerceAtLeast(0.01))
        val url = "https://nominatim.openstreetmap.org/search?amenity=${Http.enc(amenity)}&format=jsonv2" +
            "&viewbox=${lng - dLng},${lat + dLat},${lng + dLng},${lat - dLat}&bounded=1&limit=40" +
            "&extratags=1&addressdetails=1&accept-language=id"
        val text = mutex.withLock {
            val wait = 1100 - (System.currentTimeMillis() - last)
            if (wait > 0) delay(wait)
            last = System.currentTimeMillis()
            Http.get(url)
        }
        val arr = JSONArray(text)
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            val name = o.optString("name").ifBlank { return@mapNotNull null }
            val tags = HashMap<String, String>()
            o.optJSONObject("extratags")?.let { ex -> ex.keys().forEach { k -> tags[k] = ex.optString(k) } }
            o.optJSONObject("address")?.let { a ->
                a.optString("road").ifBlank { null }?.let { tags["addr:street"] = it }
                a.optString("house_number").ifBlank { null }?.let { tags["addr:housenumber"] = it }
                (a.optString("suburb").ifBlank { null } ?: a.optString("village").ifBlank { null } ?: a.optString("city_district").ifBlank { null })
                    ?.let { tags["addr:city"] = it }
            }
            tags["name"] = name
            tags[o.optString("category").ifBlank { "amenity" }] = o.optString("type")
            Overpass.Element(
                id = "${o.optString("osm_type")}/${o.optLong("osm_id")}",
                lat = o.optString("lat").toDoubleOrNull() ?: return@mapNotNull null,
                lon = o.optString("lon").toDoubleOrNull() ?: return@mapNotNull null,
                tags = tags,
            )
        }
    }
}
