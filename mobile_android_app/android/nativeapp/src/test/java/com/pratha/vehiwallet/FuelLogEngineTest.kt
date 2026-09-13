package com.pratha.vehiwallet

import com.pratha.vehiwallet.domain.model.FuelLog
import com.pratha.vehiwallet.domain.model.FuelLogEngine
import com.pratha.vehiwallet.domain.model.FuelPriceField
import com.pratha.vehiwallet.domain.model.FuelPricingState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FuelLogEngineTest {
    @Test fun linkedPricingUsesTheEditedFieldAsOwner() {
        assertEquals("110", FuelLogEngine.synchronizePricing(FuelPricingState("10", "100", "1100"), FuelPriceField.TOTAL).price)
        assertEquals("1000", FuelLogEngine.synchronizePricing(FuelPricingState("10", "100", ""), FuelPriceField.PRICE).total)
        assertEquals("10", FuelLogEngine.synchronizePricing(FuelPricingState("", "100", "1000"), FuelPriceField.TOTAL).volume)
    }

    @Test fun pricingToleratesPartialAndInvalidValues() {
        val state = FuelLogEngine.synchronizePricing(FuelPricingState(".", "100", ""), FuelPriceField.VOLUME)
        assertEquals(".", state.volume)
        assertNull(FuelLogEngine.synchronizePricing(FuelPricingState("0", "100", ""), FuelPriceField.VOLUME).total.takeIf { it.isNotBlank() })
    }

    @Test fun historicalMileageRecalculatesFromTheLatestFullTankAnchor() {
        val logs = listOf(
            log("a", 1000.0, 10.0, fullTank = true, date = 1),
            log("b", 1100.0, 8.0, fullTank = false, date = 2),
            log("c", 1200.0, 12.0, fullTank = true, date = 3)
        )
        val result = FuelLogEngine.recalculateMileage(logs, 1, true)
        assertNull(result[0].mileageValue)
        assertEquals(200.0 / 20.0, result[2].mileageValue!!, 0.001)
    }

    private fun log(id: String, odo: Double, litres: Double, fullTank: Boolean, date: Long) = FuelLog(
        id = id, uid = "u", userName = "", userEmail = "", stationName = "Station",
        odometerReading = odo, fuelVolume = litres, fuelPrice = 100.0, fuelTotalCost = litres * 100,
        fuelType = "Petrol", location = "Station", notes = "", fullTank = fullTank,
        meterLevel = 1, meterLevelAfter = 8, mileageMethod = "full_tank", gaugeTriggerLevel = null,
        gaugeTriggerEnabled = true, mileageValue = null, dateMillis = date
    )
}
