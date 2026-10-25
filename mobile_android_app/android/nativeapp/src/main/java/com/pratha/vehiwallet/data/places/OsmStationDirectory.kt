package com.pratha.vehiwallet.data.places

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.pratha.vehiwallet.domain.model.StationAddressFormat
import com.pratha.vehiwallet.domain.model.StationPlace
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/**
 * OpenStreetMap data without an API key: Photon (komoot) for nearby search and type-ahead, Nominatim as the
 * nearby fallback and for reverse geocoding. Both are free community services with fair-use limits, so the
 * app sends a descriptive User-Agent, never polls, and debounces type-ahead.
 */
internal class OsmStationDirectory(private val context: Context) : StationDirectory {
    override val attribution = "© OpenStreetMap contributors"
    override val usesGoogleMap = false

    override suspend fun nearby(latitude: Double, longitude: Double, radiusMeters: Int): List<StationPlace> {
        val photon = runCatching {
            StationParsers.photon(Http.get(PHOTON + "/reverse?lat=$latitude&lon=$longitude&osm_tag=amenity:fuel" +
                "&radius=" + (radiusMeters / 1000.0).coerceIn(0.5, 10.0) + "&limit=20&lang=en"))
        }.onFailure { if (it is CancellationException) throw it }
        photon.getOrNull()?.let { return it.nearestFirst(latitude, longitude).filter { p -> (p.distanceMeters ?: 0.0) <= radiusMeters } }
        // Photon unreachable: one bounded Nominatim search (no autocomplete use, per its usage policy).
        val delta = radiusMeters / 111_000.0
        val nominatim = runCatching {
            StationParsers.nominatimSearch(Http.get(NOMINATIM + "/search?format=jsonv2&addressdetails=1&limit=20&bounded=1&q=fuel" +
                "&viewbox=" + (longitude - delta) + "," + (latitude + delta) + "," + (longitude + delta) + "," + (latitude - delta)))
        }.onFailure { if (it is CancellationException) throw it }
        return nominatim.getOrElse { throw StationServiceException("Station search is unavailable", photon.exceptionOrNull()) }
            .nearestFirst(latitude, longitude)
    }

    override suspend fun suggest(query: String, latitude: Double?, longitude: Double?): List<StationPlace> {
        val bias = if (latitude != null && longitude != null) "&lat=$latitude&lon=$longitude" else ""
        return StationParsers.photon(Http.get(PHOTON + "/api/?q=" + URLEncoder.encode(query.trim(), "UTF-8") +
            "&osm_tag=amenity:fuel&limit=8&lang=en" + bias)).nearestFirst(latitude, longitude)
    }

    override suspend fun resolve(place: StationPlace): StationPlace = AddressLookup.complete(context, place)

    private companion object {
        const val PHOTON = "https://photon.komoot.io"
        const val NOMINATIM = "https://nominatim.openstreetmap.org"
    }
}

/** Reverse geocoding shared by both directories: Android's Geocoder first, then Nominatim. */
internal object AddressLookup {
    /**
     * Fills a place's postal parts. The device geocoder's PIN code is preferred because map data often carries
     * a city-wide PIN; other parts from the station's own data are kept and only blanks are filled.
     */
    suspend fun complete(context: Context, place: StationPlace): StationPlace {
        val lat = place.latitude ?: return place
        val lon = place.longitude ?: return place
        var result = place
        geocoder(context, lat, lon)?.let { a ->
            result = result.copy(
                street = result.street.ifBlank { StationAddressFormat.clean(a.thoroughfare) },
                area = result.area.ifBlank { StationAddressFormat.tidy(a.subLocality) },
                city = result.city.ifBlank { StationAddressFormat.tidy(a.locality ?: a.subAdminArea) },
                state = result.state.ifBlank { StationAddressFormat.tidy(a.adminArea) },
                pincode = a.postalCode?.takeIf { StationAddressFormat.isValidPincode(it) } ?: result.pincode
            )
        }
        if (result.area.isBlank() || result.city.isBlank() || result.pincode.isBlank()) {
            runCatching { nominatim(lat, lon) }.onFailure { if (it is CancellationException) throw it }.getOrNull()?.let { found ->
                result = result.copy(
                    street = result.street.ifBlank { found.street }, area = result.area.ifBlank { found.area },
                    city = result.city.ifBlank { found.city }, state = result.state.ifBlank { found.state },
                    pincode = result.pincode.ifBlank { found.pincode })
            }
        }
        return result
    }

    private suspend fun nominatim(lat: Double, lon: Double): StationPlace? {
        val body = Http.get(String.format(Locale.US,
            "https://nominatim.openstreetmap.org/reverse?format=jsonv2&addressdetails=1&zoom=18&lat=%.6f&lon=%.6f", lat, lon))
        return JSONObject(body).optJSONObject("address")?.let(StationParsers::nominatimAddress)
    }

    @Suppress("DEPRECATION")
    private suspend fun geocoder(context: Context, lat: Double, lon: Double): Address? {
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
}
