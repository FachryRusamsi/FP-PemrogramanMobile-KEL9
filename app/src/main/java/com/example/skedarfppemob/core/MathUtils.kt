package com.example.skedarfppemob.core

import android.location.Location

object MathUtils {
    // Calculates the distance and bearing from start to end location
    // Returns Pair(DistanceInMeters, BearingInDegrees)
    fun calculateDistanceAndBearing(
        startLat: Double, startLng: Double,
        endLat: Double, endLng: Double
    ): Pair<Float, Float> {
        val results = FloatArray(2)
        Location.distanceBetween(startLat, startLng, endLat, endLng, results)
        
        val distance = results[0]
        val bearing = results[1]
        
        // Convert bearing to 0-360 range
        val normalizedBearing = (bearing + 360) % 360
        
        return Pair(distance, normalizedBearing)
    }
}
