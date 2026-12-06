package com.pratha.vehiwallet.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.pratha.vehiwallet.BuildConfig
import com.pratha.vehiwallet.R
import com.pratha.vehiwallet.core.designsystem.component.*
import com.pratha.vehiwallet.core.designsystem.theme.Radius
import com.pratha.vehiwallet.core.designsystem.theme.Spacing
import com.pratha.vehiwallet.feature.admin.AdminViewModel
import com.pratha.vehiwallet.feature.auth.AuthMode
import com.pratha.vehiwallet.feature.auth.AuthSuccessRoute
import com.pratha.vehiwallet.feature.auth.AuthViewModel
import com.pratha.vehiwallet.feature.dashboard.DashboardViewModel
import com.pratha.vehiwallet.feature.profile.ProfileViewModel

@Composable
fun VehiwalletNavHost(
    navController: NavHostController = rememberNavController(),
    rootViewModel: RootViewModel = hiltViewModel()
) {
    val rootState by rootViewModel.uiState.collectAsStateWithLifecycle()
    val navigateMain: (String) -> Unit = { navController.navigateMain(it) }
    val back: () -> Unit = { navController.popBackStack() }
    val snackbar = remember { SnackbarHostState() }

    CompositionLocalProvider(LocalSnackbarHost provides snackbar) {
        NavHost(navController = navController, startDestination = AppRoute.Splash.route) {
            composable(AppRoute.Splash.route) {
                SplashScreen()
                LaunchedEffect(rootState.isLoading) {
                    if (!rootState.isLoading) {
                        navController.navigate(rootState.destination.route) { popUpTo(AppRoute.Splash.route) { inclusive = true } }
                    }
                }
            }
            composable(AppRoute.Auth.route) {
                AuthScreen(onSuccess = { route ->
                    val target = if (route == AuthSuccessRoute.ADMIN) AppRoute.Admin.route else AppRoute.Dashboard.route
                    navController.navigate(target) { popUpTo(AppRoute.Auth.route) { inclusive = true } }
                })
            }
            composable(AppRoute.Dashboard.route) {
                val viewModel: DashboardViewModel = hiltViewModel()
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                LaunchedEffect(state.forceLogout) {
                    if (state.forceLogout) navController.navigate(AppRoute.Auth.route) { popUpTo(AppRoute.Dashboard.route) { inclusive = true } }
                }
                RefreshOnResume(viewModel::refresh)
                MobileHome(state, navigateMain, viewModel::refresh)
                StatusMessage(state.message, state.isError)
            }
            composable(AppRoute.Analytics.route) {
                val viewModel: DashboardViewModel = hiltViewModel()
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                RefreshOnResume(viewModel::refresh)
                MobileAnalytics(state, null, navigateMain)
                StatusMessage(state.message, state.isError)
            }
            composable(AppRoute.Fuel.route) {
                val viewModel: DashboardViewModel = hiltViewModel()
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                RefreshOnResume(viewModel::refresh)
                MobileFuel(state, viewModel, navigateMain)
                StatusMessage(state.message, state.isError, showErrors = false)
            }
            composable(AppRoute.Service.route) { ExpensesRoute(ExpenseKind.Service, navigateMain) }
            composable(AppRoute.Other.route) { ExpensesRoute(ExpenseKind.Other, navigateMain) }
            composable(AppRoute.Profile.route) {
                val viewModel: ProfileViewModel = hiltViewModel()
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                LaunchedEffect(state.forceLogout) {
                    if (state.forceLogout) {
                        listOf(AppRoute.Dashboard.route, AppRoute.Fuel.route, AppRoute.Service.route,
                            AppRoute.Other.route, AppRoute.Analytics.route, AppRoute.Profile.route).forEach(navController::clearBackStack)
                        navController.navigate(AppRoute.Auth.route) { popUpTo(navController.graph.id) { inclusive = true } }
                    }
                }
                MobileProfile(state, viewModel, navigateMain)
                StatusMessage(state.message, state.isError, showErrors = false)
            }
            composable(AppRoute.Settings.route) { SettingsScreen(back, navigateMain) }
            composable(AppRoute.Help.route) { HelpScreen(back, navigateMain) }
            composable(AppRoute.ReportIssue.route) { ReportIssueScreen(back, navigateMain) }
            composable(AppRoute.Admin.route) {
                AdminScreen(onSignedOut = {
                    navController.navigate(AppRoute.Auth.route) { popUpTo(AppRoute.Admin.route) { inclusive = true } }
                })
            }
        }
    }
}

