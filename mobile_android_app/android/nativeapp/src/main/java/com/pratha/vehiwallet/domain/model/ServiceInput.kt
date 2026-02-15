package com.pratha.vehiwallet.domain.model

data class ServiceInput(
    val stationName: String,
    val odometer: Double,
    val amount: Double,
    val notes: String
)
