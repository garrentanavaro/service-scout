package com.servicescout.app.ui.util

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Great-circle distance in km, same formula as services/api utils/haversine.ts.
 * Used on the technician side, where the API returns both coordinates but no distance.
 */
fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
    return r * 2 * atan2(sqrt(a), sqrt(1 - a))
}

/** Null when either side has no coordinates (e.g. the technician hasn't set a work location). */
fun distanceKmOrNull(lat1: Double?, lon1: Double?, lat2: Double?, lon2: Double?): Double? =
    if (lat1 == null || lon1 == null || lat2 == null || lon2 == null) null else haversineKm(lat1, lon1, lat2, lon2)
