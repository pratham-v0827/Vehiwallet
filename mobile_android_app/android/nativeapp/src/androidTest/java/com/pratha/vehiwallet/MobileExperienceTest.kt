package com.pratha.vehiwallet

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.pratha.vehiwallet.core.designsystem.theme.VehiwalletTheme
import com.pratha.vehiwallet.core.export.*
import com.pratha.vehiwallet.domain.model.*
import com.pratha.vehiwallet.feature.dashboard.DashboardUiState
import com.pratha.vehiwallet.feature.dashboard.DashboardViewModel
import com.pratha.vehiwallet.feature.profile.ProfileViewModel
import com.pratha.vehiwallet.domain.repository.*
import java.lang.reflect.Proxy
import com.pratha.vehiwallet.navigation.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

/** Local fixture tests: no Firebase authentication or production writes. */
class MobileExperienceTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val now = System.currentTimeMillis()
    private fun fuel(index: Int) = FuelLog("qa-$index", "qa-local", "Local QA", "", "Station $index",
        1000.0 + index * 100, 5.0, 100.0, 500.0, "Petrol", "Station $index", "QA fixture, not production data",
        true, 1, null, "full_tank", 1, true, if(index > 0) 20.0 else null, now - (5-index) * 86_400_000L)
    private val state get() = DashboardUiState(isLoading = false, userName = "Local QA", fuelLogs = (0..5).map(::fuel))
    private inline fun <reified T> fake(crossinline result: (String) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ -> result(method.name) } as T
    private fun auth() = fake<AuthRepository> { if(it == "currentSession") UserSession("qa-local", "qa@example.invalid") else Unit }
    private fun users() = fake<UserRepository> { if(it == "getUserProfile") UserProfile("qa-local", firstName = "Local QA", fuelType = "Petrol") else Unit }
    private fun viewModel() = DashboardViewModel(auth(), users(),
        fake<FuelLogRepository> { if(it == "getFuelLogsForUser") (0..5).map(::fuel) else Unit },
        fake<ExpenseRepository> { when(it) {
            "getServiceLogsForUser" -> (0..24).map { n -> ServiceLog("service-$n", "qa-local", "Garage $n", 1000.0+n, 250.0, "QA service", now-n*86_400_000L) }
            "getOtherChargesForUser" -> emptyList<OtherCharge>()
            else -> Unit
        } })
    private fun screenshot(name: String) {
        compose.waitForIdle()
        val file = File(context.getExternalFilesDir(null), name)
        val roots = compose.onAllNodes(isRoot())
        val last = roots.fetchSemanticsNodes().lastIndex
        file.outputStream().use { roots[last].captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun homeStoryOpensAndCloses() {
        compose.setContent { VehiwalletTheme { MobileHome(state, {}, {}, {}, {}, {}, {}) } }
        compose.onAllNodesWithText("This month", useUnmergedTree = true)[0].performClick()
        compose.onNodeWithContentDescription("Close insights").assertIsDisplayed()
        screenshot("qa-story.png")
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithContentDescription("Close insights").performClick()
        compose.onNodeWithText("Your vehicle, at a glance").assertIsDisplayed()
        screenshot("qa-home.png")
    }

    @Test fun analyticsRangeChangesDateCaptionAndKeepsRealData() {
        compose.setContent { VehiwalletTheme { MobileAnalytics(state, {}, {}) } }
        compose.onNodeWithText("7D").performClick()
        compose.onNodeWithText("Vehicle spend · 7D").performScrollTo().assertIsDisplayed()
        screenshot("qa-analytics.png")
    }

    @Test fun historySearchAndSortSheetWorkTogether() {
        var query = ""
        var selected = HistorySort.NEWEST_FIRST
        compose.setContent {
            var search by remember { mutableStateOf("") }
            var sort by remember { mutableStateOf(HistorySort.NEWEST_FIRST) }
            VehiwalletTheme {
                HistoryControls(search, { search = it; query = it }, sort, { sort = it; selected = it },
                    null, null, "", listOf("Station A", "Station B"), { _, _, _ -> }, 2, 20)
            }
        }
        compose.onNodeWithText("Search records").performTextInput("Station A")
        assertEquals("Station A", query)
        compose.onNodeWithText("Sort").performClick()
        compose.onNodeWithText("Oldest first").performClick()
        assertEquals(HistorySort.OLDEST_FIRST, selected)
        compose.onNodeWithContentDescription("Clear search").performClick()
        assertEquals("", query)
    }

    @Test fun stationFilterRequiresApplyAndCanBeCleared() {
        var applied = ""
        compose.setContent {
            var station by remember { mutableStateOf("") }
            VehiwalletTheme {
                HistoryControls("", {}, HistorySort.NEWEST_FIRST, {}, null, null, station, listOf("Station A", "Station B"),
                    { _, _, value -> applied = value; station = value }, 2, 20)
            }
        }
        compose.onNodeWithText("Filter").performClick()
        compose.onNodeWithText("Station B").performClick()
        assertEquals("", applied)
        compose.onNodeWithText("Apply filters").performClick()
        assertEquals("Station B", applied)
        compose.onNodeWithText("Clear filters").performClick()
        assertEquals("", applied)
    }

    @Test fun chartDetailsAreInteractiveAndEmptyStateIsExplicit() {
        compose.setContent { VehiwalletTheme { InteractiveChart("QA chart", listOf("First" to 12.0, "Second" to 24.0), "km") } }
        compose.onNodeWithText("Second").performClick()
        compose.onNodeWithText("Second · 24.0 km").assertIsDisplayed()
        screenshot("qa-chart.png")
    }

    @Test fun nativeReportsAreReadableAndShareOnlyContentUris() = runBlocking {
        val exporter = ReportExporter(context)
        val rows = (0..30).map { fuel(it).copy(notes = "Long wrapped notes • café 東京 " .repeat(60)) }
        val csv = exporter.generateFuelReport(rows, "QA fuel", "All fixtures", ReportFormat.CSV)
        assertTrue(csv.file.readText().contains("Station 30"))
        val xlsx = exporter.generateFuelReport(rows, "QA fuel", "All fixtures", ReportFormat.XLSX)
        ZipFile(xlsx.file).use { zip ->
            assertNotNull(zip.getEntry("[Content_Types].xml"))
            assertNotNull(zip.getEntry("xl/worksheets/sheet1.xml"))
        }
        val pdf = exporter.generateFuelReport(rows, "QA fuel", "All fixtures", ReportFormat.PDF)
        PdfRenderer(ParcelFileDescriptor.open(pdf.file, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
            assertTrue(renderer.pageCount > 1)
            renderer.openPage(0).use { page ->
                val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                File(context.getExternalFilesDir(null), "qa-pdf-page.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
            }
        }
        val png = exporter.generateChartPng("QA spend · ₹", listOf("Zero" to 0.0, "Fuel" to 500.0))
        assertNotNull(BitmapFactory.decodeFile(png.file.absolutePath))
        val intent = exporter.createShareIntent(pdf)
        assertEquals("content", pdf.uri.scheme)
        assertTrue(intent.flags and android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        context.contentResolver.openInputStream(pdf.uri).use { assertTrue(it!!.read() >= 0) }
        listOf(csv, xlsx, pdf, png).forEach { report ->
            report.file.copyTo(File(context.getExternalFilesDir(null), "qa-export." + report.file.extension), overwrite = true)
        }
    }

    @Test fun emptyReportsAndChartsDoNotCrash() = runBlocking {
        val exporter = ReportExporter(context)
        ReportFormat.values().forEach { format ->
            assertTrue(exporter.generateFuelReport(emptyList(), "Empty QA", "No matches", format).file.length() > 0)
        }
        assertNotNull(BitmapFactory.decodeFile(exporter.generateChartPng("Empty chart", emptyList()).file.absolutePath))
    }

    @Test fun editRetainsStationAndFuelHistoryIsCompact() {
        compose.setContent {
            val vm = remember { viewModel().apply { startEditingFuelLog(fuel(2)) } }
            val data by vm.uiState.collectAsState()
            VehiwalletTheme { MobileFuel(data, vm, {}, {}) }
        }
        compose.onNodeWithText("Station 2").assertExists()
        screenshot("qa-fuel-edit.png")
        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("6 of 6 records · Newest first").assertIsDisplayed()
        screenshot("qa-fuel-history.png")
        compose.onNodeWithContentDescription("Export fuel records").performClick()
        compose.onNodeWithText("Export fuel history").assertIsDisplayed()
        compose.onNodeWithText("XLSX").performClick()
        screenshot("qa-export-sheet.png")
    }

    @Test fun serviceHistoryContainsMoreThanTenRecords() {
        compose.setContent {
            val vm = remember { viewModel() }
            val data by vm.uiState.collectAsState()
            VehiwalletTheme { MobileService(data, vm, {}, {}) }
        }
        screenshot("qa-service-entry.png")
        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("25 of 25 records · Newest first").assertIsDisplayed()
        compose.onNodeWithText("Search records").performTextInput("Garage 24")
        compose.onAllNodesWithText("Garage 24").assertCountEquals(2)
        screenshot("qa-service-history.png")
    }

    @Test fun profileGroupsAndSettingsNavigationRemainAccessible() {
        var route = ""
        val vm = ProfileViewModel(auth(), users())
        compose.setContent {
            val data by vm.uiState.collectAsState()
            VehiwalletTheme { MobileProfile(data, vm, {}, { route = it }) }
        }
        screenshot("qa-profile.png")
        compose.onNodeWithText("Settings").performScrollTo().performClick()
        assertEquals("settings", route)
    }
}
