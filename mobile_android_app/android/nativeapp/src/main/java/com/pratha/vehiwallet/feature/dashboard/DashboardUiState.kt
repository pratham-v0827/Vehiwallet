package com.pratha.vehiwallet.feature.dashboard

import com.pratha.vehiwallet.domain.model.DashboardStats
import com.pratha.vehiwallet.domain.model.FuelLog
import com.pratha.vehiwallet.domain.model.OtherCharge
import com.pratha.vehiwallet.domain.model.ServiceLog

data class DashboardUiState(
    val isLoading: Boolean = true,
    val userName: String = "User",
    val email: String = "",
    val fuelType: String = "",
    val fuelLogs: List<FuelLog> = emptyList(),
    val serviceLogs: List<ServiceLog> = emptyList(),
    val otherCharges: List<OtherCharge> = emptyList(),
    val stats: DashboardStats = DashboardStats(),

    val odometerReading: String = "",
    val fuelVolume: String = "",
    val fuelPrice: String = "",
    val fuelTotalCost: String = "",
    val location: String = "",
    val notes: String = "",
    val fullTank: Boolean = false,
    val meterLevel: String = "",

    val serviceStation: String = "",
    val serviceOdometer: String = "",
    val serviceAmount: String = "",
    val serviceNotes: String = "",

    val otherCategory: String = "",
    val otherAmount: String = "",
    val otherNotes: String = "",

    val message: String? = null,
    val isError: Boolean = false,
    val forceLogout: Boolean = false
)