/** Primary tabs retain state; account subpages stay on their parent's back stack. */
internal fun NavHostController.navigateMain(route: String) {
    navigate(route) {
        launchSingleTop = true
        if(route in listOf(AppRoute.Dashboard.route, AppRoute.Fuel.route, AppRoute.Service.route,
                AppRoute.Other.route, AppRoute.Analytics.route, AppRoute.Profile.route)) {
            popUpTo(AppRoute.Dashboard.route) { saveState = true }
            restoreState = true
        }
    }
}

@Composable
private fun ExpensesRoute(kind: ExpenseKind, navigate: (String) -> Unit, viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RefreshOnResume(viewModel::refresh)
    MobileExpenses(state, viewModel, kind, navigate)
    StatusMessage(state.message, state.isError, showErrors = false)
}

@Composable
private fun SplashScreen() {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Image(painterResource(R.drawable.vehiwallet_logo), "VehiWallet", Modifier.size(112.dp).clip(CircleShape), contentScale = ContentScale.Crop)
            Spacer(Modifier.height(Spacing.xxl))
            CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
        }
    }
}

@Composable
private fun AuthScreen(onSuccess: (AuthSuccessRoute) -> Unit, viewModel: AuthViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPassword by remember { mutableStateOf(false) }
    LaunchedEffect(state.successRoute) {
        state.successRoute?.let { onSuccess(it); viewModel.consumeSuccessRoute() }
    }
    val mask = if (showPassword) VisualTransformation.None else PasswordVisualTransformation()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.xxl, vertical = Spacing.section), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Image(painterResource(R.drawable.vehiwallet_logo), "VehiWallet", Modifier.size(64.dp).clip(CircleShape), contentScale = ContentScale.Crop)
            Spacer(Modifier.height(Spacing.sm))
            Text(when (state.mode) {
                AuthMode.LOGIN -> "Welcome back"
                AuthMode.REGISTER -> "Create your account"
                AuthMode.RESET -> "Reset password"
            }, style = MaterialTheme.typography.headlineMedium)
            SupportingText(when (state.mode) {
                AuthMode.LOGIN -> "Sign in to track fuel, service and running costs."
                AuthMode.REGISTER -> "It takes a minute. Vehicle details help with reports and can be added later."
                AuthMode.RESET -> "Enter your account email and we'll send a reset link."
            })
            if (state.mode != AuthMode.RESET) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(vertical = Spacing.sm)) {
                    SegmentedButton(state.mode == AuthMode.LOGIN, { viewModel.onModeChanged(AuthMode.LOGIN) }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("Sign in") }
                    SegmentedButton(state.mode == AuthMode.REGISTER, { viewModel.onModeChanged(AuthMode.REGISTER) }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Register") }
                }
            }
            AppTextField(state.email, viewModel::onEmailChanged, "Email", leadingIcon = Icons.Outlined.Email, keyboardType = KeyboardType.Email,
                imeAction = if (state.mode == AuthMode.RESET) ImeAction.Done else ImeAction.Next)
            if (state.mode != AuthMode.RESET) {
                PasswordField(state.password, viewModel::onPasswordChanged, "Password", mask, showPassword) { showPassword = !showPassword }
            }
            AnimatedVisibility(state.mode == AuthMode.REGISTER, enter = expandVertically(), exit = shrinkVertically()) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    PasswordField(state.confirmPassword, viewModel::onConfirmPasswordChanged, "Confirm password", mask, showPassword) { showPassword = !showPassword }
                    FieldGroupLabel("About you", Modifier.padding(top = Spacing.sm))
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        AppTextField(state.firstName, viewModel::onFirstNameChanged, "First name", Modifier.weight(1f))
                        AppTextField(state.lastName, viewModel::onLastNameChanged, "Last name", Modifier.weight(1f))
                    }
                    AppTextField(state.gender, viewModel::onGenderChanged, "Gender (optional)")
                    FieldGroupLabel("Vehicle (optional)", Modifier.padding(top = Spacing.sm))
                    AppTextField(state.vehicleModel, viewModel::onVehicleModelChanged, "Model", placeholder = "e.g. Pulsar NS200")
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        AppTextField(state.vehicleType, viewModel::onVehicleTypeChanged, "Type", Modifier.weight(1f), placeholder = "Bike, car…")
                        AppTextField(state.fuelType, viewModel::onFuelTypeChanged, "Fuel", Modifier.weight(1f), placeholder = "Petrol")
                    }
                    AppTextField(state.registrationNumber, viewModel::onRegistrationNumberChanged, "Registration number", imeAction = ImeAction.Done)
                }
            }
            if (state.mode == AuthMode.LOGIN) Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable { viewModel.onRememberMeChanged(!state.rememberMe) },
                    verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(state.rememberMe, viewModel::onRememberMeChanged)
                    Text("Remember me", style = MaterialTheme.typography.bodyMedium)
                }
                TextButton({ viewModel.onModeChanged(AuthMode.RESET) }) { Text("Forgot password?") }
            }
            state.message?.let { Banner(it, kind = if (state.isError) BannerKind.Error else BannerKind.Success) }
            PrimaryButton(when (state.mode) {
                AuthMode.REGISTER -> "Create account"
                AuthMode.RESET -> "Send reset link"
                AuthMode.LOGIN -> "Sign in"
            }, viewModel::submit, busy = state.isLoading)
            when (state.mode) {
                AuthMode.LOGIN -> OutlinedButton(viewModel::loginPreviewUser, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !state.isLoading) {
                    Icon(Icons.Outlined.Visibility, null, Modifier.size(18.dp)); Spacer(Modifier.width(Spacing.sm)); Text("Explore with demo data")
                }
                AuthMode.RESET -> TextButton({ viewModel.onModeChanged(AuthMode.LOGIN) }, Modifier.fillMaxWidth()) { Text("Back to sign in") }
                AuthMode.REGISTER -> Unit
            }
        }
    }
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, label: String, mask: VisualTransformation, visible: Boolean, toggle: () -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        leadingIcon = { Icon(Icons.Outlined.Lock, null) },
        trailingIcon = { IconButton(toggle) { Icon(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
            if (visible) "Hide password" else "Show password") } },
        visualTransformation = mask, shape = MaterialTheme.shapes.medium,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)))
}

