package com.pratha.vehiwallet.navigation

data class RootUiState(
    val isLoading: Boolean = true,
    val destination: AppRoute = AppRoute.Auth
)
