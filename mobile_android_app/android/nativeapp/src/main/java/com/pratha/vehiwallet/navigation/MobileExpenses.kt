package com.pratha.vehiwallet.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pratha.vehiwallet.core.designsystem.component.*
import com.pratha.vehiwallet.core.designsystem.theme.Spacing
import com.pratha.vehiwallet.domain.model.*
import com.pratha.vehiwallet.feature.dashboard.*
import java.util.*

internal enum class ExpenseKind(val label: String) { Service("Service"), Other("Other") }

private val otherCategories = listOf("Insurance", "Parking", "Toll", "Washing", "Repairs", "Accessories", "Fine", "Other")

/** Service visits and other vehicle costs: an add card, then the full history of the selected kind. */
@Composable internal fun MobileExpenses(state: DashboardUiState, vm: DashboardViewModel, initial: ExpenseKind, navigate: (String) -> Unit) {
    var kind by rememberSaveable(initial) { mutableStateOf(initial) }
    ScreenList("Expenses", if (kind == ExpenseKind.Service) AppRoute.Service.route else AppRoute.Other.route, null, navigate) {
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ExpenseKind.values().forEachIndexed { index, option ->
                    SegmentedButton(kind == option, { kind = option }, SegmentedButtonDefaults.itemShape(index, ExpenseKind.values().size),
                        icon = { SegmentedButtonDefaults.Icon(kind == option) {
                            Icon(if (option == ExpenseKind.Service) Icons.Outlined.Build else Icons.AutoMirrored.Outlined.ReceiptLong, null, Modifier.size(18.dp)) } }) {
                        Text(option.label)
                    }
                }
            }
        }
        if (state.isLoading) item { LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape)) }
        if (kind == ExpenseKind.Service) serviceContent(state, vm) else otherContent(state, vm)
    }
}

private fun LazyListScope.serviceContent(state: DashboardUiState, vm: DashboardViewModel) {
    item { ServiceForm(state, vm) }
    item { ServiceHistory(state) }
}

@Composable private fun ServiceForm(state: DashboardUiState, vm: DashboardViewModel) {
    var submitted by remember { mutableStateOf(false) }
    LaunchedEffect(state.isSavingService) { if (!state.isSavingService && state.serviceAmount.isBlank()) submitted = false }
    fun required(value: String, numeric: Boolean) = when {
        !submitted -> null
        value.isBlank() -> "Required"
        numeric && FuelLogFormPolicy.positiveFinite(value) == null -> "Enter a number above zero"
        else -> null
    }
    AppCard {
        FieldGroupLabel("Add service visit")
        AppTextField(state.serviceStation, vm::onServiceStationChanged, "Service station", leadingIcon = Icons.Outlined.Build,
            placeholder = "e.g. Bajaj Service Center", error = required(state.serviceStation, false))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AppTextField(state.serviceOdometer, vm::onServiceOdometerChanged, "Odometer", Modifier.weight(1f), suffix = "km",
                keyboardType = KeyboardType.Decimal, error = required(state.serviceOdometer, true))
            AppTextField(state.serviceAmount, vm::onServiceAmountChanged, "Amount", Modifier.weight(1f), prefix = "₹",
                keyboardType = KeyboardType.Decimal, error = required(state.serviceAmount, true))
        }
        AppTextField(state.serviceNotes, vm::onServiceNotesChanged, "Notes (optional)", placeholder = "Oil change, chain adjustment…", singleLine = false)
        if (state.isError && state.message != null && submitted) Banner(state.message, kind = BannerKind.Error)
        PrimaryButton(if (state.isSavingService) "Saving…" else "Save service entry", { submitted = true; vm.addServiceLog() },
            enabled = !state.isLoading, busy = state.isSavingService)
        SupportingText("Saved with today's date.")
    }
}

