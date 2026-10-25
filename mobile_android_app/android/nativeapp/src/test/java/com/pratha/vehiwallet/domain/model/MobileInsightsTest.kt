package com.pratha.vehiwallet.domain.model

import org.junit.Assert.*
import org.junit.Test

class MobileInsightsTest {
    private val march = HistoryDateRange(HistoryDate(2024, 3, 1), HistoryDate(2024, 3, 31))

    @Test fun rollingRangesHaveInclusiveCalendarBoundaries() {
        val today = HistoryDate(2024, 3, 31)
        val expected = mapOf(
            InsightTimeRange.DAYS_7 to HistoryDate(2024, 3, 25),
            InsightTimeRange.DAYS_30 to HistoryDate(2024, 3, 2),
            InsightTimeRange.MONTHS_3 to HistoryDate(2024, 1, 1),
            InsightTimeRange.MONTHS_6 to HistoryDate(2023, 10, 1),
            InsightTimeRange.YEAR_1 to HistoryDate(2023, 4, 1),
            InsightTimeRange.ALL to null
        )
        expected.forEach { (range, start) ->
            assertEquals(HistoryDateRange(start, today), range.dates(today))
        }
        assertEquals(listOf("7D", "30D", "3M", "Last 6 Months", "1Y", "All"), InsightTimeRange.values().map { it.label })
        assertEquals(HistoryDate(2023, 3, 1), InsightTimeRange.YEAR_1.dates(HistoryDate(2024, 2, 29)).start)
        assertEquals(HistoryDate(2024, 3, 1), InsightTimeRange.MONTHS_3.dates(HistoryDate(2024, 5, 31)).start)
    }

    @Test fun everyRangeFiltersAllThreeExpenseTypesAtBothBoundaries() {
        val today = HistoryDate(2024, 9, 14)
        InsightTimeRange.values().forEach { range ->
            val start = range.dates(today).start ?: HistoryDate(2000, 1, 1)
            val included = listOf(start, today)
            val excluded = listOfNotNull(if (range == InsightTimeRange.ALL) null else start.plusDays(-1), today.plusDays(1))
            val dates = included + excluded
            val result = MobileInsights.forRange(
                dates.mapIndexed { i, d -> fuel(id = "$i", date = "${d}T00:00:00", odo = 1000.0, cost = 10.0) },
                dates.map { d -> service(date = "${d}T23:59:59", odo = 1000.0, cost = 20.0) },
                dates.map { d -> other(date = "${d}T12:00:00", cost = 30.0) },
                range, today, utc
            )
            assertEquals(range.label, 20.0, result.spend.fuel!!, 0.0)
            assertEquals(40.0, result.spend.service!!, 0.0)
            assertEquals(60.0, result.spend.other!!, 0.0)
            assertEquals(120.0, result.spend.total!!, 0.0)
            assertEquals(2, result.fuelLogCount)
            assertEquals(2, result.serviceLogCount)
            assertEquals(2, result.otherChargeCount)
        }
    }

    @Test fun distanceUsesFuelEndpointsAndIgnoresServiceOdometers() {
        val logs = listOf(
            fuel("last", "2024-03-30T18:00:00", 1400.0, 200.0),
            fuel("outside", "2024-02-29T23:59:59", 0.0, 9999.0),
            fuel("middle", "2024-03-15T12:00:00", 1300.0, 100.0)
        )
        val services = listOf(service(date = "2024-03-02T10:00:00", odo = 1000.0, cost = 80.0))
        val result = MobileInsights.period(logs, services, listOf(other(cost = 20.0)), march, utc)
        assertEquals(100.0, result.distance.kilometers!!, 0.0)
        assertEquals(400.0, result.spend.total!!, 0.0)
        assertEquals(1.0, result.costPerKm!!, 0.0)
        assertEquals(2, result.distance.readingCount)
        assertEquals(DistanceCoverage.OBSERVED, result.distance.coverage)
        assertTrue(result.distance.label.contains("partial"))
        assertEquals(logs.last().dateMillis, result.distance.firstReadingMillis)
        assertEquals(logs.first().dateMillis, result.distance.lastReadingMillis)
        assertEquals(result, MobileInsights.period(logs.reversed(), services, listOf(other(cost = 20.0)), march, utc))
    }

