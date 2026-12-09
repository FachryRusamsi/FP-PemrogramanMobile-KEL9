package com.example.skedarfppemob.features.radar

import android.app.Application
import android.location.Location
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.skedarfppemob.core.LocationHelper
import com.example.skedarfppemob.model.Place
import com.example.skedarfppemob.model.PlaceType
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.util.UUID

class RadarViewModel(application: Application) : AndroidViewModel(application) {

    private val locationHelper = LocationHelper(application)

    private val _currentLocation = MutableStateFlow<Location?>(null)
    val currentLocation: StateFlow<Location?> = _currentLocation.asStateFlow()

    private val _places = MutableStateFlow<List<Place>>(emptyList())
    val places: StateFlow<List<Place>> = _places.asStateFlow()

    init {
        // Mock data
        _places.value = listOf(
            Place("1", "Senja Coffee", "Tempat ngopi anak indie", -6.200000, 106.816666, PlaceType.COFFEE_SHOP),
            Place("2", "Gigs: Indie Night", "Live music by local bands", -6.210000, 106.820000, PlaceType.GIGS),
            Place("3", "Kopi Skena", "Kopi dan vinyl", -6.195000, 106.825000, PlaceType.COFFEE_SHOP)
        )
    }

    private var locationJob: Job? = null

    fun startLocationUpdates() {
        // ViewModel ini hidup selama Activity, sedangkan RadarScreen keluar-masuk komposisi
        // (pindah ke Compass/Camera lalu balik). Tanpa guard ini tiap balik ke Radar
        // menambah satu listener GPS baru yang dobel-dobel.
        if (locationJob?.isActive == true) return
        locationJob = viewModelScope.launch {
            locationHelper.getLocationUpdates()
                .catch { e -> e.printStackTrace() }
                .collect { location ->
                    _currentLocation.value = location
                }
        }
    }

    fun addPlace(name: String, description: String, type: PlaceType, lat: Double, lng: Double) {
        val newPlace = Place(
            id = UUID.randomUUID().toString(),
            name = name,
            description = description,
            latitude = lat,
            longitude = lng,
            type = type
        )
        _places.value = _places.value + newPlace
    }
}
