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
    val consumptionBasis: String,
    /** Fills inside the measured span whose odometer was missing or out of sequence. Their purchases still count. */
    val skippedReadings: Int = 0,
    /** Fill-to-fill intervals measured, and how many of them had complete litres/price data. */
    val intervals: Int = 0,
    val intervalsWithFuelData: Int = 0
)

/**
 * One fuel-only interval definition for dashboard, analytics, details and receipts.
 *
 * Distance is measured fill to fill. A period's intervals are those that END inside the period, so the
 * drive from the last fill before the period up to the first fill inside it is included.
 * Readings that break the odometer sequence (typos, wrong dates) are left out using the longest
 * consistent sequence; their purchases are still attributed to the interval they fall in.
 * Fuel used per interval: between two full-tank fills, the closing refill(s) (replenishment); otherwise
 * the fuel bought at the opening fill. Cost always uses purchases made before the closing fill.
 */
object FuelAnalytics {
    fun calculate(records: List<FuelLog>): FuelInterval = forWindow(records) { true }

    /** Details use the previous valid fueling event through this record. */
    fun throughRecord(records: List<FuelLog>, id: String): FuelInterval = forWindow(records) { it.id == id }

    fun forWindow(records: List<FuelLog>, inWindow: (FuelLog) -> Boolean): FuelInterval {
        val dated = records.filter { it.dateMillis > 0 }.distinct()
        if (dated.groupBy { it.id }.any { it.value.size > 1 }) return unavailable(DistanceCoverage.INVALID_READINGS)
        val ordered = dated.sortedWith(compareBy<FuelLog> { it.dateMillis }.thenBy { it.odometerReading }.thenBy { it.id })
        val accepted = consistentReadings(ordered)
        val acceptedIds = accepted.mapTo(HashSet()) { it.id }
        // A second fill at the same instant and odometer as an accepted one (a split payment) is not a bad reading.
        val acceptedAt = accepted.associate { it.dateMillis to it.odometerReading }
        val windowReadings = accepted.filter(inWindow)
        if (windowReadings.isEmpty()) return unavailable(DistanceCoverage.INSUFFICIENT)
        val firstInWindow = windowReadings.first()
        val anchor = accepted.lastOrNull { !inWindow(it) && it.dateMillis < firstInWindow.dateMillis }
        val chain = listOfNotNull(anchor) + windowReadings
        if (chain.size < 2) return unavailable(DistanceCoverage.INSUFFICIENT, chain)
        // Full-tank boundaries over the whole history decide which convention each interval uses.
        val fullIndexes = accepted.indices.filter { accepted[it].fullTank && accepted[it].mileageMethod == "full_tank" }
        val acceptedIndex = accepted.withIndex().associate { it.value.id to it.index }
        val position = ordered.withIndex().associate { it.value.id to it.index }

        var distance = 0.0
        val liters = BigDecimalSum(); var litersIntervals = 0
        val cost = BigDecimalSum(); var costDistance = 0.0; var costIntervals = 0
        var skipped = 0
        var usedReplenishment = false
        for (i in 1 until chain.size) {
            val opening = chain[i - 1]
            val closing = chain[i]
            val legDistance = closing.odometerReading - opening.odometerReading
            if (!legDistance.isFinite() || legDistance < 0) return unavailable(DistanceCoverage.INVALID_READINGS, chain)
            distance += legDistance
            // Purchases strictly between the two readings that have no usable odometer.
            val between = (position.getValue(opening.id) + 1 until position.getValue(closing.id))
                .map { ordered[it] }.filter { it.id !in acceptedIds }
            skipped += between.count { acceptedAt[it.dateMillis] != it.odometerReading }
            val closingIndex = acceptedIndex.getValue(closing.id)
            val replenishment = fullIndexes.any { it < closingIndex } && fullIndexes.any { it >= closingIndex }
            usedReplenishment = usedReplenishment || replenishment
            val fuelPurchases = (if (replenishment) listOf(closing) else listOf(opening)) + between
            val costPurchases = listOf(opening) + between
            if (fuelPurchases.all { validLitres(it) }) { fuelPurchases.forEach { liters.add(it.fuelVolume) }; litersIntervals++ }
            if (costPurchases.all { validPurchase(it) }) {
                costPurchases.forEach { cost.add(it.fuelTotalCost) }; costDistance += legDistance; costIntervals++
            }
        }
        val intervals = chain.size - 1
        val consumed = if (litersIntervals > 0) liters.value() else null
        val applicable = if (costIntervals > 0) cost.value() else null
        val coverageNote = if (litersIntervals < intervals) " Based on $litersIntervals of $intervals fill intervals with complete litres." else ""
        return FuelInterval(
            ObservedDistance(distance.takeIf { it.isFinite() }, DistanceCoverage.OBSERVED, chain.size,
                chain.first().dateMillis, chain.last().dateMillis),
            consumed, applicable,
            if (costDistance > 0) applicable?.div(costDistance)?.takeIf { it.isFinite() } else null,
            (if (usedReplenishment) "Full-tank replenishment: fuel used between full fills is the amount needed to refill."
             else "Estimated consumption: fuel bought at each fill is used before the next fill.") + coverageNote,
            skipped, intervals, litersIntervals
        )
    }

    private fun unavailable(coverage: DistanceCoverage, chain: List<FuelLog> = emptyList()) = FuelInterval(
        ObservedDistance(null, coverage, chain.size, chain.firstOrNull()?.dateMillis, chain.lastOrNull()?.dateMillis),
        null, null, null, "Insufficient fuel interval data", 0, 0, 0)

    private fun validLitres(log: FuelLog) = log.fuelVolume.isFinite() && log.fuelVolume > 0
    private fun validPurchase(log: FuelLog) = validLitres(log) && log.fuelPrice.isFinite() && log.fuelPrice > 0 &&
        log.fuelTotalCost.isFinite() && log.fuelTotalCost > 0

    /**
     * The longest chronological run of readings whose odometer never decreases (ties broken towards
     * keeping earlier readings). Readings sharing one instant with different odometers conflict and are dropped.
     */
    private fun consistentReadings(ordered: List<FuelLog>): List<FuelLog> {
        val candidates = ordered.filter { it.odometerReading.isFinite() && it.odometerReading > 0 }
            .groupBy { it.dateMillis }.values
            .mapNotNull { same -> if (same.map { it.odometerReading }.distinct().size == 1) same.first() else null }
            .sortedWith(compareBy<FuelLog> { it.dateMillis }.thenBy { it.id })
        if (candidates.size < 2) return candidates
        val length = IntArray(candidates.size) { 1 }
        val previous = IntArray(candidates.size) { -1 }
        for (i in candidates.indices) for (j in 0 until i) {
            if (candidates[j].odometerReading <= candidates[i].odometerReading && length[j] + 1 > length[i]) {
                length[i] = length[j] + 1; previous[i] = j
            }
        }
        var index = length.indices.maxWithOrNull(compareBy<Int> { length[it] }.thenBy { it }) ?: return candidates
        val result = ArrayList<FuelLog>()
        while (index >= 0) { result += candidates[index]; index = previous[index] }
        return result.reversed()
    }

    private class BigDecimalSum {
        private var total = BigDecimal.ZERO
        fun add(value: Double) { total = total.add(BigDecimal.valueOf(value)) }
        fun value(): Double? = total.toDouble().takeIf { it.isFinite() }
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
