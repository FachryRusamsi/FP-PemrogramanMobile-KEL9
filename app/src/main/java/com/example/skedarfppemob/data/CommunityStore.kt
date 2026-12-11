package com.example.skedarfppemob.data

import android.content.Context
import com.example.skedarfppemob.model.Band
import com.example.skedarfppemob.model.DataSource
import com.example.skedarfppemob.model.GigEvent
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceType
import org.json.JSONArray
import org.json.JSONObject

/**
 * Spot & gigs yang ditambahkan user sendiri (mis. gigs kampus / kolektif yang cuma diumumkan
 * lewat Instagram). Disimpan permanen di perangkat sebagai JSON.
 */
class CommunityStore(context: Context) {
    private val prefs = context.getSharedPreferences("skedar_community", Context.MODE_PRIVATE)

    fun load(): List<Place> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
        } catch (_: Exception) { emptyList() }
    }

    fun save(places: List<Place>) {
        val arr = JSONArray()
        places.forEach { arr.put(toJson(it)) }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    private fun toJson(p: Place) = JSONObject().apply {
        put("id", p.id); put("name", p.name); put("type", p.type.name)
        put("lat", p.latitude); put("lng", p.longitude)
        put("desc", p.description ?: ""); put("addr", p.address ?: "")
        put("link", p.website ?: "")
        put("created", p.createdAt ?: 0L)
        p.gig?.let { g ->
            put("gig", JSONObject().apply {
                put("title", g.title)
                put("start", g.startEpochMillis ?: -1L)
                put("price", g.priceLabel ?: "")
                put("genre", g.genre ?: "")
                put("ticket", g.ticketUrl ?: "")
                put("lineup", JSONArray().apply {
                    g.lineup.forEach { b -> put(JSONObject().put("name", b.name).put("origin", b.origin ?: "")) }
                })
            })
        }
    }

    private fun fromJson(o: JSONObject): Place {
        val gig = o.optJSONObject("gig")?.let { g ->
            val start = g.optLong("start", -1L).takeIf { it > 0 }
            val lineupArr = g.optJSONArray("lineup") ?: JSONArray()
            GigEvent(
                title = g.optString("title"),
                startEpochMillis = start,
                dateLabel = start?.let { Format.eventDate(it) } ?: "Tanggal menyusul",
                lineup = (0 until lineupArr.length()).map { i ->
                    val b = lineupArr.getJSONObject(i)
                    val origin = b.optString("origin").ifBlank { null }
                    Band(b.optString("name"), origin = origin, originSource = origin?.let { "Input komunitas" })
                },
                genre = g.optString("genre").ifBlank { null },
                priceLabel = g.optString("price").ifBlank { null },
                ticketUrl = g.optString("ticket").ifBlank { null },
            )
        }
        val type = runCatching { PlaceType.valueOf(o.optString("type")) }.getOrDefault(PlaceType.COFFEE_SHOP)
        return Place(
            id = o.optString("id"),
            name = o.optString("name"),
            type = type,
            latitude = o.optDouble("lat"),
            longitude = o.optDouble("lng"),
            source = DataSource.COMMUNITY,
            description = o.optString("desc").ifBlank { null },
            address = o.optString("addr").ifBlank { null },
            category = if (type == PlaceType.GIGS) (gig?.genre ?: "Gigs komunitas") else "Spot komunitas",
            website = o.optString("link").ifBlank { null },
            gig = gig,
            createdAt = o.optLong("created", 0L).takeIf { it > 0 },
        )
    }

    companion object { private const val KEY = "places_v2" }
}
