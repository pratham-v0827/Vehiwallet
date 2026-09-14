package com.pratha.vehiwallet.navigation

import android.Manifest
import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.media.MediaPlayer
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.pratha.vehiwallet.R
import com.pratha.vehiwallet.feature.admin.AdminViewModel
import com.pratha.vehiwallet.feature.auth.AuthMode
import com.pratha.vehiwallet.feature.auth.AuthSuccessRoute
import com.pratha.vehiwallet.feature.auth.AuthViewModel
import com.pratha.vehiwallet.feature.dashboard.DashboardViewModel
import com.pratha.vehiwallet.feature.profile.ProfileViewModel
import com.pratha.vehiwallet.domain.model.FuelLogEngine
import com.pratha.vehiwallet.core.designsystem.theme.VehiwalletTokens
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun VehiwalletNavHost(
    navController: NavHostController = rememberNavController(),
    rootViewModel: RootViewModel = hiltViewModel()
) {
    val rootState by rootViewModel.uiState.collectAsStateWithLifecycle()
    val navigateMain: (String) -> Unit = { route ->
        navController.navigate(route) {
            launchSingleTop = true
            popUpTo(AppRoute.Dashboard.route) { saveState = true }
            restoreState = true
        }
    }

    NavHost(navController = navController, startDestination = AppRoute.Splash.route) {
        composable(AppRoute.Splash.route) {
            SplashScreen()
            LaunchedEffect(rootState.isLoading) {
                if (!rootState.isLoading) {
                    navController.navigate(rootState.destination.route) {
                        popUpTo(AppRoute.Splash.route) { inclusive = true }
                    }
                }
            }
        }
        composable(AppRoute.Auth.route) {
            AuthScreen(onSuccess = { route ->
                val target = if (route == AuthSuccessRoute.ADMIN) AppRoute.Admin.route else AppRoute.Dashboard.route
                navController.navigate(target) {
                    popUpTo(AppRoute.Auth.route) { inclusive = true }
                }
            })
        }
        composable(AppRoute.Dashboard.route) {
            DashboardScreen(
                onOpenFuel = { navigateMain(AppRoute.Fuel.route) },
                onOpenService = { navigateMain(AppRoute.Service.route) },
                onOpenOther = { navigateMain(AppRoute.Other.route) },
                onOpenAnalytics = { navigateMain(AppRoute.Analytics.route) },
                onOpenProfile = { navigateMain(AppRoute.Profile.route) },
                onOpenSettings = { navigateMain(AppRoute.Settings.route) },
                onOpenHelp = { navigateMain(AppRoute.Help.route) },
                onLogout = {
                    navController.navigate(AppRoute.Auth.route) {
                        popUpTo(AppRoute.Dashboard.route) { inclusive = true }
                    }
                },
                onForceLogout = {
                    navController.navigate(AppRoute.Auth.route) {
                        popUpTo(AppRoute.Dashboard.route) { inclusive = true }
                    }
                }
            )
        }
        composable(AppRoute.Analytics.route) {
            AnalyticsScreen(
                onBack = { navController.popBackStack() },
                onNavigate = navigateMain
            )
        }
        composable(AppRoute.Fuel.route) {
            FuelScreen(
                onBack = { navController.popBackStack() },
                onNavigate = navigateMain
            )
        }
        composable(AppRoute.Service.route) {
            ServiceScreen(
                onBack = { navController.popBackStack() },
                onNavigate = navigateMain
            )
        }
        composable(AppRoute.Other.route) {
            OtherScreen(
                onBack = { navController.popBackStack() },
                onNavigate = navigateMain
            )
        }
        composable(AppRoute.Profile.route) {
            ProfileScreen(
                onBack = { navController.popBackStack() },
                onNavigate = navigateMain,
                onForceLogout = {
                    navController.navigate(AppRoute.Auth.route) {
                        popUpTo(AppRoute.Profile.route) { inclusive = true }
                    }
                }
            )
        }
        composable(AppRoute.Settings.route) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onNavigate = navigateMain
            )
        }
        composable(AppRoute.Help.route) {
            HelpScreen(
                onBack = { navController.popBackStack() },
                onNavigate = navigateMain
            )
        }
        composable(AppRoute.ReportIssue.route) {
            ReportIssueScreen(
                onBack = { navController.popBackStack() },
                onNavigate = navigateMain
            )
        }
        composable(AppRoute.Admin.route) {
            AdminScreen(
                onLogout = {
                    navController.navigate(AppRoute.Auth.route) {
                        popUpTo(AppRoute.Admin.route) { inclusive = true }
                    }
                },
                onForceLogout = {
                    navController.navigate(AppRoute.Auth.route) {
                        popUpTo(AppRoute.Admin.route) { inclusive = true }
                    }
                }
            )
        }
    }
}

