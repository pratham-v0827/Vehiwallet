package com.pratha.vehiwallet.navigation

sealed class AppRoute(val route: String) {
    data object Splash : AppRoute("splash")
    data object Auth : AppRoute("auth")
    data object Dashboard : AppRoute("dashboard")
    data object Analytics : AppRoute("analytics")
    data object Fuel : AppRoute("fuel")
    data object Service : AppRoute("service")
    data object Other : AppRoute("other")
    data object Profile : AppRoute("profile")
    data object Settings : AppRoute("settings")
    data object Help : AppRoute("help")
    data object ReportIssue : AppRoute("report_issue")
    data object Admin : AppRoute("admin")
}
