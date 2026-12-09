package com.example.skedarfppemob.data

import com.example.skedarfppemob.model.Band
import com.example.skedarfppemob.model.DataSource
import com.example.skedarfppemob.model.GigEvent
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceType
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Jadwal gigs real-time dari Ticketmaster Discovery API (butuh TICKETMASTER_API_KEY).
 * Setiap acara membawa daftar artis (attractions) = lineup band.
 */
class GigsRepository {

    suspend fun upcomingNear(lat: Double, lng: Double, radiusKm: Int = 50): List<Place> {
        val key = ApiKeys.ticketmaster ?: return emptyList()
        val url = "https://app.ticketmaster.com/discovery/v2/events.json" +
            "?apikey=${Http.enc(key)}&latlong=$lat,$lng&radius=$radiusKm&unit=km" +
            "&classificationName=music&sort=date,asc&size=60&locale=*"
        val root = JSONObject(Http.get(url))
        val events = root.optJSONObject("_embedded")?.optJSONArray("events") ?: return emptyList()
        return (0 until events.length()).mapNotNull { parseEvent(events.getJSONObject(it)) }
    }

    private fun parseEvent(e: JSONObject): Place? {
        val emb = e.optJSONObject("_embedded") ?: return null
        val venue = emb.optJSONArray("venues")?.optJSONObject(0) ?: return null
        val loc = venue.optJSONObject("location") ?: return null
        val vLat = loc.optString("latitude").toDoubleOrNull() ?: return null
        val vLng = loc.optString("longitude").toDoubleOrNull() ?: return null

        val genre = e.optJSONArray("classifications")?.optJSONObject(0)?.let { c ->
            listOfNotNull(
                c.optJSONObject("genre")?.optString("name"),
                c.optJSONObject("subGenre")?.optString("name"),
            ).filter { it.isNotBlank() && it != "Undefined" && it != "Other" }.distinct().joinToString(" / ")
        }?.ifBlank { null }

        val lineup = emb.optJSONArray("attractions")?.let { a ->
            (0 until a.length()).map { i ->
                val at = a.getJSONObject(i)
                val g = at.optJSONArray("classifications")?.optJSONObject(0)
                    ?.optJSONObject("genre")?.optString("name")?.takeIf { it.isNotBlank() && it != "Undefined" }
                Band(name = at.optString("name"), genre = g)
            }
        }.orEmpty()

        val start = e.optJSONObject("dates")?.optJSONObject("start")
        val dateTime = start?.optString("dateTime")?.ifBlank { null }
        val localDate = start?.optString("localDate")?.ifBlank { null }
        val localTime = start?.optString("localTime")?.ifBlank { null }
        val epoch = dateTime?.let { parseIsoUtc(it) }
            ?: localDate?.let { parseLocal(it, localTime ?: "00:00:00") }

        val price = e.optJSONArray("priceRanges")?.optJSONObject(0)?.let { p ->
            val cur = p.optString("currency")
            val min = p.optDouble("min", Double.NaN)
            val max = p.optDouble("max", Double.NaN)
            when {
                min.isNaN() -> null
                max.isNaN() || max == min -> Format.money(min, cur)
                else -> "${Format.money(min, cur)} – ${Format.money(max, cur)}"
            }
        }

        val image = e.optJSONArray("images")?.let { imgs ->
            (0 until imgs.length()).map { imgs.getJSONObject(it) }
                .filter { it.optString("ratio") == "16_9" }
                .maxByOrNull { it.optInt("width") }?.optString("url")
        }

        val venueAddr = listOfNotNull(
            venue.optJSONObject("address")?.optString("line1")?.ifBlank { null },
            venue.optJSONObject("city")?.optString("name")?.ifBlank { null },
        ).joinToString(", ").ifBlank { null }

        val title = e.optString("name")
        return Place(
            id = "tm:" + e.optString("id"),
            name = venue.optString("name").ifBlank { title },
            type = PlaceType.GIGS,
            latitude = vLat,
            longitude = vLng,
            source = DataSource.TICKETMASTER,
            address = venueAddr,
            category = genre ?: "Konser",
            website = e.optString("url").ifBlank { null },
            photoUrl = image,
            gig = GigEvent(
                title = title,
                startEpochMillis = epoch,
                dateLabel = epoch?.let { Format.eventDate(it, hasTime = localTime != null || dateTime != null) }
                    ?: (localDate ?: "Tanggal menyusul"),
                lineup = lineup.ifEmpty { listOf(Band(name = title)) },
                genre = genre,
                priceLabel = price,
                ticketUrl = e.optString("url").ifBlank { null },
            ),
        )
    }

    private fun parseIsoUtc(s: String): Long? = try {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(s)?.time
    } catch (_: Exception) { null }

    private fun parseLocal(date: String, time: String): Long? = try {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse("$date $time")?.time
    } catch (_: Exception) { null }
}
