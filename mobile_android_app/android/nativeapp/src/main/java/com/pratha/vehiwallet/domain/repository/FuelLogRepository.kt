package com.pratha.vehiwallet.domain.repository

import com.pratha.vehiwallet.domain.model.FuelLog
import com.pratha.vehiwallet.domain.model.FuelLogInput

interface FuelLogRepository {
    suspend fun getFuelLogsForUser(uid: String): List<FuelLog>
    suspend fun getAllFuelLogs(): List<FuelLog>
    suspend fun addFuelLog(uid: String, userEmail: String, userName: String, input: FuelLogInput): FuelLog
    suspend fun updateFuelLog(logId: String, uid: String, userEmail: String, userName: String, input: FuelLogInput)
    suspend fun upsertFuelLogs(logs: List<FuelLog>)
    suspend fun deleteFuelLog(logId: String)

    /** Fetch current history and atomically save the entry and changed derived mileage. */
    suspend fun saveFuelLogAndRecalculate(
        uid: String, userEmail: String, userName: String, input: FuelLogInput,
        logId: String? = null, defaultGaugeTrigger: Int = 1, defaultGaugeEnabled: Boolean = true
    ): List<FuelLog>
}