    @Test fun emptySingleAndOutsideOnlyReadingsDoNotInventDistance() {
        val empty = MobileInsights.period(emptyList(), emptyList(), emptyList(), march, utc)
        assertEquals(0.0, empty.spend.total!!, 0.0)
        assertEquals(DistanceCoverage.INSUFFICIENT, empty.distance.coverage)
        assertNull(empty.distance.kilometers)
        assertNull(empty.distance.firstReadingMillis)
        assertNull(empty.costPerKm)
        val single = MobileInsights.period(listOf(fuel()), emptyList(), emptyList(), march, utc)
        assertEquals(1, single.distance.readingCount)
        assertNull(single.distance.kilometers)
        assertNull(single.costPerKm)
        assertEquals(DistanceCoverage.INSUFFICIENT, single.distance.coverage)
        // The fill before the period opens the first interval that ends inside it.
        val anchored = MobileInsights.period(
            listOf(fuel(), fuel("outside", "2024-02-29T12:00:00", 900.0)),
            emptyList(), emptyList(), march, utc
        )
        assertEquals(100.0, anchored.distance.kilometers!!, 0.0)
        assertEquals(2, anchored.distance.readingCount)
        assertEquals(instant("2024-02-29T12:00:00"), anchored.distance.firstReadingMillis)
    }

    @Test fun flatOdometerMeansObservedZeroButNoCostPerKm() {
        val result = MobileInsights.period(listOf(fuel(), fuel("later", "2024-03-11T12:00:00", 1000.0)), emptyList(), emptyList(), march, utc)
        assertEquals(0.0, result.distance.kilometers!!, 0.0)
        assertEquals(DistanceCoverage.OBSERVED, result.distance.coverage)
        assertNull(result.costPerKm)
    }

    @Test fun decreaseInMiddleIsSkippedNotFatal() {
        val result = MobileInsights.period(listOf(
            fuel("a", "2024-03-01T12:00:00", 1000.0),
            fuel("b", "2024-03-02T12:00:00", 1500.0),
            fuel("c", "2024-03-03T12:00:00", 1200.0),
            fuel("d", "2024-03-04T12:00:00", 1600.0)
        ).reversed(), emptyList(), emptyList(), march, utc)
        assertEquals(DistanceCoverage.OBSERVED, result.distance.coverage)
        assertEquals(600.0, result.distance.kilometers!!, 0.0)
        assertEquals(1, result.skippedReadings)
        assertNotNull(result.costPerKm)
        assertEquals(400.0, result.spend.total!!, 0.0)
    }

    @Test fun sameInstantConflictsAreInvalidAndDuplicateInstantAloneIsInsufficient() {
        listOf(1000.0, 1100.0).forEach { odo ->
            val result = MobileInsights.period(listOf(fuel(), fuel("same-time", "2024-03-10T12:00:00", odo)),
                emptyList(), emptyList(), march, utc)
            assertEquals(DistanceCoverage.INSUFFICIENT, result.distance.coverage)
            assertNull(result.distance.kilometers)
        }
        val duplicate = fuel()
        val result = MobileInsights.period(listOf(duplicate, duplicate.copy(id = "duplicate")),
            listOf(service()), emptyList(), march, utc)
        assertNull(result.distance.kilometers)
    }

