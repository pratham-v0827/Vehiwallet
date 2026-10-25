package com.pratha.vehiwallet.domain.model

import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/** A calendar date, with a one-based month. No Android or API-26 date dependencies. */
data class HistoryDate(val year: Int, val month: Int, val day: Int) : Comparable<HistoryDate> {
    init {
        require(year in 1..9999 && month in 1..12 && day in 1..31) { "Invalid calendar date" }
        calendar().timeInMillis // Strictly reject impossible dates such as February 30.
    }

    override fun compareTo(other: HistoryDate): Int =
        compareValuesBy(this, other, { it.year }, { it.month }, { it.day })

    override fun toString(): String = String.format(Locale.ROOT, "%04d-%02d-%02d", year, month, day)

    fun plusDays(days: Int): HistoryDate = shifted(Calendar.DAY_OF_MONTH, days)
    fun plusMonths(months: Int): HistoryDate = shifted(Calendar.MONTH, months)

    private fun shifted(field: Int, amount: Int): HistoryDate = calendar().let {
        it.add(field, amount)
        fromCalendar(it)
    }

    private fun calendar() = GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.ROOT).apply {
        gregorianChange = Date(Long.MIN_VALUE)
        isLenient = false
        clear()
        set(year, month - 1, day)
    }

    companion object {
        fun fromMillis(millis: Long, timeZone: TimeZone): HistoryDate =
            GregorianCalendar(timeZone, Locale.ROOT).apply {
                gregorianChange = Date(Long.MIN_VALUE)
                timeInMillis = millis
            }.let(::fromCalendar)

        private fun fromCalendar(calendar: Calendar): HistoryDate = HistoryDate(
            calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH)
        )
    }
}

/** Both endpoints are inclusive local dates; null means unbounded. Reversed ranges are rejected. */
data class HistoryDateRange(val start: HistoryDate? = null, val end: HistoryDate? = null) {
    init {
        require(start == null || end == null || start <= end) { "Start date must not follow end date" }
    }

    operator fun contains(date: HistoryDate): Boolean =
        (start == null || date >= start) && (end == null || date <= end)

    fun contains(millis: Long, timeZone: TimeZone): Boolean = HistoryDate.fromMillis(millis, timeZone) in this
}

enum class HistorySort {
    NEWEST_FIRST, OLDEST_FIRST, ODOMETER_ASCENDING, ODOMETER_DESCENDING,
    COST_ASCENDING, COST_DESCENDING, STATION_ASCENDING
}

/**
 * One query for both histories. Whitespace-separated search terms must all match somewhere in
 * station, notes, local date (ISO, dd/MM/yyyy, or English dd MMM yyyy), or plain decimal odometer.
 * Pass the user's time zone explicitly. Calendar-date comparisons include entire days, even at DST.
 */
data class HistoryQuery(
    val search: String = "",
    val dates: HistoryDateRange = HistoryDateRange(),
    val sort: HistorySort = HistorySort.NEWEST_FIRST
) {
    fun filterFuel(logs: List<FuelLog>, timeZone: TimeZone): List<FuelLog> = filter(logs, timeZone) {
        Row(it.id, it.stationName, it.notes, it.dateMillis, it.odometerReading, it.fuelTotalCost,
            listOf(it.stationAddress, it.location, it.fuelType).joinToString(" "))
    }

    fun filterService(logs: List<ServiceLog>, timeZone: TimeZone): List<ServiceLog> = filter(logs, timeZone) {
        Row(it.id, it.stationName, it.notes, it.dateMillis, it.odometer, it.amount)
    }

    private fun <T> filter(logs: List<T>, timeZone: TimeZone, row: (T) -> Row): List<T> {
        val terms = search.trim().lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.isNotEmpty() }
        val formats = listOf("dd/MM/yyyy", "dd MMM yyyy").map { pattern ->
            SimpleDateFormat(pattern, Locale.ENGLISH).apply { this.timeZone = timeZone }
        }
        return logs.map { it to row(it) }.filter { (_, entry) ->
            dates.contains(entry.date, timeZone) && (terms.isEmpty() || run {
                val odo = if (entry.odometer.isFinite()) BigDecimal.valueOf(entry.odometer)
                    .stripTrailingZeros().toPlainString() else ""
                val text = listOf(entry.station, entry.extra, entry.notes, odo,
                    HistoryDate.fromMillis(entry.date, timeZone).toString(),
                    *formats.map { it.format(Date(entry.date)) }.toTypedArray())
                    .joinToString(" ").lowercase(Locale.ROOT)
                terms.all { it in text }
            })
        }.sortedWith { a, b ->
            compareRows(a.second, b.second)
        }.map { it.first }
    }

    private fun compareRows(a: Row, b: Row): Int {
        val primary = when (sort) {
            HistorySort.NEWEST_FIRST -> b.date.compareTo(a.date)
            HistorySort.OLDEST_FIRST -> a.date.compareTo(b.date)
            HistorySort.ODOMETER_ASCENDING -> compareNumber(a.odometer, b.odometer, false)
            HistorySort.ODOMETER_DESCENDING -> compareNumber(a.odometer, b.odometer, true)
            HistorySort.COST_ASCENDING -> compareNumber(a.cost, b.cost, false)
            HistorySort.COST_DESCENDING -> compareNumber(a.cost, b.cost, true)
            HistorySort.STATION_ASCENDING -> a.station.lowercase(Locale.ROOT).compareTo(b.station.lowercase(Locale.ROOT))
        }
        // Stable across repository input ordering, including equal date/odometer/amount values.
        return primary.takeIf { it != 0 } ?: b.date.compareTo(a.date).takeIf { it != 0 }
            ?: a.id.compareTo(b.id)
    }

    private fun compareNumber(a: Double, b: Double, descending: Boolean): Int = when {
        !a.isFinite() && !b.isFinite() -> 0
        !a.isFinite() -> 1
        !b.isFinite() -> -1
        descending -> b.compareTo(a)
        else -> a.compareTo(b)
    }

    private data class Row(
        val id: String, val station: String, val notes: String, val date: Long,
        val odometer: Double, val cost: Double, val extra: String = ""
    )
}
