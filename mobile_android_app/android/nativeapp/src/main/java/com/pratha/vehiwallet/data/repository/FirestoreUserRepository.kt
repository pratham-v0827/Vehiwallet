package com.pratha.vehiwallet.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.pratha.vehiwallet.core.common.AppConstants
import com.pratha.vehiwallet.domain.model.UserProfile
import com.pratha.vehiwallet.domain.repository.UserRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.tasks.await
import java.util.Locale

@Singleton
class FirestoreUserRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : UserRepository {

    override suspend fun getUserProfile(uid: String): UserProfile? {
        val snap = firestore.collection(AppConstants.Collections.USERS).document(uid).get().await()
        return if (snap.exists()) snap.toUserProfile(uid) else null
    }

    override suspend fun upsertUserProfile(profile: UserProfile) {
        val map = hashMapOf(
            "first_name" to profile.firstName,
            "last_name" to profile.lastName,
            "email" to profile.email,
            "gender" to profile.gender,
            "vehicle_type" to profile.vehicleType,
            "vehicle_model" to profile.vehicleModel,
            "fuel_type" to profile.fuelType,
            "registration_number" to profile.registrationNumber,
            "mileage_method" to profile.mileageMethod,
            "fuel_gauge_trigger" to profile.fuelGaugeTrigger,
            "gauge_trigger_enabled" to profile.gaugeTriggerEnabled,
            "status" to profile.status,
            "updatedAt" to Timestamp.now()
        )
        firestore.collection(AppConstants.Collections.USERS).document(profile.uid).set(map).await()
    }

    override suspend fun updateUserStatus(uid: String, status: String) {
        firestore.collection(AppConstants.Collections.USERS).document(uid)
            .update(mapOf("status" to status, "updatedAt" to Timestamp.now()))
            .await()
    }

    override suspend fun deleteUserProfile(uid: String) {
        firestore.collection(AppConstants.Collections.USERS).document(uid).delete().await()
    }

    override suspend fun getAllUsers(): List<UserProfile> {
        val snap = firestore.collection(AppConstants.Collections.USERS).get().await()
        return snap.documents.map { it.toUserProfile(it.id) }
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.toUserProfile(uid: String): UserProfile {
        val method = (getString("mileage_method") ?: "full_tank").lowercase(Locale.ROOT).trim()
        val normalizedMethod = if (method == "gauge") "gauge" else "full_tank"
        return UserProfile(
            uid = uid,
            firstName = getString("first_name").orEmpty(),
            lastName = getString("last_name").orEmpty(),
            email = getString("email").orEmpty(),
            gender = getString("gender").orEmpty(),
            vehicleType = getString("vehicle_type").orEmpty(),
            vehicleModel = getString("vehicle_model").orEmpty(),
            fuelType = getString("fuel_type").orEmpty(),
            registrationNumber = getString("registration_number").orEmpty(),
            mileageMethod = normalizedMethod,
            fuelGaugeTrigger = getIntSafely("fuel_gauge_trigger") ?: 1,
            gaugeTriggerEnabled = getBoolean("gauge_trigger_enabled") != false,
            status = getString("status") ?: "active"
        )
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
