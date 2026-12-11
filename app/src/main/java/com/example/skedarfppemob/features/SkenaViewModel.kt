package com.example.skedarfppemob.features

import android.app.Application
import android.graphics.Bitmap
import android.location.Location
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.skedarfppemob.core.LocationHelper
import com.example.skedarfppemob.core.StreakManager
import com.example.skedarfppemob.data.ApiKeys
import com.example.skedarfppemob.data.BandInfoRepository
import com.example.skedarfppemob.data.CloudSync
import com.example.skedarfppemob.data.CommunityStore
import com.example.skedarfppemob.data.GigsRepository
import com.example.skedarfppemob.data.GoogleExtras
import com.example.skedarfppemob.data.GooglePlaces
import com.example.skedarfppemob.data.MomentRepository
import com.example.skedarfppemob.data.PlaceLogStore
import com.example.skedarfppemob.data.ProfileStore
import com.example.skedarfppemob.data.SettingsStore
import com.example.skedarfppemob.model.AppSettings
import com.example.skedarfppemob.model.FollowEdge
import com.example.skedarfppemob.model.Social
import com.example.skedarfppemob.data.PlacesRepository
import com.example.skedarfppemob.model.Band
import com.example.skedarfppemob.model.CloudStatus
import com.example.skedarfppemob.model.CommunityReview
import com.example.skedarfppemob.model.PublicProfile
import com.example.skedarfppemob.model.DataSource
import com.example.skedarfppemob.model.GigEvent
import com.example.skedarfppemob.model.Moment
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceLog
import com.example.skedarfppemob.model.PlaceType
import com.example.skedarfppemob.model.Profile
import com.example.skedarfppemob.model.VisitedPlace
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

data class Nearby(val place: Place, val distance: Float?)

enum class PlaceFilter(val label: String) {
    ALL("Semua"), CAFE("Cafe"), GIGS("Gigs"), OPEN_NOW("Buka sekarang"), TOP_RATED("Rating 4+")
}

data class LoadState(
    val loading: Boolean = false,
    val message: String? = null,
    val lastUpdated: Long? = null,
)

/**
 * ViewModel bersama (scope Activity) untuk tab Jelajah, Gigs, dan Momen,
 * supaya data tempat & lokasi cukup diambil sekali.
 */
class SkenaViewModel(app: Application) : AndroidViewModel(app) {

    private val locationHelper = LocationHelper(app)
    private val placesRepo = PlacesRepository()
    private val gigsRepo = GigsRepository()
    private val bandRepo = BandInfoRepository(app)
    private val community = CommunityStore(app)
    private val momentsRepo = MomentRepository(app)
    private val streak = StreakManager(app)
    private val logStore = PlaceLogStore(app)
    private val profileStore = ProfileStore(app)
    private val cloud = CloudSync(app)
    private val settingsStore = SettingsStore(app)

