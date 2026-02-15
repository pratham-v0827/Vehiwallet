package com.pratha.vehiwallet.domain.model

data class OtherCharge(
    val id: String,
    val uid: String,
    val categoryName: String,
    val amount: Double,
    val notes: String,
    val dateMillis: Long
)
