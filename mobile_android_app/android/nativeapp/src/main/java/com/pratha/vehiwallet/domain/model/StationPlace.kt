package com.pratha.vehiwallet.domain.model

import java.util.Locale

/**
 * A fuel station (or the user's own position when no station is close) with its postal address.
 * Every component is optional; nothing is invented when a provider does not return it.
 */
data class StationPlace(
    val name: String = "",
    val area: String = "",
    val city: String = "",
    val state: String = "",
    val pincode: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Double? = null,
    val distanceMeters: Double? = null,
    val osmId: String = ""
) {
    /** "Area, City, State – 411038" using only the parts that exist. */
    val address: String get() = StationAddressFormat.format(area, city, state, pincode)
}

object StationAddressFormat {
    private val placeholders = setOf("null", "undefined", "n/a", "none")
    private val pincodePattern = Regex("(?<!\\d)([1-9][0-9]{5})(?!\\d)")
    private val coordinatePattern = Regex("^\\s*lat\\s*-?\\d+(\\.\\d+)?\\s*,\\s*lon\\s*-?\\d+(\\.\\d+)?\\s*$", RegexOption.IGNORE_CASE)

    fun clean(value: String?): String = value.orEmpty().trim().takeUnless { it.lowercase(Locale.ROOT) in placeholders }.orEmpty()

    fun format(area: String, city: String, state: String, pincode: String): String {
        val parts = listOf(area, city, state).map(::clean).filter { it.isNotBlank() }
            .fold(mutableListOf<String>()) { acc, part -> if (acc.none { it.equals(part, true) }) acc += part; acc }
        val pin = clean(pincode)
        val head = parts.joinToString(", ")
        return when {
            head.isBlank() -> pin
            pin.isBlank() -> head
            else -> "$head – $pin"
        }
    }

    fun pincodeIn(text: String): String = pincodePattern.findAll(text).lastOrNull()?.groupValues?.get(1).orEmpty()

    fun isCoordinateText(text: String): Boolean = coordinatePattern.matches(text)

    /** The single legacy `location` string other clients read: "Station, Area, City, State – PIN". */
    fun composite(name: String, address: String): String =
        listOf(clean(name), clean(address)).filter { it.isNotBlank() }.distinct().joinToString(", ")
}
