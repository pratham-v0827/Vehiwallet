package com.pratha.vehiwallet.domain.repository

import com.pratha.vehiwallet.domain.model.UserSession

interface AuthRepository {
    suspend fun signIn(email: String, password: String): UserSession
    suspend fun register(email: String, password: String): UserSession
    suspend fun sendPasswordReset(email: String)
    suspend fun isRegisteredEmail(email: String): Boolean
    suspend fun signOut()
    fun currentSession(): UserSession?
}
