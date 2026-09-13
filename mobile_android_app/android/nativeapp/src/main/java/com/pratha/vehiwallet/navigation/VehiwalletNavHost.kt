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
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
        navController.navigate(route) { launchSingleTop = true }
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
                onOpenFuel = { navController.navigate(AppRoute.Fuel.route) },
                onOpenService = { navController.navigate(AppRoute.Service.route) },
                onOpenOther = { navController.navigate(AppRoute.Other.route) },
                onOpenAnalytics = { navController.navigate(AppRoute.Analytics.route) },
                onOpenProfile = { navController.navigate(AppRoute.Profile.route) },
                onOpenSettings = { navController.navigate(AppRoute.Settings.route) },
                onOpenHelp = { navController.navigate(AppRoute.Help.route) },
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
                .background(Color(0xFFF7F2EC))
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Vehiwallet", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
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
    var refreshing by remember { mutableStateOf(false) }
    val pullRefreshState = rememberPullRefreshState(
        refreshing = refreshing,
        onRefresh = {
            refreshing = true
            viewModel.refresh()
        }
    )
    LaunchedEffect(state.forceLogout) { if (state.forceLogout) onForceLogout() }
    LaunchedEffect(state.isLoading, refreshing) {
        if (refreshing && !state.isLoading) {
            delay(220)
            refreshing = false
        }
    }
    val nowDate = Date()
    val monthFmt = SimpleDateFormat("yyyy-MM", Locale.getDefault())
    val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    val monthKey = monthFmt.format(nowDate)
    val dayKey = dayFmt.format(nowDate)
    val monthFuel = state.fuelLogs.filter { monthFmt.format(Date(it.dateMillis)) == monthKey }.sumOf { it.fuelTotalCost }
    val monthService = state.serviceLogs.filter { monthFmt.format(Date(it.dateMillis)) == monthKey }.sumOf { it.amount }
    val monthOther = state.otherCharges.filter { monthFmt.format(Date(it.dateMillis)) == monthKey }.sumOf { it.amount }
    val monthTotal = monthFuel + monthService + monthOther
    val dayFuel = state.fuelLogs.filter { dayFmt.format(Date(it.dateMillis)) == dayKey }.sumOf { it.fuelTotalCost }
    val dayService = state.serviceLogs.filter { dayFmt.format(Date(it.dateMillis)) == dayKey }.sumOf { it.amount }
    val dayOther = state.otherCharges.filter { dayFmt.format(Date(it.dateMillis)) == dayKey }.sumOf { it.amount }
    val dayTotal = dayFuel + dayService + dayOther
    val daysElapsed = (SimpleDateFormat("dd", Locale.getDefault()).format(nowDate).toIntOrNull() ?: 1).coerceAtLeast(1)
    val avgDailyMonth = monthTotal / daysElapsed
    val monthInsights = listOf(
        "Today Spend" to inr(dayTotal),
        "Month Spend" to inr(monthTotal),
        "Avg/Day" to inr(avgDailyMonth),
        "Fuel (Month)" to inr(monthFuel),
        "Service (Month)" to inr(monthService),
        "Other (Month)" to inr(monthOther)
    )
    var selectedInsightIndex by remember { mutableStateOf(-1) }

    Scaffold(
        topBar = {
            AppTopBar(
                userName = state.userName,
                onAnalytics = onOpenAnalytics,
                onProfile = onOpenProfile,
                onSettings = onOpenSettings,
                onHelp = onOpenHelp,
                onLogout = { viewModel.signOut(onLogout) }
            )
        },
        bottomBar = {
            AppBottomBar(currentRoute = AppRoute.Dashboard.route) { route ->
                when (route) {
                    AppRoute.Dashboard.route -> {}
                    AppRoute.Fuel.route -> onOpenFuel()
                    AppRoute.Service.route -> onOpenService()
                    AppRoute.Other.route -> onOpenOther()
                    AppRoute.Analytics.route -> onOpenAnalytics()
                    AppRoute.Profile.route -> onOpenProfile()
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFFF3ECE4), Color(0xFFF7F2EC), Color(0xFFF6F8F9))))
                .pullRefresh(pullRefreshState)
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = Color(0xFF0F6E6A)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Expense dashboard", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Track fuel, service, and other costs with live mileage insights. Pull down to refresh.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE9FFFD))
                }
            }

            if (state.isLoading) {
                DashboardSkeleton()
            } else {
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 10 })
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Insights", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                items(monthInsights.size) { idx ->
                    val item = monthInsights[idx]
                    StoryInsightCard(
                        title = item.first,
                        value = item.second,
                        index = idx,
                        onClick = { selectedInsightIndex = idx }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SummaryCard("Total Fuel Expense", inr(state.stats.fuelSpend), Modifier.weight(1f))
                SummaryCard("Total Service", inr(state.stats.serviceSpend), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SummaryCard("Other Charges", inr(state.stats.otherSpend), Modifier.weight(1f))
                SummaryCard("Total Expense", inr(state.stats.totalSpend), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SummaryCard("Latest Mileage", state.stats.latestMileage?.let { "%.2f km/L".format(it) } ?: "NA", Modifier.weight(1f))
                SummaryCard("Average Mileage", state.stats.averageMileage?.let { "%.2f km/L".format(it) } ?: "NA", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SummaryCard("Fuel logs", state.stats.fuelLogCount.toString(), Modifier.weight(1f))
                SummaryCard("Last fuel bar", state.stats.lastMeterLevel?.toString() ?: "NA", Modifier.weight(1f))
            }

            HorizontalDivider()
            val activities = buildList {
                addAll(state.fuelLogs.map { "Fuel | ${inr(it.fuelTotalCost)} | ${it.location}" to it.dateMillis })
                addAll(state.serviceLogs.map { "Service | ${inr(it.amount)} | ${it.stationName}" to it.dateMillis })
                addAll(state.otherCharges.map { "Other | ${inr(it.amount)} | ${it.categoryName}" to it.dateMillis })
            }.sortedByDescending { it.second }.take(10)

            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Recent Activity", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    val activityListState = rememberLazyListState()
                    Box(modifier = Modifier.fillMaxWidth().height(250.dp)) {
                        if (activities.isEmpty()) {
                            Text("No recent entries.", modifier = Modifier.padding(top = 8.dp))
                        } else {
                            LazyColumn(state = activityListState, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize().padding(end = 10.dp)) {
                                items(activities) { (line, time) ->
                                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFB))) {
                                        Text("${time.asDateText()}  $line", modifier = Modifier.padding(12.dp))
                                    }
                                }
                            }
                            VerticalListScrollIndicator(
                                listState = activityListState,
                                totalItems = activities.size,
                                trackHeight = 250,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }
                }
            }
                    }
                }
            }
        }
            PullRefreshIndicator(
                refreshing = refreshing,
                state = pullRefreshState,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
    if (selectedInsightIndex >= 0) {
        StoryInsightViewerDialog(
            insights = monthInsights,
            startIndex = selectedInsightIndex,
            onDismiss = { selectedInsightIndex = -1 }
        )
    }
    ShowToastMessage(state.message, state.isError)
}

