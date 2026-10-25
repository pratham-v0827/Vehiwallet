package com.pratha.vehiwallet.domain.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StationAddress(val name: String, val address: String)
object FuelRecordPresentation {
    /** Display labels only; never saved as a station name. */
    const val NOT_RECORDED = "Station not recorded"
    const val UNMAPPED = "Unmapped location"

    private fun clean(value: String) = value.trim().takeUnless {
        it.isEmpty() || it.lowercase(Locale.ROOT) in setOf("null", "undefined", "n/a", "na", "none")
    }.orEmpty()

    fun station(log: FuelLog): StationAddress {
        // Records saved since 1.4.0 keep the name and the postal address in separate fields.
        if (log.stationAddress.isNotBlank() || log.stationLatitude != null) {
            val name = clean(log.stationName).let { if (StationAddressFormat.isCoordinateText(it)) UNMAPPED else it }.ifBlank { "Fuel station" }
            val address = clean(log.stationAddress).ifBlank { coordinates(log.stationLatitude, log.stationLongitude) }
            return StationAddress(name, address)
        }
        return station(log.stationName, log.location)
    }

    /** Legacy records: one free-text string; split it without inventing missing parts. */
    fun station(name: String, location: String): StationAddress {
        val rawName = clean(name).ifBlank { clean(location) }
        if (StationAddressFormat.isCoordinateText(rawName)) return StationAddress(UNMAPPED, rawName)
        val nameParts = name.split(',').map(::clean).filter { it.isNotBlank() }
        val placeParts = if (StationAddressFormat.isCoordinateText(location)) emptyList()
            else location.split(',').map(::clean).filter { it.isNotBlank() }
        val title = nameParts.firstOrNull() ?: placeParts.firstOrNull() ?: NOT_RECORDED
        val parts = (nameParts.drop(1) + placeParts).filterNot { it.equals(title, true) }
            .fold(mutableListOf<String>()) { acc, part -> if (acc.none { it.equals(part, true) }) acc += part; acc }
        return StationAddress(title, parts.joinToString(", ").replace(Regex(",\\s*([0-9]{6})$"), " – $1"))
    }

    private fun coordinates(lat: Double?, lon: Double?): String =
        if (lat == null || lon == null) "" else String.format(Locale.US, "%.5f, %.5f", lat, lon)

    fun date(millis: Long): String = if(millis <= 0) "—" else
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale("en", "IN")).format(Date(millis))

    private fun withUnit(value: String, unit: String) = if (value == "—") value else value + unit

    fun rows(log: FuelLog, interval: FuelInterval): List<Pair<String, String>> {
        val address = station(log)
        return listOf(
            "Date / time" to date(log.dateMillis),
            "Odometer" to withUnit(MetricFormat.distance(log.odometerReading), " km"),
            "Distance since previous fill" to withUnit(MetricFormat.distance(interval.distance.kilometers), " km"),
            "Fuel quantity" to withUnit(MetricFormat.decimal(log.fuelVolume), " L"),
            "Price / litre" to withUnit(MetricFormat.money(log.fuelPrice), "/L"),
            "Total amount" to MetricFormat.money(log.fuelTotalCost),
            "Station" to address.name,
            "Address" to address.address.ifBlank { "Not recorded" },
            "Mileage" to withUnit(MetricFormat.decimal(log.mileageValue), " km/L"),
            "Estimated fuel cost / km" to MetricFormat.money(interval.costPerKm)
        )
    }
}
