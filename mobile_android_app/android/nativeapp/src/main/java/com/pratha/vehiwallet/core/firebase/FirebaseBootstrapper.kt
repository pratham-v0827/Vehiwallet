package com.pratha.vehiwallet.core.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseBootstrapper @Inject constructor() {

    fun initialize(context: Context) {
        if (FirebaseApp.getApps(context).isNotEmpty()) return

        val options = FirebaseOptions.Builder()
            .setApiKey("AIzaSyAcURt5oESeWiwGSeC7wURpiXU5EzoVrsU")
            .setApplicationId("1:117648756158:web:cfbbaafa805448b7843def")
            .setProjectId("fueltrackerapp-39888")
            .setGcmSenderId("117648756158")
            .setStorageBucket("fueltrackerapp-39888.firebasestorage.app")
            .build()

        FirebaseApp.initializeApp(context, options)
    }
}