@Composable
internal fun SettingsScreen(onBack: () -> Unit, onNavigate: (String) -> Unit, viewModel: ProfileViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ScreenList("Settings", AppRoute.Settings.route, onBack, onNavigate,
        footer = { SaveFooter("Save settings", viewModel::saveProfile, enabled = !state.isLoading) }) {
        item { SectionHeader("Mileage calculation") }
        item { SupportingText("Applies to new fuel entries. Saved entries keep the method they were recorded with.") }
        listOf(
            Triple("full_tank", "Full tank", "Mileage from one full fill to the next: distance ÷ litres needed to refill. Most accurate."),
            Triple("gauge", "Fuel gauge trigger", "Mileage each time you fill at the same gauge level. Useful if you rarely fill up completely.")
        ).forEach { (value, label, detail) ->
            item {
                val selected = state.mileageMethod == value
                AppCard(onClick = { viewModel.onMileageMethodChanged(value) }) {
                    Row(verticalAlignment = Alignment.Top) {
                        RadioButton(selected, { viewModel.onMileageMethodChanged(value) })
                        Column(Modifier.weight(1f).padding(top = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Text(label, style = MaterialTheme.typography.titleSmall)
                            SupportingText(detail)
                        }
                    }
                }
            }
        }
        if (state.mileageMethod == "gauge") item {
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Use a specific gauge level", style = MaterialTheme.typography.bodyLarge)
                        SupportingText("Calculate only when the level before filling matches.")
                    }
                    Switch(state.gaugeTriggerEnabled, viewModel::onGaugeTriggerEnabledChanged)
                }
                if (state.gaugeTriggerEnabled) FuelGaugeSelector(state.fuelGaugeTrigger.toIntOrNull(), { viewModel.onFuelGaugeTriggerChanged(it.toString()) })
            }
        }
    }
    StatusMessage(state.message, state.isError)
}

@Composable
private fun ReportIssueScreen(onBack: () -> Unit, onNavigate: (String) -> Unit, viewModel: ProfileViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var issueMessage by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("feedback") }
    ScreenList("Feedback", AppRoute.ReportIssue.route, onBack, onNavigate) {
        item { AppCard {
            Text("Tell us what happened", style = MaterialTheme.typography.titleMedium)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(kind == "feedback", { kind = "feedback" }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("Suggestion") }
                SegmentedButton(kind == "crash", { kind = "crash" }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Problem") }
            }
            AppTextField(issueMessage, { issueMessage = it }, if (kind == "crash") "What went wrong?" else "Your idea",
                singleLine = false, minLines = 4, imeAction = ImeAction.Default)
            SupportingText("Recent diagnostic logs are attached so we can investigate. They contain no passwords.")
            if (state.isPreviewMode) Banner("Preview mode: sending feedback is disabled.", kind = BannerKind.Info)
            PrimaryButton("Send", {
                viewModel.submitIssue(type = kind, message = issueMessage, page = "report_issue"); issueMessage = ""
            }, enabled = issueMessage.isNotBlank() && !state.isPreviewMode, icon = Icons.AutoMirrored.Outlined.Send)
        } }
    }
    StatusMessage(state.message, state.isError)
}

