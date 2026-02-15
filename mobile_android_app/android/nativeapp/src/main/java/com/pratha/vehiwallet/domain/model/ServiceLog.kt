package com.pratha.vehiwallet.domain.model

data class ServiceLog(
    val id: String,
    val uid: String,
    val stationName: String,
    val odometer: Double,
    val amount: Double,
    val notes: String,
    val dateMillis: Long
)
