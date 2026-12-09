package com.example.skedarfppemob.data

import android.util.Log
import com.example.skedarfppemob.model.DataSource
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceType
import kotlin.coroutines.cancellation.CancellationException

/**
 * Mengambil cafe & venue musik di sekitar user secara live.
 * Urutan sumber: Google Places (kalau ada key) -> OpenStreetMap (selalu tersedia).
 */
class PlacesRepository {

    suspend fun cafesNear(lat: Double, lng: Double, radius: Int = 2500): List<Place> {
        ApiKeys.googlePlaces?.let { key ->
            try {
                val g = GooglePlaces.nearby(key, lat, lng, radius.toDouble(), listOf("cafe", "coffee_shop"), PlaceType.COFFEE_SHOP)
                if (g.isNotEmpty()) return g
            } catch (e: Exception) {
                Log.w(TAG, "Google Places cafe gagal, pakai OSM", e)
            }
        }
        val els = osmWithFallback(
            overpassBody = """
            nwr["amenity"="cafe"](around:$radius,$lat,$lng);
            nwr["shop"="coffee"](around:$radius,$lat,$lng);
            """.trimIndent(),
            nominatimAmenities = listOf("cafe"),
            lat = lat, lng = lng, radius = radius,
        )
        return els.map { osmCafe(it) }
    }

    suspend fun musicVenuesNear(lat: Double, lng: Double, radius: Int = 10000): List<Place> {
        ApiKeys.googlePlaces?.let { key ->
            try {
                val g = GooglePlaces.nearby(
                    key, lat, lng, radius.toDouble(),
                    listOf("night_club", "performing_arts_theater", "bar"), PlaceType.GIGS
                ).filter { "Live music" in it.amenities || it.category?.contains("bar", true) == false }
                if (g.isNotEmpty()) return g
            } catch (e: Exception) {
                Log.w(TAG, "Google Places venue gagal, pakai OSM", e)
            }
        }
        val els = osmWithFallback(
            overpassBody = """
            nwr["amenity"~"^(music_venue|nightclub|events_venue|arts_centre|concert_hall)$"](around:$radius,$lat,$lng);
            nwr["live_music"="yes"](around:$radius,$lat,$lng);
            """.trimIndent(),
            nominatimAmenities = listOf("music_venue", "nightclub", "arts_centre"),
            lat = lat, lng = lng, radius = radius,
        )
        return els.map { osmVenue(it) }
    }

    /** Overpass dulu (hasil paling lengkap); kalau semua server penuh, pakai Nominatim. */
    private suspend fun osmWithFallback(
        overpassBody: String,
        nominatimAmenities: List<String>,
        lat: Double, lng: Double, radius: Int,
    ): List<Overpass.Element> = try {
        Overpass.query(overpassBody)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Overpass gagal, fallback ke Nominatim: ${e.message?.lineSequence()?.firstOrNull()}")
        nominatimAmenities.flatMap { a ->
            try { Nominatim.amenity(a, lat, lng, radius) } catch (ce: CancellationException) { throw ce } catch (ne: Exception) {
                Log.w(TAG, "Nominatim $a gagal", ne); emptyList()
            }
        }.distinctBy { it.id }.ifEmpty { throw e }
    }

    private fun osmCafe(e: Overpass.Element): Place {
        val t = e.tags
        val hours = t["opening_hours"]
        val amenities = buildList {
            if (t["internet_access"] in setOf("wlan", "yes", "wifi")) add("Wi-Fi")
            if (t["outdoor_seating"] == "yes") add("Outdoor")
            if (t["live_music"] == "yes") add("Live music")
            if (t["takeaway"] == "yes") add("Takeaway")
            if (t["smoking"] == "no") add("Bebas rokok")
            if (t["smoking"] in setOf("yes", "outside", "separated")) add("Smoking area")
            if (t["wheelchair"] == "yes") add("Ramah kursi roda")
        }
        val cuisine = t["cuisine"]?.split(';')?.joinToString(", ") { it.replace('_', ' ') }
        return Place(
            id = "osm:${e.id}",
            name = t["name"]!!,
            type = PlaceType.COFFEE_SHOP,
            latitude = e.lat,
            longitude = e.lon,
            source = DataSource.OSM,
            description = t["description"],
            address = Overpass.address(t),
            category = listOfNotNull(if (t["shop"] == "coffee") "Toko kopi" else "Cafe", cuisine).joinToString(" • "),
            openNow = OpeningHours.isOpenNow(hours),
            openingHours = OpeningHours.humanize(hours),
            hoursSpec = hours,
            phone = Overpass.phone(t),
            website = Overpass.website(t),
            amenities = amenities,
        )
    }

    private fun osmVenue(e: Overpass.Element): Place {
        val t = e.tags
        val hours = t["opening_hours"]
        val category = when (t["amenity"]) {
            "music_venue" -> "Music venue"
            "nightclub" -> "Klub malam"
            "arts_centre" -> "Ruang seni / pertunjukan"
            "events_venue" -> "Gedung acara"
            "concert_hall" -> "Gedung konser"
            "bar" -> "Bar"
            "pub" -> "Pub"
            "cafe" -> "Cafe"
            else -> "Venue"
        }
        return Place(
            id = "osm:${e.id}",
            name = t["name"]!!,
            type = PlaceType.GIGS,
            latitude = e.lat,
            longitude = e.lon,
            source = DataSource.OSM,
            description = t["description"],
            address = Overpass.address(t),
            category = category,
            openNow = OpeningHours.isOpenNow(hours),
            openingHours = OpeningHours.humanize(hours),
            hoursSpec = hours,
            phone = Overpass.phone(t),
            website = Overpass.website(t),
            amenities = buildList {
                if (t["live_music"] == "yes" || t["amenity"] == "music_venue") add("Live music")
                t["music:genre"]?.let { add(it.replace(';', '/')) }
            },
        )
    }

    companion object { private const val TAG = "PlacesRepository" }
}
