package com.pratha.vehiwallet.domain.repository

interface AdminRepository {
    suspend fun createUserByAdmin(email: String, password: String): String
}
