package com.pratha.vehiwallet.navigation

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import android.os.Looper
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.pratha.vehiwallet.domain.model.StationAddressFormat
import com.pratha.vehiwallet.domain.model.StationPlace
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.*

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
    const val SEARCH_RADIUS_METERS = 3000

    fun autoSelect(fix: DeviceFix, stations: List<StationPlace>): StationPlace? {
        val nearest = stations.firstOrNull() ?: return null
        val distance = nearest.distanceMeters ?: return null
        if (fix.accuracyMeters > GOOD_ACCURACY_METERS || distance > AUTO_SELECT_METERS) return null
        // Two forecourts side by side: let the user choose instead of guessing.
        val second = stations.getOrNull(1)?.distanceMeters
        return nearest.takeIf { second == null || second - distance >= 40.0 }
    }
}

private val overpassEndpoints = listOf(
    "https://overpass-api.de/api/interpreter",
    "https://overpass.kumi.systems/api/interpreter",
    "https://overpass.private.coffee/api/interpreter"
)
private const val USER_AGENT = "VehiWallet/1.4 (Android fuel log; station lookup)"

/**
 * Waits for a high-accuracy GPS fix (up to [timeoutMillis]) and returns the most accurate reading seen.
 * Stops early once a reading is within [targetAccuracy] metres.
 */
@SuppressLint("MissingPermission")
internal suspend fun preciseFix(context: Context, timeoutMillis: Long = 12_000, targetAccuracy: Float = 25f): DeviceFix? {
    val client = LocationServices.getFusedLocationProviderClient(context)
    fun accuracyOf(location: Location) = if (location.hasAccuracy()) location.accuracy else Float.MAX_VALUE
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
    return best?.let { DeviceFix(it.latitude, it.longitude, accuracyOf(it).toDouble().coerceAtMost(99_999.0)) }
}

/** One precise fix, then nearby stations from OpenStreetMap with full postal addresses. */
internal suspend fun lookUpStations(context: Context): StationLookup {
    val fix = preciseFix(context) ?: return StationLookup.NoFix(
        "Couldn't get a GPS fix. Turn on Location (GPS), move near a window or outdoors, then try again.")
    val search = withContext(Dispatchers.IO) { runCatching { queryStations(fix) } }
    val stations = search.getOrDefault(emptyList())
    // Geocode the closest few now (one at a time, respecting provider limits); others on selection.
    val enriched = stations.mapIndexed { index, station -> if (index < 3) completeAddress(context, station) else station }
    val nearestIsClose = enriched.firstOrNull()?.distanceMeters?.let { it <= StationMatch.AUTO_SELECT_METERS } == true
    val position = if (nearestIsClose) null else completeAddress(context,
        StationPlace(latitude = fix.latitude, longitude = fix.longitude, accuracyMeters = fix.accuracyMeters))
    return StationLookup.Found(fix, enriched, position, search.isFailure)
}

private fun queryStations(fix: DeviceFix): List<StationPlace> {
    val query = "[out:json][timeout:12];nwr[\"amenity\"=\"fuel\"](around:${StationMatch.SEARCH_RADIUS_METERS},${fix.latitude},${fix.longitude});out center tags;"
    var lastError: Exception? = null
    for (endpoint in overpassEndpoints) {
        val body = try { post(endpoint, "data=" + URLEncoder.encode(query, "UTF-8")) } catch (e: Exception) { lastError = e; null } ?: continue
        val elements = runCatching { JSONObject(body).optJSONArray("elements") }.getOrNull() ?: continue
        return buildList {
            for (index in 0 until elements.length()) {
                val row = elements.getJSONObject(index)
                val center = row.optJSONObject("center") ?: row
                val lat = center.optDouble("lat", Double.NaN)
                val lon = center.optDouble("lon", Double.NaN)
                if (!lat.isFinite() || !lon.isFinite()) continue
                val tags = row.optJSONObject("tags") ?: JSONObject()
                fun tag(key: String) = StationAddressFormat.clean(tags.optString(key))
                val brand = tag("brand").ifBlank { tag("operator") }
                val name = tag("name").ifBlank { brand }.ifBlank { "Fuel station" }
                add(StationPlace(
                    name = name,
                    area = tag("addr:suburb").ifBlank { tag("addr:neighbourhood") }.ifBlank { tag("addr:street") },
                    city = tag("addr:city").ifBlank { tag("addr:town") }.ifBlank { tag("addr:village") },
                    state = tag("addr:state"),
                    pincode = tag("addr:postcode").filter(Char::isDigit).takeIf { it.length == 6 }.orEmpty(),
                    latitude = lat, longitude = lon, accuracyMeters = fix.accuracyMeters,
                    distanceMeters = haversine(fix.latitude, fix.longitude, lat, lon),
                    osmId = row.optString("type") + "/" + row.optLong("id")
                ))
            }
        }.sortedBy { it.distanceMeters }.distinctBy { it.osmId }.take(15)
    }
    throw lastError ?: IllegalStateException("No station provider answered")
}