@Composable
private fun AnalyticsScreen(onBack: () -> Unit, onNavigate: (String) -> Unit, viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val monthRows = remember(state.fuelLogs, state.serviceLogs, state.otherCharges) {
        val monthly = mutableMapOf<String, Double>()
        val monthFormat = SimpleDateFormat("yyyy-MM", Locale.US)
        val labelFormat = SimpleDateFormat("MMM yyyy", Locale.getDefault())
        state.fuelLogs.forEach { log ->
            val key = monthFormat.format(Date(log.dateMillis))
            monthly[key] = (monthly[key] ?: 0.0) + log.fuelTotalCost
        }
        state.serviceLogs.forEach { log ->
            val key = monthFormat.format(Date(log.dateMillis))
            monthly[key] = (monthly[key] ?: 0.0) + log.amount
        }
        state.otherCharges.forEach { log ->
            val key = monthFormat.format(Date(log.dateMillis))
            monthly[key] = (monthly[key] ?: 0.0) + log.amount
        }
        monthly.entries
            .sortedBy { it.key }
            .takeLast(6)
            .map { entry ->
                val label = runCatching { labelFormat.format(monthFormat.parse(entry.key) ?: Date()) }.getOrDefault(entry.key)
                label to entry.value
            }
    }
    val maxMonth = monthRows.maxOfOrNull { it.second } ?: 1.0

    Scaffold(
        topBar = { SimpleTopBar("Analytics", onBack, showBack = true) },
        bottomBar = { AppBottomBar(currentRoute = AppRoute.Analytics.route, onNavigate = onNavigate) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFFF4EEE7), Color(0xFFF7F2EC))))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Quick analytics", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text("For full trend charts, export, and deep filters, use the web Analytics page.", style = MaterialTheme.typography.bodySmall)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SummaryCard("Total Expense", inr(state.stats.totalSpend), Modifier.weight(1f))
                SummaryCard("Fuel Spend", inr(state.stats.fuelSpend), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SummaryCard("Service + Other", inr(state.stats.serviceSpend + state.stats.otherSpend), Modifier.weight(1f))
                SummaryCard("Fuel Fills", state.stats.fuelLogCount.toString(), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SummaryCard("Latest Mileage", state.stats.latestMileage?.let { "%.2f km/L".format(it) } ?: "NA", Modifier.weight(1f))
                SummaryCard("Avg Mileage", state.stats.averageMileage?.let { "%.2f km/L".format(it) } ?: "NA", Modifier.weight(1f))
            }

            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Last 6 months spend trend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (monthRows.isEmpty()) {
                        Text("No entries yet.")
                    } else {
                        monthRows.forEach { row ->
                            val widthFraction = (row.second / maxMonth).toFloat().coerceIn(0.08f, 1f)
                            Text("${row.first}  ${inr(row.second)}", style = MaterialTheme.typography.bodySmall)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(widthFraction)
                                    .height(10.dp)
                                    .background(Color(0xFF0E6E6A), RoundedCornerShape(20.dp))
                            )
                        }
                    }
                }
            }
        }
    }
    ShowToastMessage(state.message, state.isError)
}

