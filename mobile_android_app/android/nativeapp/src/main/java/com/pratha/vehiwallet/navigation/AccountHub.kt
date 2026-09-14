@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.pratha.vehiwallet.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pratha.vehiwallet.R
import com.pratha.vehiwallet.feature.profile.*

@Composable internal fun BrandedTopBar() {
    CenterAlignedTopAppBar(
        title = { Text("VehiWallet", fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge.merge(TextStyle(brush = Brush.horizontalGradient(
                listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.primary))))) },
        navigationIcon = {
            Image(painterResource(R.drawable.vehiwallet_logo), "VehiWallet app icon",
                Modifier.padding(start = 16.dp).size(40.dp).clip(CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape).padding(4.dp),
                contentScale = ContentScale.Fit)
        },
        actions = { Spacer(Modifier.width(56.dp)) },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
    )
}

@Composable internal fun MobileProfile(state: ProfileUiState, vm: ProfileViewModel, back: () -> Unit, navigate: (String) -> Unit) {
    var section by rememberSaveable { mutableStateOf("hub") }
    var confirmSignOut by remember { mutableStateOf(false) }
    if(section == "hub") RefreshOnResume(vm::loadProfile)
    BackHandler(section != "hub") { section = "hub" }
    when(section) {
        "profile" -> MobileProfileSettings(state, vm, { section = "hub" }, navigate)
        "security" -> ScreenList("Security Settings", AppRoute.Profile.route, { section = "hub" }, navigate) {
            item { Panel {
                Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.primary)
                SectionTitle("Password management")
                Caption("A secure reset link will be sent to your signed-in account email. Follow it to choose a new password.")
                Text(state.email, style = MaterialTheme.typography.bodyMedium)
                Button(vm::sendPasswordReset, Modifier.fillMaxWidth(), enabled = !state.isSecurityBusy && !state.isLoading && !state.isPreviewMode) {
                    Text(if(state.isSecurityBusy) "Sending…" else "Send password reset link")
                }
                state.message?.let { Text(it, color = if(state.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) }
            } }
        }
        else -> ScreenList("Profile", AppRoute.Profile.route, back, navigate) {
            item { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(Modifier.size(52.dp), CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Person, "Your account", tint = MaterialTheme.colorScheme.primary) }
                }
                Column(Modifier.weight(1f)) {
                    Text((state.firstName + " " + state.lastName).trim().ifBlank { "Your account" }, fontWeight = FontWeight.SemiBold)
                    Caption(state.email)
                }
            } }
            item { AccountRow("Account", "Profile Settings", "Personal and vehicle information", Icons.Outlined.Person) { section = "profile" } }
            item { AccountRow("Preferences", "General Settings", "Mileage method and application preferences", Icons.Outlined.Settings) { navigate(AppRoute.Settings.route) } }
            item { AccountRow("Security", "Security Settings", "Manage your password", Icons.Outlined.Shield) { section = "security" } }
            item { AccountRow("Support", "Help", "Answers and support information", Icons.Outlined.HelpOutline) { navigate(AppRoute.Help.route) } }
            item { AccountRow("", "Feedback & Suggestions", "Report an issue or suggest an improvement", Icons.Outlined.ChatBubbleOutline) { navigate(AppRoute.ReportIssue.route) } }
            item {
                HorizontalDivider()
                TextButton({ confirmSignOut = true }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !state.isSecurityBusy) {
                    Icon(Icons.Outlined.Logout, null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(8.dp)); Text("Sign Out", color = MaterialTheme.colorScheme.error)
                }
                if(state.isError) state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
    }
    if(confirmSignOut) AlertDialog(
        onDismissRequest = { confirmSignOut = false }, title = { Text("Sign out of VehiWallet?") },
        text = { Text("Your saved records will remain in your account.") },
        confirmButton = { TextButton({ confirmSignOut = false; vm.signOut() }) { Text("Sign Out") } },
        dismissButton = { TextButton({ confirmSignOut = false }) { Text("Cancel") } })
}
@Composable private fun AccountRow(group: String, label: String, detail: String, icon: ImageVector, action: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if(group.isNotBlank()) Caption(group)
        Panel(Modifier.clickable(onClick = action)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) { Text(label, fontWeight = FontWeight.Medium); Caption(detail) }
                Icon(Icons.Outlined.ChevronRight, null)
            }
        }
    }
}
