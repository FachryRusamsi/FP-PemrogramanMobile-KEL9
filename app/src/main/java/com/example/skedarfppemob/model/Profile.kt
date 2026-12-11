package com.example.skedarfppemob.model

/**
 * Profil user. Foto profilnya ala BeReal: dua foto (utama + kecil) dari kamera
 * depan & belakang, ditampilkan sebagai lingkaran besar dengan lingkaran kecil di pojok.
 */
data class Profile(
    val name: String = "",
    val username: String = "",
    val bio: String = "",
    val avatarMain: String? = null,   // path file foto utama
    val avatarPip: String? = null,    // path file foto kecil (boleh null)
    val avatarUpdatedAt: Long = 0L,
    val joinedAt: Long = System.currentTimeMillis(),
) {
    val displayName: String get() = name.ifBlank { "Anak Skena" }
    val handle: String get() = username.ifBlank { "anakskena" }
    val initials: String
        get() = displayName.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
}

/** Satu tempat yang pernah dikunjungi — gabungan dari jurnal ("sudah ke sini") dan momen di tempat itu. */
data class VisitedPlace(
    val key: String,
    val placeId: String?,
    val name: String,
    val type: PlaceType?,
    val latitude: Double?,
    val longitude: Double?,
    val spilled: Boolean,
    val momentCount: Int,
    val lastVisit: Long,
    val rating: Float?,
    val liked: Boolean,
    val coverMoment: String?,         // path foto momen terbaru di tempat ini
)
