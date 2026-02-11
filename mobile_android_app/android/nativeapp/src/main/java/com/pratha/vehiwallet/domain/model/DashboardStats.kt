package com.pratha.vehiwallet.domain.model

data class DashboardStats(
    val totalLiters: Double = 0.0,
    val totalSpend: Double = 0.0,
    val avgPrice: Double = 0.0,
    val lastOdometer: Double = 0.0,
    val logCount: Int = 0
)
