package com.pratha.vehiwallet.navigation

sealed class AppRoute(val route: String) {
    data object Splash : AppRoute("splash")
    data object Auth : AppRoute("auth")
    data object Dashboard : AppRoute("dashboard")
    data object Fuel : AppRoute("fuel")
    data object Service : AppRoute("service")
    data object Other : AppRoute("other")
    data object Profile : AppRoute("profile")
    data object Admin : AppRoute("admin")
}
