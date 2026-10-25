package com.pratha.vehiwallet

import com.pratha.vehiwallet.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import java.util.*

class FuelAnalyticsTest {
    @Test fun structuredStationKeepsNameAndFullAddressSeparate() {
        val log = row(1,100.0).copy(stationName = "Indian Oil, COCO", stationAddress = "Kothrud, Pune, Maharashtra – 411038",
            stationLatitude = 18.5, stationLongitude = 73.8)
        val address = FuelRecordPresentation.station(log)
        assertEquals("Indian Oil, COCO",address.name)
        assertEquals("Kothrud, Pune, Maharashtra – 411038",address.address)
        assertEquals("Kothrud, Pune, Maharashtra – 411038", StationAddressFormat.format("Kothrud","Pune","Maharashtra","411038"))
        assertEquals("Pune – 411038", StationAddressFormat.format("","Pune","null","411038"))
        assertEquals("411038", StationAddressFormat.pincodeIn("Kothrud, Pune 411038"))
        assertEquals("HP, Baner, Pune – 411045", StationAddressFormat.composite("HP","Baner, Pune – 411045"))
    }

    private val zone = TimeZone.getTimeZone("Asia/Kolkata")
    private val now = Calendar.getInstance(zone).apply { clear(); set(2026,8,14,12,0) }.timeInMillis
    private fun row(i: Int, odo: Double, liters: Double = 10.0) = FuelLog(
        "$i", "u", "", "", "Station", odo, liters, 100.0, liters*100, "Petrol", "", "",
        false, 1, null, "full_tank", 1, true, null, now-(5-i)*86_400_000L)
    private fun sample() = listOf(row(1,24500.0,8.0), row(2,25100.0,10.0), row(3,26000.0,9.0),
        row(4,27500.0,11.0), row(5,29250.0,12.0))

