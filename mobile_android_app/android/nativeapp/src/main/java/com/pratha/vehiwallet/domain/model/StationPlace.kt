package com.pratha.vehiwallet.domain.model

import java.util.Locale

/**
 * A fuel station (or the user's own position when no station is close) with its postal address.
 * Every component is optional; nothing is invented when a provider does not return it.
 *
 * [placeId] identifies the place at its provider and carries the provider as a prefix:
 * `node/123` / `way/456` for OpenStreetMap, `google:ChIJ…` for Google Places. It is persisted in the
 * existing `station_osm_id` field.
 */
data class StationPlace(
    val name: String = "",
    val street: String = "",
    val area: String = "",
    val city: String = "",
    val state: String = "",
    val pincode: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Double? = null,
    val distanceMeters: Double? = null,
    val placeId: String = ""
) {
    /** "Street, Area, City, State – 411038" using only the parts that exist. */
    val address: String get() = StationAddressFormat.format(area, city, state, pincode, street)

    /** Street and area only: tells apart pumps that share a brand name in one city. */
    val locality: String get() = listOf(street, area).map(StationAddressFormat::clean).filter { it.isNotBlank() }
        .distinctBy { it.lowercase(Locale.ROOT) }.joinToString(" · ")

    val hasCoordinates: Boolean get() = latitude != null && longitude != null
}

/** Postal address parts in the form's order. */
data class AddressParts(val area: String = "", val city: String = "", val state: String = "", val pincode: String = "")

object StationAddressFormat {
    private val placeholders = setOf("null", "undefined", "n/a", "none")
    private val pincodePattern = Regex("(?<!\\d)([1-9][0-9]{5})(?!\\d)")
    private val coordinatePattern = Regex("^\\s*lat\\s*-?\\d+(\\.\\d+)?\\s*,\\s*lon\\s*-?\\d+(\\.\\d+)?\\s*$", RegexOption.IGNORE_CASE)

    fun clean(value: String?): String = value.orEmpty().trim().takeUnless { it.lowercase(Locale.ROOT) in placeholders }.orEmpty()

    /** Place names: map data sometimes stores "pune" or "PUNE"; show "Pune". Mixed case is left alone. */
    fun tidy(value: String?): String = clean(value).let { text ->
        if (text.any(Char::isLetter) && (text == text.lowercase(Locale.ROOT) || text == text.uppercase(Locale.ROOT))) titleCase(text) else text
    }

    /** Station names: only all-lowercase text is fixed, so brand acronyms such as "HP" or "BPCL" stay as written. */
    fun tidyName(value: String?): String = clean(value).let { text ->
        if (text.any(Char::isLetter) && text == text.lowercase(Locale.ROOT)) titleCase(text) else text
    }

    private fun titleCase(text: String) =
        text.lowercase(Locale.ROOT).split(' ').joinToString(" ") { word -> word.replaceFirstChar { it.titlecase(Locale.ROOT) } }

    fun format(area: String, city: String, state: String, pincode: String, street: String = ""): String {
        val parts = listOf(street, area, city, state).map(::clean).filter { it.isNotBlank() }
            .fold(mutableListOf<String>()) { acc, part -> if (acc.none { it.equals(part, true) }) acc += part; acc }
        val pin = clean(pincode)
        val head = parts.joinToString(", ")
        return when {
            head.isBlank() -> pin
            pin.isBlank() -> head
            else -> "$head – $pin"
        }
    }

    /** A 6-digit Indian PIN code (first digit 1–9), or "" when [text] has none. */
    fun pincodeIn(text: String): String = pincodePattern.findAll(text).lastOrNull()?.groupValues?.get(1).orEmpty()

    fun isValidPincode(text: String): Boolean = pincodePattern.matches(text.trim())

    fun isCoordinateText(text: String): Boolean = coordinatePattern.matches(text)

    /**
     * Best-effort split of a legacy one-line address ("Area, City, State – 411038") into form fields.
     * With two parts the last is the city; with three or more the last is the state and the one before it the city.
     */
    fun split(address: String): AddressParts {
        val pin = pincodeIn(address)
        val parts = address.replace(pin, "").split(',', '–').map(::clean).filter { it.isNotBlank() }
        return when (parts.size) {
            0 -> AddressParts(pincode = pin)
            1 -> AddressParts(area = parts[0], pincode = pin)
            2 -> AddressParts(parts[0], parts[1], "", pin)
            else -> AddressParts(parts.dropLast(2).joinToString(", "), parts[parts.size - 2], parts.last(), pin)
        }
    }

    /** The single legacy `location` string other clients read: "Station, Area, City, State – PIN". */
    fun composite(name: String, address: String): String =
        listOf(clean(name), clean(address)).filter { it.isNotBlank() }.distinct().joinToString(", ")
}
