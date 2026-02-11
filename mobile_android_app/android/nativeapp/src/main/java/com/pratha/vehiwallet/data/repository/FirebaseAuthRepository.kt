package com.pratha.vehiwallet.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.pratha.vehiwallet.domain.model.UserSession
import com.pratha.vehiwallet.domain.repository.AuthRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.tasks.await

@Singleton
class FirebaseAuthRepository @Inject constructor(
    private val firebaseAuth: FirebaseAuth
) : AuthRepository {

    override suspend fun signIn(email: String, password: String): UserSession {
        val result = firebaseAuth.signInWithEmailAndPassword(email, password).await()
        val user = result.user ?: error("Authentication failed")
        return UserSession(uid = user.uid, email = user.email)
    }

    override suspend fun register(email: String, password: String): UserSession {
        val result = firebaseAuth.createUserWithEmailAndPassword(email, password).await()
        val user = result.user ?: error("Registration failed")
        return UserSession(uid = user.uid, email = user.email)
    }

    override suspend fun sendPasswordReset(email: String) {
        firebaseAuth.sendPasswordResetEmail(email).await()
    }

    override suspend fun isRegisteredEmail(email: String): Boolean {
        val methods = firebaseAuth.fetchSignInMethodsForEmail(email).await().signInMethods.orEmpty()
        return methods.isNotEmpty()
    }

    override suspend fun signOut() {
        firebaseAuth.signOut()
    }

    override fun currentSession(): UserSession? {
        val user = firebaseAuth.currentUser ?: return null
        return UserSession(uid = user.uid, email = user.email)
    }
}
