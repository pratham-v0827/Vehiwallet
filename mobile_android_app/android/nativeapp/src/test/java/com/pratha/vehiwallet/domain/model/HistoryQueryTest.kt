package com.pratha.vehiwallet.domain.model

import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone
import org.junit.Assert.*
import org.junit.Test

class HistoryQueryTest {
    @Test fun reversedRangeAndImpossibleDatesAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            HistoryDateRange(HistoryDate(2024, 3, 11), HistoryDate(2024, 3, 10))
        }
        listOf(Triple(2023, 2, 29), Triple(2024, 2, 30), Triple(2024, 13, 1), Triple(0, 1, 1)).forEach { (y, m, d) ->
            assertThrows(IllegalArgumentException::class.java) { HistoryDate(y, m, d) }
        }
        assertEquals(HistoryDate(2024, 2, 29), HistoryDate(2024, 3, 1).plusDays(-1))
    }

    @Test fun sameDaySelectionIncludesMidnightNoonAndLastMillisecondInBothHistories() {
        val day = HistoryDate(2024, 3, 10)
        val query = HistoryQuery(dates = HistoryDateRange(day, day), sort = HistorySort.OLDEST_FIRST)
        val times = listOf("2024-03-09T23:59:59.999", "2024-03-10T00:00:00", "2024-03-10T12:00:00",
            "2024-03-10T23:59:59.999", "2024-03-11T00:00:00")
        assertEquals(listOf("1", "2", "3"), query.filterFuel(times.mapIndexed { i, t -> fuel(id = "$i", date = t) }, utc).map { it.id })
        assertEquals(listOf("1", "2", "3"), query.filterService(times.mapIndexed { i, t -> service(id = "$i", date = t) }, utc).map { it.id })
    }

    @Test fun inclusiveDaysWorkAcrossShortLongAndFractionalOffsetLocalDays() {
        listOf("America/New_York" to "2024-03-10", "America/New_York" to "2024-11-03",
            "Asia/Kolkata" to "2024-03-10", "Australia/Lord_Howe" to "2024-10-06").forEach { (zoneName, iso) ->
            val local = LocalDate.parse(iso)
            val zone = ZoneId.of(zoneName)
            val start = local.atStartOfDay(zone).toInstant().toEpochMilli()
            val endExclusive = local.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val date = HistoryDate(local.year, local.monthValue, local.dayOfMonth)
            val query = HistoryQuery(dates = HistoryDateRange(date, date), sort = HistorySort.OLDEST_FIRST)
            val times = listOf(start - 1, start, start + 12 * 60 * 60 * 1000, endExclusive - 1, endExclusive)
            val tz = TimeZone.getTimeZone(zone)
            assertEquals(zoneName, listOf("1", "2", "3"), query.filterFuel(times.mapIndexed { i, t -> fuel(id = "$i").copy(dateMillis = t) }, tz).map { it.id })
            assertEquals(zoneName, listOf("1", "2", "3"), query.filterService(times.mapIndexed { i, t -> service(id = "$i").copy(dateMillis = t) }, tz).map { it.id })
        }
    }

    @Test fun bothOccurrencesOfRepeatedDstHourAreIncluded() {
        val zone = TimeZone.getTimeZone("America/New_York")
        val date = HistoryDate(2024, 11, 3)
        val query = HistoryQuery(dates = HistoryDateRange(date, date))
        val logs = listOf(fuel("first", "2024-11-03T05:30:00"), fuel("second", "2024-11-03T06:30:00"))
        assertEquals(listOf("second", "first"), query.filterFuel(logs, zone).map { it.id })
    }

    @Test fun sharedSearchMatchesStationNotesLocalDateAndPlainDecimalOdometer() {
        val f = fuel(station = "North Pump", notes = "Oil CHECK", odo = 12345.5)
        val s = service(station = "North Pump", notes = "Oil CHECK", odo = 12345.5)
        listOf(" north ", "CHECK", "2024-03-10", "10/03/2024", "10 Mar 2024", "12345.5", "PUMP oil 12345").forEach { term ->
            assertEquals(term, listOf(f), HistoryQuery(search = term).filterFuel(listOf(f), utc))
            assertEquals(term, listOf(s), HistoryQuery(search = term).filterService(listOf(s), utc))
        }
        assertTrue(HistoryQuery(search = "north absent").filterFuel(listOf(f), utc).isEmpty())
        assertTrue(HistoryQuery(search = "north absent").filterService(listOf(s), utc).isEmpty())
        assertEquals(listOf(f), HistoryQuery(search = "  \t\n").filterFuel(listOf(f), utc))
    }

    @Test fun searchDateUsesRequestedTimezoneAndCombinesWithRange() {
        val zone = TimeZone.getTimeZone("Asia/Kolkata")
        val log = fuel(date = "2024-03-09T20:00:00")
        val date = HistoryDate(2024, 3, 10)
        assertEquals(listOf(log), HistoryQuery(search = "2024-03-10", dates = HistoryDateRange(date, date)).filterFuel(listOf(log), zone))
        assertTrue(HistoryQuery(search = "2024-03-09").filterFuel(listOf(log), zone).isEmpty())
        assertTrue(HistoryQuery(search = "Station", dates = HistoryDateRange(start = date.plusDays(1))).filterFuel(listOf(log), zone).isEmpty())
    }

    @Test fun openEndedDatesAndEmptyInputsAreSupported() {
        val logs = listOf(fuel("a", "2024-03-09T12:00:00"), fuel("b", "2024-03-10T12:00:00"))
        assertEquals(listOf("b"), HistoryQuery(dates = HistoryDateRange(start = HistoryDate(2024, 3, 10))).filterFuel(logs, utc).map { it.id })
        assertEquals(listOf("a"), HistoryQuery(dates = HistoryDateRange(end = HistoryDate(2024, 3, 9))).filterFuel(logs, utc).map { it.id })
        assertEquals(listOf("b", "a"), HistoryQuery().filterFuel(logs, utc).map { it.id })
        assertTrue(HistoryQuery().filterFuel(emptyList(), utc).isEmpty())
        assertTrue(HistoryQuery().filterService(emptyList(), utc).isEmpty())
    }

    @Test fun everySortIsSharedAndDoesNotMutateInputs() {
        val logs = listOf(fuel("a", "2024-03-10T12:00:00", 300.0, 20.0, "Zulu"),
            fuel("b", "2024-03-11T12:00:00", 100.0, 30.0, "alpha"),
            fuel("c", "2024-03-09T12:00:00", 200.0, 10.0, "Beta"))
        val services = logs.map { ServiceLog(it.id, it.uid, it.stationName, it.odometerReading, it.fuelTotalCost, it.notes, it.dateMillis) }
        val expected = mapOf(
            HistorySort.NEWEST_FIRST to listOf("b", "a", "c"),
            HistorySort.OLDEST_FIRST to listOf("c", "a", "b"),
            HistorySort.ODOMETER_ASCENDING to listOf("b", "c", "a"),
            HistorySort.ODOMETER_DESCENDING to listOf("a", "c", "b"),
            HistorySort.COST_ASCENDING to listOf("c", "a", "b"),
            HistorySort.COST_DESCENDING to listOf("b", "a", "c"),
            HistorySort.STATION_ASCENDING to listOf("b", "c", "a")
        )
        expected.forEach { (sort, ids) ->
            assertEquals(ids, HistoryQuery(sort = sort).filterFuel(logs, utc).map { it.id })
            assertEquals(ids, HistoryQuery(sort = sort).filterService(services, utc).map { it.id })
        }
        assertEquals(listOf("a", "b", "c"), logs.map { it.id })
        assertEquals(listOf("a", "b", "c"), services.map { it.id })
    }

    @Test fun tiesAreDeterministicAndNonFiniteNumbersSortLastInBothDirections() {
        val logs = listOf(fuel("nan", odo = Double.NaN, cost = Double.NaN),
            fuel("b"), fuel("infinity", odo = Double.POSITIVE_INFINITY, cost = Double.NEGATIVE_INFINITY), fuel("a"))
        listOf(HistorySort.ODOMETER_ASCENDING, HistorySort.ODOMETER_DESCENDING,
            HistorySort.COST_ASCENDING, HistorySort.COST_DESCENDING).forEach { sort ->
            val query = HistoryQuery(sort = sort)
            assertEquals(listOf("a", "b", "infinity", "nan"), query.filterFuel(logs, utc).map { it.id })
            assertEquals(query.filterFuel(logs, utc), query.filterFuel(logs.reversed(), utc))
        }
        assertEquals(listOf("a", "b"), HistoryQuery().filterFuel(listOf(fuel("b"), fuel("a")), utc).map { it.id })
    }
}
