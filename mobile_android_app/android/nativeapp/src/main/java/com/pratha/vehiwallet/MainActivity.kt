package com.pratha.vehiwallet

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.pratha.vehiwallet.core.designsystem.theme.VehiwalletTheme
import com.pratha.vehiwallet.navigation.VehiwalletNavHost
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // Location permission is requested from the fuel form, where its purpose is clear.

        setContent {
            VehiwalletTheme {
                VehiwalletNavHost()
            }
        }
    }
}
