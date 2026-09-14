package com.pratha.vehiwallet.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import com.pratha.vehiwallet.core.common.AppDiagnostics
import com.pratha.vehiwallet.domain.model.DashboardStats
import com.pratha.vehiwallet.domain.model.FuelLog
import com.pratha.vehiwallet.domain.model.FuelLogEngine
import com.pratha.vehiwallet.domain.model.FuelLogInput
import com.pratha.vehiwallet.domain.model.FuelLogFormPolicy
import com.pratha.vehiwallet.domain.model.FuelLocationRequestPolicy
import com.pratha.vehiwallet.domain.model.FuelPriceField
import com.pratha.vehiwallet.domain.model.FuelPricingState
import com.pratha.vehiwallet.domain.model.OtherChargeInput
import com.pratha.vehiwallet.domain.model.ServiceInput
import com.pratha.vehiwallet.domain.repository.AuthRepository
import com.pratha.vehiwallet.domain.repository.ExpenseRepository
import com.pratha.vehiwallet.domain.repository.FuelLogRepository
import com.pratha.vehiwallet.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val fuelLogRepository: FuelLogRepository,
    private val expenseRepository: ExpenseRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()
    private val deviceLocationRequests = FuelLocationRequestPolicy()

    init {
        updateState { it.copy(fuelDateMillis = System.currentTimeMillis()) }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            updateState { it.copy(isLoading = true, message = null, isError = false, forceLogout = false) }
            runCatching {
                val session = authRepository.currentSession() ?: error("Session expired. Please sign in.")
                val profile = userRepository.getUserProfile(session.uid)
                if (profile?.status == "restricted") {
                    authRepository.signOut()
                    updateState {
                        it.copy(
                            isLoading = false,
                            forceLogout = true,
                            message = "Admin has restricted your access. Please contact site admin.",
                            isError = true
                        )
                    }
                    return@launch
                }

                val rawFuelLogs = fuelLogRepository.getFuelLogsForUser(session.uid)
                val fuelLogs = FuelLogEngine.recalculateMileage(
                    logs = rawFuelLogs,
                    defaultGaugeTrigger = profile?.fuelGaugeTrigger ?: 1,
                    defaultGaugeEnabled = profile?.gaugeTriggerEnabled != false
                ).sortedByDescending { it.dateMillis }
                var partialPermissionIssue = false
                val serviceLogs = runCatching { expenseRepository.getServiceLogsForUser(session.uid) }
                    .getOrElse { err ->
                        if (isPermissionDenied(err)) {
                            partialPermissionIssue = true
                            emptyList()
                        } else {
                            throw err
                        }
                    }
                val otherCharges = runCatching { expenseRepository.getOtherChargesForUser(session.uid) }
                    .getOrElse { err ->
                        if (isPermissionDenied(err)) {
                            partialPermissionIssue = true
                            emptyList()
                        } else {
                            throw err
                        }
                    }
                val stats = calculateStats(fuelLogs, serviceLogs.map { it.amount }, otherCharges.map { it.amount })
                val fullName = listOf(profile?.firstName.orEmpty(), profile?.lastName.orEmpty())
                    .filter { part -> part.isNotBlank() }
                    .joinToString(" ")
                    .ifBlank { session.email ?: "User" }

                updateState {
                    it.copy(
                        isLoading = false,
                        userName = fullName,
                        email = session.email.orEmpty(),
                        fuelType = profile?.fuelType.orEmpty(),
                        fuelFormType = if (it.editingFuelLogId == null && !it.fuelFormTypeEdited) profile?.fuelType.orEmpty() else it.fuelFormType,
                        fuelLogs = fuelLogs,
                        serviceLogs = serviceLogs,
                        otherCharges = otherCharges,
                        stats = stats,
                        isPreviewMode = profile?.previewMode == true,
                        mileageMethod = profile?.mileageMethod ?: "full_tank",
                        fuelGaugeTrigger = profile?.fuelGaugeTrigger ?: 1,
                        gaugeTriggerEnabled = profile?.gaugeTriggerEnabled != false,
                        message = if (partialPermissionIssue) {
                            "Permission issue for service/other collections. Update Firestore rules to allow access."
                        } else {
                            null
                        },
                        isError = partialPermissionIssue
                    )
                }
            }.onFailure { err ->
                AppDiagnostics.error("Dashboard refresh failed: ${err.message}", page = "dashboard")
                updateState {
                    it.copy(
                        isLoading = false,
                        message = err.message ?: "Failed to load dashboard.",
                        isError = true
                    )
                }
            }
        }
    }

    fun onOdometerChanged(value: String) = updateFuelState { current -> syncFuelForm(current.copy(odometerReading = value)) }
    fun onFuelDateChanged(value: Long) = updateFuelState { current ->
        syncFuelForm(current.copy(fuelDateMillis = value))
    }
    fun onFuelVolumeChanged(value: String) = updateFuelPricing(value, FuelPriceField.VOLUME)
    fun onFuelPriceChanged(value: String) = updateFuelPricing(value, FuelPriceField.PRICE)
    fun onFuelTotalCostChanged(value: String) = updateFuelPricing(value, FuelPriceField.TOTAL)
    fun onFuelTypeChanged(value: String) = updateFuelState { current ->
        syncFuelForm(current.copy(fuelFormType = value, fuelFormTypeEdited = true))
    }
    fun onLocationChanged(value: String) {
        if (uiState.value.isSavingFuel) return
        deviceLocationRequests.onManualEdit()
        updateFuelState { current -> syncFuelForm(current.copy(location = value)) }
    }

    fun beginDeviceLocationRequest(): Long? {
        val state = uiState.value
        return deviceLocationRequests.begin(state.editingFuelLogId != null, state.location, state.isSavingFuel)
    }

    // Without a captured request token an old callback cannot be distinguished from a new form.
    @Deprecated("Capture beginDeviceLocationRequest() before requesting location and return its token")
    @Suppress("UNUSED_PARAMETER")
    fun setLocationFromDevice(value: String) = Unit

    fun setLocationFromDevice(value: String, requestToken: Long) {
        val state = uiState.value
        if (!deviceLocationRequests.accept(requestToken, state.editingFuelLogId != null, state.location, state.isSavingFuel, value)) return
        updateState { current ->
            syncFuelForm(
                current.copy(
                    location = value.trim(),
                    message = "Auto location mapped successfully.",
                    isError = false
                )
            )
        }
        viewModelScope.launch {
            runCatching {
                val session = authRepository.currentSession() ?: return@launch
                userRepository.updateAppLocation(session.uid, value)
            }
        }
    }
    fun onNotesChanged(value: String) = updateFuelState { current -> syncFuelForm(current.copy(notes = value)) }
    fun onFullTankChanged(value: Boolean) = updateFuelState { current -> syncFuelForm(current.copy(fullTank = value)) }
    fun onMeterLevelChanged(value: String) = updateFuelState { current -> syncFuelForm(current.copy(meterLevel = value)) }
    fun onMeterLevelAfterChanged(value: String) = updateFuelState { current -> syncFuelForm(current.copy(meterLevelAfter = value)) }

    fun onServiceStationChanged(value: String) = updateServiceState { it.copy(serviceStation = value) }
    fun onServiceOdometerChanged(value: String) = updateServiceState { it.copy(serviceOdometer = value) }
    fun onServiceAmountChanged(value: String) = updateServiceState { it.copy(serviceAmount = value) }
    fun onServiceNotesChanged(value: String) = updateServiceState { it.copy(serviceNotes = value) }

    fun onOtherCategoryChanged(value: String) = updateState { it.copy(otherCategory = value) }
    fun onOtherAmountChanged(value: String) = updateState { it.copy(otherAmount = value) }
    fun onOtherNotesChanged(value: String) = updateState { it.copy(otherNotes = value) }

    fun addFuelLog() {
        val state = uiState.value
        if (state.isSavingFuel) return
        if (state.isPreviewMode) {
            updateState {
                it.copy(
                    message = "Not available in preview mode. Please login/register.",
                    isError = true
                )
            }
            return
        }
        val validationMessage = validateFuelForm(state)
        if (validationMessage != null) {
            updateState { it.copy(message = validationMessage, isError = true) }
            return
        }
        val odometer = state.odometerReading.toDoubleOrNull() ?: return
        val volume = state.fuelVolume.toDoubleOrNull() ?: return
        val price = state.fuelPrice.toDoubleOrNull() ?: return
        val total = state.fuelTotalCost.toDoubleOrNull() ?: return
        val meterLevel = state.meterLevel.toIntOrNull()
        val original = state.editingFuelLog
        val meterLevelAfter = if (original != null) original.meterLevelAfter else state.meterLevelAfter.toIntOrNull()

        // Set synchronously before launching so a second tap cannot enqueue another save.
        updateState { it.copy(isSavingFuel = true, message = null, isError = false) }
        deviceLocationRequests.reset()
        viewModelScope.launch {
            try {
                val session = authRepository.currentSession() ?: error("Session expired. Please sign in.")
                val profile = userRepository.getUserProfile(session.uid)
                val mileageMethod = original?.mileageMethod ?: profile?.mileageMethod ?: state.mileageMethod
                val trigger = profile?.fuelGaugeTrigger ?: state.fuelGaugeTrigger
                val gaugeEnabled = profile?.gaugeTriggerEnabled ?: state.gaugeTriggerEnabled
                val input = FuelLogInput(
                    stationName = state.location.trim(),
                    odometerReading = odometer,
                    fuelVolume = volume,
                    fuelPrice = price,
                    fuelTotalCost = total,
                    fuelType = state.fuelFormType.trim().ifBlank { original?.fuelType ?: "Fuel" },
                    location = if(original != null && state.location.trim() == original.stationName.trim()) original.location else state.location.trim(),
                    notes = state.notes.trim(),
                    fullTank = state.fullTank,
                    meterLevel = meterLevel,
                    meterLevelAfter = meterLevelAfter,
                    mileageMethod = mileageMethod,
                    gaugeTriggerLevel = if (original != null) original.gaugeTriggerLevel else trigger,
                    gaugeTriggerEnabled = if (original != null) original.gaugeTriggerEnabled else gaugeEnabled,
                    mileageValue = null,
                    dateMillis = state.fuelDateMillis
                )

                val savedLogs = fuelLogRepository.saveFuelLogAndRecalculate(
                    uid = session.uid, userEmail = state.email, userName = state.userName,
                    input = input, logId = state.editingFuelLogId,
                    defaultGaugeTrigger = trigger, defaultGaugeEnabled = gaugeEnabled
                )
                updateState { clearFuelForm(it).copy(
                    fuelLogs = savedLogs.sortedByDescending { log -> log.dateMillis },
                    message = if (state.editingFuelLogId == null) {
                        "Fuel log added successfully."
                    } else {
                        "Fuel log updated successfully."
                    },
                    isError = false
                ) }
                refresh()
            } catch (err: CancellationException) {
                throw err
            } catch (err: Exception) {
                AppDiagnostics.error("Fuel save failed: ${err.message}", page = "fuel")
                updateState {
                    it.copy(
                        message = err.message ?: "Failed to save fuel log.",
                        isError = true
                    )
                }
            } finally {
                updateState { it.copy(isSavingFuel = false) }
            }
        }
    }

    fun addServiceLog() {
        val state = uiState.value
        if (state.isSavingService) return
        if (state.isPreviewMode) {
            updateState {
                it.copy(
                    message = "Not available in preview mode. Please login/register.",
                    isError = true
                )
            }
            return
        }
        val odometer = FuelLogFormPolicy.positiveFinite(state.serviceOdometer)
        val amount = FuelLogFormPolicy.positiveFinite(state.serviceAmount)
        if (state.serviceStation.isBlank() || odometer == null || amount == null) {
            updateState { it.copy(message = "Enter a station and positive, finite odometer and amount for service.", isError = true) }
            return
        }

        updateState { it.copy(isSavingService = true, message = null, isError = false) }
        viewModelScope.launch {
            try {
                val session = authRepository.currentSession() ?: error("Session expired. Please sign in.")
                expenseRepository.addServiceLog(
                    uid = session.uid,
                    userEmail = state.email,
                    input = ServiceInput(
                        stationName = state.serviceStation.trim(),
                        odometer = odometer,
                        amount = amount,
                        notes = state.serviceNotes
                    )
                )
                updateState {
                    it.copy(
                        message = "Service entry added.",
                        isError = false,
                        serviceStation = "",
                        serviceOdometer = "",
                        serviceAmount = "",
                        serviceNotes = ""
                    )
                }
                refresh()
            } catch (err: CancellationException) {
                throw err
            } catch (err: Exception) {
                AppDiagnostics.error("Service add failed: ${err.message}", page = "service")
                updateState {
                    it.copy(
                        message = if (isPermissionDenied(err)) {
                            "Permission denied for service logs. Update Firestore rules for service_logs."
                        } else {
                            err.message ?: "Failed to add service entry."
                        },
                        isError = true
                    )
                }
            } finally {
                updateState { it.copy(isSavingService = false) }
            }
        }
    }

    fun addOtherCharge() {
        val state = uiState.value
        if (state.isPreviewMode) {
            updateState {
                it.copy(
                    message = "Not available in preview mode. Please login/register.",
                    isError = true
                )
            }
            return
        }
        val amount = state.otherAmount.toDoubleOrNull()
        if (state.otherCategory.isBlank() || amount == null) {
            updateState { it.copy(message = "Enter category and amount for other charge.", isError = true) }
            return
        }

        viewModelScope.launch {
            runCatching {
                val session = authRepository.currentSession() ?: error("Session expired. Please sign in.")
                expenseRepository.addOtherCharge(
                    uid = session.uid,
                    userEmail = state.email,
                    input = OtherChargeInput(
                        categoryName = state.otherCategory,
                        amount = amount,
                        notes = state.otherNotes
                    )
                )
            }.onSuccess {
                updateState {
                    it.copy(
                        message = "Other charge added.",
                        isError = false,
                        otherCategory = "",
                        otherAmount = "",
                        otherNotes = ""
                    )
                }
                refresh()
            }.onFailure { err ->
                AppDiagnostics.error("Other charge add failed: ${err.message}", page = "other")
                updateState {
                    it.copy(
                        message = if (isPermissionDenied(err)) {
                            "Permission denied for other charges. Update Firestore rules for other_charges."
                        } else {
                            err.message ?: "Failed to add other charge."
                        },
                        isError = true
                    )
                }
            }
        }
    }

    fun startEditingFuelLog(log: FuelLog) {
        if (uiState.value.isSavingFuel) return
        deviceLocationRequests.reset()
        updateState { current ->
            syncFuelForm(
                current.copy(
                    fuelDateMillis = log.dateMillis,
                    odometerReading = log.odometerReading.takeIf { it.isFinite() }?.toString().orEmpty(),
                    fuelVolume = log.fuelVolume.takeIf { it.isFinite() }?.toString().orEmpty(),
                    fuelPrice = log.fuelPrice.takeIf { it.isFinite() }?.toString().orEmpty(),
                    fuelTotalCost = log.fuelTotalCost.takeIf { it.isFinite() }?.toString().orEmpty(),
                    fuelFormType = log.fuelType,
                    fuelFormTypeEdited = false,
                    location = log.stationName.ifBlank { log.location },
                    notes = log.notes,
                    fullTank = log.fullTank,
                    meterLevel = log.meterLevel?.toString().orEmpty(),
                    meterLevelAfter = log.meterLevelAfter?.toString().orEmpty(),
                    editingFuelLogId = log.id,
                    editingFuelLog = log,
                    message = "Editing selected fuel log.",
                    isError = false
                )
            )
        }
    }

    fun cancelFuelEditing() {
        if (uiState.value.isSavingFuel) return
        updateState { clearFuelForm(it).copy(message = "Fuel edit cancelled.", isError = false) }
    }

    fun signOut(onSignedOut: () -> Unit) {
        viewModelScope.launch {
            authRepository.signOut()
            onSignedOut()
        }
    }

    private fun calculateStats(
        fuelLogs: List<FuelLog>,
        serviceAmounts: List<Double>,
        otherAmounts: List<Double>
    ): DashboardStats {
        val totalLiters = fuelLogs.sumOf { it.fuelVolume }
        val fuelSpend = fuelLogs.sumOf { it.fuelTotalCost }
        val serviceSpend = serviceAmounts.sum()
        val otherSpend = otherAmounts.sum()
        val totalSpend = fuelSpend + serviceSpend + otherSpend
        val avgPrice = if (totalLiters <= 0) 0.0 else fuelSpend / totalLiters
        val lastOdometer = fuelLogs.maxByOrNull { it.dateMillis }?.odometerReading ?: 0.0
        val mileageRows = fuelLogs.mapNotNull { it.mileageValue }
        return DashboardStats(
            totalLiters = totalLiters,
            fuelSpend = fuelSpend,
            serviceSpend = serviceSpend,
            otherSpend = otherSpend,
            totalSpend = totalSpend,
            avgPrice = avgPrice,
            lastOdometer = lastOdometer,
            latestMileage = fuelLogs.sortedByDescending { it.dateMillis }.firstOrNull { it.mileageValue != null }?.mileageValue,
            averageMileage = mileageRows.takeIf { it.isNotEmpty() }?.average(),
            fuelLogCount = fuelLogs.size,
            serviceLogCount = serviceAmounts.size,
            otherLogCount = otherAmounts.size,
            lastMeterLevel = fuelLogs.sortedByDescending { it.dateMillis }.firstOrNull { it.meterLevel != null }?.meterLevel
        )
    }

    private inline fun updateState(transform: (DashboardUiState) -> DashboardUiState) {
        _uiState.value = transform(_uiState.value)
    }

    private inline fun updateFuelState(transform: (DashboardUiState) -> DashboardUiState) {
        if (!uiState.value.isSavingFuel) updateState(transform)
    }

    private inline fun updateServiceState(transform: (DashboardUiState) -> DashboardUiState) {
        if (!uiState.value.isSavingService) updateState(transform)
    }

    private fun updateFuelPricing(value: String, editedField: FuelPriceField) {
        updateFuelState { current ->
            val nextState = when (editedField) {
                FuelPriceField.VOLUME -> current.copy(fuelVolume = value)
                FuelPriceField.PRICE -> current.copy(fuelPrice = value)
                FuelPriceField.TOTAL -> current.copy(fuelTotalCost = value)
            }
            val pricing = FuelPricingState(nextState.fuelVolume, nextState.fuelPrice, nextState.fuelTotalCost)
            val synced = if (listOf(pricing.volume, pricing.price, pricing.total).any { it.toDoubleOrNull()?.isFinite() == false }) pricing else FuelLogEngine.synchronizePricing(
                state = FuelPricingState(
                    volume = nextState.fuelVolume,
                    price = nextState.fuelPrice,
                    total = nextState.fuelTotalCost
                ),
                editedField = editedField
            )
            syncFuelForm(
                nextState.copy(
                    fuelVolume = synced.volume,
                    fuelPrice = synced.price,
                    fuelTotalCost = synced.total
                )
            )
        }
    }

    private fun syncFuelForm(state: DashboardUiState): DashboardUiState {
        val previewMileage = state.fuelVolume.toDoubleOrNull()
            ?.takeIf { it.isFinite() && it > 0 }
            ?.let { volume ->
                val draftLog = buildDraftFuelLog(state, volume) ?: return@let null
                val recalculated = FuelLogEngine.recalculateMileage(
                    logs = state.fuelLogs.filterNot { it.id == state.editingFuelLogId } + draftLog,
                    defaultGaugeTrigger = draftLog.gaugeTriggerLevel ?: 1,
                    defaultGaugeEnabled = draftLog.gaugeTriggerEnabled != false
                )
                recalculated.firstOrNull { it.id == draftLog.id }?.mileageValue?.takeIf { it.isFinite() }
            }

        return state.copy(draftMileageValue = previewMileage)
    }

    private fun buildDraftFuelLog(state: DashboardUiState, suppliedVolume: Double? = null): FuelLog? {
        val volume = suppliedVolume ?: state.fuelVolume.toDoubleOrNull() ?: return null
        val odometer = state.odometerReading.toDoubleOrNull() ?: return null
        val price = state.fuelPrice.toDoubleOrNull() ?: return null
        val total = state.fuelTotalCost.toDoubleOrNull() ?: return null
        val meterLevel = state.meterLevel.toIntOrNull() ?: return null
        if (listOf(volume, odometer, price, total).any { !it.isFinite() || it <= 0 }) return null
        val original = state.editingFuelLog
        return FuelLog(
            id = state.editingFuelLogId ?: "__draft__",
            uid = "__draft__",
            userName = state.userName,
            userEmail = state.email,
            stationName = state.location.trim(),
            odometerReading = odometer,
            fuelVolume = volume,
            fuelPrice = price,
            fuelTotalCost = total,
            fuelType = state.fuelFormType.trim().ifBlank { original?.fuelType ?: "Fuel" },
            location = state.location.trim(),
            notes = state.notes.trim(),
            fullTank = state.fullTank,
            meterLevel = meterLevel,
            meterLevelAfter = if (original != null) original.meterLevelAfter else state.meterLevelAfter.toIntOrNull(),
            mileageMethod = state.fuelFormMileageMethod,
            gaugeTriggerLevel = if (original != null) original.gaugeTriggerLevel else state.fuelGaugeTrigger,
            gaugeTriggerEnabled = if (original != null) original.gaugeTriggerEnabled else state.gaugeTriggerEnabled,
            mileageValue = null,
            dateMillis = normalizedDate(state.fuelDateMillis)
        )
    }

    private fun clearFuelForm(state: DashboardUiState): DashboardUiState {
        deviceLocationRequests.reset()
        return DashboardUiState(
            isLoading = state.isLoading,
            userName = state.userName,
            email = state.email,
            fuelType = state.fuelType,
            fuelFormType = state.fuelType,
            isSavingService = state.isSavingService,
            fuelLogs = state.fuelLogs,
            serviceLogs = state.serviceLogs,
            otherCharges = state.otherCharges,
            stats = state.stats,
            isPreviewMode = state.isPreviewMode,
            mileageMethod = state.mileageMethod,
            fuelGaugeTrigger = state.fuelGaugeTrigger,
            gaugeTriggerEnabled = state.gaugeTriggerEnabled,
            serviceStation = state.serviceStation,
            serviceOdometer = state.serviceOdometer,
            serviceAmount = state.serviceAmount,
            serviceNotes = state.serviceNotes,
            otherCategory = state.otherCategory,
            otherAmount = state.otherAmount,
            otherNotes = state.otherNotes,
            message = state.message,
            isError = state.isError,
            forceLogout = state.forceLogout,
            fuelDateMillis = System.currentTimeMillis()
        )
    }

    private fun validateFuelForm(state: DashboardUiState): String? {
        return FuelLogFormPolicy.validate(state.fuelDateMillis, state.location, state.odometerReading,
            state.fuelVolume, state.fuelPrice, state.fuelTotalCost, state.meterLevel)
    }

    private fun normalizedDate(dateMillis: Long): Long = if (dateMillis > 0L) dateMillis else System.currentTimeMillis()

    private fun isPermissionDenied(error: Throwable): Boolean {
        val current = generateSequence(error) { it.cause }
        return current.any { cause ->
            cause is FirebaseFirestoreException && cause.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        }
    }
}
