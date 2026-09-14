package com.pratha.vehiwallet.domain.model

import java.math.BigDecimal
import java.util.TimeZone

enum class InsightTimeRange(val label: String) {
    DAYS_7("7D"), DAYS_30("30D"), MONTHS_3("3M"), MONTHS_6("6M"), YEAR_1("1Y"), ALL("All");

    /** Rolling windows ending on today, inclusive; month/year windows use calendar arithmetic. */
    fun dates(today: HistoryDate): HistoryDateRange = HistoryDateRange(
        start = when (this) {
            DAYS_7 -> today.plusDays(-6)
            DAYS_30 -> today.plusDays(-29)
            MONTHS_3 -> today.plusMonths(-3).plusDays(1)
            MONTHS_6 -> today.plusMonths(-6).plusDays(1)
            YEAR_1 -> today.plusMonths(-12).plusDays(1)
            ALL -> null
        },
        end = today
    )
}

enum class DistanceCoverage { OBSERVED, INSUFFICIENT, INVALID_READINGS }

data class ObservedDistance(
    val kilometers: Double?,
    val coverage: DistanceCoverage,
    val readingCount: Int,
    val firstReadingMillis: Long?,
    val lastReadingMillis: Long?
) {
    val label: String get() = when (coverage) {
        DistanceCoverage.OBSERVED -> "Observed distance between logged readings; period coverage may be partial"
        DistanceCoverage.INSUFFICIENT -> "Insufficient odometer coverage"
        DistanceCoverage.INVALID_READINGS -> "Invalid or inconsistent odometer readings"
    }
}

/** Invalid/negative amounts are omitted and counted. Null sums signal numeric overflow, never zero. */
data class InsightSpend(
    val fuel: Double?, val service: Double?, val other: Double?, val total: Double?,
    val ignoredAmountCount: Int
)

data class PeriodInsights(
    val dates: HistoryDateRange,
    val spend: InsightSpend,
    val distance: ObservedDistance,
    val costPerKm: Double?,
    val fuelLogCount: Int,
    val serviceLogCount: Int,
    val otherChargeCount: Int
)

/** Current month-to-date and the complete previous calendar month, each with independent coverage. */
data class MonthlyInsights(val current: PeriodInsights, val prior: PeriodInsights)

data class DailyDistance(val date: HistoryDate, val distance: ObservedDistance)

data class InsightRecap(val period: PeriodInsights, val dailyDistance: List<DailyDistance>)

/** Pure in-memory analytics. Dates/time zone are supplied by the caller; no clock or I/O is used. */
object MobileInsights {
    fun forRange(
        fuelLogs: List<FuelLog>, serviceLogs: List<ServiceLog>, otherCharges: List<OtherCharge>,
        range: InsightTimeRange, today: HistoryDate, timeZone: TimeZone
    ): PeriodInsights = period(fuelLogs, serviceLogs, otherCharges, range.dates(today), timeZone)

    fun period(
        fuelLogs: List<FuelLog>, serviceLogs: List<ServiceLog>, otherCharges: List<OtherCharge>,
        dates: HistoryDateRange, timeZone: TimeZone
    ): PeriodInsights {
        val fuel = fuelLogs.filter { dates.contains(it.dateMillis, timeZone) }
        val service = serviceLogs.filter { dates.contains(it.dateMillis, timeZone) }
        val other = otherCharges.filter { dates.contains(it.dateMillis, timeZone) }
        val fuelAmounts = fuel.map { it.fuelTotalCost }
        val serviceAmounts = service.map { it.amount }
        val otherAmounts = other.map { it.amount }
        val allAmounts = fuelAmounts + serviceAmounts + otherAmounts
        val spend = InsightSpend(
            sumAmounts(fuelAmounts), sumAmounts(serviceAmounts), sumAmounts(otherAmounts),
            sumAmounts(allAmounts), allAmounts.count { !validAmount(it) }
        )
        val distance = observedDistance(readings(fuel, service))
        val costPerKm = distance.kilometers?.takeIf { it > 0.0 }?.let { km ->
            // An incomplete cost numerator cannot support a trustworthy cost/km.
            spend.total?.takeIf { spend.ignoredAmountCount == 0 }?.div(km)?.takeIf { it.isFinite() }
        }
        return PeriodInsights(dates, spend, distance, costPerKm, fuel.size, service.size, other.size)
    }

