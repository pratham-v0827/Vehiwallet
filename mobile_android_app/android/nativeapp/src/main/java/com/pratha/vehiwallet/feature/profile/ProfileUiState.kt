package com.pratha.vehiwallet.feature.profile

data class ProfileUiState(
    val isLoading: Boolean = true,
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val gender: String = "",
    val vehicleType: String = "",
    val vehicleModel: String = "",
    val fuelType: String = "",
    val registrationNumber: String = "",
    val status: String = "active",
    val message: String? = null,
    val isError: Boolean = false,
    val forceLogout: Boolean = false
)
