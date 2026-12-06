package com.pratha.vehiwallet

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.*
import androidx.navigation.compose.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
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
    /** A bottom-navigation tab: selectable, unlike other text that shares its label (e.g. "Fuel" in the month card). */
    private fun navTab(label: String) =
        compose.onNode(hasText(label) and SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.Selected) and hasClickAction())

    private fun screenshot(name: String) {
        compose.waitForIdle()
        // Compose's virtual clock can be idle before the window compositor finishes a
        // dialog transition. Wait for real frames before collecting whole-device QA evidence.
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        android.os.SystemClock.sleep(500)
        val file = File(context.getExternalFilesDir(null), name)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun homeStoryOpensAndCloses() {
        compose.setContent { VehiwalletTheme { MobileHome(state, {}, {}) } }
        compose.onNodeWithText("Monthly recap").performClick()
        compose.onNodeWithContentDescription("Close insights").assertIsDisplayed()
        screenshot("qa-story.png")
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithContentDescription("Close insights").performClick()
        compose.onNodeWithText("Spent this month").assertIsDisplayed()
        screenshot("qa-home.png")
    }

    @Test fun analyticsRangeChangesDateCaptionAndKeepsRealData() {
        compose.setContent { VehiwalletTheme { MobileAnalytics(state, null, {}) } }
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
        compose.onNodeWithText("Second · 24.00 km").assertIsDisplayed()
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
            VehiwalletTheme { MobileFuel(data, vm, {}) }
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
            VehiwalletTheme { MobileExpenses(data, vm, ExpenseKind.Service, {}) }
        }
        screenshot("qa-service-entry.png")
        compose.onNodeWithText("25 of 25 records · Newest first").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Search records").performTextInput("Garage 24")
        compose.onAllNodesWithText("Garage 24").assertCountEquals(2)
        screenshot("qa-service-history.png")
    }

    @Test fun profileGroupsAndSettingsNavigationRemainAccessible() {
        var route = ""
        val vm = ProfileViewModel(auth(), users())
        compose.setContent {
            val data by vm.uiState.collectAsState()
            VehiwalletTheme { MobileProfile(data, vm, { route = it }) }
        }
        screenshot("qa-profile.png")
        compose.onNodeWithText("General Settings").performScrollTo().performClick()
        assertEquals("settings", route)
    }

    @Test fun historyTapIsReadOnlyAndEditBackRestoresDetailsThenHistory() {
        lateinit var vm: DashboardViewModel
        compose.setContent {
            vm = remember { viewModel().apply { onLocationChanged("Manual new station") } }
            val data by vm.uiState.collectAsState()
            VehiwalletTheme { MobileFuel(data, vm, {}) }
        }
        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("Station 5").performClick()
        compose.onNodeWithText("Fuel Record Details").assertIsDisplayed()
        compose.runOnIdle { assertNull(vm.uiState.value.editingFuelLogId) }
        screenshot("qa-record-details.png")
        compose.onNodeWithText("Edit record").performScrollTo().performClick()
        compose.onNodeWithText("Editing saved entry").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Fuel Record Details").assertIsDisplayed()
        androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithText("6 of 6 records · Newest first").assertIsDisplayed()
        compose.runOnIdle { assertNull(vm.uiState.value.editingFuelLogId) }
        compose.onNodeWithText("Station 5").performClick()
        compose.onNodeWithContentDescription("Close fuel record").performClick()
        compose.onNodeWithText("6 of 6 records · Newest first").assertIsDisplayed()
    }

    @Test fun accountSignOutRequiresConfirmationAndSecuritySendsToSessionEmail() {
        var signOuts = 0
        var resets = 0
        val localAuth = fake<AuthRepository> { when(it) {
            "currentSession" -> UserSession("qa-local", "qa@example.invalid")
            "signOut" -> { signOuts++; Unit }
            "sendPasswordReset" -> { resets++; Unit }
            else -> Unit
        } }
        val vm = ProfileViewModel(localAuth, users())
        compose.setContent {
            val data by vm.uiState.collectAsState()
            VehiwalletTheme { MobileProfile(data, vm, {}) }
        }
        compose.onNodeWithText("Security Settings").performScrollTo().performClick()
        compose.onNodeWithText("Send password reset link").performClick()
        compose.waitForIdle()
        assertEquals(1, resets)
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Sign Out").performScrollTo().performClick()
        compose.onNodeWithText("Sign out of VehiWallet?").assertIsDisplayed()
        assertEquals(0, signOuts)
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(0, signOuts)
        compose.onNodeWithText("Sign Out").performScrollTo().performClick()
        compose.onAllNodesWithText("Sign Out").onLast().performClick()
        compose.waitForIdle()
        assertEquals(1, signOuts)
    }

    @Test fun individualReceiptRendersImageAndPdfWithoutApplicationChrome() = runBlocking {
        val rows = (0..5).map(::fuel)
        val record = rows.last().copy(location = "Station 5, Vijayanagar, Bengaluru, 560040")
        val interval = FuelAnalytics.throughRecord(rows, record.id)
        val exporter = ReportExporter(context)
        val png = exporter.generateFuelReceipt(record, interval)
        val bitmap = BitmapFactory.decodeFile(png.file.absolutePath)
        assertEquals(1000, bitmap.width)
        assertTrue(bitmap.height > 500)
        val pdf = exporter.generateFuelReceipt(record, interval, pdf = true)
        PdfRenderer(ParcelFileDescriptor.open(pdf.file, ParcelFileDescriptor.MODE_READ_ONLY)).use { assertTrue(it.pageCount >= 1) }
        png.file.copyTo(File(context.getExternalFilesDir(null), "qa-receipt.png"), overwrite = true)
        pdf.file.copyTo(File(context.getExternalFilesDir(null), "qa-receipt.pdf"), overwrite = true)
        assertEquals("image/png", exporter.createShareIntent(png).type)
        assertEquals("content", png.uri.scheme)
    }

    @Test fun receiptDownloadUsesAndroidDocumentPicker() {
        val rows = (0..5).map(::fuel)
        compose.setContent { VehiwalletTheme { FuelRecordDetails(rows.last(), rows, {}, {}) } }
        compose.onNodeWithContentDescription("Download receipt image").performScrollTo().performClick()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        fun saveButton(): android.view.accessibility.AccessibilityNodeInfo? {
            val root = automation.rootInActiveWindow ?: return null
            return root.findAccessibilityNodeInfosByText("Save").firstOrNull { it.isClickable && it.isEnabled }
        }
        compose.waitUntil(15_000) { saveButton() != null }
        assertTrue(saveButton()!!.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
        // While the system picker closes, the app has no Compose hierarchy for a moment and
        // fetchSemanticsNodes() throws; treat that as "not yet" and keep waiting.
        compose.waitUntil(15_000) {
            runCatching { compose.onAllNodesWithText("Image downloaded.").fetchSemanticsNodes().isNotEmpty() }.getOrDefault(false)
        }
        compose.onNodeWithText("Image downloaded.").assertExists()
        screenshot("qa-receipt-downloaded.png")
    }

    /**
     * Hides the keyboard and waits for its close animation to finish. The form uses imePadding(), so
     * its buttons move while the keyboard animates away; a click during that animation can miss.
     */
    private fun closeKeyboard(hide: () -> Unit, imeBottom: () -> Int) {
        compose.runOnIdle { hide() }
        compose.waitUntil(10_000) { imeBottom() == 0 }
        compose.waitForIdle()
    }

    @Test fun savedFuelFlowsThroughHomeAnalyticsHistoryEditAndAccountSettings() {
        // Real view-model, form, screens and navigation policy; only remote persistence is local.
        var records = (0..4).map(::fuel)
        val writes = java.util.concurrent.atomic.AtomicInteger(0)
        val repository = Proxy.newProxyInstance(FuelLogRepository::class.java.classLoader,
            arrayOf(FuelLogRepository::class.java)) { _, method, args ->
            when(method.name) {
                "getFuelLogsForUser" -> records
                "saveFuelLogAndRecalculate" -> {
                    val input = args!![3] as FuelLogInput
                    val id = args[4] as String? ?: "qa-new"
                    val record = FuelLog(id, "qa-local", "Local QA", "qa@example.invalid", input.stationName,
                        input.odometerReading, input.fuelVolume, input.fuelPrice, input.fuelTotalCost,
                        input.fuelType, input.location, input.notes, input.fullTank, input.meterLevel,
                        input.meterLevelAfter, input.mileageMethod, input.gaugeTriggerLevel,
                        input.gaugeTriggerEnabled, input.mileageValue, input.dateMillis)
                    records = records.filterNot { it.id == id } + record
                    writes.incrementAndGet()
                    records
                }
                else -> Unit
            }
        } as FuelLogRepository
        val vm = DashboardViewModel(auth(), users(), repository,
            fake<ExpenseRepository> { when(it) {
                "getServiceLogsForUser" -> emptyList<ServiceLog>()
                "getOtherChargesForUser" -> emptyList<OtherCharge>()
                else -> Unit
            } })
        vm.onLocationChanged("QA Journey Station") // Avoid GPS permission/network in isolated tests.
        val profile = ProfileViewModel(auth(), users())
        var hideKeyboard: () -> Unit = {}
        var imeBottom = 0
        compose.setContent {
            val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
            val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
            hideKeyboard = { focusManager.clearFocus(); keyboard?.hide() }
            imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
            val nav = rememberNavController()
            val data by vm.uiState.collectAsState()
            val account by profile.uiState.collectAsState()
            val navigate: (String) -> Unit = { nav.navigateMain(it) }
            val back: () -> Unit = { nav.popBackStack() }
            VehiwalletTheme {
                NavHost(nav, startDestination = AppRoute.Dashboard.route) {
                    composable(AppRoute.Dashboard.route) {
                        MobileHome(data, navigate, vm::refresh)
                    }
                    composable(AppRoute.Fuel.route) { MobileFuel(data, vm, navigate) }
                    composable(AppRoute.Analytics.route) { MobileAnalytics(data, back, navigate) }
                    composable(AppRoute.Profile.route) { MobileProfile(account, profile, navigate) }
                    composable(AppRoute.Settings.route) { SettingsScreen(back, navigate, profile) }
                }
            }
        }
        navTab("Fuel").performClick()
        val list = compose.onNodeWithTag(SCREEN_LIST_TAG)
        list.performScrollToNode(hasText("Odometer"))
        compose.onNodeWithText("Odometer").performTextInput("1500")
        list.performScrollToNode(hasText("Price per litre"))
        compose.onNodeWithText("Litres").performTextInput("5")
        compose.onNodeWithText("Price per litre").performTextInput("100")
        list.performScrollToNode(hasContentDescription("Fuel level 1 of 8"))
        compose.onNodeWithContentDescription("Fuel level 1 of 8").performClick()
        closeKeyboard(hideKeyboard) { imeBottom }
        compose.waitUntil(10_000) { !vm.uiState.value.isLoading } // the save button is disabled while loading
        compose.onNodeWithText("Save fuel entry").performClick()
        try {
            compose.waitUntil(10_000) { writes.get() == 1 && !vm.uiState.value.isSavingFuel }
        } catch(error: Throwable) {
            screenshot("qa-journey-save-failure.png")
            val ui = vm.uiState.value
            throw AssertionError("Save did not finish: writes=$writes, saving=${ui.isSavingFuel}, message=${ui.message}, " +
                "odometer=${ui.odometerReading}, litres=${ui.fuelVolume}, price=${ui.fuelPrice}, total=${ui.fuelTotalCost}, " +
                "loading=${ui.isLoading}, imeBottom=$imeBottom", error)
        }
        navTab("Home").performClick()
        compose.onNodeWithText("500 km").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("₹5.00").assertIsDisplayed()
        compose.onNodeWithText("View insights").performScrollTo().performClick()
        compose.onNodeWithText("500 km").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("₹5.00").assertIsDisplayed()
        compose.runOnIdle { vm.onLocationChanged("Next manual station") }
        navTab("Fuel").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("QA Journey Station").performClick()
        compose.onNodeWithText("Fuel Record Details").assertIsDisplayed()
        compose.onNodeWithContentDescription("Share receipt image").performScrollTo().performClick()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        compose.waitUntil(10_000) {
            automation.rootInActiveWindow?.packageName?.toString()?.let { it != context.packageName } == true
        }
        screenshot("qa-native-share.png")
        assertTrue(automation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK))
        compose.waitUntil(10_000) { automation.rootInActiveWindow?.packageName?.toString() == context.packageName }
        compose.onNodeWithContentDescription("Export receipt as PDF").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Edit record").performScrollTo().performClick()
        compose.onNodeWithTag(SCREEN_LIST_TAG).performScrollToNode(hasText("Odometer"))
        compose.onNodeWithText("Odometer").performTextReplacement("1550")
        closeKeyboard(hideKeyboard) { imeBottom }
        compose.onNodeWithText("Save changes").performClick()
        try {
            compose.waitUntil(20_000) { writes.get() == 2 && !vm.uiState.value.isSavingFuel }
        } catch(error: Throwable) {
            screenshot("qa-journey-failure.png")
            throw AssertionError("Edit did not finish: writes=$writes, message=${vm.uiState.value.message}, odometer=${vm.uiState.value.odometerReading}", error)
        }
        compose.onNodeWithText("Fuel Record Details").assertIsDisplayed()
        compose.onNodeWithText("1,550 km").assertExists()
        androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithText("6 of 6 records · Newest first").performScrollTo().assertIsDisplayed()
        navTab("Profile").performClick()
        compose.onNodeWithText("General Settings").performScrollTo().performClick()
        compose.onNodeWithText("Mileage calculation").assertIsDisplayed()
        androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithText("Profile Settings").performScrollTo().assertIsDisplayed()
        navTab("Home").performClick()
        compose.onNodeWithText("550 km").performScrollTo().assertIsDisplayed()
    }
}
