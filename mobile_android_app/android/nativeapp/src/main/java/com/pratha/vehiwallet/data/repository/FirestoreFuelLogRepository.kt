package com.pratha.vehiwallet.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.pratha.vehiwallet.core.common.AppConstants
import com.pratha.vehiwallet.domain.model.FuelLog
import com.pratha.vehiwallet.domain.model.FuelLogInput
import com.pratha.vehiwallet.domain.repository.FuelLogRepository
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

    override suspend fun addFuelLog(uid: String, userEmail: String, userName: String, input: FuelLogInput) {
        val data = hashMapOf(
            "uid" to uid,
            "user_email" to userEmail,
            "user_name" to userName,
            "odometer_reading" to input.odometerReading,
            "fuel_volume" to input.fuelVolume,
            "fuel_price" to input.fuelPrice,
            "fuel_total_cost" to input.fuelTotalCost,
            "fuel_type" to input.fuelType,
            "location" to input.location,
            "notes" to input.notes,
            "full_tank" to input.fullTank,
            "meter_level" to input.meterLevel,
            "mileage_method" to input.mileageMethod,
            "mileage_value" to input.mileageValue,
            "date" to Timestamp.now()
        )
        firestore.collection(AppConstants.Collections.FUEL_LOGS).add(data).await()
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
            odometerReading = getDoubleSafely("odometer_reading") ?: 0.0,
            fuelVolume = getDoubleSafely("fuel_volume") ?: 0.0,
            fuelPrice = getDoubleSafely("fuel_price") ?: 0.0,
            fuelTotalCost = getDoubleSafely("fuel_total_cost") ?: 0.0,
            fuelType = getString("fuel_type").orEmpty(),
            location = getString("location").orEmpty(),
            notes = getString("notes").orEmpty(),
            fullTank = getBoolean("full_tank") == true,
            meterLevel = getIntSafely("meter_level"),
            mileageMethod = mileageMethod,
            mileageValue = getDoubleSafely("mileage_value"),
            dateMillis = getTimestamp("date")?.toDate()?.time ?: 0L
        )
    }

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
