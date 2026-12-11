package com.example.skedarfppemob.data

import android.content.Context
import com.example.skedarfppemob.model.Band
import com.example.skedarfppemob.model.CommunityReview
import com.example.skedarfppemob.model.DataSource
import com.example.skedarfppemob.model.FollowEdge
import com.example.skedarfppemob.model.GigEvent
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceLog
import com.example.skedarfppemob.model.PlaceType
import com.example.skedarfppemob.model.PublicProfile
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Sinkronisasi ke Firebase (paket Spark, gratis):
 *  - users/{uid}               profil publik + thumbnail foto profil
 *  - spills/{placeId}          tempat yang di-spill (terlihat di peta semua user)
 *  - reviews/{uid}_{placeKey}  rating, ♥, menu favorit & ulasan per tempat
 *  - follows/{from}_{to}       relasi follow (status "accepted" / "pending" untuk akun privat)
 *
 * Login memakai akun anonim (tanpa form). Kalau google-services.json belum dipasang,
 * [enabled] = false dan semua fungsi di sini tidak melakukan apa-apa.
 */
class CloudSync(context: Context) {
    val enabled: Boolean = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    val uid: String? get() = if (enabled) auth.currentUser?.uid else null

    suspend fun signIn(): String? {
        if (!enabled) return null
        auth.currentUser?.let { return it.uid }
        return auth.signInAnonymously().await().user?.uid
    }

    // ---------------- Profil ----------------

    suspend fun pushProfile(p: PublicProfile) {
        if (!enabled) return
        val data = mapOf(
            "name" to p.name, "username" to p.username, "bio" to p.bio,
            "avatarMain" to p.avatarMain, "avatarPip" to p.avatarPip,
            "streak" to p.streak, "momentCount" to p.momentCount,
            "visitedCount" to p.visitedCount, "spillCount" to p.spillCount,
            "updatedAt" to p.updatedAt, "private" to p.isPrivate,
        )
        db.collection(USERS).document(p.uid).set(data, SetOptions.merge()).await()
    }

    fun listenProfile(uid: String): Flow<PublicProfile?> =
        if (!enabled) flowOf(null) else callbackFlow {
            val reg = db.collection(USERS).document(uid).addSnapshotListener { snap, _ ->
                trySend(snap?.takeIf { it.exists() }?.let { profileFrom(it) })
            }
            awaitClose { reg.remove() }
        }

    private fun profileFrom(d: DocumentSnapshot) = PublicProfile(
        uid = d.id,
        name = d.getString("name").orEmpty(),
        username = d.getString("username").orEmpty(),
        bio = d.getString("bio").orEmpty(),
        avatarMain = d.getString("avatarMain"),
        avatarPip = d.getString("avatarPip"),
        streak = d.getLong("streak")?.toInt() ?: 0,
        momentCount = d.getLong("momentCount")?.toInt() ?: 0,
        visitedCount = d.getLong("visitedCount")?.toInt() ?: 0,
        spillCount = d.getLong("spillCount")?.toInt() ?: 0,
        updatedAt = d.getLong("updatedAt") ?: 0L,
        isPrivate = d.getBoolean("private") == true,
    )

    /** Ambil beberapa profil sekaligus (untuk daftar pengikut / mengikuti). */
    suspend fun getProfiles(uids: Collection<String>): List<PublicProfile> {
        if (!enabled || uids.isEmpty()) return emptyList()
        return uids.distinct().chunked(10).flatMap { chunk ->
            db.collection(USERS).whereIn(FieldPath.documentId(), chunk).get().await().documents.map { profileFrom(it) }
        }
    }

    /** Cari user dari awalan username (huruf kecil, tanpa @). */
    suspend fun searchUsers(prefix: String): List<PublicProfile> {
        val q = prefix.trim().removePrefix("@").lowercase()
        if (!enabled || q.isEmpty()) return emptyList()
        return db.collection(USERS).orderBy("username").startAt(q).endAt(q + "\uf8ff").limit(20)
            .get().await().documents.map { profileFrom(it) }
    }

    // ---------------- Follow ----------------

    /** Ikuti [target]. Akun privat -> status "pending" sampai disetujui. */
    suspend fun follow(me: String, target: String, targetPrivate: Boolean) {
        if (!enabled || me == target) return
        val data = mapOf(
            "from" to me, "to" to target,
            "status" to if (targetPrivate) "pending" else "accepted",
            "createdAt" to System.currentTimeMillis(),
        )
        db.collection(FOLLOWS).document("${me}_$target").set(data).await()
    }

