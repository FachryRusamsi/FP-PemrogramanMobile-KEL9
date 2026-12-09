package com.example.skedarfppemob.features.compass

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.skedarfppemob.core.LocationHelper
import com.example.skedarfppemob.core.MathUtils
import com.example.skedarfppemob.core.SensorHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class CompassViewModel(application: Application) : AndroidViewModel(application) {

    private val sensorHelper = SensorHelper(application)
    private val locationHelper = LocationHelper(application)

    private val _azimuth = MutableStateFlow(0f)
    val azimuth: StateFlow<Float> = _azimuth.asStateFlow()

    private val _distance = MutableStateFlow(0f)
    val distance: StateFlow<Float> = _distance.asStateFlow()

    private val _bearing = MutableStateFlow(0f)
    val bearing: StateFlow<Float> = _bearing.asStateFlow()

    private var sensorJob: Job? = null
    private var locationJob: Job? = null

    fun startTracking(destLat: Double, destLng: Double) {
        // ViewModel ini hidup selama Activity; batalkan tracking tujuan sebelumnya
        // supaya tidak ada listener sensor/GPS yang dobel.
        sensorJob?.cancel()
        locationJob?.cancel()
        _distance.value = 0f

        sensorJob = viewModelScope.launch {
            sensorHelper.getCompassUpdates()
                .catch { e -> e.printStackTrace() }
                .collect { _azimuth.value = it }
        }
        locationJob = viewModelScope.launch {
            locationHelper.getLocationUpdates()
                .catch { e -> e.printStackTrace() }
                .collect { location ->
                    val (dist, bear) = MathUtils.calculateDistanceAndBearing(
                        location.latitude, location.longitude, destLat, destLng
                    )
                    _distance.value = dist
                    _bearing.value = bear
                }
        }
    }

    fun stopTracking() {
        sensorJob?.cancel()
        locationJob?.cancel()
    }
}
