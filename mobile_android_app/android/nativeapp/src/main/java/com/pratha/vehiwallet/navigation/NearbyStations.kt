package com.pratha.vehiwallet.navigation

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import android.os.SystemClock
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.pratha.vehiwallet.data.places.AddressLookup
import com.pratha.vehiwallet.data.places.StationDirectory
import com.pratha.vehiwallet.domain.model.StationPlace
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/** A precise device fix. [accuracyMeters] is the 68% radius reported by the platform. */
internal data class DeviceFix(val latitude: Double, val longitude: Double, val accuracyMeters: Double)

internal sealed interface StationLookup {
    /**
     * [stations] are sorted nearest first; [position] is the user's own address for the no-station case.
     * [searchFailed] means no station provider answered, so an empty list is not "no stations nearby".
     */
    data class Found(val fix: DeviceFix, val stations: List<StationPlace>, val position: StationPlace?,
                     val searchFailed: Boolean = false) : StationLookup
    data class NoFix(val reason: String) : StationLookup
}

/** Distance and accuracy limits for selecting a station without asking. */
internal object StationMatch {
    const val GOOD_ACCURACY_METERS = 50.0
    const val AUTO_SELECT_METERS = 150.0

    fun autoSelect(fix: DeviceFix, stations: List<StationPlace>): StationPlace? {
        val nearest = stations.firstOrNull() ?: return null
        val distance = nearest.distanceMeters ?: return null
        if (fix.accuracyMeters > GOOD_ACCURACY_METERS || distance > AUTO_SELECT_METERS) return null
        // Two forecourts side by side: let the user choose instead of guessing.
        val second = stations.getOrNull(1)?.distanceMeters
        return nearest.takeIf { second == null || second - distance >= 40.0 }
    }
}

/**
 * Waits for a high-accuracy GPS fix (up to [timeoutMillis]) and returns the most accurate reading seen.
 * Stops early once a reading is within [targetAccuracy] metres; a last-known fix that is already that good and
 * under 30 s old is returned at once. Callers must hold a location permission.
 */
@SuppressLint("MissingPermission")
internal suspend fun preciseFix(context: Context, timeoutMillis: Long = 12_000, targetAccuracy: Float = 25f): DeviceFix? {
    val client = LocationServices.getFusedLocationProviderClient(context)
    fun accuracyOf(location: Location) = if (location.hasAccuracy()) location.accuracy else Float.MAX_VALUE
    fun Location.toFix() = DeviceFix(latitude, longitude, accuracyOf(this).toDouble().coerceAtMost(99_999.0))
    try {
        val last = withTimeoutOrNull(1_500) { client.lastLocation.await() }
        val ageMillis = last?.let { (SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos) / 1_000_000 }
        if (last != null && ageMillis != null && ageMillis in 0..30_000 && accuracyOf(last) <= targetAccuracy) return last.toFix()
    } catch (e: SecurityException) {
        return null
    } catch (e: Exception) {
        if (e is CancellationException) throw e
    }
    var best: Location? = null
    var waiter: CancellableContinuation<Unit>? = null
    val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.locations.forEach { location ->
                val current = best
                if (current == null || accuracyOf(location) < accuracyOf(current)) best = location
            }
            val reached = best?.let { accuracyOf(it) <= targetAccuracy } == true
            waiter?.let { if (reached && it.isActive) it.resume(Unit) }
        }
    }
    val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L)
        .setMinUpdateIntervalMillis(500L)
        .setWaitForAccurateLocation(true)
        .setMaxUpdateAgeMillis(0L)
        .build()
    try {
        withTimeoutOrNull(timeoutMillis) {
            suspendCancellableCoroutine<Unit> { continuation ->
                waiter = continuation
                client.requestLocationUpdates(request, callback, Looper.getMainLooper())
                    .addOnFailureListener { if (continuation.isActive) continuation.resume(Unit) }
            }
        }
    } catch (e: SecurityException) {
        // Permission was revoked after the caller checked it: report "no fix" rather than a network error.
        return null
    } finally {
        waiter = null
        client.removeLocationUpdates(callback)
    }
    return best?.toFix()
}

/** One precise fix, then nearby stations from [directory], plus the user's own address when no pump is close. */
internal suspend fun lookUpStations(context: Context, directory: StationDirectory): StationLookup {
    val fix = preciseFix(context) ?: return StationLookup.NoFix(
        "Couldn't get a GPS fix. Turn on Location, move near a window or outdoors, then try again.")
    val search = runCatching { directory.nearby(fix.latitude, fix.longitude) }
        .onFailure { if (it is CancellationException) throw it }
    val stations = search.getOrDefault(emptyList()).map { it.copy(accuracyMeters = fix.accuracyMeters) }
    val nearestIsClose = stations.firstOrNull()?.distanceMeters?.let { it <= StationMatch.AUTO_SELECT_METERS } == true
    val position = if (nearestIsClose) null else AddressLookup.complete(context,
        StationPlace(latitude = fix.latitude, longitude = fix.longitude, accuracyMeters = fix.accuracyMeters))
    return StationLookup.Found(fix, stations, position, search.isFailure)
}

internal fun distanceLabel(meters: Double?): String = when {
    meters == null -> ""
    meters < 1000 -> "${(meters / 10).roundToInt() * 10} m".replace("^0 m".toRegex(), "< 10 m")
    else -> String.format(Locale.US, "%.1f km", meters / 1000)
}
