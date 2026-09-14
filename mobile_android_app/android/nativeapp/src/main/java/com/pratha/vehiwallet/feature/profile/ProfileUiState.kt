package com.pratha.vehiwallet.feature.profile

data class ProfileUiState(
    val isLoading: Boolean = true,
    val isSecurityBusy: Boolean = false,
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val gender: String = "",
    val vehicleType: String = "",
    val vehicleModel: String = "",
    val fuelType: String = "",
    val registrationNumber: String = "",
    val mileageMethod: String = "full_tank",
    val fuelGaugeTrigger: String = "1",
    val gaugeTriggerEnabled: Boolean = true,
    val status: String = "active",
    val isPreviewMode: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
    val forceLogout: Boolean = false
)
