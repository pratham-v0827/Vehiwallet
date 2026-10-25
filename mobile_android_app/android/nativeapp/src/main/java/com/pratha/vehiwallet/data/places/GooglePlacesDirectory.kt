package com.pratha.vehiwallet.data.places

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.pratha.vehiwallet.domain.model.StationPlace
import java.security.MessageDigest
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * Google Places API (New), used only when `MAPS_API_KEY` is configured. Restrict the key to this app's
 * package and signing certificate in Google Cloud; both are sent with every request.
 * Autocomplete and the following details lookup share a session token so Google bills them as one session.
 */
internal class GooglePlacesDirectory(private val context: Context, private val apiKey: String) : StationDirectory {
    override val attribution = "Google"
    override val usesGoogleMap = true

    @Volatile private var session = UUID.randomUUID().toString()

    private val identity: Map<String, String> by lazy {
        mapOf("X-Goog-Api-Key" to apiKey, "X-Android-Package" to context.packageName, "X-Android-Cert" to certificateSha1(context),
            "Content-Type" to "application/json")
    }

    override suspend fun nearby(latitude: Double, longitude: Double, radiusMeters: Int): List<StationPlace> {
        val body = JSONObject()
            .put("includedTypes", JSONArray().put("gas_station"))
            .put("maxResultCount", 20)
            .put("rankPreference", "DISTANCE")
            .put("locationRestriction", JSONObject().put("circle", circle(latitude, longitude, radiusMeters.toDouble())))
        val response = runCatching { Http.post("$BASE/places:searchNearby", body.toString(), identity + fieldMask(PLACE_FIELDS, "places.")) }
            .getOrElse { if (it is kotlinx.coroutines.CancellationException) throw it; throw StationServiceException("Google Places is unavailable", it) }
        return StationParsers.googleNearby(response).nearestFirst(latitude, longitude)
    }

    override suspend fun suggest(query: String, latitude: Double?, longitude: Double?): List<StationPlace> {
        val body = JSONObject().put("input", query.trim()).put("includedPrimaryTypes", JSONArray().put("gas_station"))
            .put("sessionToken", session)
        if (latitude != null && longitude != null) {
            body.put("locationBias", JSONObject().put("circle", circle(latitude, longitude, 20_000.0)))
                .put("origin", JSONObject().put("latitude", latitude).put("longitude", longitude))
        }
        return StationParsers.googleAutocomplete(Http.post("$BASE/places:autocomplete", body.toString(), identity))
    }

    override suspend fun resolve(place: StationPlace): StationPlace {
        val id = place.placeId.removePrefix("google:")
        if (!place.placeId.startsWith("google:") || id.isBlank()) return AddressLookup.complete(context, place)
        val details = StationParsers.googlePlace(JSONObject(Http.get("$BASE/places/$id?sessionToken=$session",
            identity + fieldMask(PLACE_FIELDS, ""))))
        session = UUID.randomUUID().toString()
        val merged = details.copy(distanceMeters = place.distanceMeters, accuracyMeters = place.accuracyMeters)
        // Google rarely omits postal parts; fill any gap from the device geocoder rather than leave it blank.
        return if (merged.pincode.isBlank() || merged.city.isBlank()) AddressLookup.complete(context, merged) else merged
    }

    private fun circle(latitude: Double, longitude: Double, radius: Double) = JSONObject()
        .put("center", JSONObject().put("latitude", latitude).put("longitude", longitude)).put("radius", radius)

    private fun fieldMask(fields: List<String>, prefix: String) = mapOf("X-Goog-FieldMask" to fields.joinToString(",") { prefix + it })

    private companion object {
        const val BASE = "https://places.googleapis.com/v1"
        val PLACE_FIELDS = listOf("id", "displayName", "location", "addressComponents")

        fun certificateSha1(context: Context): String = runCatching {
            val pm = context.packageManager
            val signature = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo?.apkContentsSigners?.firstOrNull()
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures?.firstOrNull()
            }
            MessageDigest.getInstance("SHA-1").digest(signature!!.toByteArray()).joinToString("") { "%02X".format(it) }
        }.getOrDefault("")
    }
}
