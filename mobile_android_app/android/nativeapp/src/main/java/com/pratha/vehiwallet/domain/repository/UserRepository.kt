package com.pratha.vehiwallet.domain.repository

import com.pratha.vehiwallet.domain.model.UserProfile

interface UserRepository {
    suspend fun getUserProfile(uid: String): UserProfile?
    suspend fun upsertUserProfile(profile: UserProfile)
    suspend fun updateUserStatus(uid: String, status: String)
    suspend fun deleteUserProfile(uid: String)
    suspend fun getAllUsers(): List<UserProfile>
}