@Composable private fun ServiceHistory(state: DashboardUiState) {
    var search by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(HistorySort.NEWEST_FIRST.name) }
    var start by rememberSaveable { mutableStateOf<Long?>(null) }
    var end by rememberSaveable { mutableStateOf<Long?>(null) }
    var station by rememberSaveable { mutableStateOf("") }
    val zone = TimeZone.getDefault()
    val filtered = remember(state.serviceLogs, search, sort, start, end, station) {
        HistoryQuery(search, HistoryDateRange(start?.let { HistoryDate.fromMillis(it, zone) }, end?.let { HistoryDate.fromMillis(it, zone) }),
            HistorySort.valueOf(sort)).filterService(state.serviceLogs, zone)
            .filter { station.isBlank() || station.equals(it.stationName.trim(), ignoreCase = true) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionHeader("Service history", Modifier.padding(top = Spacing.sm))
        HistoryControls(search, { search = it }, HistorySort.valueOf(sort), { sort = it.name }, start, end, station,
            state.serviceLogs.map { it.stationName }, { a, b, c -> start = a; end = b; station = c }, filtered.size, state.serviceLogs.size)
        if (filtered.isEmpty() && !state.isLoading) AppCard {
            EmptyState(Icons.Outlined.Build, if (state.serviceLogs.isEmpty()) "No service visits yet" else "No matching service records",
                if (state.serviceLogs.isEmpty()) "Log a service to keep its cost and odometer with your vehicle's history." else "Try a different search or clear your filters.")
        } else if (filtered.isNotEmpty()) GroupedList {
            filtered.forEachIndexed { index, log ->
                if (index > 0) InsetDivider()
                ListRow(log.stationName.ifBlank { "Service" },
                    subtitle = listOf(shortDateTimeLabel(log.dateMillis) + " · " + MetricFormat.distance(log.odometer) + " km",
                        log.notes).filter { it.isNotBlank() }.joinToString("\n"),
                    leading = Icons.Outlined.Build, trailing = money(log.amount))
            }
        }
    }
}

private fun LazyListScope.otherContent(state: DashboardUiState, vm: DashboardViewModel) {
    item { OtherForm(state, vm) }
    item { SectionHeader("Other expenses", Modifier.padding(top = Spacing.sm)) }
    if (state.otherCharges.isEmpty() && !state.isLoading) item {
        AppCard { EmptyState(Icons.AutoMirrored.Outlined.ReceiptLong, "No other expenses yet", "Insurance, parking, tolls and repairs you add appear here.") }
    }
    state.otherCharges.sortedByDescending { it.dateMillis }.groupBy { monthLabel(it.dateMillis) }.forEach { (month, charges) ->
        item(key = "other-$month") {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(month, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    SupportingText(money(charges.sumOf { it.amount.takeIf { v -> v.isFinite() } ?: 0.0 }))
                }
                GroupedList {
                    charges.forEachIndexed { index, charge ->
                        if (index > 0) InsetDivider()
                        ListRow(charge.categoryName.ifBlank { "Expense" },
                            subtitle = listOf(shortDateTimeLabel(charge.dateMillis), charge.notes).filter { it.isNotBlank() }.joinToString(" · "),
                            leading = Icons.AutoMirrored.Outlined.ReceiptLong, leadingContainer = MaterialTheme.colorScheme.tertiaryContainer,
                            leadingTint = MaterialTheme.colorScheme.onTertiaryContainer, trailing = money(charge.amount))
                    }
                }
            }
        }
    }
}

@Composable private fun OtherForm(state: DashboardUiState, vm: DashboardViewModel) {
    var submitted by remember { mutableStateOf(false) }
    LaunchedEffect(state.isSavingOther) { if (!state.isSavingOther && state.otherAmount.isBlank()) submitted = false }
    AppCard {
        FieldGroupLabel("Add expense")
        ChoiceChips(otherCategories, state.otherCategory, vm::onOtherCategoryChanged)
        AppTextField(state.otherCategory, vm::onOtherCategoryChanged, "Category", placeholder = "Pick above or type your own",
            error = if (submitted && state.otherCategory.isBlank()) "Required" else null)
        AppTextField(state.otherAmount, vm::onOtherAmountChanged, "Amount", prefix = "₹", keyboardType = KeyboardType.Decimal,
            error = if (submitted && FuelLogFormPolicy.positiveFinite(state.otherAmount) == null) "Enter an amount above zero" else null)
        AppTextField(state.otherNotes, vm::onOtherNotesChanged, "Notes (optional)", singleLine = false)
        if (state.isPreviewMode) Banner("Preview mode: adding expenses is disabled.", kind = BannerKind.Info)
        if (state.isError && state.message != null && submitted) Banner(state.message, kind = BannerKind.Error)
        PrimaryButton(if (state.isSavingOther) "Saving…" else "Save expense", { submitted = true; vm.addOtherCharge() },
            enabled = !state.isLoading, busy = state.isSavingOther)
        SupportingText("Saved with today's date.")
    }
}
