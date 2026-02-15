package com.pratha.vehiwallet.domain.model

data class DashboardStats(
    val totalLiters: Double = 0.0,
    val fuelSpend: Double = 0.0,
    val serviceSpend: Double = 0.0,
    val otherSpend: Double = 0.0,
    val totalSpend: Double = 0.0,
    val avgPrice: Double = 0.0,
    val lastOdometer: Double = 0.0,
    val latestMileage: Double? = null,
    val averageMileage: Double? = null,
    val fuelLogCount: Int = 0,
    val serviceLogCount: Int = 0,
    val otherLogCount: Int = 0,
    val lastMeterLevel: Int? = null
)
