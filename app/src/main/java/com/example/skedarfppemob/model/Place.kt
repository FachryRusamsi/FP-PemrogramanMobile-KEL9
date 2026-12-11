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
    val createdAt: Long? = null,           // kapan di-spill (khusus tempat komunitas)
    val ownerUid: String? = null,          // uid Firebase yang men-spill (null = spill lokal milik sendiri)
    val ownerName: String? = null,         // "@username" yang men-spill
) {
    /** Venue musik tanpa jadwal acara yang diketahui. */
    val isVenueOnly: Boolean get() = type == PlaceType.GIGS && gig == null

    /** Status buka saat INI (bukan saat data diambil). null = jam buka tidak diketahui. */
    val isOpen: Boolean? get() = hoursSpec?.let { com.example.skedarfppemob.data.OpeningHours.isOpenNow(it) } ?: openNow
}

/**
 * Catatan pribadi user untuk satu tempat — ala Letterboxd tapi buat cafe & skena.
 * Menyimpan salinan info dasar tempat supaya tetap tampil di Arsip walau tempatnya
 * sudah di luar jangkauan pencarian live.
 */
data class PlaceLog(
    val placeId: String,
    val placeName: String,
    val placeType: PlaceType,
    val latitude: Double,
    val longitude: Double,
    val category: String? = null,
    val spilled: Boolean = false,
    val rating: Float? = null,             // 0.5..5.0, kelipatan 0.5. null = belum dirating
    val liked: Boolean = false,            // ♥ tempat favorit
    val wantToGo: Boolean = false,         // 🔖 "mau dicoba" (watchlist)
    val favMenu: List<String> = emptyList(),
    val review: String? = null,
    val visitedAt: Long? = null,           // tanggal kunjungan (diary)
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val isEmpty: Boolean
        get() = rating == null && !liked && !wantToGo && favMenu.isEmpty() && review.isNullOrBlank() && visitedAt == null

    /** Muncul di diary kalau sudah pernah dikunjungi / dirating / diulas. */
    val inDiary: Boolean get() = visitedAt != null || rating != null || !review.isNullOrBlank()

    fun toPlace(): Place = Place(
        id = placeId, name = placeName, type = placeType, latitude = latitude, longitude = longitude,
        source = if (spilled) DataSource.COMMUNITY else DataSource.OSM, category = category,
    )

    companion object {
        fun from(p: Place) = PlaceLog(
            placeId = p.id, placeName = p.gig?.title ?: p.name, placeType = p.type,
            latitude = p.latitude, longitude = p.longitude,
            category = if (p.gig != null) "@ ${p.name}" else p.category,
            spilled = p.source == DataSource.COMMUNITY,
        )
    }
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
    val placeId: String? = null,     // id tempat (kalau momen diambil di tempat tertentu)
)
