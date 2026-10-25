package com.pratha.vehiwallet

import com.pratha.vehiwallet.domain.model.*
import com.pratha.vehiwallet.domain.repository.*
import com.pratha.vehiwallet.feature.dashboard.DashboardViewModel
import java.lang.reflect.Proxy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardFuelFormTest {
    private val dispatcher = StandardTestDispatcher()
    private val fuel = FakeFuelRepository()
    private val users = FakeUsers()
    private val expenses = FakeExpenses()
    private lateinit var vm: DashboardViewModel

    @Before fun setup() {
        Dispatchers.setMain(dispatcher)
        vm = DashboardViewModel(FakeAuth(), users, fuel, expenses)
        dispatcher.scheduler.advanceUntilIdle()
    }

    @After fun cleanup() { Dispatchers.resetMain() }

    @Test fun freshCreateAcceptsLocationOnlyOnce() {
        val token = vm.beginDeviceLocationRequest()!!
        vm.setLocationFromDevice(" Device station ", token)
        vm.setLocationFromDevice("Duplicate callback", token)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals("Device station", vm.uiState.value.location)
        assertTrue("Location must not be copied to the profile", users.locations.isEmpty())
        assertNull(vm.beginDeviceLocationRequest())
    }

    @Test fun lateCreateCallbackCannotOverwriteEditEvenWhenStationIsEmpty() {
        val token = vm.beginDeviceLocationRequest()!!
        vm.startEditingFuelLog(fuelFixture("edit").copy(stationName = "", location = ""))
        vm.setLocationFromDevice("Wrong station", token)
        assertEquals("", vm.uiState.value.location)
        assertNull(vm.beginDeviceLocationRequest())
        assertTrue(users.locations.isEmpty())
    }

    @Test fun manualTypingThenClearingDoesNotReenableOldOrNewAutomaticRequest() {
        val token = vm.beginDeviceLocationRequest()!!
        vm.onLocationChanged("Manual station")
        vm.setLocationFromDevice("Wrong station", token)
        assertEquals("Manual station", vm.uiState.value.location)
        vm.onLocationChanged("")
        vm.setLocationFromDevice("Wrong station", token)
        assertEquals("", vm.uiState.value.location)
        assertNull(vm.beginDeviceLocationRequest())
    }

    @Test fun oldCallbackCannotPopulateANewCreateForm() {
        val old = vm.beginDeviceLocationRequest()!!
        vm.startEditingFuelLog(fuelFixture("edit"))
        vm.cancelFuelEditing()
        val fresh = vm.beginDeviceLocationRequest()!!
        vm.setLocationFromDevice("Old callback", old)
        assertEquals("", vm.uiState.value.location)
        vm.setLocationFromDevice("Fresh station", fresh)
        assertEquals("Fresh station", vm.uiState.value.location)
    }

    @Test fun supersededAndTokenlessCallbacksAreIgnored() {
        val first = vm.beginDeviceLocationRequest()!!
        val second = vm.beginDeviceLocationRequest()!!
        vm.setLocationFromDevice("Superseded", first)
        @Suppress("DEPRECATION")
        vm.setLocationFromDevice("Untraceable callback")
        assertEquals("", vm.uiState.value.location)
        vm.setLocationFromDevice("Current", second)
        assertEquals("Current", vm.uiState.value.location)
    }

    @Test fun gpsPlaceFillsNameAndFullAddressAndIsSavedStructured() {
        val token = vm.beginDeviceLocationRequest()!!
        val place = StationPlace(name = "Indian Oil", street = "Paud Road", area = "Kothrud", city = "Pune", state = "Maharashtra",
            pincode = "411038", latitude = 18.5, longitude = 73.8, accuracyMeters = 12.0, distanceMeters = 40.0, placeId = "node/1")
        assertTrue(vm.setPlaceFromDevice(place, token))
        assertEquals("Indian Oil", vm.uiState.value.location)
        assertEquals("Kothrud", vm.uiState.value.stationArea)
        assertEquals("411038", vm.uiState.value.stationPincode)
        assertEquals("Paud Road, Kothrud, Pune, Maharashtra – 411038", vm.uiState.value.stationAddress)
        vm.onOdometerChanged("1500"); vm.onFuelVolumeChanged("10"); vm.onFuelPriceChanged("100"); vm.onMeterLevelChanged("1")
        vm.addFuelLog()
        dispatcher.scheduler.advanceUntilIdle()
        val input = fuel.lastInput!!
        assertEquals("Indian Oil", input.stationName)
        assertEquals("411038", input.stationPincode)
        assertEquals("Kothrud", input.stationArea)
        assertEquals(18.5, input.stationLatitude!!, 0.0)
        assertEquals("Paud Road", input.stationStreet)
        assertEquals("node/1", input.stationOsmId)
        assertEquals("Indian Oil, Paud Road, Kothrud, Pune, Maharashtra – 411038", input.location)
    }

    @Test fun explicitTapCanSearchAgainAfterManualTyping() {
        vm.onLocationChanged("typo")
        vm.onLocationChanged("")
        assertNull(vm.beginDeviceLocationRequest())
        assertNotNull(vm.beginExplicitLocationRequest())
    }

    @Test fun newEntryIsStampedAtSaveTimeUnlessUserPickedADate() {
        val before = System.currentTimeMillis()
        fillFuel()
        vm.addFuelLog()
        dispatcher.scheduler.advanceUntilIdle()
        assertTrue(fuel.lastInput!!.dateMillis >= before)
        fillFuel()
        vm.onFuelDateChanged(1_000_000L)
        vm.addFuelLog()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(1_000_000L, fuel.lastInput!!.dateMillis)
    }

    @Test fun lowerOdometerThanPreviousFillNeedsConfirmation() {
        fuel.logs = listOf(fuelFixture("prev", 2000.0, 10.0, true, 1))
        vm.refresh()
        dispatcher.scheduler.advanceUntilIdle()
        fillFuel()
        vm.addFuelLog()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(0, fuel.saveCalls)
        assertNotNull(vm.uiState.value.odometerWarning)
        vm.addFuelLog()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, fuel.saveCalls)
    }

    @Test fun blankProfileFuelTypeDoesNotBlockCreateAndEditableTypeIsSaved() {
        fillFuel()
        vm.addFuelLog()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals("Fuel", fuel.lastInput!!.fuelType)
        fillFuel()
        vm.onFuelTypeChanged("Diesel")
        vm.addFuelLog()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals("Diesel", fuel.lastInput!!.fuelType)
    }

    @Test fun profileRefreshCannotReplaceFormFuelTypeOrOriginalEditSettings() {
        val original = fuelFixture("edit").copy(fuelType = "Diesel", mileageMethod = "gauge", gaugeTriggerLevel = 3, gaugeTriggerEnabled = false)
        vm.startEditingFuelLog(original)
        users.profile = UserProfile("u", fuelType = "Petrol", mileageMethod = "full_tank", fuelGaugeTrigger = 1)
        vm.refresh()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals("Diesel", vm.uiState.value.fuelFormType)
        assertEquals("gauge", vm.uiState.value.fuelFormMileageMethod)
        vm.cancelFuelEditing()
        assertEquals("Petrol", vm.uiState.value.fuelFormType)
        vm.onFuelTypeChanged("CNG")
        vm.refresh()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals("CNG", vm.uiState.value.fuelFormType)
    }

    @Test fun editRetainsLegacyFieldsAndExactNumericPrecision() {
        val original = fuelFixture("edit").copy(
            fuelType = "Diesel", odometerReading = 1234.56789, fuelVolume = 10.123456,
            fuelPrice = 99.98765, fuelTotalCost = 1012.349876,
            meterLevelAfter = 7, mileageMethod = "gauge", gaugeTriggerLevel = null, gaugeTriggerEnabled = false
        )
        fuel.logs = listOf(original)
        vm.startEditingFuelLog(original)
        vm.onNotesChanged("Updated notes")
        vm.onMeterLevelAfterChanged("")
        vm.addFuelLog()
        dispatcher.scheduler.advanceUntilIdle()
        val input = fuel.lastInput!!
        assertEquals(original.fuelVolume, input.fuelVolume, 0.0)
        assertEquals(original.odometerReading, input.odometerReading, 0.0)
        assertEquals(original.fuelPrice, input.fuelPrice, 0.0)
        assertEquals(original.fuelTotalCost, input.fuelTotalCost, 0.0)
        assertEquals(7, input.meterLevelAfter)
        assertEquals("gauge", input.mileageMethod)
        assertNull(input.gaugeTriggerLevel)
        assertEquals(false, input.gaugeTriggerEnabled)
        assertEquals(original.copy(notes = "Updated notes"), fuel.logs.single())
    }

    @Test fun editingACoordinateOnlyRecordNeverSavesTheUnmappedLabelAsItsName() {
        val original = fuelFixture("edit").copy(stationName = "", location = "Lat 18.52043, Lon 73.85674")
        fuel.logs = listOf(original)
        vm.startEditingFuelLog(original)
        assertEquals(FuelRecordPresentation.UNMAPPED, vm.uiState.value.location)
        assertEquals("", vm.uiState.value.stationArea) // coordinates are never split into fake address parts
        vm.onStationAreaChanged("Shivajinagar"); vm.onStationCityChanged("Pune"); vm.onStationPincodeChanged("411005")
        vm.addFuelLog()
        dispatcher.scheduler.advanceUntilIdle()
        val input = fuel.lastInput!!
        assertEquals("Lat 18.52043, Lon 73.85674", input.stationName)
        assertEquals("411005", input.stationPincode)
        assertFalse(input.location.contains(FuelRecordPresentation.UNMAPPED))
        val saved = FuelRecordPresentation.station(fuel.logs.single())
        assertEquals(FuelRecordPresentation.UNMAPPED, saved.name)
        assertEquals("Shivajinagar, Pune – 411005", saved.address)
    }

    @Test fun invalidPincodeBlocksSaveUntilCorrected() {
        fillFuel()
        vm.onStationPincodeChanged("41100")
        vm.addFuelLog()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(0, fuel.saveCalls)
        assertEquals("PIN code must be 6 digits.", vm.uiState.value.message)
        vm.onStationPincodeChanged("411 0a05") // non-digits are dropped as typed
        assertEquals("411005", vm.uiState.value.stationPincode)
        vm.addFuelLog()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, fuel.saveCalls)
        assertEquals("411005", fuel.lastInput!!.stationPincode)
    }

    @Test fun editingALegacyRecordSplitsItsAddressIntoFields() {
        val original = fuelFixture("edit").copy(stationName = "IndianOil", location = "IndianOil, Vijayanagar, Bengaluru, Karnataka, 560040")
        vm.startEditingFuelLog(original)
        val state = vm.uiState.value
        assertEquals("IndianOil", state.location)
        assertEquals("Vijayanagar", state.stationArea)
        assertEquals("Bengaluru", state.stationCity)
        assertEquals("Karnataka", state.stationState)
        assertEquals("560040", state.stationPincode)
    }

    @Test fun editingAStructuredRecordRestoresItsStreetAndKeepsCoordinatesWhenOnlyTheNameChanges() {
        val original = fuelFixture("edit").copy(stationName = "HP", stationStreet = "FC Road", stationArea = "Shivajinagar",
            stationCity = "Pune", stationPincode = "411005", stationAddress = "FC Road, Shivajinagar, Pune – 411005",
            stationLatitude = 18.52, stationLongitude = 73.84, stationOsmId = "node/9")
        fuel.logs = listOf(original)
        vm.startEditingFuelLog(original)
        assertEquals("FC Road", vm.uiState.value.stationStreet)
        vm.onLocationChanged("HP Petrol Pump")
        vm.addFuelLog()
        dispatcher.scheduler.advanceUntilIdle()
        val input = fuel.lastInput!!
        assertEquals("HP Petrol Pump", input.stationName)
        assertEquals("FC Road, Shivajinagar, Pune – 411005", input.stationAddress)
        assertEquals(18.52, input.stationLatitude!!, 0.0)
        assertEquals("node/9", input.stationOsmId)
    }

    @Test fun typingTheAddressDiscardsAGpsResultStillInFlight() {
        val token = vm.beginDeviceLocationRequest()!!
        vm.onStationAreaChanged("Baner")
        assertFalse(vm.setPlaceFromDevice(StationPlace(name = "HP", area = "Aundh", city = "Pune", pincode = "411007"), token))
        assertEquals("Baner", vm.uiState.value.stationArea)
        assertEquals("", vm.uiState.value.location)
    }

    @Test fun duplicateFuelSaveIsRejectedBeforeLaunchAndFormIsFrozenUntilCompletion() {
        val pendingLocation = vm.beginDeviceLocationRequest()!!
        fillFuel()
        fuel.gate = CompletableDeferred()
        vm.addFuelLog()
        assertTrue(vm.uiState.value.isSavingFuel)
        vm.addFuelLog()
        dispatcher.scheduler.runCurrent()
        assertEquals(1, fuel.saveCalls)
        vm.onLocationChanged("Changed during save")
        vm.startEditingFuelLog(fuelFixture("other"))
        vm.cancelFuelEditing()
        vm.setLocationFromDevice("Late device", pendingLocation)
        assertEquals("Manual station", vm.uiState.value.location)
        assertNull(vm.uiState.value.editingFuelLogId)
        fuel.gate!!.complete(Unit)
        dispatcher.scheduler.advanceUntilIdle()
        assertFalse(vm.uiState.value.isSavingFuel)
        vm.setLocationFromDevice("Callback after clear", pendingLocation)
        assertEquals("", vm.uiState.value.location)
        assertEquals(1, fuel.logs.size)
    }

    @Test fun failedSaveKeepsDraftAndAllowsRetry() {
        fillFuel()
        fuel.fail = true
        vm.addFuelLog()
        dispatcher.scheduler.advanceUntilIdle()
        assertTrue(vm.uiState.value.isError)
        assertFalse(vm.uiState.value.isSavingFuel)
        assertEquals("Manual station", vm.uiState.value.location)
        fuel.fail = false
        vm.addFuelLog()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, fuel.saveCalls)
        assertEquals(1, fuel.logs.size)
    }

    @Test fun nonfiniteFuelValuesNeverReachRepository() {
        val edits: List<(String) -> Unit> = listOf(vm::onOdometerChanged, vm::onFuelVolumeChanged, vm::onFuelPriceChanged, vm::onFuelTotalCostChanged)
        edits.forEach { edit ->
            listOf("NaN", "Infinity", "-Infinity", "1e309").forEach { invalid ->
                vm.cancelFuelEditing()
                fillFuel()
                edit(invalid)
                vm.addFuelLog()
                dispatcher.scheduler.advanceUntilIdle()
                assertTrue("Expected rejection for $invalid", vm.uiState.value.isError)
                assertNull(vm.uiState.value.draftMileageValue)
            }
        }
        assertEquals(0, fuel.saveCalls)
    }

    @Test fun saveUsesCurrentRepositoryHistoryIncludingNewDownstreamEntry() {
        val a = fuelFixture("a", 1000.0, 10.0, true, 1)
        val b = fuelFixture("b", 1100.0, 10.0, false, 2)
        val c = fuelFixture("c", 1200.0, 10.0, true, 3)
        fuel.logs = listOf(a, b)
        vm.refresh()
        dispatcher.scheduler.advanceUntilIdle()
        fuel.logs = listOf(a, b, c) // Added elsewhere after the dashboard loaded.
        vm.startEditingFuelLog(b)
        vm.onFuelVolumeChanged("20")
        vm.addFuelLog()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(3, fuel.logs.size)
        assertEquals(200.0 / 30, fuel.logs.single { it.id == "c" }.mileageValue!!, 0.00001)
    }

    @Test fun duplicateServiceSaveIsGuardedAndFailureAllowsRetry() {
        fillService()
        expenses.gate = CompletableDeferred()
        vm.addServiceLog()
        vm.addServiceLog()
        assertTrue(vm.uiState.value.isSavingService)
        dispatcher.scheduler.runCurrent()
        assertEquals(1, expenses.serviceCalls)
        vm.onServiceStationChanged("Changed during save")
        assertEquals("Garage", vm.uiState.value.serviceStation)
        expenses.fail = true
        expenses.gate!!.complete(Unit)
        dispatcher.scheduler.advanceUntilIdle()
        assertFalse(vm.uiState.value.isSavingService)
        assertEquals("Garage", vm.uiState.value.serviceStation)
        expenses.fail = false
        vm.addServiceLog()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(2, expenses.serviceCalls)
        assertEquals("", vm.uiState.value.serviceStation)
    }

    @Test fun nonfiniteOrNonpositiveServiceInputsNeverReachRepository() {
        listOf("NaN", "Infinity", "1e309", "0", "-1").forEach { invalid ->
            fillService()
            vm.onServiceAmountChanged(invalid)
            vm.addServiceLog()
            fillService()
            vm.onServiceOdometerChanged(invalid)
            vm.addServiceLog()
        }
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(0, expenses.serviceCalls)
    }

    private fun fillFuel() {
        vm.onLocationChanged("Manual station")
        vm.onOdometerChanged("1500")
        vm.onFuelVolumeChanged("10")
        vm.onFuelPriceChanged("100")
        vm.onMeterLevelChanged("1")
    }

    private fun fillService() {
        vm.onServiceStationChanged("Garage")
        vm.onServiceOdometerChanged("1500")
        vm.onServiceAmountChanged("100")
    }
}

