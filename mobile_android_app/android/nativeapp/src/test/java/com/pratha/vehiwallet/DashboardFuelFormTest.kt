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
        assertEquals(listOf(" Device station "), users.locations)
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
