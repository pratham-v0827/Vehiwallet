package com.pratha.vehiwallet.feature.auth

enum class AuthMode {
    LOGIN,
    REGISTER,
    RESET
}

enum class AuthSuccessRoute {
    DASHBOARD,
    ADMIN
}

data class AuthUiState(
    val mode: AuthMode = AuthMode.LOGIN,
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val gender: String = "",
    val vehicleType: String = "",
    val vehicleModel: String = "",
    val fuelType: String = "",
    val registrationNumber: String = "",
    val rememberMe: Boolean = true,
    val isLoading: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
    val successRoute: AuthSuccessRoute? = null
)
