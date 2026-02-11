package com.pratha.vehiwallet.navigation

sealed class AppRoute(val route: String) {
    data object Splash : AppRoute("splash")
    data object Auth : AppRoute("auth")
    data object Dashboard : AppRoute("dashboard")
    data object Profile : AppRoute("profile")
    data object Admin : AppRoute("admin")
}
