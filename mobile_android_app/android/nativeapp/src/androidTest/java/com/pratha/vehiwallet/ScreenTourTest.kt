package com.pratha.vehiwallet

import android.graphics.Bitmap
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.pratha.vehiwallet.core.designsystem.theme.VehiwalletTheme
import com.pratha.vehiwallet.data.places.StationDirectory
import com.pratha.vehiwallet.data.places.nearestFirst
import com.pratha.vehiwallet.domain.model.*
import com.pratha.vehiwallet.domain.repository.*
import com.pratha.vehiwallet.feature.dashboard.DashboardViewModel
import com.pratha.vehiwallet.feature.profile.ProfileViewModel
import com.pratha.vehiwallet.navigation.*
import java.io.File
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Fuel stations around Shivajinagar, Pune, as OpenStreetMap/Photon returned them (Oct 2026). */
internal object PuneStations : StationDirectory {
    override val attribution = "© OpenStreetMap contributors"
    override val usesGoogleMap = false
    val all = listOf(
        StationPlace("Bharat Petroleum", "Jangli Maharaj Path", "Shivajinagar", "Pune", "Maharashtra", "411005", 18.5265726, 73.8508144, placeId = "node/1"),
        StationPlace("HP", "Jangli Maharaj Path", "Deccan Gymkhana", "Pune", "Maharashtra", "411004", 18.51873, 73.84494, placeId = "node/2"),
        StationPlace("Indian Oil", "Manik Nagar Lane No.1A", "Somwar Peth", "Pune", "Maharashtra", "411011", 18.52253, 73.86666, placeId = "node/3"),
        StationPlace("Shell", "Raja Bahadur Mill Marg", "Mangalwar Peth", "Pune", "Maharashtra", "411001", 18.52936, 73.86235, placeId = "node/4"),
        StationPlace("Indian Oil", "Babasaheb Ambedkar Marg", "Somwar Peth", "Pune", "Maharashtra", "411011", 18.5268, 73.86578, placeId = "node/5"),
        StationPlace("HP", "Gopal Krushna Gokhale Path", "Deccan Gymkhana", "Pune", "Maharashtra", "411004", 18.51703, 73.84197, placeId = "node/6"))
    var nearbyCalls = 0
    override suspend fun nearby(latitude: Double, longitude: Double, radiusMeters: Int): List<StationPlace> {
        nearbyCalls++
        return all.nearestFirst(latitude, longitude).filter { (it.distanceMeters ?: 0.0) <= radiusMeters }
    }
    override suspend fun suggest(query: String, latitude: Double?, longitude: Double?) =
        all.filter { it.name.contains(query, true) }.nearestFirst(latitude, longitude)
    override suspend fun resolve(place: StationPlace) = place
}

/**
 * Renders every main screen with local fixtures and saves screenshots to the app's external files dir
 * (`tour-*.png`) for visual review. Station data is local; the device's GPS provides the position, so set it
 * first (`adb emu geo fix 73.8508144 18.5265726` puts the emulator at the Bharat Petroleum pump). No Firebase.
 */
class ScreenTourTest {
    @get:Rule val compose = createComposeRule()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val day = 86_400_000L
    private val now = System.currentTimeMillis()

    private inline fun <reified T> fake(crossinline result: (String) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ -> result(method.name) } as T

    private val fuel = (0 until 9).map { i ->
        val s = PuneStations.all[i % 4]
        FuelLog("tour-$i", "tour", "Tour", "", s.name, 24_000.0 + i * 412.5, 9.0 + (i % 3), 103.44, (9.0 + (i % 3)) * 103.44,
            "Petrol", s.name + ", " + s.address, if (i == 7) "Highway trip" else "", i % 2 == 0, 2, null, "full_tank", 1, true,
            if (i > 0) 41.2 + (i % 4) else null, now - (8 - i) * 9 * day, stationAddress = s.address, stationStreet = s.street,
            stationArea = s.area, stationCity = s.city, stationState = s.state, stationPincode = s.pincode,
            stationLatitude = s.latitude, stationLongitude = s.longitude, stationOsmId = s.placeId)
    }
    private val service = (0 until 3).map { ServiceLog("svc-$it", "tour", listOf("Bajaj Service Center", "Quick Lube", "Tyre World")[it],
        24_100.0 + it * 1200, listOf(1450.0, 650.0, 2200.0)[it], listOf("Oil change", "", "Front tyre")[it], now - (20 + it * 30) * day) }
    private val other = listOf(OtherCharge("o1", "tour", "Insurance", 4300.0, "Annual renewal", now - 40 * day),
        OtherCharge("o2", "tour", "Parking", 120.0, "", now - 3 * day))