    fun monthly(
        fuelLogs: List<FuelLog>, serviceLogs: List<ServiceLog>, otherCharges: List<OtherCharge>,
        today: HistoryDate, timeZone: TimeZone
    ): MonthlyInsights {
        val monthStart = HistoryDate(today.year, today.month, 1)
        return MonthlyInsights(
            period(fuelLogs, serviceLogs, otherCharges, HistoryDateRange(monthStart, today), timeZone),
            period(fuelLogs, serviceLogs, otherCharges,
                HistoryDateRange(monthStart.plusMonths(-1), monthStart.plusDays(-1)), timeZone)
        )
    }

    /**
     * Sparse, chronological rows for days with odometer logs. Each distance uses only that day's
     * readings: overnight gaps are never assigned to a day or interpolated. Missing days are unknown,
     * not zero, and daily distances need not sum to the period's observed distance.
     */
    fun dailyDistance(
        fuelLogs: List<FuelLog>, serviceLogs: List<ServiceLog>,
        dates: HistoryDateRange, timeZone: TimeZone
    ): List<DailyDistance> = readings(fuelLogs, serviceLogs)
        .filter { dates.contains(it.millis, timeZone) }
        .groupBy { HistoryDate.fromMillis(it.millis, timeZone) }
        .toSortedMap()
        .map { (date, observations) -> DailyDistance(date, observedDistance(observations)) }

    fun recap(
        fuelLogs: List<FuelLog>, serviceLogs: List<ServiceLog>, otherCharges: List<OtherCharge>,
        dates: HistoryDateRange, timeZone: TimeZone
    ): InsightRecap = InsightRecap(
        period(fuelLogs, serviceLogs, otherCharges, dates, timeZone),
        dailyDistance(fuelLogs, serviceLogs, dates, timeZone)
    )

    private fun readings(fuel: List<FuelLog>, service: List<ServiceLog>): List<Reading> =
        fuel.map { Reading(it.dateMillis, it.odometerReading) } +
            service.map { Reading(it.dateMillis, it.odometer) }

    private fun observedDistance(readings: List<Reading>): ObservedDistance {
        val ordered = readings.sortedBy { it.millis }
        fun result(km: Double?, coverage: DistanceCoverage) = ObservedDistance(
            km, coverage, ordered.size, ordered.firstOrNull()?.millis, ordered.lastOrNull()?.millis
        )
        if (ordered.any { !it.odometer.isFinite() || it.odometer < 0.0 }) {
            return result(null, DistanceCoverage.INVALID_READINGS)
        }
        // Reject resets/decreases anywhere in the chronology, even when final minus first is positive.
        // Conflicting readings at the same instant have no knowable order.
        if (ordered.zipWithNext().any { (a, b) ->
                b.odometer < a.odometer || (a.millis == b.millis && a.odometer != b.odometer)
            }) return result(null, DistanceCoverage.INVALID_READINGS)
        if (ordered.size < 2 || ordered.first().millis == ordered.last().millis) {
            return result(null, DistanceCoverage.INSUFFICIENT)
        }
        return result(ordered.last().odometer - ordered.first().odometer, DistanceCoverage.OBSERVED)
    }

    private fun validAmount(amount: Double): Boolean = amount.isFinite() && amount >= 0.0

    private fun sumAmounts(amounts: List<Double>): Double? = amounts.asSequence()
        .filter(::validAmount)
        .fold(BigDecimal.ZERO) { total, amount -> total.add(BigDecimal.valueOf(amount)) }
        .toDouble().takeIf { it.isFinite() }

    private data class Reading(val millis: Long, val odometer: Double)
}
