package com.servicescout.app.ui.util

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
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

/**
 * Asks for a fresh fix (up to 10 s), then falls back to the last known one. No fake fallback here:
 * a wrong location would match the technician with the wrong customers or mislead the live map.
 */
@SuppressLint("MissingPermission") // callers check ACCESS_FINE_LOCATION first
fun fetchCurrentLocation(
    context: Context,
    onResult: (Double, Double) -> Unit,
    onFailure: () -> Unit,
    /** Live tracking passes true: GPS while driving instead of a cached network fix. */
    highAccuracy: Boolean = false,
) {
    val client = LocationServices.getFusedLocationProviderClient(context)
    val cancel = CancellationTokenSource()
    val handler = Handler(Looper.getMainLooper())
    val timeout = Runnable { cancel.cancel() }
    handler.postDelayed(timeout, LOCATION_TIMEOUT_MS)

    fun useLastKnown() {
        client.lastLocation
            .addOnSuccessListener { last -> if (last != null) onResult(last.latitude, last.longitude) else onFailure() }
            .addOnFailureListener { onFailure() }
    }

    val priority = if (highAccuracy) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
    client.getCurrentLocation(priority, cancel.token)
        .addOnCompleteListener { task ->
            handler.removeCallbacks(timeout)
            val fix = if (task.isSuccessful) task.result else null
            if (fix != null) onResult(fix.latitude, fix.longitude) else useLastKnown()
        }
}

private const val LOCATION_TIMEOUT_MS = 10_000L
