package com.pratha.vehiwallet.domain.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StationAddress(val name: String, val address: String)
object FuelRecordPresentation {
    private fun clean(value: String) = value.trim().takeUnless {
        it.isEmpty() || it.lowercase(Locale.ROOT) in setOf("null", "undefined", "n/a", "na", "none")
    }.orEmpty()
    fun station(log: FuelLog): StationAddress = station(log.stationName, log.location)
    fun station(name: String, location: String): StationAddress {
        val nameParts = name.split(',').map(::clean).filter { it.isNotBlank() }
        val placeParts = location.split(',').map(::clean).filter { it.isNotBlank() }
        val title = nameParts.firstOrNull() ?: "Station not recorded"
        val parts = (nameParts.drop(1) + placeParts).filterNot { it.equals(title, true) }.distinct()
        return StationAddress(title, parts.joinToString(", ").replace(Regex(",\\s*([0-9]{6})$"), " – $1"))
    }
    fun date(millis: Long): String = if(millis <= 0) "—" else
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale("en", "IN")).format(Date(millis))
    fun rows(log: FuelLog, interval: FuelInterval): List<Pair<String, String>> {
        val address = station(log)
        return listOf(
            "Date / time" to date(log.dateMillis),
            "Odometer" to (MetricFormat.distance(log.odometerReading) + " km"),
            "Distance since previous fill" to (MetricFormat.distance(interval.distance.kilometers) + " km"),
            "Fuel quantity" to (MetricFormat.decimal(log.fuelVolume) + " L"),
            "Price / litre" to (MetricFormat.money(log.fuelPrice) + "/L"),
            "Total amount" to MetricFormat.money(log.fuelTotalCost),
            "Station" to address.name,
            "Location" to address.address.ifBlank { "Not recorded" },
            "Mileage" to (MetricFormat.decimal(log.mileageValue) + " km/L"),
            "Estimated fuel cost / km" to MetricFormat.money(interval.costPerKm)
        )
    }
}
