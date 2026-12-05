package com.pratha.vehiwallet.core.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.pratha.vehiwallet.BuildConfig
import javax.inject.Inject
import javax.inject.Singleton

/** Initializes Firebase from the build's FIREBASE_* settings (see nativeapp/build.gradle). */
@Singleton
class FirebaseBootstrapper @Inject constructor() {

    fun initialize(context: Context) {
        if (FirebaseApp.getApps(context).isNotEmpty()) return

        val options = FirebaseOptions.Builder()
            .setApiKey(BuildConfig.FIREBASE_API_KEY)
            .setApplicationId(BuildConfig.FIREBASE_APP_ID)
            .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
            .setGcmSenderId(BuildConfig.FIREBASE_GCM_SENDER_ID)
            .setStorageBucket(BuildConfig.FIREBASE_STORAGE_BUCKET)
            .build()

        FirebaseApp.initializeApp(context, options)
    }
}
