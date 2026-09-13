package com.pratha.vehiwallet

import android.app.Application
import com.pratha.vehiwallet.core.common.AppDiagnostics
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

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            AppDiagnostics.error(
                message = "Uncaught exception: ${throwable.message ?: throwable::class.java.simpleName}",
                page = thread.name
            )
            previousHandler?.uncaughtException(thread, throwable)
        }
    }
}