    /** Berhenti mengikuti / batalkan permintaan. */
    suspend fun unfollow(me: String, target: String) {
        if (!enabled) return
        db.collection(FOLLOWS).document("${me}_$target").delete().await()
    }

    /** Terima permintaan follow dari [from]. */
    suspend fun acceptFollower(me: String, from: String) {
        if (!enabled) return
        db.collection(FOLLOWS).document("${from}_$me").update("status", "accepted").await()
    }

    /** Tolak permintaan / hapus pengikut. */
    suspend fun removeFollower(me: String, from: String) {
        if (!enabled) return
        db.collection(FOLLOWS).document("${from}_$me").delete().await()
    }

    /** Relasi di mana [uid] yang mengikuti (from == uid). */
    fun listenFollowing(uid: String): Flow<List<FollowEdge>> = listenEdges("from", uid)

    /** Relasi di mana [uid] yang diikuti (to == uid). */
    fun listenFollowers(uid: String): Flow<List<FollowEdge>> = listenEdges("to", uid)

    private fun listenEdges(field: String, uid: String): Flow<List<FollowEdge>> =
        if (!enabled) flowOf(emptyList()) else callbackFlow {
            val reg = db.collection(FOLLOWS).whereEqualTo(field, uid).limit(1000).addSnapshotListener { snap, _ ->
                if (snap != null) trySend(snap.documents.mapNotNull { d ->
                    val from = d.getString("from") ?: return@mapNotNull null
                    val to = d.getString("to") ?: return@mapNotNull null
                    FollowEdge(from, to, d.getString("status") == "accepted", d.getLong("createdAt") ?: 0L)
                })
            }
            awaitClose { reg.remove() }
        }

    // ---------------- Spill ----------------

    suspend fun pushSpill(p: Place, ownerUid: String, ownerName: String) {
        if (!enabled) return
        val data = mutableMapOf<String, Any?>(
            "name" to p.name, "type" to p.type.name,
            "lat" to p.latitude, "lng" to p.longitude,
            "desc" to p.description, "category" to p.category, "link" to p.website,
            "createdAt" to (p.createdAt ?: System.currentTimeMillis()),
            "ownerUid" to ownerUid, "ownerName" to ownerName,
        )
        p.gig?.let { g ->
            data["gig"] = mapOf(
                "title" to g.title, "start" to g.startEpochMillis, "price" to g.priceLabel,
                "genre" to g.genre, "ticket" to g.ticketUrl,
                "lineup" to g.lineup.map { mapOf("name" to it.name, "origin" to it.origin) },
            )
        }
        db.collection(SPILLS).document(docId(p.id)).set(data).await()
    }

    suspend fun deleteSpill(placeId: String) {
        if (!enabled) return
        db.collection(SPILLS).document(docId(placeId)).delete().await()
    }

    /** Semua spill dari semua user (300 terbaru), real-time. */
    fun listenSpills(): Flow<List<Place>> =
        if (!enabled) flowOf(emptyList()) else callbackFlow {
            val reg = db.collection(SPILLS).orderBy("createdAt", Query.Direction.DESCENDING).limit(300)
                .addSnapshotListener { snap, _ ->
                    if (snap != null) trySend(snap.documents.mapNotNull { runCatching { spillFrom(it) }.getOrNull() })
                }
            awaitClose { reg.remove() }
        }

    @Suppress("UNCHECKED_CAST")
    private fun spillFrom(d: DocumentSnapshot): Place? {
        val name = d.getString("name") ?: return null
        val type = runCatching { PlaceType.valueOf(d.getString("type").orEmpty()) }.getOrDefault(PlaceType.COFFEE_SHOP)
        val gig = (d.get("gig") as? Map<String, Any?>)?.let { g ->
            val start = (g["start"] as? Number)?.toLong()
            val genre = g["genre"] as? String
            GigEvent(
                title = g["title"] as? String ?: name,
                startEpochMillis = start,
                dateLabel = start?.let { Format.eventDate(it) } ?: "Tanggal menyusul",
                lineup = (g["lineup"] as? List<Map<String, Any?>>).orEmpty().map {
                    val origin = (it["origin"] as? String)?.ifBlank { null }
                    Band(it["name"] as? String ?: "?", origin = origin, originSource = origin?.let { "Input komunitas" })
                },
                genre = genre,
                priceLabel = g["price"] as? String,
                ticketUrl = g["ticket"] as? String,
            )
        }
        return Place(
            id = idFromDoc(d.id),
            name = name,
            type = type,
            latitude = d.getDouble("lat") ?: return null,
            longitude = d.getDouble("lng") ?: return null,
            source = DataSource.COMMUNITY,
            description = d.getString("desc"),
            category = d.getString("category") ?: if (type == PlaceType.GIGS) (gig?.genre ?: "Gigs komunitas") else "Spot komunitas",
            website = d.getString("link"),
            gig = gig,
            createdAt = d.getLong("createdAt"),
            ownerUid = d.getString("ownerUid"),
            ownerName = d.getString("ownerName"),
        )
    }

