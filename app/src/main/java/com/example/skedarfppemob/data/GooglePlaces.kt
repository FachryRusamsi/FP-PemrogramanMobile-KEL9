package com.example.skedarfppemob.data

import com.example.skedarfppemob.model.DataSource
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceType
import org.json.JSONArray
import org.json.JSONObject

data class GoogleReview(
    val author: String,
    val authorPhoto: String?,
    val authorUri: String?,
    val rating: Int,
    val text: String,
    val relativeTime: String?,
)

data class GooglePhoto(val url: String, val author: String?)

/** Data tambahan dari Google untuk satu tempat (dimuat saat detail dibuka). */
data class GoogleExtras(
    val googleId: String,
    val name: String?,
    val rating: Double?,
    val ratingCount: Int?,
    val summary: String?,
    val reviews: List<GoogleReview>,
    val photos: List<GooglePhoto>,
    val mapsUrl: String?,
    val amenities: List<String>,
)

/** Google Places API (New) — Nearby Search, Place Details, Text Search. Butuh GOOGLE_PLACES_API_KEY. */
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

    // ---------------------------------------------------------------------------------
    // Detail tempat: ulasan, galeri foto, fasilitas lengkap, link Google Maps.
    // ---------------------------------------------------------------------------------

    private val DETAIL_FIELDS = listOf(
        "id", "displayName", "rating", "userRatingCount", "reviews", "photos", "googleMapsUri",
        "editorialSummary", "servesCoffee", "servesDessert", "servesVegetarianFood", "servesBrunch",
        "takeout", "delivery", "dineIn", "allowsDogs", "restroom", "outdoorSeating", "liveMusic",
        "goodForGroups", "paymentOptions", "parkingOptions",
    ).joinToString(",")

    suspend fun details(key: String, googleId: String): GoogleExtras {
        val text = Http.get(
            "https://places.googleapis.com/v1/places/${Http.enc(googleId)}?languageCode=id",
            mapOf("X-Goog-Api-Key" to key, "X-Goog-FieldMask" to DETAIL_FIELDS),
        )
        val o = JSONObject(text)
        val reviews = o.optJSONArray("reviews")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                val r = arr.getJSONObject(i)
                val body = r.optJSONObject("text")?.optString("text")?.ifBlank { null }
                    ?: r.optJSONObject("originalText")?.optString("text")?.ifBlank { null }
                    ?: return@mapNotNull null
                val author = r.optJSONObject("authorAttribution")
                GoogleReview(
                    author = author?.optString("displayName")?.ifBlank { null } ?: "Pengguna Google",
                    authorPhoto = author?.optString("photoUri")?.ifBlank { null },
                    authorUri = author?.optString("uri")?.ifBlank { null },
                    rating = r.optInt("rating", 0),
                    text = body,
                    relativeTime = r.optString("relativePublishTimeDescription").ifBlank { null },
                )
            }
        }.orEmpty()
        val photos = o.optJSONArray("photos")?.let { arr ->
            (0 until minOf(arr.length(), 8)).mapNotNull { i ->
                val ph = arr.getJSONObject(i)
                val name = ph.optString("name").ifBlank { return@mapNotNull null }
                val by = ph.optJSONArray("authorAttributions")?.optJSONObject(0)?.optString("displayName")?.ifBlank { null }
                GooglePhoto("https://places.googleapis.com/v1/$name/media?maxWidthPx=900&key=$key", by)
            }
        }.orEmpty()
        val amenities = buildList {
            if (o.optBoolean("servesCoffee")) add("Kopi")
            if (o.optBoolean("servesDessert")) add("Dessert")
            if (o.optBoolean("servesBrunch")) add("Brunch")
            if (o.optBoolean("servesVegetarianFood")) add("Menu vegetarian")
            if (o.optBoolean("dineIn")) add("Makan di tempat")
            if (o.optBoolean("takeout")) add("Takeaway")
            if (o.optBoolean("delivery")) add("Delivery")
            if (o.optBoolean("outdoorSeating")) add("Outdoor")
            if (o.optBoolean("liveMusic")) add("Live music")
            if (o.optBoolean("goodForGroups")) add("Cocok rame-rame")
            if (o.optBoolean("allowsDogs")) add("Boleh bawa anjing")
            if (o.optBoolean("restroom")) add("Toilet")
            o.optJSONObject("paymentOptions")?.let { pay ->
                if (pay.optBoolean("acceptsCashOnly")) add("Cash only")
                else if (pay.optBoolean("acceptsCreditCards") || pay.optBoolean("acceptsDebitCards")) add("Bayar kartu")
                if (pay.optBoolean("acceptsNfc")) add("Tap to pay")
            }
            o.optJSONObject("parkingOptions")?.let { park ->
                when {
                    park.optBoolean("freeParkingLot") || park.optBoolean("freeStreetParking") -> add("Parkir gratis")
                    park.optBoolean("paidParkingLot") || park.optBoolean("paidStreetParking") -> add("Parkir berbayar")
                }
            }
        }
        return GoogleExtras(
            googleId = o.optString("id", googleId),
            name = o.optJSONObject("displayName")?.optString("text")?.ifBlank { null },
            rating = if (o.has("rating")) o.optDouble("rating") else null,
            ratingCount = if (o.has("userRatingCount")) o.optInt("userRatingCount") else null,
            summary = o.optJSONObject("editorialSummary")?.optString("text")?.ifBlank { null },
            reviews = reviews,
            photos = photos,
            mapsUrl = o.optString("googleMapsUri").ifBlank { null },
            amenities = amenities,
        )
    }

    /**
     * Cari padanan tempat (OSM / hasil spill) di Google lewat Text Search: nama + lokasi.
     * Hanya diterima kalau lokasinya < 250 m dari titik aslinya.
     */
    suspend fun findMatch(key: String, name: String, lat: Double, lng: Double): String? {
        val body = JSONObject().apply {
            put("textQuery", name)
            put("maxResultCount", 3)
            put("languageCode", "id")
            put("locationBias", JSONObject().put("circle", JSONObject().apply {
                put("center", JSONObject().put("latitude", lat).put("longitude", lng))
                put("radius", 300.0)
            }))
        }.toString()
        val text = Http.postJson(
            "https://places.googleapis.com/v1/places:searchText", body,
            mapOf("X-Goog-Api-Key" to key, "X-Goog-FieldMask" to "places.id,places.location"),
        )
        val arr = JSONObject(text).optJSONArray("places") ?: return null
        val d = FloatArray(1)
        for (i in 0 until arr.length()) {
            val p = arr.getJSONObject(i)
            val loc = p.optJSONObject("location") ?: continue
            android.location.Location.distanceBetween(lat, lng, loc.optDouble("latitude"), loc.optDouble("longitude"), d)
            if (d[0] < 250f) return p.optString("id").ifBlank { null }
        }
        return null
    }

    /** Nama-nama tempat di Google Maps di sekitar titik (untuk saran nama saat spill tempat). */
    suspend fun namesNear(key: String, lat: Double, lng: Double, radius: Double = 80.0): List<String> {
        val body = JSONObject().apply {
            put("maxResultCount", 8)
            put("rankPreference", "DISTANCE")
            put("languageCode", "id")
            put("locationRestriction", JSONObject().put("circle", JSONObject().apply {
                put("center", JSONObject().put("latitude", lat).put("longitude", lng))
                put("radius", radius)
            }))
        }.toString()
        val text = Http.postJson(URL, body, mapOf("X-Goog-Api-Key" to key, "X-Goog-FieldMask" to "places.displayName"))
        val arr = JSONObject(text).optJSONArray("places") ?: return emptyList()
        return (0 until arr.length()).mapNotNull {
            arr.getJSONObject(it).optJSONObject("displayName")?.optString("text")?.ifBlank { null }
        }.distinct()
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
