package com.pratha.vehiwallet.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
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
            "preview_mode" to profile.previewMode,
            "updatedAt" to Timestamp.now()
        )
        firestore.collection(AppConstants.Collections.USERS).document(profile.uid).set(map, SetOptions.merge()).await()
    }

    override suspend fun updateAppActivity(
        uid: String,
        source: String,
        installId: String,
        deviceSummary: String,
        deviceModel: String,
        userAgent: String
    ) {
        val now = Timestamp.now()
        val patch = hashMapOf<String, Any>(
            "app_last_active_at" to now,
            "app_last_active_source" to source,
            "app_install_id" to installId,
            "app_device_summary" to deviceSummary,
            "app_device_model" to deviceModel,
            "app_user_agent" to userAgent,
            "updatedAt" to now
        )
        if (source == "app") {
            patch["app_last_active_app_at"] = now
        } else {
            patch["app_last_active_web_at"] = now
        }
        firestore.collection(AppConstants.Collections.USERS).document(uid).set(patch, SetOptions.merge()).await()
    }

    override suspend fun updateAppLocation(uid: String, locationLabel: String) {
        firestore.collection(AppConstants.Collections.USERS).document(uid)
            .set(
                mapOf(
                    "app_last_location_label" to locationLabel,
                    "updatedAt" to Timestamp.now()
                ),
                SetOptions.merge()
            )
            .await()
    }

    override suspend fun submitAppIssue(
        uid: String,
        type: String,
        message: String,
        page: String,
        logs: List<Map<String, Any>>
    ) {
        val field = if (type == "crash") "app_crash_reports" else "app_feedback_reports"
        val report = hashMapOf<String, Any>(
            "type" to type,
            "message" to message.take(1200),
            "page" to page.take(120),
            "reportedAt" to Timestamp.now(),
            "severity" to if (type == "crash") "critical" else "info",
            "logs" to logs.takeLast(30)
        )
        firestore.collection(AppConstants.Collections.USERS).document(uid)
            .set(
                mapOf(
                    field to FieldValue.arrayUnion(report),
                    "updatedAt" to Timestamp.now()
                ),
                SetOptions.merge()
            )
            .await()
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
            status = getString("status") ?: "active",
            previewMode = isPreviewAccount(get("preview_mode"), getString("email"))
        )
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.getIntSafely(field: String): Int? = firestoreInt(get(field))
}

/**
 * Preview Mode is the shared demo account. Match the web client and firestore.rules, which
 * identify it by its email: the `preview_mode` flag alone is not enough, because a profile
 * saved without it would otherwise show write actions that the rules then reject.
 */
internal fun isPreviewAccount(previewFlag: Any?, email: String?, previewEmail: String = AppConstants.PREVIEW_EMAIL): Boolean =
    previewFlag == true ||
        (previewEmail.isNotBlank() && email?.trim()?.equals(previewEmail.trim(), ignoreCase = true) == true)
