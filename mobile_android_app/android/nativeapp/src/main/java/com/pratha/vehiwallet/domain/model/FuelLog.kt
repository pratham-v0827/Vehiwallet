package com.pratha.vehiwallet.domain.model

data class FuelLog(
    val id: String,
    val uid: String,
    val userName: String,
    val userEmail: String,
    val stationName: String,
    val odometerReading: Double,
    val fuelVolume: Double,
    val fuelPrice: Double,
    val fuelTotalCost: Double,
    val fuelType: String,
    val location: String,
    val notes: String,
    val fullTank: Boolean,
    val meterLevel: Int?,
    val meterLevelAfter: Int?,
    val mileageMethod: String,
    val gaugeTriggerLevel: Int?,
    val gaugeTriggerEnabled: Boolean?,
    val mileageValue: Double?,
    val dateMillis: Long,
    // Structured station location (1.4.0+). Absent on older records; never fabricated.
    val stationAddress: String = "",
    val stationArea: String = "",
    val stationCity: String = "",
    val stationState: String = "",
    val stationPincode: String = "",
    val stationLatitude: Double? = null,
    val stationLongitude: Double? = null,
    val locationAccuracyMeters: Double? = null,
    val stationOsmId: String = ""
)
