package com.pratha.vehiwallet.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pratha.vehiwallet.core.common.AppDiagnostics
import com.pratha.vehiwallet.domain.model.UserProfile
import com.pratha.vehiwallet.domain.repository.AuthRepository
import com.pratha.vehiwallet.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        loadProfile()
    }

    fun loadProfile() {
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
                updateState {
                    it.copy(
                        isLoading = false,
                        firstName = profile?.firstName.orEmpty(),
                        lastName = profile?.lastName.orEmpty(),
                        email = session.email.orEmpty(),
                        gender = profile?.gender.orEmpty(),
                        vehicleType = profile?.vehicleType.orEmpty(),
                        vehicleModel = profile?.vehicleModel.orEmpty(),
                        fuelType = profile?.fuelType.orEmpty(),
                        registrationNumber = profile?.registrationNumber.orEmpty(),
                        mileageMethod = profile?.mileageMethod ?: "full_tank",
                        fuelGaugeTrigger = (profile?.fuelGaugeTrigger ?: 1).toString(),
                        gaugeTriggerEnabled = profile?.gaugeTriggerEnabled != false,
                        status = profile?.status ?: "active",
                        isPreviewMode = profile?.previewMode == true
                    )
                }
            }.onFailure { err ->
                updateState {
                    it.copy(
                        isLoading = false,
                        message = err.message ?: "Failed to load profile.",
                        isError = true
                    )
                }
            }
        }
    }

    fun onFirstNameChanged(value: String) = updateState { it.copy(firstName = value) }

    fun sendPasswordReset() {
        if(uiState.value.isSecurityBusy) return
        if(uiState.value.isPreviewMode) { updateState { it.copy(message = "Sign in to manage your password.", isError = true) }; return }
        updateState { it.copy(isSecurityBusy = true, message = null) }
        viewModelScope.launch {
            try {
                val email = authRepository.currentSession()?.email?.takeIf { it.isNotBlank() } ?: error("Sign in again to manage your password.")
                authRepository.sendPasswordReset(email)
                updateState { it.copy(message = "Password reset link sent to your account email.", isError = false) }
            } catch(e: Exception) {
                if(e is kotlinx.coroutines.CancellationException) throw e
                updateState { it.copy(message = e.message ?: "Unable to send reset link. Try again.", isError = true) }
            } finally { updateState { it.copy(isSecurityBusy = false) } }
        }
    }

    fun signOut() {
        if(uiState.value.isSecurityBusy) return
        updateState { it.copy(isSecurityBusy = true) }
        viewModelScope.launch {
            try {
                authRepository.signOut()
                updateState { it.copy(forceLogout = true) }
            } catch(e: Exception) {
                if(e is kotlinx.coroutines.CancellationException) throw e
                updateState { it.copy(message = "Could not sign out. Please retry.", isError = true) }
            } finally { updateState { it.copy(isSecurityBusy = false) } }
        }
    }
    fun onLastNameChanged(value: String) = updateState { it.copy(lastName = value) }
    fun onGenderChanged(value: String) = updateState { it.copy(gender = value) }
    fun onVehicleTypeChanged(value: String) = updateState { it.copy(vehicleType = value) }
    fun onVehicleModelChanged(value: String) = updateState { it.copy(vehicleModel = value) }
    fun onFuelTypeChanged(value: String) = updateState { it.copy(fuelType = value) }
    fun onRegistrationNumberChanged(value: String) = updateState { it.copy(registrationNumber = value) }
    fun onMileageMethodChanged(value: String) = updateState { it.copy(mileageMethod = value) }
    fun onFuelGaugeTriggerChanged(value: String) = updateState { it.copy(fuelGaugeTrigger = value) }
    fun onGaugeTriggerEnabledChanged(value: Boolean) = updateState { it.copy(gaugeTriggerEnabled = value) }

    fun saveProfile() {
        val state = uiState.value
        val trigger = state.fuelGaugeTrigger.toIntOrNull() ?: 1
        viewModelScope.launch {
            runCatching {
                val session = authRepository.currentSession() ?: error("Session expired. Please sign in.")
                userRepository.upsertUserProfile(
                    UserProfile(
                        uid = session.uid,
                        firstName = state.firstName,
                        lastName = state.lastName,
                        email = session.email.orEmpty(),
                        gender = state.gender,
                        vehicleType = state.vehicleType,
                        vehicleModel = state.vehicleModel,
                        fuelType = state.fuelType,
                        registrationNumber = state.registrationNumber,
                        mileageMethod = state.mileageMethod,
                        fuelGaugeTrigger = trigger,
                        gaugeTriggerEnabled = state.gaugeTriggerEnabled,
                        status = state.status,
                        previewMode = state.isPreviewMode
                    )
                )
            }.onSuccess {
                updateState { it.copy(message = "Profile and settings updated.", isError = false) }
            }.onFailure { err ->
                AppDiagnostics.error("Profile save failed: ${err.message}", page = "profile")
                updateState {
                    it.copy(
                        message = err.message ?: "Failed to update profile.",
                        isError = true
                    )
                }
            }
        }
    }

    fun submitIssue(type: String, message: String, page: String = "profile") {
        if (uiState.value.isPreviewMode) {
            updateState { it.copy(message = "Not available in preview mode. Please login/register.", isError = true) }
            return
        }
        val trimmed = message.trim()
        if (trimmed.isBlank()) {
            updateState { it.copy(message = "Please enter details before submitting.", isError = true) }
            return
        }
        viewModelScope.launch {
            runCatching {
                val session = authRepository.currentSession() ?: error("Session expired. Please sign in.")
                userRepository.submitAppIssue(
                    uid = session.uid,
                    type = type,
                    message = trimmed,
                    page = page,
                    logs = AppDiagnostics.snapshot()
                )
            }.onSuccess {
                updateState {
                    it.copy(
                        message = if (type == "crash") "Crash report sent with diagnostic logs." else "Feedback sent with diagnostics.",
                        isError = false
                    )
                }
            }.onFailure { err ->
                AppDiagnostics.error("Issue submit failed: ${err.message}", page = "profile")
                updateState {
                    it.copy(
                        message = err.message ?: "Failed to submit report.",
                        isError = true
                    )
                }
            }
        }
    }

    private inline fun updateState(transform: (ProfileUiState) -> ProfileUiState) {
        _uiState.value = transform(_uiState.value)
    }
}
