package com.example.skedarfppemob.data

import android.content.Context
import com.example.skedarfppemob.model.PlaceLog
import com.example.skedarfppemob.model.PlaceType
import org.json.JSONArray
import org.json.JSONObject

/** Jurnal pribadi user (rating, ♥, menu favorit, ulasan) — disimpan permanen sebagai JSON. */
class PlaceLogStore(context: Context) {
    private val prefs = context.getSharedPreferences("skedar_journal", Context.MODE_PRIVATE)

    fun load(): Map<String, PlaceLog> {
        val raw = prefs.getString(KEY, null) ?: return emptyMap()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }.associateBy { it.placeId }
        } catch (_: Exception) { emptyMap() }
    }

    fun save(logs: Map<String, PlaceLog>) {
        val arr = JSONArray()
        logs.values.forEach { arr.put(toJson(it)) }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    private fun toJson(l: PlaceLog) = JSONObject().apply {
        put("id", l.placeId); put("name", l.placeName); put("type", l.placeType.name)
        put("lat", l.latitude); put("lng", l.longitude)
        put("cat", l.category ?: "")
        put("spilled", l.spilled)
        put("rating", l.rating?.toDouble() ?: -1.0)
        put("liked", l.liked)
        put("want", l.wantToGo)
        put("menu", JSONArray().apply { l.favMenu.forEach { put(it) } })
        put("review", l.review ?: "")
        put("visited", l.visitedAt ?: 0L)
        put("updated", l.updatedAt)
    }

    private fun fromJson(o: JSONObject): PlaceLog {
        val menu = o.optJSONArray("menu") ?: JSONArray()
        return PlaceLog(
            placeId = o.optString("id"),
            placeName = o.optString("name"),
            placeType = runCatching { PlaceType.valueOf(o.optString("type")) }.getOrDefault(PlaceType.COFFEE_SHOP),
            latitude = o.optDouble("lat"),
            longitude = o.optDouble("lng"),
            category = o.optString("cat").ifBlank { null },
            spilled = o.optBoolean("spilled"),
            rating = o.optDouble("rating", -1.0).takeIf { it > 0 }?.toFloat(),
            liked = o.optBoolean("liked"),
            wantToGo = o.optBoolean("want"),
            favMenu = (0 until menu.length()).map { menu.optString(it) }.filter { it.isNotBlank() },
            review = o.optString("review").ifBlank { null },
            visitedAt = o.optLong("visited", 0L).takeIf { it > 0 },
            updatedAt = o.optLong("updated", System.currentTimeMillis()),
        )
    }

    companion object { private const val KEY = "logs_v1" }
}