    @Test fun invalidOdometersCannotBecomeDistance() {
        listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, -1.0).forEach { odo ->
            val result = MobileInsights.period(listOf(fuel(odo = odo)), listOf(service()), emptyList(), march, utc)
            assertEquals(DistanceCoverage.INSUFFICIENT, result.distance.coverage)
            assertNull(result.distance.kilometers)
            assertNull(result.costPerKm)
        }
    }

    @Test fun invalidAmountsAreCountedAndSuppressIncompleteCostPerKm() {
        val result = MobileInsights.period(
            listOf(fuel(cost = Double.NaN)), listOf(service(cost = Double.POSITIVE_INFINITY)),
            listOf(other(cost = -10.0), other(cost = 25.0)), march, utc
        )
        assertEquals(3, result.spend.ignoredAmountCount)
        assertEquals(0.0, result.spend.fuel!!, 0.0)
        assertEquals(0.0, result.spend.service!!, 0.0)
        assertEquals(25.0, result.spend.total!!, 0.0)
        assertNull(result.distance.kilometers)
        assertNull(result.costPerKm)
    }

    @Test fun overflowDoesNotLeakInfinityOrMisleadingZero() {
        val result = MobileInsights.period(listOf(fuel(cost = Double.MAX_VALUE)),
            listOf(service(cost = Double.MAX_VALUE)), emptyList(), march, utc)
        assertEquals(Double.MAX_VALUE, result.spend.fuel!!, 0.0)
        assertNull(result.spend.total)
        assertNull(result.costPerKm)
        val ratio = MobileInsights.period(listOf(fuel(odo = 0.0, cost = Double.MAX_VALUE)),
            listOf(service(odo = Double.MIN_VALUE, cost = 0.0)), emptyList(), march, utc)
        assertNull(ratio.costPerKm)
        val category = MobileInsights.period(listOf(fuel(cost = Double.MAX_VALUE), fuel(id = "second", cost = Double.MAX_VALUE)),
            emptyList(), emptyList(), march, utc)
        assertNull(category.spend.fuel)
        assertNull(category.spend.total)
    }

    @Test fun decimalCostsAndZeroCostsRemainUsable() {
        val result = MobileInsights.period(listOf(fuel(cost = 0.1)), listOf(service(cost = 0.2)),
            emptyList(), march, utc)
        assertEquals(0.3, result.spend.total!!, 0.0)
        val free = MobileInsights.period(listOf(fuel(cost = 0.0)), listOf(service(cost = 0.0)),
            emptyList(), march, utc)
        assertNull(free.costPerKm)
    }

    @Test fun monthlyUsesMonthToDateAndFullPriorMonthWithIndependentReadings() {
        val result = MobileInsights.monthly(
            listOf(fuel("prior", "2024-02-29T23:59:59", 900.0, 20.0),
                fuel("current", "2024-03-01T00:00:00", 1000.0, 30.0),
                fuel("future", "2024-03-16T00:00:00", 1300.0, 9000.0)),
            listOf(service(date = "2024-03-15T23:59:59", odo = 1200.0, cost = 40.0)),
            listOf(other("2024-02-01T00:00:00", 10.0), other("2024-03-15T12:00:00", 50.0)),
            HistoryDate(2024, 3, 15), utc
        )
        assertEquals(HistoryDateRange(HistoryDate(2024, 2, 1), HistoryDate(2024, 2, 29)), result.prior.dates)
        assertEquals(30.0, result.prior.spend.total!!, 0.0)
        assertNull(result.prior.distance.kilometers)
        assertEquals(120.0, result.current.spend.total!!, 0.0)
        // The drive from the 29 Feb fill to the 1 Mar fill ends in March.
        assertEquals(100.0, result.current.distance.kilometers!!, 0.0)
        assertEquals(0.2, result.current.costPerKm!!, 1e-9)
        assertEquals(HistoryDate(2024, 3, 15), result.current.dates.end)
        val january = MobileInsights.monthly(emptyList(), emptyList(), emptyList(), HistoryDate(2024, 1, 1), utc)
        assertEquals(HistoryDate(2023, 12, 1), january.prior.dates.start)
        assertEquals(HistoryDate(2023, 12, 31), january.prior.dates.end)
    }

    @Test fun recapKeepsDailyCoverageSparseWithoutAssigningOvernightDistance() {
        val logs = listOf(fuel("b", "2024-03-12T10:00:00", 1200.0),
            fuel("a", "2024-03-10T10:00:00", 1000.0))
        val services = listOf(service(date = "2024-03-10T18:00:00", odo = 1050.0))
        val recap = MobileInsights.recap(logs, services, listOf(other(cost = 25.0)), march, utc)
        assertEquals(MobileInsights.period(logs, services, listOf(other(cost = 25.0)), march, utc), recap.period)
        assertEquals(200.0, recap.period.distance.kilometers!!, 0.0)
        assertEquals(listOf(HistoryDate(2024, 3, 10), HistoryDate(2024, 3, 12)), recap.dailyDistance.map { it.date })
        assertNull(recap.dailyDistance.first().distance.kilometers)
        assertNull(recap.dailyDistance.last().distance.kilometers)
        assertEquals(DistanceCoverage.INSUFFICIENT, recap.dailyDistance.last().distance.coverage)
        assertTrue(MobileInsights.dailyDistance(emptyList(), emptyList(), march, utc).isEmpty())
    }

    @Test fun dailyDistanceAndSpendRespectLocalDaysAcrossDst() {
        val zone = java.util.TimeZone.getTimeZone("America/New_York")
        val date = HistoryDate(2024, 3, 10)
        val dates = HistoryDateRange(date, date)
        val logs = listOf(
            fuel("outside", "2024-03-10T04:59:59", 900.0),
            fuel("start", "2024-03-10T05:00:00", 1000.0),
            fuel("end", "2024-03-11T03:59:59", 1100.0),
            fuel("next", "2024-03-11T04:00:00", 1200.0)
        )
        val result = MobileInsights.recap(logs, emptyList(), emptyList(), dates, zone)
        assertEquals(200.0, result.period.spend.total!!, 0.0)
        assertEquals(100.0, result.dailyDistance.single().distance.kilometers!!, 0.0)
        assertEquals(date, result.dailyDistance.single().date)
    }
}
