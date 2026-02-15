package com.pratha.vehiwallet.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import com.pratha.vehiwallet.domain.model.DashboardStats
import com.pratha.vehiwallet.domain.model.FuelLog
import com.pratha.vehiwallet.domain.model.FuelLogInput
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

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val fuelLogRepository: FuelLogRepository,
    private val expenseRepository: ExpenseRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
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

                val fuelLogs = fuelLogRepository.getFuelLogsForUser(session.uid)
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
                        fuelLogs = fuelLogs,
                        serviceLogs = serviceLogs,
                        otherCharges = otherCharges,
                        stats = stats,
                        message = if (partialPermissionIssue) {
                            "Permission issue for service/other collections. Update Firestore rules to allow access."
                        } else {
                            null
                        },
                        isError = partialPermissionIssue
                    )
                }
            }.onFailure { err ->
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

    fun onOdometerChanged(value: String) = updateState { it.copy(odometerReading = value) }
    fun onFuelVolumeChanged(value: String) = updateState { it.copy(fuelVolume = value) }
    fun onFuelPriceChanged(value: String) = updateState { it.copy(fuelPrice = value) }
    fun onFuelTotalCostChanged(value: String) = updateState { it.copy(fuelTotalCost = value) }
    fun onLocationChanged(value: String) = updateState { it.copy(location = value) }
    fun onNotesChanged(value: String) = updateState { it.copy(notes = value) }
    fun onFullTankChanged(value: Boolean) = updateState { it.copy(fullTank = value) }
    fun onMeterLevelChanged(value: String) = updateState { it.copy(meterLevel = value) }

    fun onServiceStationChanged(value: String) = updateState { it.copy(serviceStation = value) }
    fun onServiceOdometerChanged(value: String) = updateState { it.copy(serviceOdometer = value) }
    fun onServiceAmountChanged(value: String) = updateState { it.copy(serviceAmount = value) }
    fun onServiceNotesChanged(value: String) = updateState { it.copy(serviceNotes = value) }

    fun onOtherCategoryChanged(value: String) = updateState { it.copy(otherCategory = value) }
    fun onOtherAmountChanged(value: String) = updateState { it.copy(otherAmount = value) }
    fun onOtherNotesChanged(value: String) = updateState { it.copy(otherNotes = value) }

    fun autoCalculateTotal() {
        val state = uiState.value
        val volume = state.fuelVolume.toDoubleOrNull() ?: 0.0
        val price = state.fuelPrice.toDoubleOrNull() ?: 0.0
        if (volume > 0 && price > 0) {
            updateState { it.copy(fuelTotalCost = "%.2f".format(volume * price)) }
        }
    }

    fun addFuelLog() {
        val state = uiState.value
        val odometer = state.odometerReading.toDoubleOrNull()
        val volume = state.fuelVolume.toDoubleOrNull()
        val price = state.fuelPrice.toDoubleOrNull()
        val total = state.fuelTotalCost.toDoubleOrNull()
        val meterLevel = state.meterLevel.toIntOrNull()

        if (odometer == null || volume == null || price == null || total == null) {
            updateState { it.copy(message = "Enter valid numeric values for fuel details.", isError = true) }
            return
        }
        if (state.location.isBlank()) {
            updateState { it.copy(message = "Location is required.", isError = true) }
            return
        }

        viewModelScope.launch {
            runCatching {
                val session = authRepository.currentSession() ?: error("Session expired. Please sign in.")
                val profile = userRepository.getUserProfile(session.uid)
                val mileageMethod = profile?.mileageMethod ?: "full_tank"
                val trigger = profile?.fuelGaugeTrigger ?: 1
                val gaugeEnabled = profile?.gaugeTriggerEnabled != false
                val mileage = computeMileage(
                    existingLogs = state.fuelLogs,
                    mileageMethod = mileageMethod,
                    fullTank = state.fullTank,
                    meterLevel = meterLevel,
                    trigger = trigger,
                    gaugeEnabled = gaugeEnabled,
                    odometer = odometer,
                    liters = volume
                )

                fuelLogRepository.addFuelLog(
                    uid = session.uid,
                    userEmail = state.email,
                    userName = state.userName,
                    input = FuelLogInput(
                        odometerReading = odometer,
                        fuelVolume = volume,
                        fuelPrice = price,
                        fuelTotalCost = total,
                        fuelType = if (state.fuelType.isBlank()) "Fuel" else state.fuelType,
                        location = state.location,
                        notes = state.notes,
                        fullTank = state.fullTank,
                        meterLevel = meterLevel,
                        mileageMethod = mileageMethod,
                        mileageValue = mileage
                    )
                )
            }.onSuccess {
                updateState {
                    it.copy(
                        message = "Fuel log added successfully.",
                        isError = false,
                        odometerReading = "",
                        fuelVolume = "",
                        fuelPrice = "",
                        fuelTotalCost = "",
                        location = "",
                        notes = "",
                        fullTank = false,
                        meterLevel = ""
                    )
                }
                refresh()
            }.onFailure { err ->
                updateState {
                    it.copy(
                        message = err.message ?: "Failed to add fuel log.",
                        isError = true
                    )
                }
            }
        }
    }

    fun addServiceLog() {
        val state = uiState.value
        val odometer = state.serviceOdometer.toDoubleOrNull()
        val amount = state.serviceAmount.toDoubleOrNull()
        if (state.serviceStation.isBlank() || odometer == null || amount == null) {
            updateState { it.copy(message = "Enter station, odometer, and amount for service.", isError = true) }
            return
        }

        viewModelScope.launch {
            runCatching {
                val session = authRepository.currentSession() ?: error("Session expired. Please sign in.")
                expenseRepository.addServiceLog(
                    uid = session.uid,
                    userEmail = state.email,
                    input = ServiceInput(
                        stationName = state.serviceStation,
                        odometer = odometer,
                        amount = amount,
                        notes = state.serviceNotes
                    )
                )
            }.onSuccess {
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
            }.onFailure { err ->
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
            }
        }
    }

    fun addOtherCharge() {
        val state = uiState.value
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

    fun prefillFromLog(log: FuelLog) {
        updateState {
            it.copy(
                odometerReading = log.odometerReading.toString(),
                fuelVolume = log.fuelVolume.toString(),
                fuelPrice = log.fuelPrice.toString(),
                fuelTotalCost = log.fuelTotalCost.toString(),
                location = log.location,
                notes = log.notes,
                fullTank = log.fullTank,
                meterLevel = log.meterLevel?.toString().orEmpty()
            )
        }
    }

    fun signOut(onSignedOut: () -> Unit) {
        viewModelScope.launch {
            authRepository.signOut()
            onSignedOut()
        }
    }

    private fun computeMileage(
        existingLogs: List<FuelLog>,
        mileageMethod: String,
        fullTank: Boolean,
        meterLevel: Int?,
        trigger: Int,
        gaugeEnabled: Boolean,
        odometer: Double,
        liters: Double
    ): Double? {
        val sortedAsc = existingLogs.sortedBy { it.dateMillis }
        if (mileageMethod == "full_tank") {
            if (!fullTank) return null
            val lastFull = sortedAsc.lastOrNull { it.fullTank }
            if (lastFull == null) return null
            val litersBetween = sortedAsc.filter { it.dateMillis > lastFull.dateMillis }.sumOf { it.fuelVolume } + liters
            val odoDiff = odometer - lastFull.odometerReading
            if (odoDiff <= 0 || litersBetween <= 0) return null
            return odoDiff / litersBetween
        }

        if (!gaugeEnabled) return null
        if (meterLevel == null || meterLevel != trigger) return null
        val lastTrigger = sortedAsc.lastOrNull { it.meterLevel == trigger }
        if (lastTrigger == null) return null
        val litersBetween = sortedAsc.filter { it.dateMillis > lastTrigger.dateMillis }.sumOf { it.fuelVolume } + liters
        val odoDiff = odometer - lastTrigger.odometerReading
        if (odoDiff <= 0 || litersBetween <= 0) return null
        return odoDiff / litersBetween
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

    private fun isPermissionDenied(error: Throwable): Boolean {
        val current = generateSequence(error) { it.cause }
        return current.any { cause ->
            cause is FirebaseFirestoreException && cause.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        }
    }
}
