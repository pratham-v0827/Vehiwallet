package com.pratha.vehiwallet.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pratha.vehiwallet.core.designsystem.component.AppScaffold
import com.pratha.vehiwallet.core.designsystem.theme.Spacing
import com.pratha.vehiwallet.data.places.StationDirectory
import com.pratha.vehiwallet.domain.model.HistoryDate
import com.pratha.vehiwallet.domain.model.MetricFormat
import java.text.SimpleDateFormat
import java.util.*

internal fun money(value: Double?): String = MetricFormat.money(value)
internal fun number(value: Double?): String = MetricFormat.decimal(value)
internal fun dateLabel(value: Long): String = if(value <= 0) "—" else SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(value))
internal fun dateTimeLabel(value: Long): String = if(value <= 0) "—" else SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault()).format(Date(value))
internal fun shortDateTimeLabel(value: Long): String = if(value <= 0) "—" else SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(value))
internal fun monthLabel(value: Long): String = if(value <= 0) "Undated" else SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(value))
internal fun today(): HistoryDate = HistoryDate.fromMillis(System.currentTimeMillis(), TimeZone.getDefault())

/** Station source for the fuel form and map; tests provide a local fake. */
/** Test tag of every [ScreenList]'s list, for scrolling to items that are not composed yet. */
internal const val SCREEN_LIST_TAG = "screen-list"

internal val LocalStationDirectory = staticCompositionLocalOf<StationDirectory?> { null }

@Composable internal fun rememberStationDirectory(): StationDirectory {
    val provided = LocalStationDirectory.current
    val context = LocalContext.current
    return provided ?: remember { StationDirectory.create(context) }
}

@Composable internal fun RefreshOnResume(refresh: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val latest by rememberUpdatedState(refresh)
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) latest() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

/**
 * A scrolling screen with the app bars. [back] is null for top-level tabs (no back arrow) and set for
 * sub-pages and modes such as editing. [footer] sits above the navigation bar, e.g. a sticky Save button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun ScreenList(
    title: String, route: String, back: (() -> Unit)?, navigate: (String) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    actions: @Composable RowScope.() -> Unit = {},
    footer: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit
) {
    // While typing, the navigation bar steps aside and the footer (e.g. Save) rides on top of the keyboard,
    // so it stays reachable without closing the keyboard first.
    val typing = WindowInsets.isImeVisible
    AppScaffold(title, onBack = back, actions = actions, bottomBar = {
        Column(Modifier.imePadding()) {
            footer?.invoke()
            if (!typing) AppBottomBar(route, navigate)
        }
    }) { padding ->
        LazyColumn(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize().testTag(SCREEN_LIST_TAG), state = listState,
            contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, top = Spacing.sm, bottom = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md), content = content)
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector, val also: Set<String> = emptySet())

private val tabs = listOf(
    Tab(AppRoute.Dashboard.route, "Home", Icons.Outlined.Home, Icons.Filled.Home),
    Tab(AppRoute.Fuel.route, "Fuel", Icons.Outlined.LocalGasStation, Icons.Filled.LocalGasStation),
    Tab(AppRoute.Service.route, "Expenses", Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong, setOf(AppRoute.Other.route)),
    Tab(AppRoute.Analytics.route, "Insights", Icons.Outlined.Insights, Icons.Filled.Insights),
    Tab(AppRoute.Profile.route, "Profile", Icons.Outlined.AccountCircle, Icons.Filled.AccountCircle,
        setOf(AppRoute.Settings.route, AppRoute.Help.route, AppRoute.ReportIssue.route))
)

@Composable
internal fun AppBottomBar(currentRoute: String, onNavigate: (String) -> Unit) {
    // Five labels must fit at large text sizes too.
    val labelStyle = if (LocalDensity.current.fontScale > 1.15f) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
        tabs.forEach { tab ->
            val selected = currentRoute == tab.route || currentRoute in tab.also
            NavigationBarItem(
                selected = selected,
                onClick = { if (currentRoute != tab.route) onNavigate(tab.route) },
                icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                label = { Text(tab.label, maxLines = 1, style = labelStyle) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer)
            )
        }
    }
}
