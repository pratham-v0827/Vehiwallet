package com.pratha.vehiwallet.domain.model

data class FuelLog(
    val id: String,
    val uid: String,
    val userName: String,
    val userEmail: String,
    val odometerReading: Double,
    val fuelVolume: Double,
    val fuelPrice: Double,
    val fuelTotalCost: Double,
    val fuelType: String,
    val location: String,
    val notes: String,
    val fullTank: Boolean,
    val meterLevel: Int?,
    val mileageMethod: String,
    val mileageValue: Double?,
    val dateMillis: Long
)
