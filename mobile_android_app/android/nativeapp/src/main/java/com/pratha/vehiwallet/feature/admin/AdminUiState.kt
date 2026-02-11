package com.pratha.vehiwallet.feature.admin

import com.pratha.vehiwallet.domain.model.FuelLog
import com.pratha.vehiwallet.domain.model.UserProfile

data class AdminUiState(
    val isLoading: Boolean = true,
    val users: List<UserProfile> = emptyList(),
    val logs: List<FuelLog> = emptyList(),
    val createFirstName: String = "",
    val createLastName: String = "",
    val createEmail: String = "",
    val createPassword: String = "",
    val message: String? = null,
    val isError: Boolean = false,
    val forceLogout: Boolean = false
)
