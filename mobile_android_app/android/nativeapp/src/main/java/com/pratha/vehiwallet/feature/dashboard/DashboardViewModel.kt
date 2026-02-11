package com.pratha.vehiwallet.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pratha.vehiwallet.domain.model.DashboardStats
import com.pratha.vehiwallet.domain.model.FuelLog
import com.pratha.vehiwallet.domain.model.FuelLogInput
import com.pratha.vehiwallet.domain.repository.AuthRepository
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
    private val fuelLogRepository: FuelLogRepository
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

                val logs = fuelLogRepository.getFuelLogsForUser(session.uid)
                val stats = calculateStats(logs)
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
                        logs = logs,
                        stats = stats,
                        message = null,
                        isError = false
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

    fun autoCalculateTotal() {
        val state = uiState.value
        val volume = state.fuelVolume.toDoubleOrNull() ?: 0.0
        val price = state.fuelPrice.toDoubleOrNull() ?: 0.0
        if (volume > 0 && price > 0) {
            updateState { it.copy(fuelTotalCost = (volume * price).toString()) }
        }
    }

    fun addFuelLog() {
        val state = uiState.value
        val odometer = state.odometerReading.toDoubleOrNull()
        val volume = state.fuelVolume.toDoubleOrNull()
        val price = state.fuelPrice.toDoubleOrNull()
        val total = state.fuelTotalCost.toDoubleOrNull()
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
                        notes = state.notes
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
                        notes = ""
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

    fun prefillFromLog(log: FuelLog) {
        updateState {
            it.copy(
                odometerReading = log.odometerReading.toString(),
                fuelVolume = log.fuelVolume.toString(),
                fuelPrice = log.fuelPrice.toString(),
                fuelTotalCost = log.fuelTotalCost.toString(),
                location = log.location,
                notes = log.notes
            )
        }
    }

    fun signOut(onSignedOut: () -> Unit) {
        viewModelScope.launch {
            authRepository.signOut()
            onSignedOut()
        }
    }

    private fun calculateStats(logs: List<FuelLog>): DashboardStats {
        val totalLiters = logs.sumOf { it.fuelVolume }
        val totalSpend = logs.sumOf { it.fuelTotalCost }
        val avgPrice = if (totalLiters <= 0) 0.0 else totalSpend / totalLiters
        val lastOdometer = logs.maxByOrNull { it.dateMillis }?.odometerReading ?: 0.0
        return DashboardStats(
            totalLiters = totalLiters,
            totalSpend = totalSpend,
            avgPrice = avgPrice,
            lastOdometer = lastOdometer,
            logCount = logs.size
        )
    }

    private inline fun updateState(transform: (DashboardUiState) -> DashboardUiState) {
        _uiState.value = transform(_uiState.value)
    }
}