    private fun auth() = fake<AuthRepository> { if (it == "currentSession") UserSession("tour", "rider@example.invalid") else Unit }
    private fun users() = fake<UserRepository> { if (it == "getUserProfile") UserProfile("tour", "Pratham", "V", "rider@example.invalid",
        vehicleType = "Motorcycle", vehicleModel = "Pulsar NS200", fuelType = "Petrol", registrationNumber = "MH12 AB 1234") else Unit }
    private fun dashboard() = DashboardViewModel(auth(), users(),
        fake<FuelLogRepository> { if (it == "getFuelLogsForUser") fuel else Unit },
        fake<ExpenseRepository> { when (it) { "getServiceLogsForUser" -> service; "getOtherChargesForUser" -> other; else -> Unit } })

    private fun shot(name: String) {
        compose.waitForIdle(); instrumentation.waitForIdleSync(); Thread.sleep(800)
        val file = File(instrumentation.targetContext.getExternalFilesDir(null), "tour-$name.png")
        file.outputStream().use { instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun tour() {
        val pkg = instrumentation.targetContext.packageName
        instrumentation.uiAutomation.grantRuntimePermission(pkg, android.Manifest.permission.ACCESS_FINE_LOCATION)
        instrumentation.uiAutomation.grantRuntimePermission(pkg, android.Manifest.permission.ACCESS_COARSE_LOCATION)
        val vm = dashboard()
        val profile = ProfileViewModel(auth(), users())
        var screen by mutableStateOf("home")
        compose.setContent {
            val data by vm.uiState.collectAsState()
            val account by profile.uiState.collectAsState()
            CompositionLocalProvider(LocalStationDirectory provides PuneStations) {
                VehiwalletTheme {
                    when (screen) {
                        "home" -> MobileHome(data, {}, {})
                        "fuel" -> MobileFuel(data, vm, {})
                        "analytics" -> MobileAnalytics(data, null, {})
                        "service" -> MobileExpenses(data, vm, ExpenseKind.Service, {})
                        "other" -> MobileExpenses(data, vm, ExpenseKind.Other, {})
                        "profile" -> MobileProfile(account, profile, {})
                        "settings" -> SettingsScreen({}, {}, profile)
                    }
                }
            }
        }
        compose.waitUntil(10_000) { vm.uiState.value.fuelLogs.isNotEmpty() && !vm.uiState.value.isLoading }
        shot("01-home")

        // A blank form takes a GPS fix and, standing at a pump, fills it in.
        screen = "fuel"
        compose.waitUntil(30_000) { vm.uiState.value.stationPlace != null }
        val picked = vm.uiState.value
        assertEquals("Bharat Petroleum", picked.location)
        assertEquals("Shivajinagar", picked.stationArea)
        assertEquals("411005", picked.stationPincode)
        shot("02-fuel-gps-autofill")
        compose.onNodeWithTag(SCREEN_LIST_TAG).performScrollToNode(hasText("Fuel gauge before filling"))
        shot("03-fuel-form-lower")

        // Type-ahead suggests nearby matches first.
        compose.onNodeWithTag(SCREEN_LIST_TAG).performScrollToIndex(0)
        compose.onNode(hasText("Bharat Petroleum") and hasSetTextAction()).performTextReplacement("Indian")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Manik Nagar Lane No.1A · Somwar Peth").fetchSemanticsNodes().isNotEmpty() }
        shot("04-fuel-typeahead")
        compose.onAllNodesWithText("Manik Nagar Lane No.1A · Somwar Peth")[0].performClick()
        compose.waitUntil(5_000) { vm.uiState.value.stationPincode == "411011" }

        // The map shows pumps around the fix; tapping a row selects it.
        compose.onNodeWithContentDescription("Choose on map").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Use Indian Oil").fetchSemanticsNodes().isNotEmpty() }
        Thread.sleep(4_000) // let OpenStreetMap tiles load
        shot("05-station-map")
        compose.onAllNodesWithText("Shell")[0].performClick()
        compose.onNodeWithText("Use Shell").performClick()
        compose.waitUntil(5_000) { vm.uiState.value.location == "Shell" }
        assertEquals("Mangalwar Peth", vm.uiState.value.stationArea)
        assertTrue(PuneStations.nearbyCalls >= 1)

        compose.onNodeWithText("History").performClick()
        shot("06-fuel-history")
        compose.onAllNodesWithText("Indian Oil")[0].performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Fuel Record Details").fetchSemanticsNodes().isNotEmpty() }
        shot("07-fuel-details")
        compose.onNodeWithContentDescription("Close fuel record").performClick()

        screen = "analytics"; shot("08-insights")
        screen = "service"; shot("09-expenses-service")
        screen = "other"; shot("10-expenses-other")
        screen = "profile"; shot("11-profile")
        screen = "settings"; shot("12-settings")
    }
}