/** Fills missing area / city / state / pincode from Android's geocoder, then OpenStreetMap Nominatim. */
internal suspend fun completeAddress(context: Context, place: StationPlace): StationPlace {
    val lat = place.latitude ?: return place
    val lon = place.longitude ?: return place
    var result = place
    if (result.needsAddress()) androidAddress(context, lat, lon)?.let { address ->
        result = result.merge(
            area = address.subLocality ?: address.thoroughfare,
            city = address.locality ?: address.subAdminArea,
            state = address.adminArea,
            pincode = address.postalCode
        )
    }
    if (result.needsAddress()) withContext(Dispatchers.IO) { runCatching { nominatim(lat, lon) }.getOrNull() }?.let { a ->
        fun s(key: String) = StationAddressFormat.clean(a.optString(key))
        result = result.merge(
            area = s("suburb").ifBlank { s("neighbourhood") }.ifBlank { s("quarter") }.ifBlank { s("road") },
            city = s("city").ifBlank { s("town") }.ifBlank { s("village") }.ifBlank { s("county") },
            state = s("state"),
            pincode = s("postcode")
        )
    }
    return result
}

private fun StationPlace.needsAddress() = area.isBlank() || city.isBlank() || pincode.isBlank()

private fun StationPlace.merge(area: String?, city: String?, state: String?, pincode: String?) = copy(
    area = this.area.ifBlank { StationAddressFormat.clean(area) },
    city = this.city.ifBlank { StationAddressFormat.clean(city) },
    state = this.state.ifBlank { StationAddressFormat.clean(state) },
    pincode = this.pincode.ifBlank { StationAddressFormat.clean(pincode).filter(Char::isDigit).takeIf { it.length == 6 }.orEmpty() }
)

@Suppress("DEPRECATION")
private suspend fun androidAddress(context: Context, lat: Double, lon: Double): Address? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(context, Locale("en", "IN"))
    return withTimeoutOrNull(6_000) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) suspendCancellableCoroutine { continuation ->
            geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) { if (continuation.isActive) continuation.resume(addresses.firstOrNull()) }
                override fun onError(errorMessage: String?) { if (continuation.isActive) continuation.resume(null) }
            })
        } else withContext(Dispatchers.IO) { runCatching { geocoder.getFromLocation(lat, lon, 1)?.firstOrNull() }.getOrNull() }
    }
}

private fun nominatim(lat: Double, lon: Double): JSONObject? {
    val url = String.format(Locale.US,
        "https://nominatim.openstreetmap.org/reverse?format=jsonv2&addressdetails=1&zoom=18&lat=%.6f&lon=%.6f", lat, lon)
    val connection = URL(url).openConnection() as HttpURLConnection
    return try {
        connection.connectTimeout = 6000; connection.readTimeout = 8000
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.setRequestProperty("Accept-Language", "en-IN,en")
        if (connection.responseCode !in 200..299) null
        else JSONObject(connection.inputStream.bufferedReader().use { it.readText() }).optJSONObject("address")
    } finally { connection.disconnect() }
}

private fun post(endpoint: String, body: String): String? {
    val connection = URL(endpoint).openConnection() as HttpURLConnection
    return try {
        connection.requestMethod = "POST"
        connection.connectTimeout = 7000
        connection.readTimeout = 14000
        connection.doOutput = true
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
        connection.outputStream.bufferedWriter().use { it.write(body) }
        if (connection.responseCode !in 200..299) null else connection.inputStream.bufferedReader().use { it.readText() }
    } finally { connection.disconnect() }
}

internal fun haversine(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 6_371_000 * 2 * atan2(sqrt(a), sqrt((1 - a).coerceAtLeast(0.0)))
}

internal fun distanceLabel(meters: Double?): String = when {
    meters == null -> ""
    meters < 1000 -> "${meters.roundToInt()} m"
    else -> String.format(Locale.US, "%.1f km", meters / 1000)
}
