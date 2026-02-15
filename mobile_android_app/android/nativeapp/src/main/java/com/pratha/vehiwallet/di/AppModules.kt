package com.pratha.vehiwallet.di

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.pratha.vehiwallet.data.repository.FirebaseAdminRepository
import com.pratha.vehiwallet.data.repository.FirebaseAuthRepository
import com.pratha.vehiwallet.data.repository.FirestoreExpenseRepository
import com.pratha.vehiwallet.data.repository.FirestoreFuelLogRepository
import com.pratha.vehiwallet.data.repository.FirestoreUserRepository
import com.pratha.vehiwallet.domain.repository.AdminRepository
import com.pratha.vehiwallet.domain.repository.AuthRepository
import com.pratha.vehiwallet.domain.repository.ExpenseRepository
import com.pratha.vehiwallet.domain.repository.FuelLogRepository
import com.pratha.vehiwallet.domain.repository.UserRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun provideFirestore(): FirebaseFirestore = FirebaseFirestore.getInstance()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: FirebaseAuthRepository): AuthRepository

    @Binds
    @Singleton
    abstract fun bindUserRepository(impl: FirestoreUserRepository): UserRepository

    @Binds
    @Singleton
    abstract fun bindFuelLogRepository(impl: FirestoreFuelLogRepository): FuelLogRepository

    @Binds
    @Singleton
    abstract fun bindExpenseRepository(impl: FirestoreExpenseRepository): ExpenseRepository

    @Binds
    @Singleton
    abstract fun bindAdminRepository(impl: FirebaseAdminRepository): AdminRepository
}