    @Test fun suppliedExampleExcludesLatestFuelAndCost() {
        val m = FuelAnalytics.calculate(sample())
        assertEquals(4750.0,m.distance.kilometers!!,0.0)
        assertEquals(38.0,m.consumedLiters!!,0.0)
        assertEquals(3800.0,m.applicableCost!!,0.0)
        assertEquals(0.8,m.costPerKm!!,0.00001)
    }
    @Test fun emptyAndSingleAreUnavailable() {
        assertNull(FuelAnalytics.calculate(emptyList()).costPerKm)
        assertNull(FuelAnalytics.calculate(listOf(row(1,24500.0))).distance.kilometers)
    }
    @Test fun exactlyTwoRecordsUseDifferenceNotSum() {
        val m = FuelAnalytics.calculate(listOf(row(1,50000.0),row(2,50685.0,20.0)))
        assertEquals(685.0,m.distance.kilometers!!,0.0)
        assertEquals(10.0,m.consumedLiters!!,0.0)
        assertEquals(1000.0,m.applicableCost!!,0.0)
    }
    @Test fun missingFirstOdometerDoesNotBecomeZero() {
        val m = FuelAnalytics.calculate(listOf(row(0,Double.NaN), row(1,50000.0), row(2,50685.0)))
        assertEquals(685.0,m.distance.kilometers!!,0.0)
    }
    @Test fun missingInteriorOdometerStillCountsItsPurchase() {
        val m = FuelAnalytics.calculate(listOf(row(1,50000.0),row(2,Double.NaN),row(3,50685.0)))
        assertEquals(685.0,m.distance.kilometers!!,0.0)
        assertEquals(20.0,m.consumedLiters!!,0.0)
        assertEquals(2000.0/685.0,m.costPerKm!!,1e-9)
        assertEquals(1,m.skippedReadings)
    }
    @Test fun repeatedIdenticalRecordIsNotDoubleCounted() {
        assertEquals(FuelAnalytics.calculate(sample()), FuelAnalytics.calculate(sample()+sample()[2]))
    }
    @Test fun conflictingDuplicateIdIsRejected() {
        assertNull(FuelAnalytics.calculate(sample()+sample()[2].copy(fuelVolume=100.0)).distance.kilometers)
    }
    @Test fun duplicateOdometersCannotDivideByZero() {
        assertEquals(0.0,FuelAnalytics.calculate(listOf(row(1,5.0),row(2,5.0))).distance.kilometers!!,0.0)
        assertNull(FuelAnalytics.calculate(listOf(row(1,5.0),row(2,5.0))).costPerKm)
    }
    @Test fun outOfSequenceReadingIsSkippedInsteadOfBlankingEveryMetric() {
        val m = FuelAnalytics.calculate(listOf(row(1,100.0),row(2,90.0),row(3,150.0)))
        assertEquals(50.0,m.distance.kilometers!!,0.0)
        assertEquals(1,m.skippedReadings)
        assertEquals(20.0,m.consumedLiters!!,0.0)
    }
    @Test fun aTypoThatIsTooHighDoesNotHideLaterFills() {
        val m = FuelAnalytics.calculate(listOf(row(1,45000.0),row(2,452300.0),row(3,45600.0),row(4,46100.0)))
        assertEquals(1100.0,m.distance.kilometers!!,0.0)
        assertEquals(1,m.skippedReadings)
    }
    @Test fun zeroOdometerIsNeverUsedAsAStartingPoint() {
        val m = FuelAnalytics.calculate(listOf(row(1,0.0,0.0),row(2,50000.0),row(3,50400.0)))
        assertEquals(400.0,m.distance.kilometers!!,0.0)
        assertNotNull(m.consumedLiters)
    }
    @Test fun periodIncludesTheDriveSinceTheLastFillBeforeIt() {
        val all = sample()
        val m = FuelAnalytics.forWindow(all) { it.id in setOf("4","5") }
        assertEquals(3250.0,m.distance.kilometers!!,0.0) // 26,000 (fill 3) → 29,250
        assertEquals(20.0,m.consumedLiters!!,0.0)          // fills 3 and 4 used before fills 4 and 5
        assertEquals(2000.0,m.applicableCost!!,0.0)
    }
    @Test fun sameDayDifferentTimesAreSupportedButConflictingInstantIsNot() {
        val a = row(1,100.0).copy(dateMillis=now)
        assertEquals(25.0,FuelAnalytics.calculate(listOf(a,row(2,125.0).copy(dateMillis=now+1000))).distance.kilometers!!,0.0)
        assertNull(FuelAnalytics.calculate(listOf(a,row(2,125.0).copy(dateMillis=now))).distance.kilometers)
    }
    @Test fun splitPaymentAtOneInstantCountsBothPurchasesWithoutFlaggingASkip() {
        val first = row(1,100.0)
        val split = row(2,100.0,5.0).copy(dateMillis=first.dateMillis)
        val m = FuelAnalytics.calculate(listOf(first,split,row(3,200.0)))
        assertEquals(100.0,m.distance.kilometers!!,0.0)
        assertEquals(15.0,m.consumedLiters!!,0.0)
        assertEquals(0,m.skippedReadings)
    }
    @Test fun missingLitersPricesAndNegativeCostAreUnavailable() {
        listOf(row(1,100.0).copy(fuelVolume=Double.NaN), row(1,100.0).copy(fuelPrice=0.0),
            row(1,100.0).copy(fuelTotalCost=-1.0)).forEach {
            assertNull(FuelAnalytics.calculate(listOf(it,row(2,200.0))).costPerKm)
        }
    }
    @Test fun latestMissingPriceDoesNotChargeFutureFuel() {
        assertNotNull(FuelAnalytics.calculate(listOf(row(1,100.0),row(2,200.0).copy(fuelPrice=Double.NaN))).costPerKm)
    }
    @Test fun fullTankBoundariesUseExistingReplenishmentConvention() {
        val rows = sample().mapIndexed { index,r -> r.copy(fullTank=index==0 || index==4) }
        val m = FuelAnalytics.calculate(rows)
        assertEquals(42.0,m.consumedLiters!!,0.0)
        assertEquals(3800.0,m.applicableCost!!,0.0)
        assertTrue(m.consumptionBasis.startsWith("Full-tank"))
    }
    @Test fun sharedSixMonthPeriodExcludesServiceAndOldFuelOdometers() {
        val today = HistoryDate(2026,9,14)
        val old = row(0,0.0).copy(dateMillis=Calendar.getInstance(zone).apply { clear(); set(2026,0,1) }.timeInMillis)
        val m = MobileInsights.forRange(sample()+old, listOf(ServiceLog("s","u","Garage",0.0,99999.0,"",now)),emptyList(),
            InsightTimeRange.MONTHS_6,today,zone)
        assertEquals("Last 6 Months",InsightTimeRange.MONTHS_6.label)
        assertEquals(4750.0,m.distance.kilometers!!,0.0)
        assertEquals(0.8,m.costPerKm!!,0.0)
    }
    @Test fun detailsUseOnlyPreviousFuelInterval() {
        val m = FuelAnalytics.throughRecord(sample(),"5")
        assertEquals(1750.0,m.distance.kilometers!!,0.0)
        assertEquals(1100.0,m.applicableCost!!,0.0)
    }
    @Test fun detailsDoNotHideIncompleteRecordsInsideTheInterval() {
        val rows = listOf(row(1,50000.0),row(2,Double.NaN),row(3,50685.0))
        assertEquals(FuelAnalytics.calculate(rows), FuelAnalytics.throughRecord(rows,"3"))
        assertNull(FuelAnalytics.throughRecord(rows,"2").distance.kilometers)
    }
    @Test fun editsAndDeletionsAreReflectedWithoutCachedAggregates() {
        assertEquals(3000.0,FuelAnalytics.calculate(sample().dropLast(1)).distance.kilometers!!,0.0)
        assertEquals(5000.0,FuelAnalytics.calculate(sample().dropLast(1)+sample().last().copy(odometerReading=29500.0)).distance.kilometers!!,0.0)
    }
    @Test fun extremeFiniteOdometersUseTheirDifference() {
        assertEquals(1000.0,FuelAnalytics.calculate(listOf(row(1,1e12),row(2,1e12+1000))).distance.kilometers!!,0.0)
    }
    @Test fun formattingNeverDisplaysInvalidOrNegativeZero() {
        listOf(Double.NaN,Double.POSITIVE_INFINITY,-1.0).forEach { assertEquals("—",MetricFormat.decimal(it)) }
        assertEquals("₹0.00",MetricFormat.money(-0.0))
        assertEquals("4,750",MetricFormat.distance(4750.0))
        assertEquals("₹0.80",MetricFormat.money(0.8))
    }
    @Test fun pricingOverflowDoesNotPutInfinityInTheForm() {
        val result = FuelLogEngine.synchronizePricing(FuelPricingState("1e308","1e308",""), FuelPriceField.PRICE)
        assertEquals("",result.total)
        assertEquals("0",FuelLogEngine.formatNumber(-0.0))
    }
    @Test fun addressUsesOnlyExistingComponents() {
        val address = FuelRecordPresentation.station("IndianOil Fuel Station", "IndianOil Fuel Station, Vijayanagar, Bengaluru, 560040")
        assertEquals("IndianOil Fuel Station",address.name)
        assertEquals("Vijayanagar, Bengaluru – 560040",address.address)
        val coordinates = FuelRecordPresentation.station("Lat 18.52043, Lon 73.85674", "Lat 18.52043, Lon 73.85674")
        assertEquals("Unmapped location",coordinates.name)
        assertEquals("Lat 18.52043, Lon 73.85674",coordinates.address)
        assertEquals("",FuelRecordPresentation.station("Station","null, undefined, N/A, Station").address)
        assertEquals("Station not recorded",FuelRecordPresentation.station("null","undefined").name)
    }
}
