package com.pratha.vehiwallet.domain.model

data class UserProfile(
    val uid: String,
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val gender: String = "",
    val vehicleType: String = "",
    val vehicleModel: String = "",
    val fuelType: String = "",
    val registrationNumber: String = "",
    val status: String = "active"
)
