package com.pratha.vehiwallet.domain.repository

import com.pratha.vehiwallet.domain.model.OtherCharge
import com.pratha.vehiwallet.domain.model.OtherChargeInput
import com.pratha.vehiwallet.domain.model.ServiceInput
import com.pratha.vehiwallet.domain.model.ServiceLog

interface ExpenseRepository {
    suspend fun getServiceLogsForUser(uid: String): List<ServiceLog>
    suspend fun addServiceLog(uid: String, userEmail: String, input: ServiceInput)

    suspend fun getOtherChargesForUser(uid: String): List<OtherCharge>
    suspend fun addOtherCharge(uid: String, userEmail: String, input: OtherChargeInput)
}
