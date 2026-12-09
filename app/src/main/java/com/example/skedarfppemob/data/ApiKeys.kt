package com.example.skedarfppemob.data

import com.example.skedarfppemob.BuildConfig

/**
 * API key opsional, diisi dari `local.properties` (tidak ikut ke git):
 *
 *   GOOGLE_PLACES_API_KEY=...   -> rating, jumlah ulasan, harga, jam buka & foto cafe (Google Places API New)
 *   TICKETMASTER_API_KEY=...    -> jadwal konser + lineup real-time (Ticketmaster Discovery API)
 *
 * Tanpa key, aplikasi tetap jalan memakai data live OpenStreetMap + MusicBrainz.
 */
object ApiKeys {
    val googlePlaces: String? = BuildConfig.GOOGLE_PLACES_API_KEY.takeIf { it.isNotBlank() }
    val ticketmaster: String? = BuildConfig.TICKETMASTER_API_KEY.takeIf { it.isNotBlank() }
}