@Composable
private fun SplashScreen() {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = androidx.compose.ui.res.painterResource(id = R.drawable.vehiwallet_logo),
                contentDescription = "Vehiwallet logo",
                modifier = Modifier.width(190.dp),
                contentScale = ContentScale.Fit
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text("Loading...", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(10.dp))
            CircularProgressIndicator()
        }
    }
}

@Composable
private fun AuthScreen(onSuccess: (AuthSuccessRoute) -> Unit, viewModel: AuthViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.successRoute) {
        state.successRoute?.let {
            onSuccess(it)
            viewModel.consumeSuccessRoute()
        }
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Vehiwallet", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = when (state.mode) {
                            AuthMode.LOGIN -> "Welcome back"
                            AuthMode.REGISTER -> "Join Vehiwallet"
                            AuthMode.RESET -> "Reset password"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (state.mode != AuthMode.RESET) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = state.mode == AuthMode.LOGIN,
                                onClick = { viewModel.onModeChanged(AuthMode.LOGIN) },
                                shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                modifier = Modifier.weight(1f)
                            ) { Text("Login") }
                            SegmentedButton(
                                selected = state.mode == AuthMode.REGISTER,
                                onClick = { viewModel.onModeChanged(AuthMode.REGISTER) },
                                shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                modifier = Modifier.weight(1f)
                            ) { Text("Register") }
                        }
                    }
                    OutlinedTextField(state.email, viewModel::onEmailChanged, label = { Text("Email") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    if (state.mode != AuthMode.RESET) {
                        OutlinedTextField(state.password, viewModel::onPasswordChanged, label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true)
                    }
                    if (state.mode == AuthMode.REGISTER) {
                        OutlinedTextField(state.confirmPassword, viewModel::onConfirmPasswordChanged, label = { Text("Confirm password") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(state.firstName, viewModel::onFirstNameChanged, label = { Text("First name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(state.lastName, viewModel::onLastNameChanged, label = { Text("Last name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(state.gender, viewModel::onGenderChanged, label = { Text("Gender") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(state.vehicleType, viewModel::onVehicleTypeChanged, label = { Text("Vehicle type") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(state.vehicleModel, viewModel::onVehicleModelChanged, label = { Text("Model") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(state.fuelType, viewModel::onFuelTypeChanged, label = { Text("Fuel type") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(state.registrationNumber, viewModel::onRegistrationNumberChanged, label = { Text("Registration number") }, modifier = Modifier.fillMaxWidth())
                    }
                    if (state.mode == AuthMode.LOGIN) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = state.rememberMe, onCheckedChange = viewModel::onRememberMeChanged)
                            Text("Remember me")
                            Spacer(modifier = Modifier.weight(1f))
                            OutlinedButton(onClick = { viewModel.onModeChanged(AuthMode.RESET) }) { Text("Forgot password?") }
                        }
                        OutlinedButton(
                            onClick = viewModel::loginPreviewUser,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Preview App")
                        }
                    }
                    state.message?.let { msg ->
                        Text(msg, color = if (state.isError) Color(0xFF9A2D2D) else Color(0xFF1B5E20))
                    }
                    Button(onClick = viewModel::submit, modifier = Modifier.fillMaxWidth()) {
                        Text(if (state.mode == AuthMode.REGISTER) "Create account" else if (state.mode == AuthMode.RESET) "Send reset link" else "Sign in")
                    }
                }
            }
        }
    }
    ShowToastMessage(state.message, state.isError)
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
private fun DashboardScreen(
    onOpenFuel: () -> Unit,
    onOpenService: () -> Unit,
    onOpenOther: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit,
    onLogout: () -> Unit,
    onForceLogout: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.forceLogout) { if (state.forceLogout) onForceLogout() }
    RefreshOnResume(viewModel::refresh)
    MobileHome(state, onOpenFuel, onOpenService, onOpenAnalytics, viewModel::refresh,
        topBar = { AppTopBar(state.userName, onOpenAnalytics, onOpenProfile, onOpenSettings, onOpenHelp) { viewModel.signOut(onLogout) } },
        bottomBar = { AppBottomBar(AppRoute.Dashboard.route) { route ->
            when(route) {
                AppRoute.Fuel.route -> onOpenFuel()
                AppRoute.Service.route -> onOpenService()
                AppRoute.Other.route -> onOpenOther()
                AppRoute.Analytics.route -> onOpenAnalytics()
                AppRoute.Profile.route -> onOpenProfile()
            }
        } })
    ShowToastMessage(state.message, state.isError)
}

@Composable
private fun AnalyticsScreen(onBack: () -> Unit, onNavigate: (String) -> Unit, viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RefreshOnResume(viewModel::refresh)
    MobileAnalytics(state, onBack, onNavigate)
    ShowToastMessage(state.message, state.isError)
}

@Composable
private fun FuelScreen(onBack: () -> Unit, onNavigate: (String) -> Unit, viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MobileFuel(state, viewModel, onBack, onNavigate)
    ShowToastMessage(state.message, state.isError)
}

@Composable
private fun FuelHistoryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF4F5B62),
            modifier = Modifier.width(108.dp)
        )
        Text(text = value, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ServiceScreen(onBack: () -> Unit, onNavigate: (String) -> Unit, viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MobileService(state, viewModel, onBack, onNavigate)
    ShowToastMessage(state.message, state.isError)
}

@Composable
private fun OtherScreen(onBack: () -> Unit, onNavigate: (String) -> Unit, viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        topBar = { SimpleTopBar("Other Charges", onBack, showBack = true) },
        bottomBar = { AppBottomBar(currentRoute = AppRoute.Other.route, onNavigate = onNavigate) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(state.otherCategory, viewModel::onOtherCategoryChanged, label = { Text("Category") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(state.otherAmount, viewModel::onOtherAmountChanged, label = { Text("Amount") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(state.otherNotes, viewModel::onOtherNotesChanged, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                    Button(onClick = viewModel::addOtherCharge, modifier = Modifier.fillMaxWidth()) { Text("Save Charge") }
                    if (state.isPreviewMode) {
                        Text(
                            "Preview mode: add charge is disabled.",
                            color = Color(0xFF9A2D2D),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            Text("Other charges history (latest 10)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            val otherItems = state.otherCharges.take(10)
            val otherListState = rememberLazyListState()
            Box(modifier = Modifier.fillMaxWidth().height(240.dp)) {
                LazyColumn(state = otherListState, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize().padding(end = 10.dp)) {
                    items(otherItems) { log ->
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Text("${log.categoryName} | ${inr(log.amount)} | ${log.dateMillis.asDateText()}", modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileScreen(onBack: () -> Unit, onNavigate: (String) -> Unit, onForceLogout: () -> Unit, viewModel: ProfileViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.forceLogout) { if (state.forceLogout) onForceLogout() }
    MobileProfile(state, viewModel, onBack, onNavigate)
    ShowToastMessage(state.message, state.isError)
}

@Composable
private fun SettingsScreen(onBack: () -> Unit, onNavigate: (String) -> Unit, viewModel: ProfileViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ScreenList("Settings", AppRoute.Profile.route, onBack, onNavigate) {
        item { Panel {
            SectionTitle("Mileage calculation")
            Caption("Applies to new fuel entries. Saved entries keep their original method.")
            listOf("full_tank" to "Full tank", "gauge" to "Fuel gauge trigger").forEach { (value, label) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { viewModel.onMileageMethodChanged(value) }, verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.RadioButton(state.mileageMethod == value, { viewModel.onMileageMethodChanged(value) })
                    Text(label)
                }
            }
            if(state.mileageMethod == "gauge") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Use a specific gauge level", Modifier.weight(1f))
                    Switch(state.gaugeTriggerEnabled, viewModel::onGaugeTriggerEnabledChanged)
                }
                if(state.gaugeTriggerEnabled) {
                    Caption("Calculate when the pre-refill level matches:")
                    listOf((0..4).toList(), (5..8).toList()).forEach { levels ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            levels.forEach { level ->
                                FilterChip(state.fuelGaugeTrigger == level.toString(), { viewModel.onFuelGaugeTriggerChanged(level.toString()) },
                                    label = { Text(level.toString()) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp))
                            }
                            if(levels.size == 4) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            Button(viewModel::saveProfile, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !state.isLoading) { Text("Save settings") }
        } }
    }
    ShowToastMessage(state.message, state.isError)
}

@Composable
private fun ReportIssueScreen(onBack: () -> Unit, onNavigate: (String) -> Unit, viewModel: ProfileViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var issueMessage by remember { mutableStateOf("") }
    Scaffold(
        topBar = { SimpleTopBar("Crash & Feedback", onBack, showBack = true) },
        bottomBar = { AppBottomBar(currentRoute = AppRoute.Profile.route, onNavigate = onNavigate) }
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Report an issue", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    if (state.isPreviewMode) {
                        Text(
                            "Preview mode: crash/feedback reporting is disabled.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF9A2D2D)
                        )
                    }
                    Text("Recent diagnostic logs are attached automatically.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = issueMessage,
                        onValueChange = { issueMessage = it },
                        label = { Text("Describe the issue") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                viewModel.submitIssue(type = "feedback", message = issueMessage, page = "report_issue")
                                issueMessage = ""
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Send Feedback") }
                        Button(
                            onClick = {
                                viewModel.submitIssue(type = "crash", message = issueMessage, page = "report_issue")
                                issueMessage = ""
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Report Crash") }
                    }
                }
            }
        }
    }
    ShowToastMessage(state.message, state.isError)
}

@Composable
private fun HelpScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    Scaffold(
        topBar = { SimpleTopBar("Help & FAQ", onBack, showBack = true) },
        bottomBar = { AppBottomBar(currentRoute = AppRoute.Profile.route, onNavigate = onNavigate) }
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HelpFaqCard(
                q = "How is mileage calculated in Full Tank mode?",
                a = "Mileage = (current odometer - last full tank odometer) / total liters filled between those full tank events."
            )
            HelpFaqCard(
                q = "How does Fuel Bar Trigger mode work?",
                a = "Mileage is computed only when your selected fuel bar trigger matches the meter level before fill. Otherwise mileage is NA."
            )
            HelpFaqCard(
                q = "Why do I see NA for mileage?",
                a = "NA appears when trigger conditions are not met or when there is no valid previous segment to calculate distance/liters."
            )
            HelpFaqCard(
                q = "How does auto location work?",
                a = "A blank new fuel entry can suggest a nearby mapped station. You can type manually if permission, GPS, or network access is unavailable. Editing keeps the saved station."
            )
            Spacer(modifier = Modifier.height(VehiwalletTokens.Spacing10))
            Text(
                "Made by a coding enthusiast",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Vehiwallet 0.8.3",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HelpFaqCard(q: String, a: String) {
    ElevatedCard(
        shape = RoundedCornerShape(VehiwalletTokens.Radius16),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = VehiwalletTokens.CardElevationMd)
    ) {
        Column(modifier = Modifier.padding(VehiwalletTokens.Spacing14), verticalArrangement = Arrangement.spacedBy(VehiwalletTokens.Spacing8)) {
            Text(q, fontWeight = FontWeight.SemiBold)
            Text(a, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun AdminScreen(onLogout: () -> Unit, onForceLogout: () -> Unit, viewModel: AdminViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.forceLogout) { if (state.forceLogout) onForceLogout() }

    Scaffold(topBar = { SimpleTopBar("Admin", onBack = {}, showBack = false) }) { padding ->
        LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { OutlinedButton(onClick = { viewModel.signOut(onLogout) }) { Text("Logout") } }
            item { Text("Users: ${state.users.size} | Fuel logs: ${state.logs.size}") }
            items(state.users, key = { it.uid }) { user ->
                Card {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(user.email)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { viewModel.toggleUserStatus(user) }) { Text(if (user.status == "restricted") "Unrestrict" else "Restrict") }
                            OutlinedButton(onClick = { viewModel.deleteUserProfile(user.uid) }) { Text("Delete") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ShowToastMessage(message: String?, isError: Boolean) {
    val context = LocalContext.current
    var lastShown by remember { mutableStateOf("") }
    LaunchedEffect(message) {
        val text = message?.trim().orEmpty()
        if (text.isBlank() || text == lastShown) return@LaunchedEffect
        lastShown = text
        Toast.makeText(
            context,
            if (isError) "Error: $text" else text,
            Toast.LENGTH_SHORT
        ).show()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppTopBar(
    userName: String,
    onAnalytics: () -> Unit,
    onProfile: () -> Unit,
    onSettings: () -> Unit,
    onHelp: () -> Unit,
    onLogout: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = androidx.compose.ui.res.painterResource(id = R.drawable.vehiwallet_logo),
                    contentDescription = null,
                    modifier = Modifier.size(VehiwalletTokens.IconLg),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(VehiwalletTokens.Spacing10))
                Text("Vehiwallet", fontWeight = FontWeight.Bold)
            }
        },
        actions = {
            Box {
                OutlinedButton(onClick = { expanded = true }, shape = RoundedCornerShape(20.dp)) {
                    Icon(imageVector = Icons.Outlined.Person, contentDescription = "User")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(userName.ifBlank { "User" })
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Profile") },
                        leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                        onClick = { expanded = false; onProfile() }
                    )
                    DropdownMenuItem(
                        text = { Text("Settings") },
                        leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                        onClick = { expanded = false; onSettings() }
                    )
                    DropdownMenuItem(
                        text = { Text("Help") },
                        leadingIcon = { Icon(Icons.Outlined.HelpOutline, contentDescription = null) },
                        onClick = { expanded = false; onHelp() }
                    )
                    DropdownMenuItem(
                        text = { Text("Analytics") },
                        leadingIcon = { Icon(Icons.Outlined.BarChart, contentDescription = null) },
                        onClick = { expanded = false; onAnalytics() }
                    )
                    DropdownMenuItem(
                        text = { Text("Logout") },
                        leadingIcon = { Icon(Icons.Outlined.Logout, contentDescription = null) },
                        onClick = { expanded = false; onLogout() }
                    )
                }
            }
        }
    )
}

@Composable
internal fun AppBottomBar(currentRoute: String, onNavigate: (String) -> Unit) {
    val items = listOf(
        Triple(AppRoute.Dashboard.route, "Home", Icons.Outlined.Home),
        Triple(AppRoute.Fuel.route, "Fuel", Icons.Outlined.LocalGasStation),
        Triple(AppRoute.Service.route, "Service", Icons.Outlined.Build),
        Triple(AppRoute.Other.route, "Other", Icons.Outlined.DirectionsCar),
        Triple(AppRoute.Analytics.route, "Stats", Icons.Outlined.BarChart),
        Triple(AppRoute.Profile.route, "Profile", Icons.Outlined.Person)
    )
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        items.forEach { (route, label, icon) ->
            val selected = currentRoute == route
            NavigationBarItem(
                selected = selected,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer),
                onClick = { if (!selected) onNavigate(route) },
                icon = { Icon(imageVector = icon, contentDescription = label) },
                label = { Text(label) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SimpleTopBar(title: String, onBack: () -> Unit, showBack: Boolean) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        title = { Text(title, fontWeight = FontWeight.Bold) },
        navigationIcon = {
            if (showBack) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
            }
        }
    )
}

@Composable
internal fun SummaryCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(VehiwalletTokens.Radius16),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = VehiwalletTokens.CardElevationLow)
    ) {
        Column(modifier = Modifier.padding(VehiwalletTokens.Spacing12), verticalArrangement = Arrangement.spacedBy(VehiwalletTokens.Spacing6)) {
            Box(
                modifier = Modifier
                    .size(width = 34.dp, height = VehiwalletTokens.Spacing4)
                    .background(Color(0xFF0E6E6A), RoundedCornerShape(VehiwalletTokens.Radius20))
            )
            Text(title, style = MaterialTheme.typography.bodySmall)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DashboardSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SkeletonCard(Modifier.weight(1f))
                SkeletonCard(Modifier.weight(1f))
            }
        }
        SkeletonActivityCard()
    }
}

@Composable
private fun SkeletonCard(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(VehiwalletTokens.Radius16),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = VehiwalletTokens.CardElevationLow)
    ) {
        Column(modifier = Modifier.padding(VehiwalletTokens.Spacing12), verticalArrangement = Arrangement.spacedBy(VehiwalletTokens.Spacing8)) {
            Box(modifier = Modifier.fillMaxWidth(0.5f).height(VehiwalletTokens.Spacing10).background(Color(0xFFE9ECEF), RoundedCornerShape(VehiwalletTokens.Radius10)))
            Box(modifier = Modifier.fillMaxWidth(0.7f).height(VehiwalletTokens.Spacing20).background(Color(0xFFE3E7EB), RoundedCornerShape(VehiwalletTokens.Radius10)))
        }
    }
}

@Composable
private fun SkeletonActivityCard() {
    ElevatedCard(
        shape = RoundedCornerShape(VehiwalletTokens.Radius20),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = VehiwalletTokens.CardElevationMd),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(VehiwalletTokens.Spacing14), verticalArrangement = Arrangement.spacedBy(VehiwalletTokens.Spacing8)) {
            Box(modifier = Modifier.fillMaxWidth(0.45f).height(VehiwalletTokens.Spacing14).background(Color(0xFFE9ECEF), RoundedCornerShape(VehiwalletTokens.Radius10)))
            repeat(4) {
                Box(modifier = Modifier.fillMaxWidth().height(36.dp).background(Color(0xFFF1F4F7), RoundedCornerShape(VehiwalletTokens.Radius10)))
            }
        }
    }
}

private fun Long.asDateText(): String {
    if (this <= 0L) return "-"
    val format = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    return format.format(Date(this))
}

private fun inr(value: Double): String = "INR ${"%.2f".format(value)}"
