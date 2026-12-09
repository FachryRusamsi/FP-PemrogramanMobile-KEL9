package com.example.skedarfppemob.model

enum class PlaceType { COFFEE_SHOP, GIGS }

/** Dari mana data sebuah tempat berasal — ditampilkan di UI supaya jujur soal sumbernya. */
enum class DataSource(val label: String) {
    GOOGLE("Google Maps"),
    OSM("OpenStreetMap"),
    TICKETMASTER("Ticketmaster"),
    COMMUNITY("Komunitas SKEDAR"),
}

data class Place(
    val id: String,
    val name: String,
    val type: PlaceType,
    val latitude: Double,
    val longitude: Double,
    val source: DataSource,
    val description: String? = null,
    val address: String? = null,
    val category: String? = null,          // "Coffee shop", "Music venue", dst.
    val rating: Double? = null,            // 0..5
    val ratingCount: Int? = null,
    val priceLevel: Int? = null,           // 1..4  ($ .. $$$$)
    val openNow: Boolean? = null,
    val openingHours: List<String> = emptyList(),
    val hoursSpec: String? = null,         // format mentah OSM "Mo-Fr 08:00-22:00", dievaluasi ulang tiap saat
    val phone: String? = null,
    val website: String? = null,
    val photoUrl: String? = null,
    val amenities: List<String> = emptyList(), // "Wi-Fi", "Outdoor", "Live music", ...
    val gig: GigEvent? = null,             // terisi kalau ini acara gigs dengan jadwal
) {
    /** Venue musik tanpa jadwal acara yang diketahui. */
    val isVenueOnly: Boolean get() = type == PlaceType.GIGS && gig == null

    /** Status buka saat INI (bukan saat data diambil). null = jam buka tidak diketahui. */
    val isOpen: Boolean? get() = hoursSpec?.let { com.example.skedarfppemob.data.OpeningHours.isOpenNow(it) } ?: openNow
}

data class GigEvent(
    val title: String,
    val startEpochMillis: Long?,     // null kalau jam tidak diketahui
    val dateLabel: String,           // teks siap tampil, mis. "Sab, 13 Des • 19.30"
    val lineup: List<Band>,
    val genre: String? = null,
    val priceLabel: String? = null,
    val ticketUrl: String? = null,
)

data class Band(
    val name: String,
    val origin: String? = null,      // "Jakarta, Indonesia"
    val genre: String? = null,
    val formedYear: String? = null,
    val originSource: String? = null // "MusicBrainz" / "Input komunitas"
)

data class Moment(
    val id: String,
    val filePath: String,
    val timestamp: Long,
    val placeName: String?,
    val placeType: PlaceType?,
    val latitude: Double?,
    val longitude: Double?,
    val caption: String?,
    val frontFirst: Boolean,
)
