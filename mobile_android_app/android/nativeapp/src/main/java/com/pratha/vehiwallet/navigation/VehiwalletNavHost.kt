package com.pratha.vehiwallet.navigation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.pratha.vehiwallet.R
import com.pratha.vehiwallet.domain.model.FuelLog
import com.pratha.vehiwallet.domain.model.UserProfile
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
            AuthScreen(
                onSuccess = { route ->
                    val target = if (route == AuthSuccessRoute.ADMIN) AppRoute.Admin.route else AppRoute.Dashboard.route
                    navController.navigate(target) {
                        popUpTo(AppRoute.Auth.route) { inclusive = true }
                    }
                }
            )
        }

        composable(AppRoute.Dashboard.route) {
            DashboardScreen(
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
private fun AuthScreen(
    onSuccess: (AuthSuccessRoute) -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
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
            WebLikeTopBarTitleOnly(title = "Vehiwallet")

            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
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
                    Text(
                        text = when (state.mode) {
                            AuthMode.LOGIN -> "Sign in to access your personal dashboard and fuel history."
                            AuthMode.REGISTER -> "Create your account and track every vehicle expense smarter."
                            AuthMode.RESET -> "Enter your email and we will send a secure reset link."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )

                    if (state.mode != AuthMode.RESET) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { viewModel.onModeChanged(AuthMode.LOGIN) }) { Text("Login") }
                            OutlinedButton(onClick = { viewModel.onModeChanged(AuthMode.REGISTER) }) { Text("Register") }
                        }
                    }

                    OutlinedTextField(
                        value = state.email,
                        onValueChange = viewModel::onEmailChanged,
                        label = { Text("Email") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )

                    if (state.mode != AuthMode.RESET) {
                        OutlinedTextField(
                            value = state.password,
                            onValueChange = viewModel::onPasswordChanged,
                            label = { Text("Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }

                    if (state.mode == AuthMode.REGISTER) {
                        OutlinedTextField(state.confirmPassword, viewModel::onConfirmPasswordChanged, label = { Text("Confirm password") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(state.firstName, viewModel::onFirstNameChanged, label = { Text("First name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(state.lastName, viewModel::onLastNameChanged, label = { Text("Last name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(state.gender, viewModel::onGenderChanged, label = { Text("Gender") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(state.vehicleType, viewModel::onVehicleTypeChanged, label = { Text("Vehicle type") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(state.vehicleModel, viewModel::onVehicleModelChanged, label = { Text("Model") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(state.fuelType, viewModel::onFuelTypeChanged, label = { Text("Fuel type") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(state.registrationNumber, viewModel::onRegistrationNumberChanged, label = { Text("Registration number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    }

                    if (state.mode == AuthMode.LOGIN) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = state.rememberMe, onCheckedChange = viewModel::onRememberMeChanged)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Remember me")
                            Spacer(modifier = Modifier.weight(1f))
                            TextButton(onClick = { viewModel.onModeChanged(AuthMode.RESET) }) {
                                Text("Forgot password?")
                            }
                        }
                    }

                    state.message?.let { message ->
                        val bg = if (state.isError) Color(0xFFFFF2F2) else Color(0xFFF1FFF6)
                        val fg = if (state.isError) Color(0xFF9A2D2D) else Color(0xFF1B5E20)
                        Text(
                            text = message,
                            color = fg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(bg, RoundedCornerShape(12.dp))
                                .padding(10.dp)
                        )
                    }

                    Button(enabled = !state.isLoading, onClick = viewModel::submit, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            if (state.mode == AuthMode.REGISTER) "Create account"
                            else if (state.mode == AuthMode.RESET) "Send reset link"
                            else "Sign in"
                        )
                    }

                    if (state.mode == AuthMode.RESET) {
                        OutlinedButton(onClick = { viewModel.onModeChanged(AuthMode.LOGIN) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Back to login")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardScreen(
    onOpenProfile: () -> Unit,
    onLogout: () -> Unit,
    onForceLogout: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.forceLogout) {
        if (state.forceLogout) onForceLogout()
    }

    Scaffold(
        topBar = {
            WebLikeTopBar(
                userName = state.userName,
                onEditProfile = onOpenProfile,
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Fuel clarity for every trip.", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Track fill-ups, keep costs transparent, and spot trends before they cost you.")

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.weight(1f)) {
                    StatCardCompact("Total liters", "${"%.1f".format(state.stats.totalLiters)} L", modifier = Modifier.fillMaxWidth())
                }
                Box(modifier = Modifier.weight(1f)) {
                    StatCardCompact("Log entries", state.stats.logCount.toString(), modifier = Modifier.fillMaxWidth())
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.weight(1f)) {
                    StatCardCompact("Total spend", "INR ${"%.2f".format(state.stats.totalSpend)}", modifier = Modifier.fillMaxWidth())
                }
                Box(modifier = Modifier.weight(1f)) {
                    StatCardCompact("Avg price", "INR ${"%.2f".format(state.stats.avgPrice)}", modifier = Modifier.fillMaxWidth())
                }
            }

            HorizontalDivider()
            Text("Add Fuel Entry", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(state.odometerReading, viewModel::onOdometerChanged, label = { Text("Odometer Reading (km)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(state.fuelVolume, viewModel::onFuelVolumeChanged, label = { Text("Fuel Volume (L)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(state.fuelPrice, viewModel::onFuelPriceChanged, label = { Text("Fuel Price") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(state.fuelTotalCost, viewModel::onFuelTotalCostChanged, label = { Text("Total Cost") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(state.location, viewModel::onLocationChanged, label = { Text("Location") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(state.notes, viewModel::onNotesChanged, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = viewModel::addFuelLog, modifier = Modifier.weight(1f)) { Text("Save Entry") }
                OutlinedButton(onClick = viewModel::autoCalculateTotal, modifier = Modifier.weight(1f)) { Text("Auto-calc") }
            }

            state.message?.let { message ->
                Text(message, color = if (state.isError) MaterialTheme.colorScheme.error else Color(0xFF1B5E20))
            }

            HorizontalDivider()
            Text("Fuel Logs", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            if (state.logs.isEmpty()) {
                Text("No logs yet.")
            } else {
                state.logs.forEach { log -> FuelLogCard(log = log, onPrefill = { viewModel.prefillFromLog(log) }) }
            }
        }
    }
}

@Composable
private fun ProfileScreen(
    onBack: () -> Unit,
    onForceLogout: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.forceLogout) {
        if (state.forceLogout) onForceLogout()
    }

    Scaffold(
        topBar = {
            WebLikeTopBar(
                userName = state.firstName.ifBlank { state.email.ifBlank { "User" } },
                onEditProfile = {},
                onLogout = onForceLogout,
                enableEdit = false
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(Color(0xFFF7F2EC))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Profile", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Email: ${state.email}")
            Text("Status: ${state.status}")

            OutlinedTextField(state.firstName, viewModel::onFirstNameChanged, label = { Text("First name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(state.lastName, viewModel::onLastNameChanged, label = { Text("Last name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(state.gender, viewModel::onGenderChanged, label = { Text("Gender") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(state.vehicleType, viewModel::onVehicleTypeChanged, label = { Text("Vehicle type") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(state.vehicleModel, viewModel::onVehicleModelChanged, label = { Text("Vehicle model") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(state.fuelType, viewModel::onFuelTypeChanged, label = { Text("Fuel type") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(state.registrationNumber, viewModel::onRegistrationNumberChanged, label = { Text("Registration number") }, modifier = Modifier.fillMaxWidth())

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = viewModel::saveProfile, modifier = Modifier.weight(1f)) { Text("Save") }
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Back") }
            }

            state.message?.let { msg ->
                Text(msg, color = if (state.isError) MaterialTheme.colorScheme.error else Color(0xFF1B5E20))
            }
        }
    }
}

@Composable
private fun AdminScreen(
    onLogout: () -> Unit,
    onForceLogout: () -> Unit,
    viewModel: AdminViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.forceLogout) {
        if (state.forceLogout) onForceLogout()
    }

    Scaffold(
        topBar = {
            WebLikeTopBar(
                userName = "Admin",
                onEditProfile = {},
                onLogout = { viewModel.signOut(onLogout) },
                enableEdit = false
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(Color(0xFFF7F2EC))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Admin Control", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Users: ${state.users.size} | Fuel logs: ${state.logs.size}")
            }

            item {
                Card {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Create user", style = MaterialTheme.typography.titleLarge)
                        OutlinedTextField(state.createFirstName, viewModel::onCreateFirstNameChanged, label = { Text("First name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(state.createLastName, viewModel::onCreateLastNameChanged, label = { Text("Last name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(state.createEmail, viewModel::onCreateEmailChanged, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(state.createPassword, viewModel::onCreatePasswordChanged, label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                        Button(onClick = viewModel::createUser, modifier = Modifier.fillMaxWidth()) { Text("Create") }
                        OutlinedButton(onClick = viewModel::refresh, modifier = Modifier.fillMaxWidth()) { Text("Refresh") }
                    }
                }
            }

            item { Text("Users", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) }
            items(state.users, key = { it.uid }) { user ->
                UserRow(user = user, onToggleStatus = { viewModel.toggleUserStatus(user) }, onDelete = { viewModel.deleteUserProfile(user.uid) })
            }

            item { Text("Fuel logs", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) }
            items(state.logs, key = { it.id }) { log ->
                AdminFuelLogRow(log = log, onDelete = { viewModel.deleteLog(log.id) })
            }

            item {
                state.message?.let { msg ->
                    Text(msg, color = if (state.isError) MaterialTheme.colorScheme.error else Color(0xFF1B5E20))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WebLikeTopBar(
    userName: String,
    onEditProfile: () -> Unit,
    onLogout: () -> Unit,
    enableEdit: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }

    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = androidx.compose.ui.res.painterResource(id = R.drawable.vehiwallet_logo),
                    contentDescription = "Vehiwallet logo",
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Vehiwallet", fontWeight = FontWeight.Bold)
            }
        },
        actions = {
            Text(
                text = "?",
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE8E8E8))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .align(Alignment.CenterVertically),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Box {
                TextButton(onClick = { expanded = true }) {
                    Text("Menu")
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(text = { Text(userName.ifBlank { "User" }) }, onClick = { expanded = false })
                    if (enableEdit) {
                        DropdownMenuItem(text = { Text("Edit profile") }, onClick = {
                            expanded = false
                            onEditProfile()
                        })
                    }
                    DropdownMenuItem(text = { Text("Logout") }, onClick = {
                        expanded = false
                        onLogout()
                    })
                }
            }
        }
    )
}

@Composable
private fun WebLikeTopBarTitleOnly(title: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = androidx.compose.ui.res.painterResource(id = R.drawable.vehiwallet_logo),
            contentDescription = "Vehiwallet logo",
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(10.dp)),
            contentScale = ContentScale.Crop
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatCardCompact(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FuelLogCard(log: FuelLog, onPrefill: () -> Unit) {
    Card {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${log.fuelType} - ${log.location}", fontWeight = FontWeight.Bold)
            Text("Date: ${log.dateMillis.asDateText()}")
            Text("Odometer: ${log.odometerReading} km")
            Text("Volume: ${log.fuelVolume} L")
            Text("Price: INR ${"%.2f".format(log.fuelPrice)}")
            Text("Total: INR ${"%.2f".format(log.fuelTotalCost)}")
            if (log.notes.isNotBlank()) {
                Text("Notes: ${log.notes}")
            }
            OutlinedButton(onClick = onPrefill) {
                Text("Prefill")
            }
        }
    }
}

@Composable
private fun UserRow(
    user: UserProfile,
    onToggleStatus: () -> Unit,
    onDelete: () -> Unit
) {
    Card {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(listOf(user.firstName, user.lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Unnamed" }, fontWeight = FontWeight.Bold)
            Text(user.email)
            Text("Status: ${user.status}")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onToggleStatus) {
                    Text(if (user.status == "restricted") "Unrestrict" else "Restrict")
                }
                OutlinedButton(onClick = onDelete) {
                    Text("Delete profile")
                }
            }
        }
    }
}

@Composable
private fun AdminFuelLogRow(log: FuelLog, onDelete: () -> Unit) {
    Card {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(log.userName.ifBlank { log.userEmail }, fontWeight = FontWeight.Bold)
            Text("${log.fuelType} | ${log.fuelVolume} L | INR ${"%.2f".format(log.fuelTotalCost)}")
            Text(log.dateMillis.asDateText())
            OutlinedButton(onClick = onDelete) {
                Text("Delete")
            }
        }
    }
}

private fun Long.asDateText(): String {
    if (this <= 0L) return "-"
    val format = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    return format.format(Date(this))
}
