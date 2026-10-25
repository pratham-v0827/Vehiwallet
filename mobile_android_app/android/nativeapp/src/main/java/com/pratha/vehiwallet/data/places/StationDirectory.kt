package com.pratha.vehiwallet.data.places

import android.content.Context
import com.pratha.vehiwallet.BuildConfig
import com.pratha.vehiwallet.domain.model.StationPlace
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Where fuel stations come from. Results are sorted nearest first and carry [StationPlace.distanceMeters]. */
interface StationDirectory {
    /** Map/data credit shown under station lists and on the map, as the providers' terms require. */
    val attribution: String

    /** True when the map picker must use Google Maps (Google Places results may only be shown on a Google map). */
    val usesGoogleMap: Boolean

    suspend fun nearby(latitude: Double, longitude: Double, radiusMeters: Int = DEFAULT_RADIUS_METERS): List<StationPlace>

    /** Type-ahead suggestions for [query], biased towards the given position when known. */
    suspend fun suggest(query: String, latitude: Double?, longitude: Double?): List<StationPlace>

    /** Completes the name, address and coordinates of a place returned by [nearby] or [suggest]. */
    suspend fun resolve(place: StationPlace): StationPlace

    companion object {
        const val DEFAULT_RADIUS_METERS = 3000

        /** Google Places when a Maps Platform key is configured; otherwise OpenStreetMap (no key, no billing). */
        fun create(context: Context): StationDirectory {
            val app = context.applicationContext
            return if (BuildConfig.MAPS_API_KEY.isNotBlank()) GooglePlacesDirectory(app, BuildConfig.MAPS_API_KEY)
            else OsmStationDirectory(app)
        }
    }
}

/** Thrown when no provider answered, so the UI can say "couldn't reach" instead of "no stations". */
class StationServiceException(message: String, cause: Throwable? = null) : IOException(message, cause)

internal object Http {
    val userAgent = "VehiWallet/" + BuildConfig.VERSION_NAME + " (Android; " + BuildConfig.APPLICATION_ID + ")"

    suspend fun get(url: String, headers: Map<String, String> = emptyMap()): String = request("GET", url, null, headers)

    suspend fun post(url: String, body: String, headers: Map<String, String> = emptyMap()): String = request("POST", url, body, headers)

    private suspend fun request(method: String, url: String, body: String?, headers: Map<String, String>): String =
        withContext(Dispatchers.IO) {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = method
                connection.connectTimeout = 6_000
                connection.readTimeout = 8_000
                connection.setRequestProperty("User-Agent", userAgent)
                connection.setRequestProperty("Accept", "application/json")
                connection.setRequestProperty("Accept-Language", "en-IN,en")
                headers.forEach { (key, value) -> connection.setRequestProperty(key, value) }
                if (body != null) {
                    connection.doOutput = true
                    connection.outputStream.bufferedWriter().use { it.write(body) }
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) throw IOException("HTTP $code from " + URL(url).host + ": " + text.take(200))
                text
            } finally {
                connection.disconnect()
            }
        }
}

internal fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 6_371_000 * 2 * atan2(sqrt(a), sqrt((1 - a).coerceAtLeast(0.0)))
}

/** Adds distances from the given point, drops duplicates and sorts nearest first. */
internal fun List<StationPlace>.nearestFirst(latitude: Double?, longitude: Double?): List<StationPlace> =
    map { place ->
        if (latitude == null || longitude == null || place.latitude == null || place.longitude == null) place
        else place.copy(distanceMeters = haversineMeters(latitude, longitude, place.latitude, place.longitude))
    }.distinctBy { it.placeId.ifBlank { it.name + it.latitude + it.longitude } }
        .sortedWith(compareBy(nullsLast()) { it.distanceMeters })
