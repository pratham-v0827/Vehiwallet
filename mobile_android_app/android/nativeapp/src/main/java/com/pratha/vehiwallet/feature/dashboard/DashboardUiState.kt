package com.pratha.vehiwallet.feature.dashboard

import com.pratha.vehiwallet.domain.model.DashboardStats
import com.pratha.vehiwallet.domain.model.FuelLog

data class DashboardUiState(
    val isLoading: Boolean = true,
    val userName: String = "User",
    val email: String = "",
    val fuelType: String = "",
    val logs: List<FuelLog> = emptyList(),
    val stats: DashboardStats = DashboardStats(),
    val odometerReading: String = "",
    val fuelVolume: String = "",
    val fuelPrice: String = "",
    val fuelTotalCost: String = "",
    val location: String = "",
    val notes: String = "",
    val message: String? = null,
    val isError: Boolean = false,
    val forceLogout: Boolean = false
)
