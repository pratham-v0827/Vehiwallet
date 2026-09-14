package com.pratha.vehiwallet.domain.model

import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

data class FuelInterval(
    val distance: ObservedDistance,
    val consumedLiters: Double?,
    val applicableCost: Double?,
    val costPerKm: Double?,
    val consumptionBasis: String
)

/** One fuel-only interval definition for dashboard, analytics, details and receipts. */
object FuelAnalytics {
    fun calculate(records: List<FuelLog>): FuelInterval {
        val dated = records.filter { it.dateMillis > 0 }.distinct()
        val conflictingIds = dated.groupBy { it.id }.any { it.value.size > 1 }
        val rows = dated.filter { it.odometerReading.isFinite() && it.odometerReading >= 0 }
            .sortedWith(compareBy<FuelLog> { it.dateMillis }.thenBy { it.id })
        fun unavailable(coverage: DistanceCoverage) = FuelInterval(
            ObservedDistance(null, coverage, rows.size, rows.firstOrNull()?.dateMillis, rows.lastOrNull()?.dateMillis),
            null, null, null, "Insufficient fuel interval data")
        if(conflictingIds) return unavailable(DistanceCoverage.INVALID_READINGS)
        if(rows.size < 2) return unavailable(DistanceCoverage.INSUFFICIENT)
        if(rows.zipWithNext().any { (a,b) -> b.odometerReading < a.odometerReading ||
                (a.dateMillis == b.dateMillis && a.odometerReading != b.odometerReading) })
            return unavailable(DistanceCoverage.INVALID_READINGS)
        if(rows.first().dateMillis == rows.last().dateMillis) return unavailable(DistanceCoverage.INSUFFICIENT)
        val distance = rows.last().odometerReading - rows.first().odometerReading
        if(!distance.isFinite() || distance < 0) return unavailable(DistanceCoverage.INVALID_READINGS)
        // Missing readings inside the interval make consumption attribution uncertain.
        val interval = dated.filter { it.dateMillis in rows.first().dateMillis..rows.last().dateMillis }
            .sortedWith(compareBy<FuelLog> { it.dateMillis }.thenBy { it.id })
        val complete = interval.size == rows.size
        val fullTank = rows.first().fullTank && rows.last().fullTank &&
            rows.first().mileageMethod == "full_tank" && rows.last().mileageMethod == "full_tank"
        // With equal full-tank boundaries, replenishment measures fuel used since the opening fill.
        // Otherwise the purchase-based estimate excludes the newest fill still in the tank.
        val consumedRows = if(fullTank) rows.drop(1) else rows.dropLast(1)
        val liters = if(complete) sumValid(consumedRows.map { it.fuelVolume }) else null
        // Purchase-cost estimate for the driven interval always excludes the newest purchase.
        val costRows = rows.dropLast(1)
        val cost = if(complete && costRows.all { it.fuelVolume.isFinite() && it.fuelVolume > 0 &&
                it.fuelPrice.isFinite() && it.fuelPrice > 0 }) sumValid(costRows.map { it.fuelTotalCost }) else null
        return FuelInterval(ObservedDistance(distance, DistanceCoverage.OBSERVED, rows.size,
            rows.first().dateMillis, rows.last().dateMillis), liters, cost,
            if(distance > 0) cost?.div(distance)?.takeIf { it.isFinite() } else null,
            if(fullTank) "Full-tank replenishment: opening fill excluded; closing refill measures prior use."
            else "Estimated consumption: newest fill excluded. Actual tank balance is unknown.")
    }

    /** Details use the previous valid fueling event through this record, never all-time odometer sums. */
    fun throughRecord(records: List<FuelLog>, id: String): FuelInterval {
        val ordered = records.filter { it.dateMillis > 0 && it.odometerReading.isFinite() && it.odometerReading >= 0 }
            .distinct().sortedWith(compareBy<FuelLog> { it.dateMillis }.thenBy { it.id })
        val index = ordered.indexOfFirst { it.id == id }
        // Keep incomplete records inside the selected interval so the shared calculator can
        // withhold uncertain fuel/cost attribution just as it does for period summaries.
        return calculate(if(index < 1) records.filter { it.id == id } else records.filter {
            it.dateMillis in ordered[index - 1].dateMillis..ordered[index].dateMillis
        })
    }

    private fun sumValid(values: List<Double>): Double? {
        if(values.isEmpty() || values.any { !it.isFinite() || it <= 0 }) return null
        return values.fold(BigDecimal.ZERO) { total, value -> total + BigDecimal.valueOf(value) }
            .toDouble().takeIf { it.isFinite() }
    }
}

object MetricFormat {
    fun decimal(value: Double?, digits: Int = 2): String {
        if(value == null || !value.isFinite() || value < 0) return "—"
        val rounded = if(value < 0.5 / Math.pow(10.0, digits.toDouble())) 0.0 else value
        return DecimalFormat("#,##0" + if(digits == 0) "" else "." + "0".repeat(digits),
            DecimalFormatSymbols(Locale("en", "IN"))).format(rounded)
    }
    fun money(value: Double?): String = decimal(value).let { if(it == "—") it else "₹$it" }
    fun distance(value: Double?): String = decimal(value, if(value != null && value % 1.0 == 0.0) 0 else 1)
}
