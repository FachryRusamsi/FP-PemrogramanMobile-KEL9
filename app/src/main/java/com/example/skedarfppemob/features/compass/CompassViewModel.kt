package com.example.skedarfppemob.features.compass

import android.app.Application
import android.location.Location
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.skedarfppemob.core.LocationHelper
import com.example.skedarfppemob.core.MathUtils
import com.example.skedarfppemob.core.SensorHelper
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

    fun startTracking(destLat: Double, destLng: Double) {
        // Track compass azimuth
        viewModelScope.launch {
            sensorHelper.getCompassUpdates()
                .catch { e -> e.printStackTrace() }
                .collect { currentAzimuth ->
                    _azimuth.value = currentAzimuth
                }
        }

        // Track location to update distance and bearing
        viewModelScope.launch {
            locationHelper.getLocationUpdates()
                .catch { e -> e.printStackTrace() }
                .collect { location ->
                    val (dist, bear) = MathUtils.calculateDistanceAndBearing(
                        location.latitude, location.longitude,
                        destLat, destLng
                    )
                    _distance.value = dist
                    _bearing.value = bear
                }
        }
    }
}