private inline fun <reified T> unexpectedRepository(): T = Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
    error("Unexpected repository call: ${method.name}")
} as T

private class FakeAuth : AuthRepository by unexpectedRepository<AuthRepository>() {
    override fun currentSession() = UserSession("u", "current@example.com")
}

private class FakeUsers : UserRepository by unexpectedRepository<UserRepository>() {
    var profile = UserProfile("u")
    val locations = mutableListOf<String>()
    override suspend fun getUserProfile(uid: String) = profile
    override suspend fun updateAppLocation(uid: String, locationLabel: String) { locations += locationLabel }
}

private class FakeExpenses : ExpenseRepository by unexpectedRepository<ExpenseRepository>() {
    var gate: CompletableDeferred<Unit>? = null
    var fail = false
    var serviceCalls = 0
    override suspend fun getServiceLogsForUser(uid: String) = emptyList<ServiceLog>()
    override suspend fun getOtherChargesForUser(uid: String) = emptyList<OtherCharge>()
    override suspend fun addServiceLog(uid: String, userEmail: String, input: ServiceInput) {
        serviceCalls++
        gate?.await()
        check(!fail) { "Service save failed" }
    }
}

private class FakeFuelRepository : FuelLogRepository by unexpectedRepository<FuelLogRepository>() {
    var logs = emptyList<FuelLog>()
    var gate: CompletableDeferred<Unit>? = null
    var fail = false
    var saveCalls = 0
    var lastInput: FuelLogInput? = null
    override suspend fun getFuelLogsForUser(uid: String) = logs
    override suspend fun saveFuelLogAndRecalculate(
        uid: String, userEmail: String, userName: String, input: FuelLogInput,
        logId: String?, defaultGaugeTrigger: Int, defaultGaugeEnabled: Boolean
    ): List<FuelLog> {
        saveCalls++
        lastInput = input
        gate?.await()
        check(!fail) { "Fuel save failed" }
        val original = if (logId != null) logs.single { it.id == logId } else fuelFixture("new-$saveCalls").copy(
            uid = uid, userEmail = userEmail, userName = userName, meterLevelAfter = input.meterLevelAfter,
            mileageMethod = input.mileageMethod, gaugeTriggerLevel = input.gaugeTriggerLevel, gaugeTriggerEnabled = input.gaugeTriggerEnabled
        )
        logs = FuelLogFormPolicy.planSave(logs, FuelLogFormPolicy.applyEdit(original, input), defaultGaugeTrigger, defaultGaugeEnabled).logs
        return logs
    }
}

internal fun fuelFixture(id: String, odo: Double = 1000.0, litres: Double = 10.0, full: Boolean = true, date: Long = 1) = FuelLog(
    id = id, uid = "u", userName = "Original owner", userEmail = "original@example.com", stationName = "Stored station",
    odometerReading = odo, fuelVolume = litres, fuelPrice = 100.0, fuelTotalCost = litres * 100,
    fuelType = "Petrol", location = "Stored station", notes = "", fullTank = full, meterLevel = 1, meterLevelAfter = 8,
    mileageMethod = "full_tank", gaugeTriggerLevel = null, gaugeTriggerEnabled = true, mileageValue = null, dateMillis = date
)
