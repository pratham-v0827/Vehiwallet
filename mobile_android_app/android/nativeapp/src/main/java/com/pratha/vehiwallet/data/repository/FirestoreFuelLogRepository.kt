package com.pratha.vehiwallet.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.pratha.vehiwallet.core.common.AppConstants
import com.pratha.vehiwallet.domain.model.FuelLog
import com.pratha.vehiwallet.domain.model.FuelLogInput
import com.pratha.vehiwallet.domain.repository.FuelLogRepository
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.tasks.await

@Singleton
class FirestoreFuelLogRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : FuelLogRepository {

    override suspend fun getFuelLogsForUser(uid: String): List<FuelLog> {
        val snap = firestore.collection(AppConstants.Collections.FUEL_LOGS)
            .whereEqualTo("uid", uid)
            .get()
            .await()
        return snap.documents.mapNotNull { it.toFuelLog() }.sortedByDescending { it.dateMillis }
    }

    override suspend fun getAllFuelLogs(): List<FuelLog> {
        val snap = firestore.collection(AppConstants.Collections.FUEL_LOGS)
            .get()
            .await()
        return snap.documents.mapNotNull { it.toFuelLog() }.sortedByDescending { it.dateMillis }
    }

    override suspend fun addFuelLog(uid: String, userEmail: String, userName: String, input: FuelLogInput): FuelLog {
        val ref = firestore.collection(AppConstants.Collections.FUEL_LOGS).document()
        val data = buildFuelLogPayload(
            uid = uid,
            userEmail = userEmail,
            userName = userName,
            input = input
        )
        ref.set(data).await()
        return FuelLog(
            id = ref.id,
            uid = uid,
            userName = userName,
            userEmail = userEmail,
            stationName = input.stationName,
            odometerReading = input.odometerReading,
            fuelVolume = input.fuelVolume,
            fuelPrice = input.fuelPrice,
            fuelTotalCost = input.fuelTotalCost,
            fuelType = input.fuelType,
            location = input.location,
            notes = input.notes,
            fullTank = input.fullTank,
            meterLevel = input.meterLevel,
            meterLevelAfter = input.meterLevelAfter,
            mileageMethod = input.mileageMethod,
            gaugeTriggerLevel = input.gaugeTriggerLevel,
            gaugeTriggerEnabled = input.gaugeTriggerEnabled,
            mileageValue = input.mileageValue,
            dateMillis = input.dateMillis
        )
    }

    override suspend fun updateFuelLog(
        logId: String,
        uid: String,
        userEmail: String,
        userName: String,
        input: FuelLogInput
    ) {
        val data = buildFuelLogPayload(
            uid = uid,
            userEmail = userEmail,
            userName = userName,
            input = input
        )
        firestore.collection(AppConstants.Collections.FUEL_LOGS)
            .document(logId)
            .set(data, SetOptions.merge())
            .await()
    }

    override suspend fun upsertFuelLogs(logs: List<FuelLog>) {
        if (logs.isEmpty()) return
        val batch = firestore.batch()
        val collection = firestore.collection(AppConstants.Collections.FUEL_LOGS)
        logs.forEach { log ->
            batch.set(
                collection.document(log.id),
                mapOf(
                    "uid" to log.uid,
                    "user_email" to log.userEmail,
                    "user_name" to log.userName,
                    "station_name" to log.stationName,
                    "odometer_reading" to log.odometerReading,
                    "fuel_volume" to log.fuelVolume,
                    "fuel_price" to log.fuelPrice,
                    "fuel_total_cost" to log.fuelTotalCost,
                    "fuel_type" to log.fuelType,
                    "location" to log.location,
                    "notes" to log.notes,
                    "full_tank" to log.fullTank,
                    "meter_level" to log.meterLevel,
                    "meter_level_after" to log.meterLevelAfter,
                    "mileage_method" to log.mileageMethod,
                    "gauge_trigger_level" to log.gaugeTriggerLevel,
                    "gauge_trigger_enabled" to log.gaugeTriggerEnabled,
                    "mileage_value" to log.mileageValue,
                    "date" to Timestamp(Date(log.dateMillis))
                ),
                SetOptions.merge()
            )
        }
        batch.commit().await()
    }

    override suspend fun deleteFuelLog(logId: String) {
        firestore.collection(AppConstants.Collections.FUEL_LOGS).document(logId).delete().await()
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.toFuelLog(): FuelLog? {
        val methodRaw = (getString("mileage_method") ?: "full_tank").lowercase().trim()
        val mileageMethod = if (methodRaw == "gauge") "gauge" else "full_tank"
        return FuelLog(
            id = id,
            uid = getString("uid") ?: return null,
            userName = getString("user_name").orEmpty(),
            userEmail = getString("user_email").orEmpty(),
            stationName = getString("station_name").orEmpty().ifBlank { getString("location").orEmpty() },
            odometerReading = getDoubleSafely("odometer_reading") ?: 0.0,
            fuelVolume = getDoubleSafely("fuel_volume") ?: 0.0,
            fuelPrice = getDoubleSafely("fuel_price") ?: 0.0,
            fuelTotalCost = getDoubleSafely("fuel_total_cost") ?: 0.0,
            fuelType = getString("fuel_type").orEmpty(),
            location = getString("location").orEmpty(),
            notes = getString("notes").orEmpty(),
            fullTank = getBoolean("full_tank") == true,
            meterLevel = getIntSafely("meter_level"),
            meterLevelAfter = getIntSafely("meter_level_after"),
            mileageMethod = mileageMethod,
            gaugeTriggerLevel = getIntSafely("gauge_trigger_level"),
            gaugeTriggerEnabled = getBoolean("gauge_trigger_enabled"),
            mileageValue = getDoubleSafely("mileage_value"),
            dateMillis = getTimestamp("date")?.toDate()?.time ?: 0L
        )
    }

    private fun buildFuelLogPayload(
        uid: String,
        userEmail: String,
        userName: String,
        input: FuelLogInput
    ) = hashMapOf(
        "uid" to uid,
        "user_email" to userEmail,
        "user_name" to userName,
        "station_name" to input.stationName,
        "odometer_reading" to input.odometerReading,
        "fuel_volume" to input.fuelVolume,
        "fuel_price" to input.fuelPrice,
        "fuel_total_cost" to input.fuelTotalCost,
        "fuel_type" to input.fuelType,
        "location" to input.location,
        "notes" to input.notes,
        "full_tank" to input.fullTank,
        "meter_level" to input.meterLevel,
        "meter_level_after" to input.meterLevelAfter,
        "mileage_method" to input.mileageMethod,
        "gauge_trigger_level" to input.gaugeTriggerLevel,
        "gauge_trigger_enabled" to input.gaugeTriggerEnabled,
        "mileage_value" to input.mileageValue,
        "date" to Timestamp(Date(input.dateMillis))
    )

    private fun com.google.firebase.firestore.DocumentSnapshot.getDoubleSafely(field: String): Double? {
        val value = get(field) ?: return null
        return when (value) {
            is Number -> value.toDouble()
            is String -> value.toDoubleOrNull()
            else -> null
        }
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.getIntSafely(field: String): Int? {
        val value = get(field) ?: return null
        return when (value) {
            is Number -> value.toInt()
            is String -> value.toIntOrNull()
            else -> null
        }
    }
}
