package com.pratha.vehiwallet.domain.model

data class FuelLogInput(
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
    val mileageValue: Double?
)
