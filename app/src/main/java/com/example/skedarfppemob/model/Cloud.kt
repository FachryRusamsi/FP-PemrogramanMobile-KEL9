package com.example.skedarfppemob.model

/** Profil yang bisa dilihat user lain (disimpan di Firestore: users/{uid}). */
data class PublicProfile(
    val uid: String,
    val name: String,
    val username: String,
    val bio: String,
    val avatarMain: String?,     // thumbnail JPEG dalam Base64 (kecil, ~10 KB)
    val avatarPip: String?,
    val streak: Int,
    val momentCount: Int,
    val visitedCount: Int,
    val spillCount: Int,
    val updatedAt: Long,
    /** Akun privat: jurnal & ulasan hanya terlihat oleh pengikut yang sudah disetujui. */
    val isPrivate: Boolean = false,
) {
    val displayName: String get() = name.ifBlank { "Anak Skena" }
    val handle: String get() = username.ifBlank { "anakskena" }
    val initials: String
        get() = displayName.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
}

/** Ulasan satu user untuk satu tempat (Firestore: reviews/{uid}_{placeKey}). */
data class CommunityReview(
    val uid: String,
    val authorName: String,
    val authorHandle: String,
    val authorThumb: String?,    // Base64
    val placeId: String,
    val placeName: String,
    val placeType: PlaceType,
    val latitude: Double,
    val longitude: Double,
    val rating: Float?,
    val liked: Boolean,
    val favMenu: List<String>,
    val review: String?,
    val visitedAt: Long?,
    val updatedAt: Long,
    val authorPrivate: Boolean = false,
)

sealed interface CloudStatus {
    /** google-services.json belum dipasang -> semua data hanya di HP ini. */
    data object Disabled : CloudStatus
    data object Connecting : CloudStatus
    data class Online(val uid: String) : CloudStatus
    data class Error(val message: String) : CloudStatus
}
