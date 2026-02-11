package com.pratha.vehiwallet.data.repository

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.pratha.vehiwallet.domain.repository.AdminRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.tasks.await

@Singleton
class FirebaseAdminRepository @Inject constructor(
    @ApplicationContext context: Context
) : AdminRepository {

    private val secondaryAuth: FirebaseAuth

    init {
        val primary = FirebaseApp.getInstance()
        val secondary = FirebaseApp.getApps(context).firstOrNull { it.name == "admin-secondary" }
            ?: FirebaseApp.initializeApp(context, primary.options, "admin-secondary")
        secondaryAuth = FirebaseAuth.getInstance(secondary)
    }

    override suspend fun createUserByAdmin(email: String, password: String): String {
        val result = secondaryAuth.createUserWithEmailAndPassword(email, password).await()
        val uid = result.user?.uid ?: error("User UID missing")
        secondaryAuth.signOut()
        return uid
    }
}
