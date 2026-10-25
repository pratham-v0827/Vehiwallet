package com.pratha.vehiwallet.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.pratha.vehiwallet.BuildConfig
import com.pratha.vehiwallet.core.designsystem.component.*
import com.pratha.vehiwallet.core.designsystem.theme.Spacing
import com.pratha.vehiwallet.feature.profile.*

@Composable internal fun MobileProfile(state: ProfileUiState, vm: ProfileViewModel, navigate: (String) -> Unit) {
    var section by rememberSaveable { mutableStateOf("hub") }
    var confirmSignOut by remember { mutableStateOf(false) }
    if(section == "hub") RefreshOnResume(vm::loadProfile)
    BackHandler(section != "hub") { section = "hub" }
    when(section) {
        "profile" -> MobileProfileSettings(state, vm, { section = "hub" }, navigate)
        "security" -> ScreenList("Security Settings", AppRoute.Profile.route, { section = "hub" }, navigate) {
            item { AppCard {
                IconBadge(Icons.Outlined.Lock, size = 48.dp)
                Text("Password", style = MaterialTheme.typography.titleMedium)
                SupportingText("We'll email a secure link to your account address. Open it to choose a new password.")
                Text(state.email, style = MaterialTheme.typography.bodyLarge)
                PrimaryButton(if(state.isSecurityBusy) "Sending…" else "Send password reset link", vm::sendPasswordReset,
                    enabled = !state.isLoading && !state.isPreviewMode, busy = state.isSecurityBusy)
                if (state.isPreviewMode) Banner("Sign in with your own account to manage its password.", kind = BannerKind.Info)
                state.message?.let { Banner(it, kind = if (state.isError) BannerKind.Error else BannerKind.Success) }
            } }
        }
        else -> ScreenList("Profile", AppRoute.Profile.route, null, navigate) {
            item { IdentityCard(state) }
            item { SectionHeader("Account", Modifier.padding(top = Spacing.sm)) }
            item { GroupedList {
                ListRow("Profile Settings", subtitle = "Name and vehicle details", leading = Icons.Outlined.Person, showChevron = true) { section = "profile" }
                InsetDivider()
                ListRow("General Settings", subtitle = "Mileage calculation method", leading = Icons.Outlined.Tune, showChevron = true) { navigate(AppRoute.Settings.route) }
                InsetDivider()
                ListRow("Security Settings", subtitle = "Password", leading = Icons.Outlined.Shield, showChevron = true) { section = "security" }
            } }
            item { SectionHeader("Support", Modifier.padding(top = Spacing.sm)) }
            item { GroupedList {
                ListRow("Help", subtitle = "How mileage, distance and cost are calculated", leading = Icons.AutoMirrored.Outlined.HelpOutline, showChevron = true) { navigate(AppRoute.Help.route) }
                InsetDivider()
                ListRow("Feedback & Suggestions", subtitle = "Report a problem or suggest an improvement", leading = Icons.Outlined.ChatBubbleOutline, showChevron = true) { navigate(AppRoute.ReportIssue.route) }
            } }
            item {
                OutlinedButton({ confirmSignOut = true }, Modifier.fillMaxWidth().padding(top = Spacing.md).heightIn(min = 52.dp),
                    enabled = !state.isSecurityBusy, colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, null); Spacer(Modifier.width(Spacing.sm)); Text("Sign Out")
                }
            }
            if(state.isError) state.message?.let { item { Banner(it, kind = BannerKind.Error) } }
            item { SupportingText("VehiWallet " + BuildConfig.VERSION_NAME, Modifier.fillMaxWidth().padding(top = Spacing.sm)) }
        }
    }
    if(confirmSignOut) AlertDialog(
        onDismissRequest = { confirmSignOut = false },
        icon = { Icon(Icons.AutoMirrored.Outlined.Logout, null) },
        title = { Text("Sign out of VehiWallet?") },
        text = { Text("Your records stay saved in your account.") },
        confirmButton = { TextButton({ confirmSignOut = false; vm.signOut() }) { Text("Sign Out") } },
        dismissButton = { TextButton({ confirmSignOut = false }) { Text("Cancel") } })
}

@Composable private fun IdentityCard(state: ProfileUiState) {
    val name = (state.firstName + " " + state.lastName).trim()
    val initials = listOf(state.firstName, state.lastName).mapNotNull { it.trim().firstOrNull()?.uppercaseChar() }.joinToString("").ifBlank { "?" }
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                Text(initials, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimary)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name.ifBlank { "Your account" }, style = MaterialTheme.typography.titleLarge)
                SupportingText(state.email)
            }
        }
        val vehicle = listOf(state.vehicleModel, state.registrationNumber, state.fuelType).filter { it.isNotBlank() }
        if (vehicle.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Icon(Icons.Outlined.DirectionsCar, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(vehicle.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