@Composable
private fun FuelScreen(onBack: () -> Unit, onNavigate: (String) -> Unit, viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var autoLocating by remember { mutableStateOf(false) }
    var locationHint by remember { mutableStateOf("") }
    var locationError by remember { mutableStateOf(false) }
    var locationSuggestions by remember { mutableStateOf(emptyList<String>()) }
    var locationSuggestionExpanded by remember { mutableStateOf(false) }
    var suggestionJob by remember { mutableStateOf<Job?>(null) }
    var fuelTabIndex by remember { mutableStateOf(0) }
    var historySearchQuery by rememberSaveable { mutableStateOf("") }
    var selectedStation by rememberSaveable { mutableStateOf("All Stations") }
    var historyFromDate by rememberSaveable { mutableStateOf<Long?>(null) }
    var historyToDate by rememberSaveable { mutableStateOf<Long?>(null) }
    var stationFilterExpanded by remember { mutableStateOf(false) }
    val shortDateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    fun pickDate(initialMillis: Long, onSelected: (Long) -> Unit) {
        val calendar = java.util.Calendar.getInstance().apply {
            timeInMillis = if (initialMillis > 0L) initialMillis else System.currentTimeMillis()
        }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val selected = java.util.Calendar.getInstance().apply {
                    set(year, month, dayOfMonth, 12, 0, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }
                onSelected(selected.timeInMillis)
            },
            calendar.get(java.util.Calendar.YEAR),
            calendar.get(java.util.Calendar.MONTH),
            calendar.get(java.util.Calendar.DAY_OF_MONTH)
        ).show()
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            autoLocating = true
            locationHint = "Waiting... auto fetching location"
            locationError = false
            scope.launch {
                mapNearestFuelPump(
                    context = context,
                    onResolved = { label, distance ->
                        autoLocating = false
                        viewModel.setLocationFromDevice(label)
                        locationHint = if (distance > 200) {
                            "Far from pump. Nearest: $label (${distance.toInt()}m)"
                        } else {
                            "Nearest petrol pump: $label (${distance.toInt()}m)"
                        }
                        locationError = distance > 200
                    },
                    onFallback = { fallback ->
                        autoLocating = false
                        viewModel.setLocationFromDevice(fallback)
                        locationHint = "Mapped using coordinates fallback."
                        locationError = true
                    },
                    onError = { msg ->
                        autoLocating = false
                        locationHint = msg
                        locationError = true
                    }
                )
            }
        } else {
            autoLocating = false
            locationHint = "Location permission denied. Enable it in app settings."
            locationError = true
        }
    }

    fun requestAndMapLocation() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            autoLocating = true
            locationHint = "Waiting... auto fetching location"
            locationError = false
            scope.launch {
                mapNearestFuelPump(
                    context = context,
                    onResolved = { label, distance ->
                        autoLocating = false
                        viewModel.setLocationFromDevice(label)
                        locationHint = if (distance > 200) {
                            "Far from pump. Nearest: $label (${distance.toInt()}m)"
                        } else {
                            "Nearest petrol pump: $label (${distance.toInt()}m)"
                        }
                        locationError = distance > 200
                    },
                    onFallback = { fallback ->
                        autoLocating = false
                        viewModel.setLocationFromDevice(fallback)
                        locationHint = "Mapped using coordinates fallback."
                        locationError = true
                    },
                    onError = { msg ->
                        autoLocating = false
                        locationHint = msg
                        locationError = true
                    }
                )
            }
        } else {
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    LaunchedEffect(state.location) {
        val query = state.location.trim()
        suggestionJob?.cancel()
        if (query.length < 3) {
            locationSuggestions = emptyList()
            locationSuggestionExpanded = false
            return@LaunchedEffect
        }
        suggestionJob = scope.launch {
            val rows = fetchLocationSuggestions(query)
            locationSuggestions = rows
            locationSuggestionExpanded = rows.isNotEmpty()
        }
    }

    LaunchedEffect(Unit) {
        if (state.location.isBlank()) {
            requestAndMapLocation()
        }
    }
    val stationOptions = remember(state.fuelLogs) {
        listOf("All Stations") + state.fuelLogs
            .map { it.stationName.ifBlank { it.location }.ifBlank { "Unknown" } }
            .distinct()
            .sorted()
    }
    val filteredFuelLogs = remember(state.fuelLogs, historySearchQuery, selectedStation, historyFromDate, historyToDate) {
        state.fuelLogs.filter { log ->
            val stationLabel = log.stationName.ifBlank { log.location }
            val matchesStation = selectedStation == "All Stations" || stationLabel == selectedStation
            val matchesFrom = historyFromDate == null || log.dateMillis >= historyFromDate!!
            val matchesTo = historyToDate == null || log.dateMillis <= historyToDate!! + 86_399_999L
            val searchBlob = listOf(
                stationLabel,
                log.location,
                log.fuelType,
                log.notes,
                shortDateFormat.format(Date(log.dateMillis)),
                log.dateMillis.asDateText(),
                FuelLogEngine.formatNumber(log.odometerReading)
            ).joinToString(" ").lowercase(Locale.getDefault())
            val matchesSearch = historySearchQuery.isBlank() || searchBlob.contains(historySearchQuery.trim().lowercase(Locale.getDefault()))
            matchesStation && matchesFrom && matchesTo && matchesSearch
        }.sortedByDescending { it.dateMillis }
    }

    Scaffold(
        topBar = { SimpleTopBar("Fuel Fill-Up", onBack, showBack = true) },
        bottomBar = { AppBottomBar(currentRoute = AppRoute.Fuel.route, onNavigate = onNavigate) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFFF4EEE7), Color(0xFFF7F2EC))))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = fuelTabIndex == 0,
                    onClick = { fuelTabIndex = 0 },
                    shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.weight(1f)
                ) { Text("Fuel Entry") }
                SegmentedButton(
                    selected = fuelTabIndex == 1,
                    onClick = { fuelTabIndex = 1 },
                    shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.weight(1f)
                ) { Text("Fuel History") }
            }

            if (fuelTabIndex == 0) {
                LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f, fill = true), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        ElevatedCard(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Fields marked * are required.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF4F5B62))
                                if (state.editingFuelLogId != null) {
                                    FilterChip(selected = true, onClick = {}, label = { Text("Editing existing fuel entry") })
                                }
                                if (state.message != null) {
                                    Text(
                                        text = state.message ?: "",
                                        color = if (state.isError) Color(0xFF9A2D2D) else Color(0xFF1B5E20),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Text("Fuel Date *", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                OutlinedButton(
                                    onClick = { pickDate(state.fuelDateMillis) { viewModel.onFuelDateChanged(it) } },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(shortDateFormat.format(Date(if (state.fuelDateMillis > 0L) state.fuelDateMillis else System.currentTimeMillis())))
                                }
                                OutlinedTextField(
                                    state.odometerReading,
                                    viewModel::onOdometerChanged,
                                    label = { Text("Odometer Reading (km) *") },
                                    modifier = Modifier.fillMaxWidth(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                                )
                                OutlinedTextField(
                                    state.fuelVolume,
                                    viewModel::onFuelVolumeChanged,
                                    label = { Text("Fuel Volume (L) *") },
                                    modifier = Modifier.fillMaxWidth(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                                )
                                OutlinedTextField(
                                    state.fuelPrice,
                                    viewModel::onFuelPriceChanged,
                                    label = { Text("Fuel Price / Litre *") },
                                    modifier = Modifier.fillMaxWidth(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                                )
                                OutlinedTextField(
                                    state.fuelTotalCost,
                                    viewModel::onFuelTotalCostChanged,
                                    label = { Text("Total Fuel Cost *") },
                                    modifier = Modifier.fillMaxWidth(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                                )
                                Box {
                                    OutlinedTextField(
                                        state.location,
                                        viewModel::onLocationChanged,
                                        label = { Text("Fuel Station / Location *") },
                                        modifier = Modifier.fillMaxWidth(),
                                        placeholder = { Text("Type station or location for suggestions") }
                                    )
                                    DropdownMenu(
                                        expanded = locationSuggestionExpanded,
                                        onDismissRequest = { locationSuggestionExpanded = false },
                                        modifier = Modifier.fillMaxWidth(0.92f).background(Color.White).offset(y = 64.dp)
                                    ) {
                                        locationSuggestions.forEach { suggestion ->
                                            DropdownMenuItem(
                                                text = { Text(suggestion) },
                                                onClick = {
                                                    viewModel.onLocationChanged(suggestion)
                                                    locationSuggestionExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(onClick = { requestAndMapLocation() }, modifier = Modifier.weight(1f)) { Text("Auto Locate") }
                                    OutlinedButton(
                                        onClick = {
                                            val query = if (state.location.isBlank()) "nearest petrol pump" else state.location
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${URLEncoder.encode(query, "UTF-8")}"))
                                            context.startActivity(intent)
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Pin / Search Map") }
                                }
                                if (autoLocating) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Text("Waiting... auto fetching location", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                if (locationHint.isNotBlank()) {
                                    Text(
                                        locationHint,
                                        color = if (locationError) Color(0xFF9A2D2D) else Color(0xFF1B5E20),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                OutlinedTextField(
                                    state.meterLevel,
                                    viewModel::onMeterLevelChanged,
                                    label = { Text("Fuel Level Before Refuelling *") },
                                    modifier = Modifier.fillMaxWidth(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                                OutlinedTextField(
                                    state.meterLevelAfter,
                                    viewModel::onMeterLevelAfterChanged,
                                    label = { Text("Fuel Level After Refuelling *") },
                                    modifier = Modifier.fillMaxWidth(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                                OutlinedTextField(state.notes, viewModel::onNotesChanged, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(checked = state.fullTank, onCheckedChange = viewModel::onFullTankChanged)
                                    Text("Full tank", modifier = Modifier.padding(start = 8.dp))
                                }
                                Text(
                                    "Mileage preview: ${state.draftMileageValue?.let { "%.2f km/L".format(it) } ?: "NA"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF0E6E6A),
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (state.editingFuelLogId == null) {
                                    Button(onClick = viewModel::addFuelLog, modifier = Modifier.fillMaxWidth()) { Text("Save Entry") }
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        Button(onClick = viewModel::addFuelLog, modifier = Modifier.weight(1f)) { Text("Save Changes") }
                                        OutlinedButton(onClick = viewModel::cancelFuelEditing, modifier = Modifier.weight(1f)) { Text("Cancel") }
                                    }
                                }
                                if (state.isPreviewMode) {
                                    Text(
                                        "Preview mode: add entry is disabled.",
                                        color = Color(0xFF9A2D2D),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                ElevatedCard(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Search and filter fuel logs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = historySearchQuery,
                            onValueChange = { historySearchQuery = it },
                            label = { Text("Search station, date, notes, odometer") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box {
                            OutlinedButton(onClick = { stationFilterExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text("Fuel Station: $selectedStation")
                            }
                            DropdownMenu(
                                expanded = stationFilterExpanded,
                                onDismissRequest = { stationFilterExpanded = false },
                                modifier = Modifier.fillMaxWidth(0.92f).background(Color.White)
                            ) {
                                stationOptions.forEach { station ->
                                    DropdownMenuItem(
                                        text = { Text(station) },
                                        onClick = {
                                            selectedStation = station
                                            stationFilterExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { pickDate(historyFromDate ?: System.currentTimeMillis()) { historyFromDate = it } },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("From: ${historyFromDate?.let { shortDateFormat.format(Date(it)) } ?: "Any"}")
                            }
                            OutlinedButton(
                                onClick = { pickDate(historyToDate ?: System.currentTimeMillis()) { historyToDate = it } },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("To: ${historyToDate?.let { shortDateFormat.format(Date(it)) } ?: "Any"}")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                historySearchQuery = ""
                                selectedStation = "All Stations"
                                historyFromDate = null
                                historyToDate = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Clear Filters")
                        }
                    }
                }
                Text("Fuel logs (${filteredFuelLogs.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                val fuelListState = rememberLazyListState()
                Box(modifier = Modifier.fillMaxWidth().weight(1f, fill = true)) {
                    if (filteredFuelLogs.isEmpty()) {
                        ElevatedCard(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("No fuel logs found", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (state.fuelLogs.isEmpty()) "Add your first fuel entry to start tracking history." else "Try changing the search term or clearing filters.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    } else {
                        LazyColumn(state = fuelListState, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize().padding(end = 10.dp)) {
                            items(filteredFuelLogs, key = { it.id }) { log ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        viewModel.startEditingFuelLog(log)
                                        fuelTabIndex = 0
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(log.stationName.ifBlank { log.location }, fontWeight = FontWeight.Bold)
                                        Text(log.dateMillis.asDateText(), style = MaterialTheme.typography.bodySmall, color = Color(0xFF4F5B62))
                                        FuelHistoryRow("Fuel type", log.fuelType.ifBlank { "Fuel" })
                                        FuelHistoryRow("Odometer", "${FuelLogEngine.formatNumber(log.odometerReading)} km")
                                        FuelHistoryRow("Volume", "${FuelLogEngine.formatNumber(log.fuelVolume)} L")
                                        FuelHistoryRow("Price/L", inr(log.fuelPrice))
                                        FuelHistoryRow("Total cost", inr(log.fuelTotalCost))
                                        FuelHistoryRow("Before level", log.meterLevel?.toString() ?: "NA")
                                        FuelHistoryRow("After level", log.meterLevelAfter?.toString() ?: "NA")
                                        FuelHistoryRow("Full tank", if (log.fullTank) "Yes" else "No")
                                        FuelHistoryRow("Mileage", log.mileageValue?.let { "%.2f km/L".format(it) } ?: "NA")
                                        if (log.notes.isNotBlank()) {
                                            FuelHistoryRow("Notes", log.notes)
                                        }
                                        Text("Tap to edit", style = MaterialTheme.typography.labelMedium, color = Color(0xFF0E6E6A), fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                        VerticalListScrollIndicator(
                            listState = fuelListState,
                            totalItems = filteredFuelLogs.size,
                            trackHeight = 360,
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                }
            }
        }
    }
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
    Scaffold(
        topBar = { SimpleTopBar("Service", onBack, showBack = true) },
        bottomBar = { AppBottomBar(currentRoute = AppRoute.Service.route, onNavigate = onNavigate) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFFF4EEE7), Color(0xFFF7F2EC))))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(state.serviceStation, viewModel::onServiceStationChanged, label = { Text("Service station") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(state.serviceOdometer, viewModel::onServiceOdometerChanged, label = { Text("Odometer") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(state.serviceAmount, viewModel::onServiceAmountChanged, label = { Text("Amount") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(state.serviceNotes, viewModel::onServiceNotesChanged, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                    Button(onClick = viewModel::addServiceLog, modifier = Modifier.fillMaxWidth()) { Text("Save Service") }
                    if (state.isPreviewMode) {
                        Text(
                            "Preview mode: add service is disabled.",
                            color = Color(0xFF9A2D2D),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            Text("Service history (latest 10)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            val serviceItems = state.serviceLogs.take(10)
            val serviceListState = rememberLazyListState()
            Box(modifier = Modifier.fillMaxWidth().weight(1f, fill = true)) {
                LazyColumn(state = serviceListState, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize().padding(end = 10.dp)) {
                    items(serviceItems) { log ->
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Text("${log.stationName} | ${inr(log.amount)} | ${log.dateMillis.asDateText()}", modifier = Modifier.padding(12.dp))
                        }
                    }
                }
                VerticalListScrollIndicator(
                    listState = serviceListState,
                    totalItems = serviceItems.size,
                    trackHeight = 360,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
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
                .background(Brush.verticalGradient(listOf(Color(0xFFF4EEE7), Color(0xFFF7F2EC))))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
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
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Text("${log.categoryName} | ${inr(log.amount)} | ${log.dateMillis.asDateText()}", modifier = Modifier.padding(12.dp))
                        }
                    }
                }
                VerticalListScrollIndicator(
                    listState = otherListState,
                    totalItems = otherItems.size,
                    trackHeight = 240,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
}

@Composable
private fun ProfileScreen(onBack: () -> Unit, onNavigate: (String) -> Unit, onForceLogout: () -> Unit, viewModel: ProfileViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.forceLogout) { if (state.forceLogout) onForceLogout() }

    Scaffold(
        topBar = { SimpleTopBar("Profile", onBack, showBack = true) },
        bottomBar = { AppBottomBar(currentRoute = AppRoute.Profile.route, onNavigate = onNavigate) }
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFF3ECE4), Color(0xFFF7F2EC)))).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Vehicle profile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(state.firstName, viewModel::onFirstNameChanged, label = { Text("First name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(state.lastName, viewModel::onLastNameChanged, label = { Text("Last name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(state.gender, viewModel::onGenderChanged, label = { Text("Gender") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(state.vehicleType, viewModel::onVehicleTypeChanged, label = { Text("Vehicle type") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(state.vehicleModel, viewModel::onVehicleModelChanged, label = { Text("Vehicle model") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(state.fuelType, viewModel::onFuelTypeChanged, label = { Text("Fuel type") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(state.registrationNumber, viewModel::onRegistrationNumberChanged, label = { Text("Registration number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                }
            }

            Button(onClick = viewModel::saveProfile, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), shape = RoundedCornerShape(14.dp)) {
                Text("Save changes")
            }

            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("More options", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    OutlinedButton(onClick = { onNavigate(AppRoute.Settings.route) }, modifier = Modifier.fillMaxWidth()) { Text("Open Settings") }
                    OutlinedButton(onClick = { onNavigate(AppRoute.Help.route) }, modifier = Modifier.fillMaxWidth()) { Text("Help / FAQ") }
                    OutlinedButton(onClick = { onNavigate(AppRoute.ReportIssue.route) }, modifier = Modifier.fillMaxWidth()) { Text("Crash & Feedback") }
                }
            }
        }
    }
    ShowToastMessage(state.message, state.isError)
}

@Composable
private fun SettingsScreen(onBack: () -> Unit, onNavigate: (String) -> Unit, viewModel: ProfileViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        topBar = { SimpleTopBar("Settings", onBack, showBack = true) },
        bottomBar = { AppBottomBar(currentRoute = AppRoute.Profile.route, onNavigate = onNavigate) }
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFF3ECE4), Color(0xFFF7F2EC)))).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Mileage Calculation Method", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = state.mileageMethod == "full_tank",
                            onClick = { viewModel.onMileageMethodChanged("full_tank") },
                            shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                        ) { Text("Full tank") }
                        SegmentedButton(
                            selected = state.mileageMethod == "gauge",
                            onClick = { viewModel.onMileageMethodChanged("gauge") },
                            shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                        ) { Text("Fuel bar trigger") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Switch(checked = state.gaugeTriggerEnabled, onCheckedChange = viewModel::onGaugeTriggerEnabledChanged)
                        Text("Calculate only when fuel bar equals trigger")
                    }
                    OutlinedTextField(
                        value = state.fuelGaugeTrigger,
                        onValueChange = viewModel::onFuelGaugeTriggerChanged,
                        label = { Text("Fuel bar trigger (integer)") },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = state.mileageMethod == "gauge" && state.gaugeTriggerEnabled,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            }
            Button(onClick = viewModel::saveProfile, modifier = Modifier.fillMaxWidth()) { Text("Save settings") }
        }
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
            modifier = Modifier.padding(padding).fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFF3ECE4), Color(0xFFF7F2EC)))).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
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
            modifier = Modifier.padding(padding).fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFF3ECE4), Color(0xFFF7F2EC)))).verticalScroll(rememberScrollState()).padding(16.dp),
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
                a = "Tap Auto Locate. The app fetches your position and maps the nearest petrol pump label, with distance warning if far."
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
        colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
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
private fun ShowToastMessage(message: String?, isError: Boolean) {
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
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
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
private fun AppBottomBar(currentRoute: String, onNavigate: (String) -> Unit) {
    val items = listOf(
        Triple(AppRoute.Dashboard.route, "Home", Icons.Outlined.Home),
        Triple(AppRoute.Fuel.route, "Fuel", Icons.Outlined.LocalGasStation),
        Triple(AppRoute.Service.route, "Service", Icons.Outlined.Build),
        Triple(AppRoute.Other.route, "Other", Icons.Outlined.DirectionsCar),
        Triple(AppRoute.Analytics.route, "Stats", Icons.Outlined.BarChart),
        Triple(AppRoute.Profile.route, "Profile", Icons.Outlined.Person)
    )
    NavigationBar(containerColor = Color.White) {
        items.forEach { (route, label, icon) ->
            val selected = currentRoute == route
            NavigationBarItem(
                selected = selected,
                onClick = { if (!selected) onNavigate(route) },
                icon = { Icon(imageVector = icon, contentDescription = label) },
                label = { Text(label) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleTopBar(title: String, onBack: () -> Unit, showBack: Boolean) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
        title = { Text(title, fontWeight = FontWeight.Bold) },
        navigationIcon = {
            if (showBack) {
                FilterChip(
                    selected = false,
                    onClick = onBack,
                    label = { Text("Back") },
            modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    )
}

@Composable
private fun SummaryCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(VehiwalletTokens.Radius16),
        colors = CardDefaults.cardColors(containerColor = Color.White),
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
private fun StoryInsightCard(title: String, value: String, index: Int, onClick: () -> Unit) {
    val palette = when (index % 5) {
        0 -> listOf(Color(0xFF0E6E6A), Color(0xFF21A39A), Color(0xFF73DDD5))
        1 -> listOf(Color(0xFF324A8F), Color(0xFF4F6CC2), Color(0xFF8FA8F2))
        2 -> listOf(Color(0xFF8D3E59), Color(0xFFC05D82), Color(0xFFF3A1C0))
        3 -> listOf(Color(0xFF5D4A1F), Color(0xFF8B6E32), Color(0xFFD2B16A))
        else -> listOf(Color(0xFF3A4F25), Color(0xFF5B7A3A), Color(0xFFA0C47A))
    }
    ElevatedCard(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = VehiwalletTokens.CardElevationMd),
        modifier = Modifier.size(124.dp).clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(palette))
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(VehiwalletTokens.Spacing12),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text("View", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.9f))
                }
                Column(verticalArrangement = Arrangement.spacedBy(VehiwalletTokens.Spacing4)) {
                    Text(title, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(value, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StoryInsightViewerDialog(
    insights: List<Pair<String, String>>,
    startIndex: Int,
    onDismiss: () -> Unit
) {
    if (insights.isEmpty()) return
    val context = LocalContext.current
    val pagerState = rememberPagerState(
        initialPage = startIndex.coerceIn(0, insights.lastIndex),
        pageCount = { insights.size }
    )
    val scope = rememberCoroutineScope()
    var muted by remember { mutableStateOf(false) }
    val player = remember {
        runCatching { MediaPlayer.create(context, R.raw.beauty_story_loop) }.getOrNull()
    }
    LaunchedEffect(player, muted) {
        player?.setVolume(if (muted) 0f else 0.18f, if (muted) 0f else 0.18f)
    }
    DisposableEffect(player) {
        if (player != null) {
            player.isLooping = true
            runCatching { if (!player.isPlaying) player.start() }
        }
        onDispose {
            runCatching {
                player?.stop()
                player?.release()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                val item = insights[page]
                val palette = when (page % 5) {
                    0 -> listOf(Color(0xFF0F6E6A), Color(0xFF1B8E88), Color(0xFF3DBAB2))
                    1 -> listOf(Color(0xFF5A3D9A), Color(0xFF7A59C5), Color(0xFF9F84E1))
                    2 -> listOf(Color(0xFFB24A35), Color(0xFFD36A4A), Color(0xFFE79A72))
                    3 -> listOf(Color(0xFF1F4E79), Color(0xFF3E78AD), Color(0xFF6CA3D3))
                    else -> listOf(Color(0xFF3D5B2A), Color(0xFF5E8545), Color(0xFF8DBD6A))
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(palette))
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable {
                                    if (pagerState.currentPage > 0) {
                                        scope.launch {
                                            pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                        }
                                    }
                                }
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable {
                                    if (pagerState.currentPage < insights.lastIndex) {
                                        scope.launch {
                                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                        }
                                    }
                                }
                        )
                    }
                    Column(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Image(
                            painter = androidx.compose.ui.res.painterResource(id = R.drawable.vehiwallet_logo),
                            contentDescription = null,
                            modifier = Modifier.size(72.dp).align(Alignment.CenterHorizontally),
                            contentScale = ContentScale.Crop
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(VehiwalletTokens.Spacing10)
                        ) {
                            Text(item.first, style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
                            Text(item.second, style = MaterialTheme.typography.displaySmall, color = Color.White, fontWeight = FontWeight.ExtraBold)
                            Text(
                                "Swipe for next insight",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFEAF8F7)
                            )
                        }
                        Text(
                            "Insight ${page + 1} / ${insights.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp, start = 16.dp, end = 16.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(insights.size) { idx ->
                    val active = idx == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .background(
                                if (active) Color.White else Color.White.copy(alpha = 0.35f),
                                RoundedCornerShape(12.dp)
                            )
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 24.dp, end = 6.dp)
            ) {
                Icon(Icons.Outlined.Close, contentDescription = "Close insights", tint = Color.White)
            }
            IconButton(
                onClick = { muted = !muted },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 24.dp, start = 8.dp)
            ) {
                Icon(
                    imageVector = if (muted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                    contentDescription = "Toggle audio",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun VerticalListScrollIndicator(
    listState: androidx.compose.foundation.lazy.LazyListState,
    totalItems: Int,
    trackHeight: Int = 240,
    modifier: Modifier = Modifier
) {
    if (totalItems <= 0) return
    val visibleItems = listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
    val proportion = (visibleItems.toFloat() / totalItems.toFloat()).coerceIn(0.12f, 1f)
    val thumbHeight = (trackHeight.toFloat() * proportion).dp
    val maxOffset = (trackHeight.toFloat() - trackHeight.toFloat() * proportion).coerceAtLeast(0f)
    val scrollRatio = if (totalItems <= visibleItems) 0f
    else listState.firstVisibleItemIndex.toFloat() / (totalItems - visibleItems).toFloat()
    val offsetY = (maxOffset * scrollRatio).dp

    Box(
        modifier = modifier
            .width(4.dp)
            .height(trackHeight.dp)
            .background(Color(0xFFDDE4E9), RoundedCornerShape(20.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(thumbHeight)
                .offset(y = offsetY)
                .background(Color(0xFF0E6E6A), RoundedCornerShape(20.dp))
        )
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
        colors = CardDefaults.cardColors(containerColor = Color.White),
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
        colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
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

private data class GeoPoint(val lat: Double, val lon: Double)
private data class PumpResult(val label: String, val distanceMeters: Double)

private suspend fun fetchLocationSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
    runCatching {
        val url = URL(
            "https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&limit=5&q=${
                URLEncoder.encode(query, "UTF-8")
            }"
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Vehiwallet/1.0")
        }
        if (conn.responseCode !in 200..299) return@runCatching emptyList<String>()
        val body = BufferedReader(conn.inputStream.reader()).use { it.readText() }
        val arr = org.json.JSONArray(body)
        buildList {
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i) ?: continue
                val display = row.optString("display_name")
                if (display.isNotBlank()) add(display)
            }
        }
    }.getOrElse { emptyList() }
}

@SuppressLint("MissingPermission")
private suspend fun mapNearestFuelPump(
    context: Context,
    onResolved: (String, Double) -> Unit,
    onFallback: (String) -> Unit,
    onError: (String) -> Unit
) {
    val location = getCurrentLocation(context)
    if (location == null) {
        onError("Unable to fetch current location.")
        return
    }

    val nearest = withContext(Dispatchers.IO) { fetchNearestFuelPump(location.lat, location.lon, context) }
    if (nearest != null) {
        onResolved(nearest.label, nearest.distanceMeters)
    } else {
        onFallback("Lat ${"%.5f".format(location.lat)}, Lon ${"%.5f".format(location.lon)}")
    }
}

@SuppressLint("MissingPermission")
private suspend fun getCurrentLocation(context: Context): GeoPoint? = suspendCancellableCoroutine { cont ->
    val client = LocationServices.getFusedLocationProviderClient(context)
    client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
        .addOnSuccessListener { loc ->
            if (!cont.isCompleted) {
                if (loc == null) cont.resume(null)
                else cont.resume(GeoPoint(loc.latitude, loc.longitude))
            }
        }
        .addOnFailureListener {
            if (!cont.isCompleted) cont.resume(null)
        }
}

private fun haversineMeters(aLat: Double, aLon: Double, bLat: Double, bLon: Double): Double {
    val r = 6371000.0
    val dLat = Math.toRadians(bLat - aLat)
    val dLon = Math.toRadians(bLon - aLon)
    val aa = sin(dLat / 2).pow(2.0) + cos(Math.toRadians(aLat)) * cos(Math.toRadians(bLat)) * sin(dLon / 2).pow(2.0)
    return 2 * r * atan2(sqrt(aa), sqrt(1 - aa))
}

private fun parsePumpLabel(tags: JSONObject, fallbackLocality: String): String {
    val name = tags.optString("name").ifBlank {
        listOf(tags.optString("brand"), tags.optString("operator")).filter { it.isNotBlank() }.joinToString(" ")
    }.ifBlank { "Fuel Pump" }
    val suburb = tags.optString("addr:suburb")
    val city = tags.optString("addr:city").ifBlank { tags.optString("addr:town") }
    val locality = listOf(suburb, city).filter { it.isNotBlank() }.joinToString(", ").ifBlank { fallbackLocality }
    return if (locality.isBlank()) name else "$name, $locality"
}

private fun reverseLocality(context: Context, lat: Double, lon: Double): String {
    return runCatching {
        val geocoder = Geocoder(context, Locale.getDefault())
        val rows = geocoder.getFromLocation(lat, lon, 1) ?: emptyList()
        val a = rows.firstOrNull() ?: return@runCatching ""
        listOf(a.subLocality, a.locality).filter { !it.isNullOrBlank() }.joinToString(", ")
    }.getOrDefault("")
}

private fun fetchNearestFuelPump(lat: Double, lon: Double, context: Context): PumpResult? {
    val query = """
[out:json][timeout:20];
(
  node["amenity"="fuel"](around:10000,$lat,$lon);
  way["amenity"="fuel"](around:10000,$lat,$lon);
  relation["amenity"="fuel"](around:10000,$lat,$lon);
);
out center tags;
""".trimIndent()

    val endpoints = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://lz4.overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter"
    )

    endpoints.forEach { endpoint ->
        try {
            val conn = URL(endpoint).openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 10000
            conn.readTimeout = 12000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            OutputStreamWriter(conn.outputStream).use { it.write("data=${URLEncoder.encode(query, "UTF-8")}") }
            if (conn.responseCode !in 200..299) return@forEach
            val body = BufferedReader(conn.inputStream.reader()).use { it.readText() }
            val root = JSONObject(body)
            val elements = root.optJSONArray("elements") ?: return@forEach
            var best: PumpResult? = null
            val fallbackLocality = reverseLocality(context, lat, lon)
            for (i in 0 until elements.length()) {
                val row = elements.getJSONObject(i)
                val itemLat = if (row.has("lat")) row.optDouble("lat", Double.NaN) else row.optJSONObject("center")?.optDouble("lat", Double.NaN) ?: Double.NaN
                val itemLon = if (row.has("lon")) row.optDouble("lon", Double.NaN) else row.optJSONObject("center")?.optDouble("lon", Double.NaN) ?: Double.NaN
                if (!itemLat.isFinite() || !itemLon.isFinite()) continue
                val distance = haversineMeters(lat, lon, itemLat, itemLon)
                val tags = row.optJSONObject("tags") ?: JSONObject()
                val label = parsePumpLabel(tags, fallbackLocality)
                if (best == null || distance < best!!.distanceMeters) {
                    best = PumpResult(label = label, distanceMeters = distance)
                }
            }
            if (best != null) return best
        } catch (_: Throwable) {
            // try next endpoint
        }
    }
    return null
}
