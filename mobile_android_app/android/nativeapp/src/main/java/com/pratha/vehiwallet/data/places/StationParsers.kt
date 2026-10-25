package com.pratha.vehiwallet.data.places

import com.pratha.vehiwallet.domain.model.StationAddressFormat
import com.pratha.vehiwallet.domain.model.StationPlace
import org.json.JSONArray
import org.json.JSONObject

/** Converts provider responses into [StationPlace]s. Missing parts stay blank; nothing is guessed. */
internal object StationParsers {
    private const val UNNAMED = "Fuel station"

    private fun JSONObject.text(key: String): String = if (isNull(key)) "" else StationAddressFormat.clean(optString(key))
    private fun pin(value: String): String = value.filter(Char::isDigit).takeIf { StationAddressFormat.isValidPincode(it) }.orEmpty()

    /** Photon (komoot) GeoJSON from `/api` (search) or `/reverse`. */
    fun photon(body: String): List<StationPlace> {
        val features = JSONObject(body).optJSONArray("features") ?: return emptyList()
        return (0 until features.length()).mapNotNull { index ->
            val feature = features.optJSONObject(index) ?: return@mapNotNull null
            val p = feature.optJSONObject("properties") ?: return@mapNotNull null
            val coordinates = feature.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return@mapNotNull null
            val lon = coordinates.optDouble(0, Double.NaN)
            val lat = coordinates.optDouble(1, Double.NaN)
            if (!lat.isFinite() || !lon.isFinite()) return@mapNotNull null
            val type = when (p.text("osm_type")) { "N" -> "node"; "W" -> "way"; "R" -> "relation"; else -> "" }
            StationPlace(
                name = StationAddressFormat.tidyName(p.text("name")).ifBlank { UNNAMED },
                street = p.text("street"),
                area = StationAddressFormat.tidy(p.text("district").ifBlank { p.text("locality") }),
                city = StationAddressFormat.tidy(p.text("city").ifBlank { p.text("county") }),
                state = StationAddressFormat.tidy(p.text("state")),
                pincode = pin(p.text("postcode")),
                latitude = lat, longitude = lon,
                placeId = if (type.isBlank() || p.optLong("osm_id", 0L) == 0L) "" else type + "/" + p.optLong("osm_id")
            )
        }
    }

    /** Nominatim `jsonv2` search results (with `addressdetails=1`). */
    fun nominatimSearch(body: String): List<StationPlace> {
        val rows = JSONArray(body)
        return (0 until rows.length()).mapNotNull { index ->
            val row = rows.optJSONObject(index) ?: return@mapNotNull null
            val lat = row.optString("lat").toDoubleOrNull() ?: return@mapNotNull null
            val lon = row.optString("lon").toDoubleOrNull() ?: return@mapNotNull null
            val address = row.optJSONObject("address") ?: JSONObject()
            nominatimAddress(address).copy(
                name = StationAddressFormat.tidyName(row.text("name").ifBlank { address.text("amenity") }).ifBlank { UNNAMED },
                latitude = lat, longitude = lon,
                placeId = row.text("osm_type").takeIf { it.isNotBlank() }?.let { it + "/" + row.optLong("osm_id") }.orEmpty()
            )
        }
    }

    /** The `address` object of a Nominatim result: the postal parts only. */
    fun nominatimAddress(a: JSONObject): StationPlace = StationPlace(
        street = a.text("road"),
        area = StationAddressFormat.tidy(listOf("suburb", "neighbourhood", "quarter", "city_district").map { a.text(it) }.firstOrNull { it.isNotBlank() }.orEmpty()),
        city = StationAddressFormat.tidy(listOf("city", "town", "village", "county").map { a.text(it) }.firstOrNull { it.isNotBlank() }.orEmpty()),
        state = StationAddressFormat.tidy(a.text("state")),
        pincode = pin(a.text("postcode"))
    )

    /** One Places API (New) `Place` object. */
    fun googlePlace(place: JSONObject): StationPlace {
        val components = place.optJSONArray("addressComponents") ?: JSONArray()
        fun component(vararg types: String): String = types.firstNotNullOfOrNull { wanted ->
            (0 until components.length()).mapNotNull { components.optJSONObject(it) }
                .firstOrNull { c -> c.optJSONArray("types")?.let { t -> (0 until t.length()).any { t.optString(it) == wanted } } == true }
                ?.text("longText")?.takeIf { it.isNotBlank() }
        }.orEmpty()
        val location = place.optJSONObject("location")
        return StationPlace(
            name = place.optJSONObject("displayName")?.text("text").orEmpty().ifBlank { UNNAMED },
            street = component("route"),
            area = component("sublocality_level_1", "sublocality", "neighborhood", "sublocality_level_2"),
            city = component("locality", "administrative_area_level_3", "administrative_area_level_2"),
            state = component("administrative_area_level_1"),
            pincode = pin(component("postal_code")),
            latitude = location?.optDouble("latitude", Double.NaN)?.takeIf { it.isFinite() },
            longitude = location?.optDouble("longitude", Double.NaN)?.takeIf { it.isFinite() },
            placeId = place.text("id").takeIf { it.isNotBlank() }?.let { "google:$it" }.orEmpty()
        )
    }

    /** Places API (New) `places:searchNearby` response. */
    fun googleNearby(body: String): List<StationPlace> {
        val places = JSONObject(body).optJSONArray("places") ?: return emptyList()
        return (0 until places.length()).mapNotNull { places.optJSONObject(it)?.let(::googlePlace) }
    }

    /**
     * Places API (New) `places:autocomplete` response. Predictions carry no coordinates or postal parts;
     * the secondary text is shown until [StationDirectory.resolve] fetches the details.
     */
    fun googleAutocomplete(body: String): List<StationPlace> {
        val suggestions = JSONObject(body).optJSONArray("suggestions") ?: return emptyList()
        return (0 until suggestions.length()).mapNotNull { index ->
            val prediction = suggestions.optJSONObject(index)?.optJSONObject("placePrediction") ?: return@mapNotNull null
            val format = prediction.optJSONObject("structuredFormat")
            val main = format?.optJSONObject("mainText")?.text("text").orEmpty()
                .ifBlank { prediction.optJSONObject("text")?.text("text").orEmpty() }
            StationPlace(
                name = main.ifBlank { UNNAMED },
                street = format?.optJSONObject("secondaryText")?.text("text").orEmpty(),
                distanceMeters = prediction.optDouble("distanceMeters", Double.NaN).takeIf { it.isFinite() },
                placeId = prediction.text("placeId").takeIf { it.isNotBlank() }?.let { "google:$it" }.orEmpty()
            )
        }
    }
}
