package com.pratha.vehiwallet.domain.repository

import com.pratha.vehiwallet.domain.model.UserProfile

interface UserRepository {
    suspend fun getUserProfile(uid: String): UserProfile?
    suspend fun upsertUserProfile(profile: UserProfile)
    suspend fun updateAppActivity(
        uid: String,
        source: String,
        installId: String,
        deviceSummary: String,
        deviceModel: String,
        userAgent: String = ""
    )
    suspend fun updateAppLocation(uid: String, locationLabel: String)
    suspend fun submitAppIssue(
        uid: String,
        type: String,
        message: String,
        page: String,
        logs: List<Map<String, Any>>
    )
    suspend fun updateUserStatus(uid: String, status: String)
    suspend fun deleteUserProfile(uid: String)
    suspend fun getAllUsers(): List<UserProfile>
}