    private val _settings = MutableStateFlow(settingsStore.load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _location = MutableStateFlow<Location?>(null)
    val location: StateFlow<Location?> = _location.asStateFlow()

    private val cafes = MutableStateFlow<List<Place>>(emptyList())
    private val venues = MutableStateFlow<List<Place>>(emptyList())
    private val liveGigs = MutableStateFlow<List<Place>>(emptyList())
    private val communityPlaces = MutableStateFlow(community.load())

    // ---------- Cloud (Firebase) ----------

    /** false = google-services.json belum dipasang; aplikasi jalan offline. */
    val cloudEnabled: Boolean = cloud.enabled
    private val _cloudStatus = MutableStateFlow<CloudStatus>(if (cloud.enabled) CloudStatus.Connecting else CloudStatus.Disabled)
    val cloudStatus: StateFlow<CloudStatus> = _cloudStatus.asStateFlow()
    val myUid: String? get() = (_cloudStatus.value as? CloudStatus.Online)?.uid

    /** Spill dari SEMUA user (termasuk punyamu), real-time dari Firestore. */
    private val cloudSpills = MutableStateFlow<List<Place>>(emptyList())
    private val allCommunity: Flow<List<Place>> = combine(communityPlaces, cloudSpills, _settings) { local, remote, set ->
        if (!set.showOthersSpills) local
        else local + remote.filter { r -> local.none { it.id == r.id } }
    }

    // ---------- Sosial: follow ----------

    private val _following = MutableStateFlow<List<FollowEdge>>(emptyList())
    private val _followers = MutableStateFlow<List<FollowEdge>>(emptyList())
    /** Siapa yang aku ikuti / mengikutiku / minta ikut — real-time. */
    val social: StateFlow<Social> = combine(_following, _followers) { out, inc ->
        Social(
            following = out.filter { it.accepted }.map { it.to }.toSet(),
            requested = out.filter { !it.accepted }.map { it.to }.toSet(),
            followers = inc.filter { it.accepted }.map { it.from }.toSet(),
            requests = inc.filter { !it.accepted }.map { it.from }.toSet(),
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Social())

    /** Tempat yang di-spill user sendiri, terbaru di atas (untuk tab Arsip). */
    val spilledPlaces: StateFlow<List<Place>> = communityPlaces
        .map { list -> list.sortedByDescending { it.createdAt ?: 0L } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _logs = MutableStateFlow(logStore.load())
    /** Jurnal pribadi (rating, ♥, menu favorit, ulasan) — key: id tempat. */
    val logs: StateFlow<Map<String, PlaceLog>> = _logs.asStateFlow()

    /** Permintaan dari tab lain untuk menyorot satu tempat di peta Jelajah. */
    private val _focus = MutableStateFlow<Place?>(null)
    val focus: StateFlow<Place?> = _focus.asStateFlow()
    fun requestFocus(p: Place) { _focus.value = p }
    fun consumeFocus() { _focus.value = null }

    private val _loadState = MutableStateFlow(LoadState())
    val loadState: StateFlow<LoadState> = _loadState.asStateFlow()

    private val _bandInfo = MutableStateFlow<Map<String, Band>>(emptyMap())
    /** Band yang sudah diperkaya (asal, genre) — key: nama huruf kecil. */
    val bandInfo: StateFlow<Map<String, Band>> = _bandInfo.asStateFlow()

    private val _moments = MutableStateFlow(momentsRepo.load())
    val moments: StateFlow<List<Moment>> = _moments.asStateFlow()

    private val _profile = MutableStateFlow(profileStore.load())
    val profile: StateFlow<Profile> = _profile.asStateFlow()

    /**
     * Tempat yang pernah dikunjungi: yang ditandai "sudah ke sini" di jurnal + tempat
     * yang punya momen. Digabung per id tempat (atau nama, untuk momen lama), terbaru di atas.
     */
    val visitedPlaces: StateFlow<List<VisitedPlace>> = combine(_logs, _moments) { logs, moments ->
        val byKey = LinkedHashMap<String, VisitedPlace>()
        fun keyOf(id: String?, name: String) = id ?: ("n:" + name.lowercase(Locale.ROOT).trim())
        // Momen lama belum menyimpan id tempat -> cocokkan lewat nama.
        val idByName = logs.values.associate { it.placeName.lowercase(Locale.ROOT).trim() to it.placeId }

        moments.filter { it.placeName != null }.sortedByDescending { it.timestamp }.forEach { m ->
            val id = m.placeId ?: idByName[m.placeName!!.lowercase(Locale.ROOT).trim()]
            val k = keyOf(id, m.placeName!!)
            val cur = byKey[k]
            byKey[k] = cur?.copy(momentCount = cur.momentCount + 1, lastVisit = maxOf(cur.lastVisit, m.timestamp))
                ?: VisitedPlace(
                    key = k, placeId = id, name = m.placeName, type = m.placeType,
                    latitude = m.latitude, longitude = m.longitude, spilled = id?.startsWith("c:") == true,
                    momentCount = 1, lastVisit = m.timestamp, rating = null, liked = false, coverMoment = m.filePath,
                )
        }
        logs.values.forEach { l ->
            val k = keyOf(l.placeId, l.placeName)
            val cur = byKey[k]
            if (cur != null) {
                byKey[k] = cur.copy(
                    name = l.placeName, type = l.placeType, latitude = l.latitude, longitude = l.longitude,
                    spilled = l.spilled, rating = l.rating, liked = l.liked,
                    lastVisit = maxOf(cur.lastVisit, l.visitedAt ?: 0L),
                )
            } else if (l.visitedAt != null) {
                byKey[k] = VisitedPlace(
                    key = k, placeId = l.placeId, name = l.placeName, type = l.placeType,
                    latitude = l.latitude, longitude = l.longitude, spilled = l.spilled,
                    momentCount = 0, lastVisit = l.visitedAt, rating = l.rating, liked = l.liked, coverMoment = null,
                )
            }
        }
        byKey.values.sortedByDescending { it.lastVisit }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _streak = MutableStateFlow(streak.getStreakCount())
    val streakCount: StateFlow<Int> = _streak.asStateFlow()
    private val _postedToday = MutableStateFlow(streak.hasUploadedToday())
    val postedToday: StateFlow<Boolean> = _postedToday.asStateFlow()

    /** Semua tempat (cafe, venue, gigs, komunitas) beserta jaraknya, urut dari yang terdekat. */
    val nearby: StateFlow<List<Nearby>> = combine(
        _location, cafes, venues, liveGigs, allCommunity
    ) { loc, c, v, g, comm ->
        // Venue yang sudah punya acara terjadwal tidak perlu tampil dobel.
        val gigVenueKeys = (g + comm).filter { it.gig != null }.map { venueKey(it) }.toSet()
        val all = c + v.filterNot { venueKey(it) in gigVenueKeys } + g + comm
        all.distinctBy { it.id }.map { p ->
            Nearby(p, loc?.let { l -> distance(l.latitude, l.longitude, p.latitude, p.longitude) })
        }.sortedBy { it.distance ?: Float.MAX_VALUE }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Gigs terjadwal, urut berdasarkan tanggal. */
    val upcomingGigs: StateFlow<List<Nearby>> = combine(nearby, _location) { list, _ ->
        val cutoff = System.currentTimeMillis() - 6 * 3600_000L
        list.filter { it.place.gig != null && (it.place.gig.startEpochMillis ?: Long.MAX_VALUE) >= cutoff }
            .sortedBy { it.place.gig?.startEpochMillis ?: Long.MAX_VALUE }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val hasGooglePlaces = ApiKeys.googlePlaces != null
    val hasTicketmaster = ApiKeys.ticketmaster != null

    private var locationJob: Job? = null
    private var loadJob: Job? = null
    private var lastLoadedAt: Location? = null

    fun startLocationUpdates() {
        if (locationJob?.isActive == true) return
        locationJob = viewModelScope.launch {
            locationHelper.getLocationUpdates()
                .catch { e -> Log.w(TAG, "Lokasi gagal", e) }
                .collect { loc ->
                    _location.value = loc
                    val last = lastLoadedAt
                    if (last == null || last.distanceTo(loc) > 1500f) refresh()
                }
        }
    }

    fun refresh() {
        val loc = _location.value ?: return
        lastLoadedAt = loc
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _loadState.update { it.copy(loading = true, message = null) }
            val lat = loc.latitude
            val lng = loc.longitude
            val errors = mutableListOf<String>()
            val c = async { runCatching { placesRepo.cafesNear(lat, lng) } }
            val v = async { runCatching { placesRepo.musicVenuesNear(lat, lng) } }
            val g = async { runCatching { gigsRepo.upcomingNear(lat, lng) } }
            c.await().onSuccess { cafes.value = it }.onFailure { errors += "cafe"; Log.w(TAG, "cafe", it) }
            v.await().onSuccess { venues.value = it }.onFailure { errors += "venue"; Log.w(TAG, "venue", it) }
            g.await().onSuccess { liveGigs.value = it }.onFailure { errors += "jadwal gigs"; Log.w(TAG, "gigs", it) }
            _loadState.value = LoadState(
                loading = false,
                message = if (errors.isEmpty()) null else "Gagal memuat ${errors.joinToString(", ")}. Cek koneksi lalu coba lagi.",
                lastUpdated = System.currentTimeMillis(),
            )
            prefetchBands()
        }
    }

    // ---------- Band info ----------

    private fun prefetchBands() {
        val soon = System.currentTimeMillis() + 21 * 86_400_000L
        val names = upcomingGigs.value
            .filter { (it.place.gig?.startEpochMillis ?: 0) < soon }
            .flatMap { it.place.gig!!.lineup }
            .take(12)
        enrichBands(names)
    }

    fun enrichBands(bands: List<Band>) {
        viewModelScope.launch {
            for (b in bands.distinctBy { it.name.lowercase(Locale.ROOT) }) {
                val k = b.name.lowercase(Locale.ROOT)
                // Lewati yang sudah beres; yang gagal (server sibuk/offline) dicoba lagi.
                if (_bandInfo.value.containsKey(k) && (_bandInfo.value[k]?.origin != null || bandRepo.isResolved(b.name))) continue
                val enriched = bandRepo.enrich(b)
                _bandInfo.update { it + (k to enriched) }
            }
        }
    }

    // ---------- Komunitas ----------

    fun addCommunitySpot(name: String, description: String, lat: Double, lng: Double) {
        val p = Place(
            id = "c:" + UUID.randomUUID(), name = name, type = PlaceType.COFFEE_SHOP,
            latitude = lat, longitude = lng, source = DataSource.COMMUNITY,
            description = description.ifBlank { null }, category = "Spot komunitas",
            createdAt = System.currentTimeMillis(),
        )
        communityPlaces.update { it + p }
        community.save(communityPlaces.value)
        syncSpill(p)
        syncProfile()
    }

    fun addCommunityGig(
        title: String,
        venueName: String,
        lat: Double,
        lng: Double,
        startMillis: Long,
        lineup: List<Band>,
        genre: String?,
        price: String?,
        link: String?,
    ) {
        val p = Place(
            id = "c:" + UUID.randomUUID(), name = venueName, type = PlaceType.GIGS,
            latitude = lat, longitude = lng, source = DataSource.COMMUNITY,
            category = genre ?: "Gigs komunitas", website = link,
            gig = GigEvent(
                title = title, startEpochMillis = startMillis,
                dateLabel = com.example.skedarfppemob.data.Format.eventDate(startMillis),
                lineup = lineup, genre = genre, priceLabel = price, ticketUrl = link,
            ),
            createdAt = System.currentTimeMillis(),
        )
        communityPlaces.update { it + p }
        community.save(communityPlaces.value)
        enrichBands(lineup.filter { it.origin == null })
        syncSpill(p)
        syncProfile()
    }

    /** Spill hanya bisa dihapus oleh yang men-spill. */
    fun canDelete(place: Place): Boolean =
        place.source == DataSource.COMMUNITY &&
            (communityPlaces.value.any { it.id == place.id } || (place.ownerUid != null && place.ownerUid == myUid))

    fun deleteCommunity(place: Place) {
        if (!canDelete(place)) return
        communityPlaces.update { list -> list.filterNot { it.id == place.id } }
        community.save(communityPlaces.value)
        cloudSpills.update { list -> list.filterNot { it.id == place.id } }
        cloudLaunch("hapus spill") { cloud.deleteSpill(place.id) }
        deleteLog(place.id)
        syncProfile()
    }

    // ---------- Jurnal (rating, ♥, menu favorit, ulasan) ----------

    /**
     * Ubah catatan untuk [place]. Info dasar tempat ikut diperbarui supaya Arsip tetap
     * menampilkan nama/lokasi terbaru. Catatan yang jadi kosong otomatis dihapus.
     */
    fun updateLog(place: Place, change: (PlaceLog) -> PlaceLog) {
        _logs.update { all ->
            val base = PlaceLog.from(place)
            val current = all[place.id]?.copy(
                placeName = base.placeName, placeType = base.placeType,
                latitude = base.latitude, longitude = base.longitude,
                category = base.category, spilled = base.spilled,
            ) ?: base
            val next = change(current).copy(updatedAt = System.currentTimeMillis())
            if (next.isEmpty) all - place.id else all + (place.id to next)
        }
        logStore.save(_logs.value)
        syncReview(place.id)
    }

    fun deleteLog(placeId: String) {
        if (!_logs.value.containsKey(placeId)) return
        _logs.update { it - placeId }
        logStore.save(_logs.value)
        syncReview(placeId)
    }

    // ---------- Momen ----------

    fun saveMoment(bitmap: Bitmap, place: Place?, caption: String?, frontFirst: Boolean, onDone: (Moment) -> Unit) {
        viewModelScope.launch {
            val loc = _location.value
            val m = momentsRepo.add(
                bitmap, place?.name, place?.type,
                place?.latitude ?: loc?.latitude, place?.longitude ?: loc?.longitude,
                caption?.ifBlank { null }, frontFirst, place?.id,
            )
            // Momen di sebuah tempat = sudah pernah ke sana -> otomatis tercatat di jurnal.
            place?.let { p ->
                updateLog(p) { if (it.visitedAt == null) it.copy(visitedAt = m.timestamp, wantToGo = false) else it }
            }
            streak.recordUpload()
            _streak.value = streak.getStreakCount()
            _postedToday.value = true
            _moments.value = momentsRepo.load()
            syncProfile()
            onDone(m)
        }
    }

    // ---------- Google: ulasan, foto, fasilitas, saran nama ----------

    private val _google = MutableStateFlow<Map<String, GoogleExtras?>>(emptyMap())
    /** Data Google per id tempat. Nilai null = sudah dicari tapi tidak ketemu di Google. */
    val google: StateFlow<Map<String, GoogleExtras?>> = _google.asStateFlow()
    private val googleLoading = mutableSetOf<String>()

    /**
     * Muat ulasan, galeri foto & fasilitas dari Google untuk [place]. Tempat dari OSM / hasil
     * spill dicarikan padanannya di Google dulu (nama + lokasi), jadi ikut dapat rating Google.
     */
    fun loadGoogle(place: Place) {
        val key = ApiKeys.googlePlaces ?: return
        if (_google.value.containsKey(place.id) || !googleLoading.add(place.id)) return
        viewModelScope.launch {
            runCatching {
                val gid = if (place.id.startsWith("g:")) place.id.removePrefix("g:")
                else GooglePlaces.findMatch(key, place.name, place.latitude, place.longitude)
                gid?.let { GooglePlaces.details(key, it) }
            }.onSuccess { ex -> _google.update { it + (place.id to ex) } }
                .onFailure { Log.w(TAG, "Google detail gagal untuk ${place.name}", it) }
            googleLoading.remove(place.id)
        }
    }

    /** Saran nama tempat dari Google Maps di sekitar titik spill. Kosong kalau tidak ada key. */
    suspend fun googleNamesNear(lat: Double, lng: Double): List<String> {
        val key = ApiKeys.googlePlaces ?: return emptyList()
        return runCatching { GooglePlaces.namesNear(key, lat, lng) }
            .onFailure { Log.w(TAG, "Saran nama Google gagal", it) }
            .getOrDefault(emptyList())
    }

    // ---------- Profil ----------

    fun updateProfile(name: String, username: String, bio: String) {
        val handle = username.trim().removePrefix("@").lowercase(Locale.ROOT).filter { it.isLetterOrDigit() || it == '_' || it == '.' }.take(24)
        profileStore.saveInfo(name.trim().take(40), handle, bio.trim().take(150))
        _profile.value = profileStore.load()
        syncProfile(withReviews = true)
    }

    fun setAvatarFromUri(uri: android.net.Uri, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = runCatching { profileStore.avatarFromUri(uri) }.isSuccess
            _profile.value = profileStore.load()
            myThumbs = null
            syncProfile(withReviews = true)
            onDone(ok)
        }
    }

    fun setAvatarFromMoment(m: Moment, onDone: () -> Unit) {
        viewModelScope.launch {
            runCatching { profileStore.avatarFromFile(m.filePath) }
            _profile.value = profileStore.load()
            myThumbs = null
            syncProfile(withReviews = true)
            onDone()
        }
    }

    fun deleteMoment(m: Moment) {
        momentsRepo.delete(m)
        _moments.value = momentsRepo.load()
    }

    fun exportMoment(m: Moment, onResult: (Boolean) -> Unit) {
        viewModelScope.launch { onResult(runCatching { momentsRepo.exportToGallery(m) }.getOrDefault(false)) }
    }

    private fun venueKey(p: Place) = p.name.lowercase(Locale.ROOT).trim()

    // ---------- Sinkronisasi cloud ----------

    /** Ulasan komunitas (semua user SKEDAR) untuk satu tempat, real-time. */
    fun reviewsFor(placeId: String): Flow<List<CommunityReview>> = cloud.listenReviewsForPlace(placeId)
    fun publicProfile(uid: String): Flow<PublicProfile?> = cloud.listenProfile(uid)
    fun reviewsBy(uid: String): Flow<List<CommunityReview>> = cloud.listenReviewsByUser(uid)
    fun spillsBy(uid: String): List<Place> =
        if (uid == myUid) communityPlaces.value else cloudSpills.value.filter { it.ownerUid == uid }

    /** Jumlah (pengikut, mengikuti) milik user mana pun. */
    fun followCounts(uid: String): Flow<Pair<Int, Int>> =
        combine(cloud.listenFollowers(uid), cloud.listenFollowing(uid)) { inc, out ->
            inc.count { it.accepted } to out.count { it.accepted }
        }

    suspend fun profiles(uids: Collection<String>): List<PublicProfile> =
        runCatching { cloud.getProfiles(uids) }.getOrElse { Log.w(TAG, "Ambil profil gagal", it); emptyList() }

    suspend fun searchUsers(query: String): List<PublicProfile> =
        runCatching { cloud.searchUsers(query) }.getOrElse { Log.w(TAG, "Cari user gagal", it); emptyList() }
            .filter { it.uid != myUid }

    fun follow(target: PublicProfile) = cloudLaunch("follow") { uid -> cloud.follow(uid, target.uid, target.isPrivate) }
    fun unfollow(target: String) = cloudLaunch("unfollow") { uid -> cloud.unfollow(uid, target) }
    fun acceptFollower(from: String) = cloudLaunch("terima") { uid -> cloud.acceptFollower(uid, from) }
    fun removeFollower(from: String) = cloudLaunch("hapus pengikut") { uid -> cloud.removeFollower(uid, from) }

    /** Konten akun privat hanya untuk diri sendiri & pengikut yang sudah disetujui. */
    fun canSee(uid: String, isPrivate: Boolean): Boolean =
        !isPrivate || uid == myUid || uid in social.value.following

    // ---------- Pengaturan ----------

    fun updateSettings(change: (AppSettings) -> AppSettings) {
        val old = _settings.value
        val new = change(old)
        if (new == old) return
        _settings.value = new
        settingsStore.save(new)
        if (new.privateAccount != old.privateAccount) {
            syncProfile(withReviews = true)
            // Jadi publik -> semua permintaan yang menunggu otomatis diterima.
            if (!new.privateAccount) social.value.requests.forEach { acceptFollower(it) }
        }
    }

    private var myThumbs: Pair<String?, String?>? = null
    private suspend fun thumbs(): Pair<String?, String?> {
        myThumbs?.let { return it }
        val p = _profile.value
        val t = withContext(Dispatchers.IO) { profileStore.thumbBase64(p.avatarMain) to profileStore.thumbBase64(p.avatarPip) }
        myThumbs = t
        return t
    }

    /** "Mau dicoba" saja tidak dipublikasikan — itu wishlist pribadi. */
    private fun isPublic(l: PlaceLog) =
        l.rating != null || l.liked || l.favMenu.isNotEmpty() || !l.review.isNullOrBlank() || l.visitedAt != null

    private fun cloudLaunch(what: String, block: suspend (uid: String) -> Unit) {
        val uid = myUid ?: return
        viewModelScope.launch {
            runCatching { block(uid) }.onFailure { Log.w(TAG, "Cloud: $what gagal", it) }
        }
    }

    private fun syncSpill(p: Place) = cloudLaunch("spill") { uid ->
        cloud.pushSpill(p, uid, "@" + _profile.value.handle)
    }

    private fun syncReview(placeId: String) = cloudLaunch("ulasan") { uid ->
        val l = _logs.value[placeId]
        if (l != null && isPublic(l)) cloud.pushReview(l, uid, _profile.value.displayName, _profile.value.handle, thumbs().first, _settings.value.privateAccount)
        else cloud.deleteReview(uid, placeId)
    }

    private fun syncProfile(withReviews: Boolean = false) = cloudLaunch("profil") { uid ->
        val p = _profile.value
        val (main, pip) = thumbs()
        cloud.pushProfile(
            PublicProfile(
                uid = uid, name = p.name, username = p.username, bio = p.bio,
                avatarMain = main, avatarPip = pip,
                streak = _streak.value, momentCount = _moments.value.size,
                visitedCount = visitedPlaces.value.size, spillCount = communityPlaces.value.size,
                updatedAt = System.currentTimeMillis(),
                isPrivate = _settings.value.privateAccount,
            )
        )
        // Nama & foto ikut tersimpan di tiap ulasan -> perbarui semuanya.
        if (withReviews) _logs.value.values.filter(::isPublic).forEach {
            cloud.pushReview(it, uid, p.displayName, p.handle, main, _settings.value.privateAccount)
        }
    }

    private var spillJob: Job? = null
    private var socialJob: Job? = null

    /** Login anonim, dengarkan spill semua user, lalu unggah data lokal yang belum ada di cloud. */
    fun connectCloud() {
        if (!cloud.enabled || _cloudStatus.value is CloudStatus.Online) return
        viewModelScope.launch {
            _cloudStatus.value = CloudStatus.Connecting
            val uid = try {
                cloud.signIn()
            } catch (e: Exception) {
                Log.w(TAG, "Login Firebase gagal", e)
                _cloudStatus.value = CloudStatus.Error(
                    if (e.message?.contains("CONFIGURATION_NOT_FOUND") == true || e.message?.contains("operation is not allowed", true) == true)
                        "Aktifkan login Anonymous di Firebase Console"
                    else "Gagal tersambung. Cek internet lalu coba lagi."
                )
                return@launch
            }
            if (uid == null) { _cloudStatus.value = CloudStatus.Error("Gagal masuk"); return@launch }
            _cloudStatus.value = CloudStatus.Online(uid)
            spillJob?.cancel()
            spillJob = launch { cloud.listenSpills().collect { cloudSpills.value = it } }
            socialJob?.cancel()
            socialJob = launch {
                launch { cloud.listenFollowing(uid).collect { _following.value = it } }
                launch { cloud.listenFollowers(uid).collect { _followers.value = it } }
            }
            communityPlaces.value.forEach { syncSpill(it) }
            syncProfile(withReviews = true)
        }
    }

    init {
        // Ditaruh paling bawah supaya semua properti di atas sudah terinisialisasi.
        connectCloud()
    }

    companion object {
        private const val TAG = "SkenaViewModel"

        fun distance(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Float {
            val r = FloatArray(1)
            Location.distanceBetween(lat1, lng1, lat2, lng2, r)
            return r[0]
        }
    }
}
