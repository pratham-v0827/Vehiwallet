package com.pratha.vehiwallet.navigation

import android.annotation.SuppressLint
import android.content.Context
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.coroutines.resume
import kotlin.math.*

internal data class NearbyStation(val label: String, val distanceMeters: Double)

/** One bounded location lookup, one existing Overpass-provider request. No per-keystroke network calls. */
@SuppressLint("MissingPermission")
internal suspend fun findNearbyStations(context: Context): List<NearbyStation> {
    val point = withTimeoutOrNull(12_000) {
        suspendCancellableCoroutine<Pair<Double, Double>?> { continuation ->
            val token = CancellationTokenSource()
            continuation.invokeOnCancellation { token.cancel() }
            LocationServices.getFusedLocationProviderClient(context)
                .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, token.token)
                .addOnSuccessListener { location ->
                    if(continuation.isActive) continuation.resume(location?.let { it.latitude to it.longitude })
                }.addOnFailureListener { if(continuation.isActive) continuation.resume(null) }
        }
    } ?: return emptyList()
    return withContext(Dispatchers.IO) {
        val (lat, lon) = point
        val query = "[out:json][timeout:8];nwr[\"amenity\"=\"fuel\"](around:10000,$lat,$lon);out center tags;"
        val connection = URL("https://overpass-api.de/api/interpreter").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 8000
            connection.readTimeout = 10000
            connection.doOutput = true
            connection.setRequestProperty("User-Agent", "Vehiwallet/1.2 (mobile fuel station lookup)")
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            connection.outputStream.bufferedWriter().use { it.write("data=" + URLEncoder.encode(query, "UTF-8")) }
            if(connection.responseCode !in 200..299) return@withContext emptyList()
            val elements = JSONObject(connection.inputStream.bufferedReader().use { it.readText() }).optJSONArray("elements")
                ?: return@withContext emptyList()
            buildList {
                for(index in 0 until elements.length()) {
                    val row = elements.getJSONObject(index)
                    val center = row.optJSONObject("center") ?: row
                    val rowLat = center.optDouble("lat", Double.NaN)
                    val rowLon = center.optDouble("lon", Double.NaN)
                    if(!rowLat.isFinite() || !rowLon.isFinite()) continue
                    val tags = row.optJSONObject("tags") ?: continue
                    val name = tags.optString("name").ifBlank { tags.optString("brand") }.ifBlank { tags.optString("operator") }
                    if(name.isBlank()) continue
                    val locality = listOf(tags.optString("addr:suburb").ifBlank { tags.optString("addr:neighbourhood") },
                        tags.optString("addr:city").ifBlank { tags.optString("addr:town") }, tags.optString("addr:postcode"))
                        .filter { it.isNotBlank() && it.lowercase() !in listOf("null", "undefined", "n/a") }.distinct().joinToString(", ")
                    val deltaLat = Math.toRadians(rowLat - lat)
                    val deltaLon = Math.toRadians(rowLon - lon)
                    val a = sin(deltaLat / 2).pow(2) + cos(Math.toRadians(lat)) * cos(Math.toRadians(rowLat)) * sin(deltaLon / 2).pow(2)
                    val meters = 6371000 * 2 * atan2(sqrt(a), sqrt((1-a).coerceAtLeast(0.0)))
                    add(NearbyStation(if(locality.isBlank()) name else "$name, $locality", meters))
                }
            }.sortedBy { it.distanceMeters }.distinctBy { it.label }.take(30)
        } finally { connection.disconnect() }
    }
}
