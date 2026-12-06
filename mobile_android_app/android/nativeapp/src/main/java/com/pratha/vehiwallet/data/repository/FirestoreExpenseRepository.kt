package com.pratha.vehiwallet.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.pratha.vehiwallet.core.common.AppConstants
import com.pratha.vehiwallet.domain.model.OtherCharge
import com.pratha.vehiwallet.domain.model.OtherChargeInput
import com.pratha.vehiwallet.domain.model.ServiceInput
import com.pratha.vehiwallet.domain.model.ServiceLog
import com.pratha.vehiwallet.domain.repository.ExpenseRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.tasks.await

@Singleton
class FirestoreExpenseRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : ExpenseRepository {

    override suspend fun getServiceLogsForUser(uid: String): List<ServiceLog> {
        val snap = firestore.collection(AppConstants.Collections.SERVICE_LOGS)
            .whereEqualTo("uid", uid)
            .get()
            .await()
        return snap.documents.mapNotNull { it.toServiceLog() }.sortedByDescending { it.dateMillis }
    }

    override suspend fun addServiceLog(uid: String, userEmail: String, input: ServiceInput) {
        val data = hashMapOf(
            "uid" to uid,
            "user_email" to userEmail,
            "station_name" to input.stationName,
            "odometer" to input.odometer,
            "amount" to input.amount,
            "notes" to input.notes,
            "date" to Timestamp.now()
        )
        firestore.collection(AppConstants.Collections.SERVICE_LOGS).add(data).await()
    }

    override suspend fun getOtherChargesForUser(uid: String): List<OtherCharge> {
        val snap = firestore.collection(AppConstants.Collections.OTHER_CHARGES)
            .whereEqualTo("uid", uid)
            .get()
            .await()
        return snap.documents.mapNotNull { it.toOtherCharge() }.sortedByDescending { it.dateMillis }
    }

    override suspend fun addOtherCharge(uid: String, userEmail: String, input: OtherChargeInput) {
        val data = hashMapOf(
            "uid" to uid,
            "user_email" to userEmail,
            "category_name" to input.categoryName,
            "amount" to input.amount,
            "notes" to input.notes,
            "date" to Timestamp.now()
        )
        firestore.collection(AppConstants.Collections.OTHER_CHARGES).add(data).await()
    }

    // Type-tolerant: one legacy document with a string amount or a text date must not
    // fail the whole Home/expenses load (getDouble/getTimestamp throw on a type mismatch).
    private fun com.google.firebase.firestore.DocumentSnapshot.toServiceLog(): ServiceLog? =
        serviceLogFromFields(id, data.orEmpty())

    private fun com.google.firebase.firestore.DocumentSnapshot.toOtherCharge(): OtherCharge? =
        otherChargeFromFields(id, data.orEmpty())
}

internal fun serviceLogFromFields(id: String, fields: Map<String, Any?>): ServiceLog? {
    val uid = (fields["uid"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    return ServiceLog(
        id = id,
        uid = uid,
        stationName = firestoreString(fields["station_name"]),
        odometer = firestoreDouble(fields["odometer"]) ?: 0.0,
        amount = firestoreDouble(fields["amount"]) ?: 0.0,
        notes = firestoreString(fields["notes"]),
        dateMillis = firestoreMillis(fields["date"]) ?: firestoreMillis(fields["createdAt"]) ?: 0L
    )
}

internal fun otherChargeFromFields(id: String, fields: Map<String, Any?>): OtherCharge? {
    val uid = (fields["uid"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    return OtherCharge(
        id = id,
        uid = uid,
        categoryName = firestoreString(fields["category_name"]),
        amount = firestoreDouble(fields["amount"]) ?: 0.0,
        notes = firestoreString(fields["notes"]),
        dateMillis = firestoreMillis(fields["date"]) ?: firestoreMillis(fields["createdAt"]) ?: 0L
    )
}
