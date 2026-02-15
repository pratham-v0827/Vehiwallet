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

    private fun com.google.firebase.firestore.DocumentSnapshot.toServiceLog(): ServiceLog? {
        return ServiceLog(
            id = id,
            uid = getString("uid") ?: return null,
            stationName = getString("station_name").orEmpty(),
            odometer = getDouble("odometer") ?: 0.0,
            amount = getDouble("amount") ?: 0.0,
            notes = getString("notes").orEmpty(),
            dateMillis = getTimestamp("date")?.toDate()?.time ?: 0L
        )
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.toOtherCharge(): OtherCharge? {
        return OtherCharge(
            id = id,
            uid = getString("uid") ?: return null,
            categoryName = getString("category_name").orEmpty(),
            amount = getDouble("amount") ?: 0.0,
            notes = getString("notes").orEmpty(),
            dateMillis = getTimestamp("date")?.toDate()?.time ?: 0L
        )
    }
}
