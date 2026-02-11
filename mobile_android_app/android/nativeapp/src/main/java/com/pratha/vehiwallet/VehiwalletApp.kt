package com.pratha.vehiwallet

import android.app.Application
import com.pratha.vehiwallet.core.firebase.FirebaseBootstrapper
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class VehiwalletApp : Application() {

    @Inject
    lateinit var firebaseBootstrapper: FirebaseBootstrapper

    override fun onCreate() {
        super.onCreate()
        firebaseBootstrapper.initialize(this)
    }
}
