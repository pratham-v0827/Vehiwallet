package com.pratha.vehiwallet.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pratha.vehiwallet.core.common.AppConstants
import com.pratha.vehiwallet.domain.model.FuelLogEngine
import com.pratha.vehiwallet.domain.model.UserProfile
import com.pratha.vehiwallet.domain.repository.AdminRepository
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
class AdminViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val adminRepository: AdminRepository,
    private val userRepository: UserRepository,
    private val fuelLogRepository: FuelLogRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminUiState())
    val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            updateState { it.copy(isLoading = true, message = null, isError = false, forceLogout = false) }
            runCatching {
                val session = authRepository.currentSession() ?: error("Session expired. Please sign in.")
                if (session.uid != AppConstants.ADMIN_UID) {
                    authRepository.signOut()
                    updateState {
                        it.copy(
                            isLoading = false,
                            forceLogout = true,
                            message = "Admin access only.",
                            isError = true
                        )
                    }
                    return@launch
                }
                val users = userRepository.getAllUsers().sortedByDescending { it.email }
                val logs = fuelLogRepository.getAllFuelLogs().sortedByDescending { it.dateMillis }
                updateState { it.copy(isLoading = false, users = users, logs = logs) }
            }.onFailure { err ->
                updateState {
                    it.copy(
                        isLoading = false,
                        message = err.message ?: "Failed to load admin data.",
                        isError = true
                    )
                }
            }
        }
    }

    fun onCreateFirstNameChanged(value: String) = updateState { it.copy(createFirstName = value) }
    fun onCreateLastNameChanged(value: String) = updateState { it.copy(createLastName = value) }
    fun onCreateEmailChanged(value: String) = updateState { it.copy(createEmail = value) }
    fun onCreatePasswordChanged(value: String) = updateState { it.copy(createPassword = value) }

    fun createUser() {
        val state = uiState.value
        if (state.createEmail.isBlank() || state.createPassword.length < 6) {
            updateState { it.copy(message = "Provide email and a password with at least 6 characters.", isError = true) }
            return
        }
        viewModelScope.launch {
            runCatching {
                val uid = adminRepository.createUserByAdmin(state.createEmail.trim(), state.createPassword)
                userRepository.upsertUserProfile(
                    UserProfile(
                        uid = uid,
                        firstName = state.createFirstName,
                        lastName = state.createLastName,
                        email = state.createEmail.trim(),
                        status = "active"
                    )
                )
            }.onSuccess {
                updateState {
                    it.copy(
                        message = "User created successfully.",
                        isError = false,
                        createFirstName = "",
                        createLastName = "",
                        createEmail = "",
                        createPassword = ""
                    )
                }
                refresh()
            }.onFailure { err ->
                updateState {
                    it.copy(
                        message = err.message ?: "Failed to create user.",
                        isError = true
                    )
                }
            }
        }
    }

    fun toggleUserStatus(profile: UserProfile) {
        viewModelScope.launch {
            runCatching {
                val nextStatus = if (profile.status == "restricted") "active" else "restricted"
                userRepository.updateUserStatus(profile.uid, nextStatus)
            }.onSuccess {
                updateState { it.copy(message = "User status updated.", isError = false) }
                refresh()
            }.onFailure { err ->
                updateState {
                    it.copy(
                        message = err.message ?: "Failed to update user status.",
                        isError = true
                    )
                }
            }
        }
    }

    fun deleteUserProfile(uid: String) {
        viewModelScope.launch {
            runCatching {
                userRepository.deleteUserProfile(uid)
            }.onSuccess {
                updateState { it.copy(message = "User profile deleted.", isError = false) }
                refresh()
            }.onFailure { err ->
                updateState {
                    it.copy(
                        message = err.message ?: "Failed to delete user profile.",
                        isError = true
                    )
                }
            }
        }
    }

    fun deleteLog(logId: String) {
        val state = uiState.value
        val targetLog = state.logs.firstOrNull { it.id == logId }
        viewModelScope.launch {
            runCatching {
                if (targetLog != null) {
                    val profile = userRepository.getUserProfile(targetLog.uid)
                    val remainingUserLogs = state.logs.filter { it.uid == targetLog.uid && it.id != logId }
                    val recalculated = FuelLogEngine.recalculateMileage(
                        logs = remainingUserLogs,
                        defaultGaugeTrigger = profile?.fuelGaugeTrigger ?: 1,
                        defaultGaugeEnabled = profile?.gaugeTriggerEnabled != false
                    )
                    fuelLogRepository.deleteFuelLog(logId)
                    fuelLogRepository.upsertFuelLogs(recalculated)
                } else {
                    fuelLogRepository.deleteFuelLog(logId)
                }
            }.onSuccess {
                updateState { it.copy(message = "Fuel log deleted.", isError = false) }
                refresh()
            }.onFailure { err ->
                updateState {
                    it.copy(
                        message = err.message ?: "Failed to delete fuel log.",
                        isError = true
                    )
                }
            }
        }
    }

    fun signOut(onSignedOut: () -> Unit) {
        viewModelScope.launch {
            authRepository.signOut()
            onSignedOut()
        }
    }

    private inline fun updateState(transform: (AdminUiState) -> AdminUiState) {
        _uiState.value = transform(_uiState.value)
    }
}
