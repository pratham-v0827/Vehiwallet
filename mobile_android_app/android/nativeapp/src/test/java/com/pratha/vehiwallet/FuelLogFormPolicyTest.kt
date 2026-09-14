package com.pratha.vehiwallet

import com.pratha.vehiwallet.data.repository.fuelLogEditableFields
import com.pratha.vehiwallet.data.repository.fuelLogMileageFields
import com.pratha.vehiwallet.domain.model.FuelLogEngine
import com.pratha.vehiwallet.domain.model.FuelLogFormPolicy
import com.pratha.vehiwallet.domain.model.FuelLogInput
import org.junit.Assert.*
import org.junit.Test

class FuelLogFormPolicyTest {
    @Test fun backdatedInsertionRecalculatesOnlyAffectedDownstreamMileage() {
        val a = fuelFixture("a", 1000.0, 10.0, true, 1)
        val c = fuelFixture("c", 1200.0, 10.0, true, 3)
        val d = fuelFixture("d", 1300.0, 10.0, true, 4)
        val current = FuelLogEngine.recalculateMileage(listOf(a, c, d), 1, true)
        val b = fuelFixture("b", 1100.0, 10.0, false, 2)
        val plan = FuelLogFormPolicy.planSave(current, b, 1, true)
        assertEquals(listOf("c"), plan.mileageChanges.map { it.id })
        assertEquals(10.0, plan.mileageChanges.single().mileageValue!!, 0.0)
        assertEquals(current.last(), plan.logs.last())
    }

    @Test fun editingAnAnchorCanClearAFormerlyCalculatedMileage() {
        val a = fuelFixture("a", 1000.0, 10.0, true, 1)
        val b = fuelFixture("b", 1100.0, 10.0, true, 2)
        val current = FuelLogEngine.recalculateMileage(listOf(a, b), 1, true)
        val plan = FuelLogFormPolicy.planSave(current, a.copy(fullTank = false), 1, true)
        assertEquals(listOf("b"), plan.mileageChanges.map { it.id })
        assertNull(plan.mileageChanges.single().mileageValue)
        assertTrue(fuelLogMileageFields(plan.mileageChanges.single()).containsKey("mileage_value"))
        assertNull(fuelLogMileageFields(plan.mileageChanges.single())["mileage_value"])
    }

    @Test fun movingDateRecalculatesChronologicalNeighbors() {
        val a = fuelFixture("a", 1000.0, 10.0, true, 1)
        val b = fuelFixture("b", 1100.0, 10.0, false, 2)
        val c = fuelFixture("c", 1200.0, 10.0, true, 3)
        val current = FuelLogEngine.recalculateMileage(listOf(a, b, c), 1, true)
        val plan = FuelLogFormPolicy.planSave(current, b.copy(dateMillis = 4), 1, true)
        assertEquals(listOf("a", "c", "b"), plan.logs.map { it.id })
        assertEquals(20.0, plan.mileageChanges.single().mileageValue!!, 0.0)
    }

    @Test fun noteOnlyEditDoesNotRewriteDownstreamRecords() {
        val current = FuelLogEngine.recalculateMileage(listOf(
            fuelFixture("a", 1000.0, 10.0, true, 1), fuelFixture("b", 1100.0, 10.0, true, 2)
        ), 1, true)
        val plan = FuelLogFormPolicy.planSave(current, current.first().copy(notes = "Changed"), 1, true)
        assertTrue(plan.mileageChanges.isEmpty())
    }

    @Test fun editAndMileagePatchesPreserveUnknownAndImmutableStoredFields() {
        val original = fuelFixture("a").copy(mileageMethod = "gauge", gaugeTriggerLevel = 3, gaugeTriggerEnabled = false)
        val input = FuelLogInput("Changed", 1500.0, 15.0, 100.0, 1500.0, "Diesel", "Changed", "Note", false, 2,
            null, "full_tank", 1, true, null, 5)
        val changed = FuelLogFormPolicy.applyEdit(original, input)
        assertEquals(original.uid, changed.uid)
        assertEquals(original.userName, changed.userName)
        assertEquals(original.userEmail, changed.userEmail)
        assertEquals(original.mileageMethod, changed.mileageMethod)
        assertEquals(original.meterLevelAfter, changed.meterLevelAfter)
        assertEquals(original.gaugeTriggerLevel, changed.gaugeTriggerLevel)
        assertEquals(original.gaugeTriggerEnabled, changed.gaugeTriggerEnabled)
        val protected = mapOf(
            "unknown_field" to mapOf("legacy" to "value"), "created_at" to "original timestamp", "uid" to "u",
            "user_email" to "old@example.com", "user_name" to "Original", "meter_level_after" to 7,
            "mileage_method" to "GAUGE", "gauge_trigger_level" to 3, "gauge_trigger_enabled" to false
        )
        val patch = fuelLogEditableFields(changed)
        assertTrue(patch.keys.intersect(protected.keys).isEmpty())
        val after = protected + patch
        protected.forEach { (key, value) -> assertEquals(value, after[key]) }
        assertEquals("Changed", after["station_name"])
        assertEquals(setOf("mileage_value"), fuelLogMileageFields(changed).keys)
    }

    @Test fun positiveFiniteParserRejectsOverflowNonfiniteAndNonpositiveValues() {
        listOf("NaN", "Infinity", "-Infinity", "1e309", "0", "-1", "", ".").forEach {
            assertNull("Must reject $it", FuelLogFormPolicy.positiveFinite(it))
        }
        assertEquals(0.01, FuelLogFormPolicy.positiveFinite("0.01")!!, 0.0)
    }

    @Test fun validationRejectsInvalidDateAndMeterWithoutRequiringHiddenFields() {
        assertNull(FuelLogFormPolicy.validate(1, "Station", "1000", "10", "100", "1000", "0"))
        assertNotNull(FuelLogFormPolicy.validate(0, "Station", "1000", "10", "100", "1000", "0"))
        assertNotNull(FuelLogFormPolicy.validate(1, "Station", "1000", "10", "100", "1000", "9"))
    }
}
