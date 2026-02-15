package com.pratha.vehiwallet.navigation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VehiwalletNavHost(
    navController: NavHostController = rememberNavController(),
    rootViewModel: RootViewModel = hiltViewModel()
) {
    val rootState by rootViewModel.uiState.collectAsStateWithLifecycle()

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
                onOpenProfile = { navController.navigate(AppRoute.Profile.route) },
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
        composable(AppRoute.Fuel.route) {
            FuelScreen(onBack = { navController.popBackStack() })
        }
        composable(AppRoute.Service.route) {
            ServiceScreen(onBack = { navController.popBackStack() })
        }
        composable(AppRoute.Other.route) {
            OtherScreen(onBack = { navController.popBackStack() })
        }
        composable(AppRoute.Profile.route) {
            ProfileScreen(
                onBack = { navController.popBackStack() },
                onForceLogout = {
                    navController.navigate(AppRoute.Auth.route) {
                        popUpTo(AppRoute.Profile.route) { inclusive = true }
                    }
                }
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { viewModel.onModeChanged(AuthMode.LOGIN) }) { Text("Login") }
                            OutlinedButton(onClick = { viewModel.onModeChanged(AuthMode.REGISTER) }) { Text("Register") }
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
}

@Composable
private fun DashboardScreen(
    onOpenFuel: () -> Unit,
    onOpenService: () -> Unit,
    onOpenOther: () -> Unit,
    onOpenProfile: () -> Unit,
    onLogout: () -> Unit,
    onForceLogout: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.forceLogout) { if (state.forceLogout) onForceLogout() }

    Scaffold(
        topBar = {
            AppTopBar(
                userName = state.userName,
                onProfile = onOpenProfile,
                onLogout = { viewModel.signOut(onLogout) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(Color(0xFFF7F2EC))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Expense dashboard", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Track fuel, service, and other costs with live mileage insights.", style = MaterialTheme.typography.bodyMedium)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                FilledChipButton("Fuel Fill", onOpenFuel, true, Modifier.weight(1f))
                FilledChipButton("Service", onOpenService, false, Modifier.weight(1f))
                FilledChipButton("Other", onOpenOther, false, Modifier.weight(1f))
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
            Text("Recent Activity", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            val activities = buildList {
                addAll(state.fuelLogs.take(3).map { "Fuel | ${inr(it.fuelTotalCost)} | ${it.location}" to it.dateMillis })
                addAll(state.serviceLogs.take(3).map { "Service | ${inr(it.amount)} | ${it.stationName}" to it.dateMillis })
                addAll(state.otherCharges.take(3).map { "Other | ${inr(it.amount)} | ${it.categoryName}" to it.dateMillis })
            }.sortedByDescending { it.second }.take(8)

            if (activities.isEmpty()) {
                Text("No recent entries.")
            } else {
                activities.forEach { (line, time) ->
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Text("${time.asDateText()}  $line", modifier = Modifier.padding(12.dp))
                    }
                }
            }

            state.message?.let { msg ->
                Text(msg, color = if (state.isError) MaterialTheme.colorScheme.error else Color(0xFF1B5E20))
            }
        }
    }
}

@Composable
private fun FuelScreen(onBack: () -> Unit, viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(topBar = { SimpleTopBar("Fuel Fill-Up", onBack, showBack = true) }) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(state.odometerReading, viewModel::onOdometerChanged, label = { Text("Odometer (km)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(state.fuelVolume, viewModel::onFuelVolumeChanged, label = { Text("Fuel Volume (L)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(state.fuelPrice, viewModel::onFuelPriceChanged, label = { Text("Fuel Price") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(state.fuelTotalCost, viewModel::onFuelTotalCostChanged, label = { Text("Total Cost") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(state.location, viewModel::onLocationChanged, label = { Text("Location") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(state.notes, viewModel::onNotesChanged, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(state.meterLevel, viewModel::onMeterLevelChanged, label = { Text("Fuel meter before fill (integer)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = state.fullTank, onCheckedChange = viewModel::onFullTankChanged)
                Text("Full tank")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = viewModel::addFuelLog, modifier = Modifier.weight(1f)) { Text("Save Entry") }
                OutlinedButton(onClick = viewModel::autoCalculateTotal, modifier = Modifier.weight(1f)) { Text("Auto-calc") }
            }
            Text("Fuel logs", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            state.fuelLogs.forEach { log ->
                Card(modifier = Modifier.fillMaxWidth().clickable { viewModel.prefillFromLog(log) }) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("${log.fuelType} - ${log.location}", fontWeight = FontWeight.Bold)
                        Text("${log.dateMillis.asDateText()} | ${inr(log.fuelTotalCost)} | Meter ${log.meterLevel ?: "NA"}")
                        Text("Mileage: ${log.mileageValue?.let { "%.2f km/L".format(it) } ?: "NA"}")
                    }
                }
            }
        }
    }
}

@Composable
private fun ServiceScreen(onBack: () -> Unit, viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(topBar = { SimpleTopBar("Service", onBack, showBack = true) }) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(state.serviceStation, viewModel::onServiceStationChanged, label = { Text("Service station") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(state.serviceOdometer, viewModel::onServiceOdometerChanged, label = { Text("Odometer") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(state.serviceAmount, viewModel::onServiceAmountChanged, label = { Text("Amount") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(state.serviceNotes, viewModel::onServiceNotesChanged, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = viewModel::addServiceLog, modifier = Modifier.fillMaxWidth()) { Text("Save Service") }
            Text("Service history", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            state.serviceLogs.forEach { log ->
                Card { Text("${log.stationName} | ${inr(log.amount)} | ${log.dateMillis.asDateText()}", modifier = Modifier.padding(12.dp)) }
            }
        }
    }
}

@Composable
private fun OtherScreen(onBack: () -> Unit, viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(topBar = { SimpleTopBar("Other Charges", onBack, showBack = true) }) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(state.otherCategory, viewModel::onOtherCategoryChanged, label = { Text("Category") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(state.otherAmount, viewModel::onOtherAmountChanged, label = { Text("Amount") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(state.otherNotes, viewModel::onOtherNotesChanged, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = viewModel::addOtherCharge, modifier = Modifier.fillMaxWidth()) { Text("Save Charge") }
            Text("Other charges history", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            state.otherCharges.forEach { log ->
                Card { Text("${log.categoryName} | ${inr(log.amount)} | ${log.dateMillis.asDateText()}", modifier = Modifier.padding(12.dp)) }
            }
        }
    }
}

@Composable
private fun ProfileScreen(onBack: () -> Unit, onForceLogout: () -> Unit, viewModel: ProfileViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.forceLogout) { if (state.forceLogout) onForceLogout() }

    Scaffold(topBar = { SimpleTopBar("Profile & Settings", onBack, showBack = true) }) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().background(Color(0xFFF7F2EC)).verticalScroll(rememberScrollState()).padding(16.dp),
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

            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Mileage settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text("Calculation method", style = MaterialTheme.typography.bodyMedium)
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

            Button(onClick = viewModel::saveProfile, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), shape = RoundedCornerShape(14.dp)) {
                Text("Save changes")
            }
            state.message?.let { msg ->
                Text(msg, color = if (state.isError) MaterialTheme.colorScheme.error else Color(0xFF1B5E20))
            }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppTopBar(userName: String, onProfile: () -> Unit, onLogout: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = androidx.compose.ui.res.painterResource(id = R.drawable.vehiwallet_logo),
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text("Vehiwallet", fontWeight = FontWeight.Bold)
                    Text(userName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        actions = {
            Box {
                IconButton(onClick = { expanded = true }) {
                    Icon(imageVector = Icons.Outlined.MoreVert, contentDescription = "Menu")
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(text = { Text("Profile & Settings") }, onClick = { expanded = false; onProfile() })
                    DropdownMenuItem(text = { Text("Logout") }, onClick = { expanded = false; onLogout() })
                }
            }
        }
    )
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
private fun FilledChipButton(text: String, onClick: () -> Unit, primary: Boolean = true, modifier: Modifier = Modifier) {
    if (primary) {
        Button(onClick = onClick, shape = RoundedCornerShape(14.dp), modifier = modifier.heightIn(min = 46.dp)) { Text(text) }
    } else {
        OutlinedButton(onClick = onClick, shape = RoundedCornerShape(14.dp), modifier = modifier.heightIn(min = 46.dp)) { Text(text) }
    }
}

@Composable
private fun SummaryCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

private fun Long.asDateText(): String {
    if (this <= 0L) return "-"
    val format = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    return format.format(Date(this))
}

private fun inr(value: Double): String = "INR ${"%.2f".format(value)}"