private val faqs = listOf(
    "How is mileage calculated in full-tank mode?" to "Distance between two full fills divided by the litres you bought to refill. Partial fills in between are added to the litres.",
    "How does the fuel gauge trigger work?" to "Mileage is worked out only when the gauge level before filling matches your chosen level, so each measurement starts from the same point.",
    "How are distance and cost per km measured?" to "Fill to fill. A period counts each drive that ends in it, starting from your last fill before it. Cost per km divides what you paid for the fuel used on those drives by their distance; service and other costs are excluded.",
    "Why was a fill left out of the distance?" to "Its odometer is missing or out of sequence (for example a typo). Its purchase still counts. Open Fuel → History, fix the reading and the figures update.",
    "How does station lookup work?" to "With location allowed, the app takes a precise GPS fix and lists mapped fuel stations nearby. It fills one in automatically only when you are clearly at it; otherwise pick from the list or the map. You can always type the station.",
    "Why does mileage show “pending”?" to "There are not yet enough fills, or the conditions of your mileage method were not met for that fill."
)

@Composable
private fun HelpScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    var open by remember { mutableStateOf<Int?>(null) }
    ScreenList("Help", AppRoute.Help.route, onBack, onNavigate) {
        item { GroupedList {
            faqs.forEachIndexed { index, (question, answer) ->
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = Spacing.lg), color = MaterialTheme.colorScheme.outlineVariant)
                Column(Modifier.fillMaxWidth().clickable { open = if (open == index) null else index }.padding(horizontal = Spacing.lg, vertical = Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(question, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Icon(if (open == index) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    AnimatedVisibility(open == index) { Text(answer, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        } }
        item { SupportingText("VehiWallet " + BuildConfig.VERSION_NAME + " · Made by a coding enthusiast", Modifier.fillMaxWidth().padding(top = Spacing.md)) }
    }
}

@Composable
private fun AdminScreen(onSignedOut: () -> Unit, viewModel: AdminViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf<com.pratha.vehiwallet.domain.model.UserProfile?>(null) }
    LaunchedEffect(state.forceLogout) { if (state.forceLogout) onSignedOut() }
    AppScaffold("Admin", actions = { IconButton({ viewModel.signOut(onSignedOut) }) { Icon(Icons.AutoMirrored.Outlined.Logout, "Sign out") } }) { padding ->
        androidx.compose.foundation.lazy.LazyColumn(Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(Spacing.screen), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            item { StatGrid(listOf(
                { m -> StatTile("Users", state.users.size.toString(), m, Icons.Outlined.Group) },
                { m -> StatTile("Fuel logs", state.logs.size.toString(), m, Icons.Outlined.LocalGasStation) })) }
            if (state.isLoading) item { LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape)) }
            items(state.users, key = { it.uid }) { user ->
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(user.email.ifBlank { user.uid }, style = MaterialTheme.typography.bodyLarge)
                            SupportingText((user.firstName + " " + user.lastName).trim().ifBlank { "No name" } + " · " + user.status)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        OutlinedButton({ viewModel.toggleUserStatus(user) }, Modifier.weight(1f)) { Text(if (user.status == "restricted") "Unrestrict" else "Restrict") }
                        OutlinedButton({ confirmDelete = user }, Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Delete") }
                    }
                }
            }
        }
    }
    confirmDelete?.let { user ->
        AlertDialog(onDismissRequest = { confirmDelete = null },
            title = { Text("Delete this user's profile?") },
            text = { Text(user.email.ifBlank { user.uid } + " will lose their profile. This cannot be undone.") },
            confirmButton = { TextButton({ viewModel.deleteUserProfile(user.uid); confirmDelete = null },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Delete") } },
            dismissButton = { TextButton({ confirmDelete = null }) { Text("Cancel") } })
    }
    StatusMessage(state.message, state.isError)
}