    // ---------------- Ulasan ----------------

    suspend fun pushReview(l: PlaceLog, uid: String, authorName: String, authorHandle: String, authorThumb: String?, authorPrivate: Boolean) {
        if (!enabled) return
        val key = docId(l.placeId)
        val data = mapOf(
            "uid" to uid, "placeId" to l.placeId, "placeKey" to key,
            "authorName" to authorName, "authorHandle" to authorHandle, "authorThumb" to authorThumb,
            "placeName" to l.placeName, "placeType" to l.placeType.name,
            "lat" to l.latitude, "lng" to l.longitude,
            "rating" to l.rating?.toDouble(), "liked" to l.liked, "favMenu" to l.favMenu,
            "review" to l.review, "visitedAt" to l.visitedAt, "updatedAt" to l.updatedAt,
            "authorPrivate" to authorPrivate,
        )
        db.collection(REVIEWS).document("${uid}_$key").set(data).await()
    }

    suspend fun deleteReview(uid: String, placeId: String) {
        if (!enabled) return
        db.collection(REVIEWS).document("${uid}_${docId(placeId)}").delete().await()
    }

    fun listenReviewsForPlace(placeId: String): Flow<List<CommunityReview>> =
        listenReviews(if (enabled) db.collection(REVIEWS).whereEqualTo("placeId", placeId) else null)

    fun listenReviewsByUser(uid: String): Flow<List<CommunityReview>> =
        listenReviews(if (enabled) db.collection(REVIEWS).whereEqualTo("uid", uid) else null)

    private fun listenReviews(q: Query?): Flow<List<CommunityReview>> =
        if (q == null) flowOf(emptyList()) else callbackFlow {
            val reg = q.limit(100).addSnapshotListener { snap, _ ->
                if (snap != null) trySend(
                    snap.documents.mapNotNull { runCatching { reviewFrom(it) }.getOrNull() }.sortedByDescending { it.updatedAt }
                )
            }
            awaitClose { reg.remove() }
        }

    @Suppress("UNCHECKED_CAST")
    private fun reviewFrom(d: DocumentSnapshot) = CommunityReview(
        uid = d.getString("uid").orEmpty(),
        authorName = d.getString("authorName").orEmpty().ifBlank { "Anak Skena" },
        authorHandle = d.getString("authorHandle").orEmpty().ifBlank { "anakskena" },
        authorThumb = d.getString("authorThumb"),
        placeId = d.getString("placeId").orEmpty(),
        placeName = d.getString("placeName").orEmpty(),
        placeType = runCatching { PlaceType.valueOf(d.getString("placeType").orEmpty()) }.getOrDefault(PlaceType.COFFEE_SHOP),
        latitude = d.getDouble("lat") ?: 0.0,
        longitude = d.getDouble("lng") ?: 0.0,
        rating = d.getDouble("rating")?.toFloat(),
        liked = d.getBoolean("liked") == true,
        favMenu = (d.get("favMenu") as? List<String>).orEmpty(),
        review = d.getString("review")?.ifBlank { null },
        visitedAt = d.getLong("visitedAt"),
        updatedAt = d.getLong("updatedAt") ?: 0L,
        authorPrivate = d.getBoolean("authorPrivate") == true,
    )

    companion object {
        private const val USERS = "users"
        private const val SPILLS = "spills"
        private const val REVIEWS = "reviews"
        private const val FOLLOWS = "follows"

        /** Id dokumen Firestore tidak boleh berisi "/" (mis. id OSM "osm:node/123"). */
        fun docId(placeId: String) = placeId.replace("/", "__")
        private fun idFromDoc(doc: String) = doc.replace("__", "/")
    }
}

/** Tunggu Task Firebase selesai di dalam coroutine (tanpa library tambahan). */
@Suppress("UNCHECKED_CAST")
suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnCompleteListener { t ->
        val e = t.exception
        if (e != null) cont.resumeWithException(e)
        else if (t.isCanceled) cont.cancel()
        else cont.resume(t.result as T)
    }
}
