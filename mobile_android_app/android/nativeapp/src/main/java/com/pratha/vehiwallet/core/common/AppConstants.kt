package com.pratha.vehiwallet.core.common

import com.pratha.vehiwallet.BuildConfig

object AppConstants {
    // Configurable per build; see nativeapp/build.gradle and README > Self-hosting.
    val ADMIN_UID: String = BuildConfig.VEHIWALLET_ADMIN_UID

    // Shared read-only demo account behind "Preview Mode". The password is public by design;
    // firestore.rules keeps this account read-only.
    val PREVIEW_EMAIL: String = BuildConfig.VEHIWALLET_PREVIEW_EMAIL
    val PREVIEW_PASSWORD: String = BuildConfig.VEHIWALLET_PREVIEW_PASSWORD

    object Collections {
        const val USERS = "users"
        const val FUEL_LOGS = "fuel_logs"
        const val SERVICE_LOGS = "service_logs"
        const val OTHER_CHARGES = "other_charges"
    }
}
