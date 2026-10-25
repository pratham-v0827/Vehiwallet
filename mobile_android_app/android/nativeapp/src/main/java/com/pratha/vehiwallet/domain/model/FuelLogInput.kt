package com.pratha.vehiwallet.domain.model

data class FuelLogInput(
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
