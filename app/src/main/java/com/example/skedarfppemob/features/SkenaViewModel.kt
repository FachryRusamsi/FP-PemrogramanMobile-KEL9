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
import com.example.skedarfppemob.data.CommunityStore
import com.example.skedarfppemob.data.GigsRepository
import com.example.skedarfppemob.data.MomentRepository
import com.example.skedarfppemob.data.PlacesRepository
import com.example.skedarfppemob.model.Band
import com.example.skedarfppemob.model.DataSource
import com.example.skedarfppemob.model.GigEvent
import com.example.skedarfppemob.model.Moment
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceType
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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

    private val _location = MutableStateFlow<Location?>(null)
    val location: StateFlow<Location?> = _location.asStateFlow()

    private val cafes = MutableStateFlow<List<Place>>(emptyList())
    private val venues = MutableStateFlow<List<Place>>(emptyList())
    private val liveGigs = MutableStateFlow<List<Place>>(emptyList())
    private val communityPlaces = MutableStateFlow(community.load())

    private val _loadState = MutableStateFlow(LoadState())
    val loadState: StateFlow<LoadState> = _loadState.asStateFlow()

    private val _bandInfo = MutableStateFlow<Map<String, Band>>(emptyMap())
    /** Band yang sudah diperkaya (asal, genre) — key: nama huruf kecil. */
    val bandInfo: StateFlow<Map<String, Band>> = _bandInfo.asStateFlow()

    private val _moments = MutableStateFlow(momentsRepo.load())
    val moments: StateFlow<List<Moment>> = _moments.asStateFlow()

    private val _streak = MutableStateFlow(streak.getStreakCount())
    val streakCount: StateFlow<Int> = _streak.asStateFlow()
    private val _postedToday = MutableStateFlow(streak.hasUploadedToday())
    val postedToday: StateFlow<Boolean> = _postedToday.asStateFlow()

    /** Semua tempat (cafe, venue, gigs, komunitas) beserta jaraknya, urut dari yang terdekat. */
    val nearby: StateFlow<List<Nearby>> = combine(
        _location, cafes, venues, liveGigs, communityPlaces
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
        )
        communityPlaces.update { it + p }
        community.save(communityPlaces.value)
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
        )
        communityPlaces.update { it + p }
        community.save(communityPlaces.value)
        enrichBands(lineup.filter { it.origin == null })
    }

    fun deleteCommunity(place: Place) {
        communityPlaces.update { list -> list.filterNot { it.id == place.id } }
        community.save(communityPlaces.value)
    }

    // ---------- Momen ----------

    fun saveMoment(bitmap: Bitmap, place: Place?, caption: String?, frontFirst: Boolean, onDone: (Moment) -> Unit) {
        viewModelScope.launch {
            val loc = _location.value
            val m = momentsRepo.add(
                bitmap, place?.name, place?.type,
                place?.latitude ?: loc?.latitude, place?.longitude ?: loc?.longitude,
                caption?.ifBlank { null }, frontFirst,
            )
            streak.recordUpload()
            _streak.value = streak.getStreakCount()
            _postedToday.value = true
            _moments.value = momentsRepo.load()
            onDone(m)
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

    companion object {
        private const val TAG = "SkenaViewModel"

        fun distance(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Float {
            val r = FloatArray(1)
            Location.distanceBetween(lat1, lng1, lat2, lng2, r)
            return r[0]
        }
    }
}
