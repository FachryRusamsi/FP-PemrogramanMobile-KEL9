package com.example.skedarfppemob.data

import com.example.skedarfppemob.model.DataSource
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceType
import org.json.JSONArray
import org.json.JSONObject

/** Google Places API (New) — Nearby Search. Butuh GOOGLE_PLACES_API_KEY. */
object GooglePlaces {
    private const val URL = "https://places.googleapis.com/v1/places:searchNearby"
    private val FIELDS = listOf(
        "places.id", "places.displayName", "places.formattedAddress", "places.shortFormattedAddress",
        "places.location", "places.rating", "places.userRatingCount", "places.priceLevel",
        "places.currentOpeningHours", "places.regularOpeningHours", "places.nationalPhoneNumber",
        "places.websiteUri", "places.photos", "places.primaryType", "places.primaryTypeDisplayName",
        "places.editorialSummary", "places.outdoorSeating", "places.liveMusic", "places.goodForGroups",
        "places.servesBreakfast", "places.reservable",
    ).joinToString(",")

    suspend fun nearby(
        key: String,
        lat: Double,
        lng: Double,
        radiusMeters: Double,
        types: List<String>,
        placeType: PlaceType,
    ): List<Place> {
        val body = JSONObject().apply {
            put("includedTypes", JSONArray(types))
            put("maxResultCount", 20)
            put("rankPreference", "DISTANCE")
            put("languageCode", "id")
            put("locationRestriction", JSONObject().put("circle", JSONObject().apply {
                put("center", JSONObject().put("latitude", lat).put("longitude", lng))
                put("radius", radiusMeters)
            }))
        }.toString()
        val text = Http.postJson(URL, body, mapOf("X-Goog-Api-Key" to key, "X-Goog-FieldMask" to FIELDS))
        val arr = JSONObject(text).optJSONArray("places") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { parse(arr.getJSONObject(it), key, placeType) }
    }

    private fun parse(o: JSONObject, key: String, placeType: PlaceType): Place? {
        val loc = o.optJSONObject("location") ?: return null
        val name = o.optJSONObject("displayName")?.optString("text").orEmpty().ifBlank { return null }
        val hours = o.optJSONObject("currentOpeningHours") ?: o.optJSONObject("regularOpeningHours")
        val weekday = hours?.optJSONArray("weekdayDescriptions")
        val photoName = o.optJSONArray("photos")?.optJSONObject(0)?.optString("name")
        val amenities = buildList {
            if (o.optBoolean("liveMusic")) add("Live music")
            if (o.optBoolean("outdoorSeating")) add("Outdoor")
            if (o.optBoolean("goodForGroups")) add("Cocok rame-rame")
            if (o.optBoolean("servesBreakfast")) add("Sarapan")
            if (o.optBoolean("reservable")) add("Bisa reservasi")
        }
        return Place(
            id = "g:" + o.optString("id"),
            name = name,
            type = placeType,
            latitude = loc.optDouble("latitude"),
            longitude = loc.optDouble("longitude"),
            source = DataSource.GOOGLE,
            description = o.optJSONObject("editorialSummary")?.optString("text")?.ifBlank { null },
            address = o.optString("shortFormattedAddress").ifBlank { o.optString("formattedAddress") }.ifBlank { null },
            category = o.optJSONObject("primaryTypeDisplayName")?.optString("text")?.ifBlank { null },
            rating = if (o.has("rating")) o.optDouble("rating") else null,
            ratingCount = if (o.has("userRatingCount")) o.optInt("userRatingCount") else null,
            priceLevel = when (o.optString("priceLevel")) {
                "PRICE_LEVEL_INEXPENSIVE" -> 1
                "PRICE_LEVEL_MODERATE" -> 2
                "PRICE_LEVEL_EXPENSIVE" -> 3
                "PRICE_LEVEL_VERY_EXPENSIVE" -> 4
                else -> null
            },
            openNow = o.optJSONObject("currentOpeningHours")?.let { if (it.has("openNow")) it.optBoolean("openNow") else null },
            openingHours = weekday?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
            phone = o.optString("nationalPhoneNumber").ifBlank { null },
            website = o.optString("websiteUri").ifBlank { null },
            photoUrl = photoName?.takeIf { it.isNotBlank() }
                ?.let { "https://places.googleapis.com/v1/$it/media?maxWidthPx=800&key=$key" },
            amenities = amenities,
        )
    }
}
