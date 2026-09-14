package com.pratha.vehiwallet.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.pratha.vehiwallet.core.common.AppConstants
import com.pratha.vehiwallet.domain.model.FuelLog
import com.pratha.vehiwallet.domain.model.FuelLogFormPolicy
import com.pratha.vehiwallet.domain.model.FuelLogInput
import com.pratha.vehiwallet.domain.repository.FuelLogRepository
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

@Singleton
class FirestoreFuelLogRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : FuelLogRepository {
    private val writeMutex = Mutex()
    private val collection get() = firestore.collection(AppConstants.Collections.FUEL_LOGS)

    override suspend fun getFuelLogsForUser(uid: String): List<FuelLog> = collection
        .whereEqualTo("uid", uid).get().await().documents.mapNotNull { it.toFuelLog() }.sortedByDescending { it.dateMillis }

    override suspend fun getAllFuelLogs(): List<FuelLog> = collection
        .get().await().documents.mapNotNull { it.toFuelLog() }.sortedByDescending { it.dateMillis }

    override suspend fun saveFuelLogAndRecalculate(
        uid: String, userEmail: String, userName: String, input: FuelLogInput,
        logId: String?, defaultGaugeTrigger: Int, defaultGaugeEnabled: Boolean
    ): List<FuelLog> = save(uid, userEmail, userName, input, logId, defaultGaugeTrigger, defaultGaugeEnabled).second

    override suspend fun addFuelLog(uid: String, userEmail: String, userName: String, input: FuelLogInput): FuelLog =
        save(uid, userEmail, userName, input, null, input.gaugeTriggerLevel ?: 1, input.gaugeTriggerEnabled != false).first

    override suspend fun updateFuelLog(logId: String, uid: String, userEmail: String, userName: String, input: FuelLogInput) {
        save(uid, userEmail, userName, input, logId, input.gaugeTriggerLevel ?: 1, input.gaugeTriggerEnabled != false)
    }

    private suspend fun save(
        uid: String, userEmail: String, userName: String, input: FuelLogInput,
        logId: String?, defaultGaugeTrigger: Int, defaultGaugeEnabled: Boolean
    ): Pair<FuelLog, List<FuelLog>> = writeMutex.withLock {
        require(listOf(input.odometerReading, input.fuelVolume, input.fuelPrice, input.fuelTotalCost).all { it.isFinite() && it > 0 }) {
            "Fuel values must be finite and greater than zero."
        }
        // A server read avoids recalculating from a stale dashboard or offline cache.
        // The batch is atomic; concurrent writes from other devices still require server-side serialization.
        val current = collection.whereEqualTo("uid", uid).get(Source.SERVER).await()
            .documents.mapNotNull { it.toFuelLog() }
        val original = logId?.let { id -> current.find { it.id == id } ?: error("Fuel log no longer exists or belongs to another user.") }
        val ref = collection.document(logId ?: collection.document().id)
        val entry = if (original != null) FuelLogFormPolicy.applyEdit(original, input) else FuelLog(
            id = ref.id, uid = uid, userName = userName, userEmail = userEmail,
            stationName = input.stationName, odometerReading = input.odometerReading,
            fuelVolume = input.fuelVolume, fuelPrice = input.fuelPrice, fuelTotalCost = input.fuelTotalCost,
            fuelType = input.fuelType, location = input.location, notes = input.notes, fullTank = input.fullTank,
            meterLevel = input.meterLevel, meterLevelAfter = input.meterLevelAfter, mileageMethod = input.mileageMethod,
            gaugeTriggerLevel = input.gaugeTriggerLevel, gaugeTriggerEnabled = input.gaugeTriggerEnabled,
            mileageValue = null, dateMillis = input.dateMillis
        )
        val plan = FuelLogFormPolicy.planSave(current, entry, defaultGaugeTrigger, defaultGaugeEnabled)
        require(plan.mileageChanges.size + 1 <= 500) { "Too many affected fuel logs to save atomically. Please contact support." }
        val batch = firestore.batch()
        if (original == null) {
            batch.set(ref, fuelLogEditableFields(plan.entry) + mapOf(
                "uid" to uid, "user_email" to userEmail, "user_name" to userName,
                "meter_level_after" to entry.meterLevelAfter, "mileage_method" to entry.mileageMethod,
                "gauge_trigger_level" to entry.gaugeTriggerLevel, "gauge_trigger_enabled" to entry.gaugeTriggerEnabled
            ))
        } else {
            // update fails the entire batch if this entry was deleted during the read.
            // Unknown fields and legacy settings are absent from the patch.
            batch.update(ref, fuelLogEditableFields(plan.entry))
        }
        plan.mileageChanges.forEach { log -> batch.update(collection.document(log.id), fuelLogMileageFields(log)) }
        batch.commit().await()
        plan.entry to plan.logs
    }

    /** Legacy callers use this only to persist derived mileage, never to rewrite full records. */
    override suspend fun upsertFuelLogs(logs: List<FuelLog>) = writeMutex.withLock {
        if (logs.isEmpty()) return@withLock
        val changes = logs.groupBy { it.uid }.flatMap { (uid, requested) ->
            val current = collection.whereEqualTo("uid", uid).get(Source.SERVER).await().documents
                .mapNotNull { it.toFuelLog() }.associateBy { it.id }
            requested.filter { log -> current[log.id]?.let { it.mileageValue != log.mileageValue } == true }
        }
        require(changes.size <= 500) { "Too many mileage updates for one atomic batch." }
        if (changes.isEmpty()) return@withLock
        val batch = firestore.batch()
        changes.forEach { log -> batch.update(collection.document(log.id), fuelLogMileageFields(log)) }
        batch.commit().await()
    }

    override suspend fun deleteFuelLog(logId: String) {
        collection.document(logId).delete().await()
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
            odometerReading = getDoubleSafely("odometer_reading") ?: Double.NaN,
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

internal fun fuelLogMileageFields(log: FuelLog): Map<String, Any?> = mapOf("mileage_value" to log.mileageValue)

internal fun fuelLogEditableFields(log: FuelLog): Map<String, Any?> = mapOf(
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
    "mileage_value" to log.mileageValue,
    "date" to Timestamp(Date(log.dateMillis))
)
