@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.pratha.vehiwallet.navigation

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.pratha.vehiwallet.core.designsystem.component.*
import com.pratha.vehiwallet.core.designsystem.theme.Spacing
import com.pratha.vehiwallet.core.export.*
import com.pratha.vehiwallet.data.places.StationDirectory
import com.pratha.vehiwallet.domain.model.*
import com.pratha.vehiwallet.feature.dashboard.*
import kotlinx.coroutines.*
import java.util.*
import kotlin.math.roundToInt

/** Where the station finder stands, shown as a banner under the station fields. */
private data class FinderStatus(val text: String, val kind: BannerKind, val action: FinderAction? = null)
private enum class FinderAction { Settings, Retry }

/** A type-ahead row: a mapped station, or one the user filled at before. */
private data class StationSuggestion(val place: StationPlace, val fromHistory: Boolean)

/**
 * Location and station-lookup state for the fuel form. Owned by the Fuel screen (not the lazy form item) so the
 * permission launcher, the "already asked" flag and nearby results survive tab switches.
 */
@Stable private class StationController(val directory: StationDirectory) {
    var locating by mutableStateOf(false)
    var resolving by mutableStateOf(false)
    var fix by mutableStateOf<DeviceFix?>(null)
    var nearby by mutableStateOf<List<StationPlace>>(emptyList())
    var position by mutableStateOf<StationPlace?>(null)
    var status by mutableStateOf<FinderStatus?>(null)
    var mapOpen by mutableStateOf(false)

    // Re-bound on every composition so they always see current state.
    var requestLocation: (explicit: Boolean) -> Unit = {}
    var choose: (StationPlace) -> Unit = {}
}

private val fuelTypes = listOf("Petrol", "Premium petrol", "Diesel", "CNG")

@Composable internal fun MobileFuel(state: DashboardUiState, vm: DashboardViewModel, navigate: (String) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    var editReturnId by rememberSaveable { mutableStateOf<String?>(null) }
    fun openEdit(log: FuelLog) {
        editReturnId = log.id; detailId = null; vm.startEditingFuelLog(log); tab = 0
    }
    fun returnFromEdit() {
        if(state.isSavingFuel) return
        val returnId = editReturnId
        editReturnId = null
        vm.cancelFuelEditing(); tab = 1; detailId = returnId
    }
    androidx.activity.compose.BackHandler(enabled = state.editingFuelLogId != null) { returnFromEdit() }
    LaunchedEffect(state.editingFuelLogId, state.isSavingFuel) {
        if(state.editingFuelLogId == null && !state.isSavingFuel && editReturnId != null) {
            detailId = editReturnId; editReturnId = null; tab = 1
        }
    }
    var search by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(HistorySort.NEWEST_FIRST.name) }
    var start by rememberSaveable { mutableStateOf<Long?>(null) }
    var end by rememberSaveable { mutableStateOf<Long?>(null) }
    var station by rememberSaveable { mutableStateOf("") }
    var export by remember { mutableStateOf(false) }
    var submitted by remember(state.editingFuelLogId) { mutableStateOf(false) }
    LaunchedEffect(state.isSavingFuel) {
        if(!state.isSavingFuel && state.odometerReading.isBlank() && state.location.isBlank()) submitted = false
    }
    val zone = TimeZone.getDefault()
    val filtered = remember(state.fuelLogs, search, sort, start, end, station) {
        HistoryQuery(search, HistoryDateRange(start?.let { HistoryDate.fromMillis(it, zone) }, end?.let { HistoryDate.fromMillis(it, zone) }),
            HistorySort.valueOf(sort)).filterFuel(state.fuelLogs, zone)
            .filter { station.isBlank() || FuelRecordPresentation.station(it).name.equals(station, ignoreCase = true) }
    }
    // Add and History share one list; without this, History opens at the scroll offset left by the taller form.
    val listState = rememberLazyListState()
    LaunchedEffect(tab) { listState.scrollToItem(0) }
    val editing = state.editingFuelLogId != null
    val stations = rememberStationController(state, vm, active = tab == 0)
    ScreenList(if (editing) "Edit fuel entry" else "Fuel", AppRoute.Fuel.route, if (editing) ({ returnFromEdit() }) else null, navigate, listState,
        footer = if (tab == 0) ({
            SaveFooter(when {
                state.isSavingFuel -> "Saving…"
                state.odometerWarning != null -> "Save anyway"
                !editing -> "Save fuel entry"
                else -> "Save changes"
            }, { submitted = true; vm.addFuelLog() }, enabled = !state.isLoading, busy = state.isSavingFuel)
        }) else null) {
        stickyHeader {
            Surface(color = MaterialTheme.colorScheme.surface) {
                PrimaryTabRow(tab, containerColor = MaterialTheme.colorScheme.surface) {
                    Tab(tab == 0, { tab = 0 }, text = { Text(if (!editing) "Add entry" else "Edit entry") })
                    Tab(tab == 1, { tab = 1 }, text = { Text("History") })
                }
            }
        }
        if (state.isLoading) item { LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape)) }
        if (tab == 0) fuelForm(state, vm, submitted, editing, stations, ::returnFromEdit)
        else fuelHistory(state, filtered, search, { search = it }, HistorySort.valueOf(sort), { sort = it.name }, start, end, station,
            { a, b, c -> start = a; end = b; station = c }, { export = true }) { detailId = it }
    }
    if (stations.mapOpen) StationPickerDialog(stations.directory, stations.fix, stations.nearby, state.stationPlace, { picked ->
        stations.mapOpen = false; stations.choose(picked)
    }) { stations.mapOpen = false }
    detailId?.let { id -> state.fuelLogs.find { it.id == id }?.let { log -> FuelRecordDetails(log, state.fuelLogs, { detailId = null }, { openEdit(log) }) } }
    if (export) FuelExportSheet(filtered, state.fuelLogs, "Search: " + search.ifBlank { "none" } + "; station: " + station.ifBlank { "all" } +
        "; dates: " + (start?.let(::dateLabel) ?: "any") + " – " + (end?.let(::dateLabel) ?: "any") + "; " + sortLabel(HistorySort.valueOf(sort))) { export = false }
}

private fun LazyListScope.fuelForm(state: DashboardUiState, vm: DashboardViewModel, submitted: Boolean, editing: Boolean,
                                    stations: StationController, cancelEdit: () -> Unit) {
    if (editing) item {
        Banner("Changes update this record and recalculate mileage for later fills.", kind = BannerKind.Info,
            title = "Editing saved entry", actionLabel = "Cancel editing", onAction = cancelEdit)
    }
    item { StationSection(state, vm, submitted, stations) }
    item { FillSection(state, vm, submitted) }
    item { TankSection(state, vm, submitted) }
    if (state.isError && state.message != null && state.message != state.odometerWarning) item {
        Banner(state.message, kind = BannerKind.Error)
    }
}

@Composable private fun StationSection(state: DashboardUiState, vm: DashboardViewModel, submitted: Boolean, finder: StationController) {
    val context = LocalContext.current
    val directory = finder.directory
    var typing by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf<List<StationSuggestion>>(emptyList()) }
    fun choose(place: StationPlace) { typing = false; suggestions = emptyList(); finder.choose(place) }
    fun requestLocation(explicit: Boolean) = finder.requestLocation(explicit)
    LaunchedEffect(state.editingFuelLogId) { typing = false; suggestions = emptyList() }
    LaunchedEffect(state.location, typing) {
        val query = state.location.trim()
        if (!typing || query.length < 2) { suggestions = emptyList(); return@LaunchedEffect }
        val local = finder.nearby.filter { it.name.contains(query, true) }.map { StationSuggestion(it, false) }
        val history = state.fuelLogs.sortedByDescending { it.dateMillis }.map(::historyPlace)
            .filter { it.name.contains(query, true) && !it.name.equals(query, true) }
            .distinctBy { (it.name + "|" + it.area).lowercase(Locale.ROOT) }.take(3).map { StationSuggestion(it, true) }
        suggestions = (local + history).take(6)
        delay(350)
        val remote = runCatching { directory.suggest(query, finder.fix?.latitude, finder.fix?.longitude) }
            .onFailure { if (it is CancellationException) throw it }.getOrDefault(emptyList()).map { StationSuggestion(it, false) }
        suggestions = (local + remote).distinctBy { it.place.placeId.ifBlank { it.place.name + it.place.locality } }.take(6) + history
    }

    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FieldGroupLabel("Fuel station", Modifier.weight(1f))
            if (finder.resolving) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            state.stationPlace?.accuracyMeters?.let { SupportingText("GPS ±" + it.roundToInt() + " m") }
        }
        AppTextField(state.location, { typing = true; vm.onLocationChanged(it) }, "Station name",
            placeholder = "Search or type, e.g. Indian Oil",
            leadingIcon = Icons.Outlined.LocalGasStation,
            error = if (submitted && state.location.isBlank()) "Enter or pick the station" else null,
            trailing = {
                Row {
                    if (finder.locating) Box(Modifier.size(Spacing.touch), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else IconButton({ requestLocation(true) }, enabled = !state.isSavingFuel) { Icon(Icons.Outlined.MyLocation, "Find nearby stations") }
                    IconButton({ typing = false; finder.mapOpen = true; if (finder.fix == null && !finder.locating) requestLocation(true) }, enabled = !state.isSavingFuel) { Icon(Icons.Outlined.Map, "Choose on map") }
                }
            })
        if (suggestions.isNotEmpty()) Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.padding(vertical = Spacing.xs)) {
                suggestions.forEach { s ->
                    ListRow(s.place.name, subtitle = if (s.fromHistory) "Used before · " + s.place.address else s.place.locality.ifBlank { s.place.address },
                        leading = if (s.fromHistory) Icons.Outlined.History else Icons.Outlined.LocalGasStation,
                        trailing = distanceLabel(s.place.distanceMeters).ifBlank { null }) { choose(s.place) }
                }
            }
        }
        val showNearby = !typing && finder.nearby.isNotEmpty() && state.editingFuelLogId == null
        if (showNearby) {
            SupportingText("Nearby")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                items(finder.nearby.take(6), key = { it.placeId.ifBlank { it.name + it.latitude } }) { place ->
                    val chosen = state.stationPlace?.placeId == place.placeId && place.placeId.isNotBlank()
                    FilterChip(chosen, { choose(place) },
                        label = { Text(place.name + " · " + distanceLabel(place.distanceMeters), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = if (chosen) ({ Icon(Icons.Outlined.Check, null, Modifier.size(18.dp)) }) else null)
                }
                item { AssistChip({ finder.mapOpen = true }, label = { Text("More on map") }, leadingIcon = { Icon(Icons.Outlined.Map, null, Modifier.size(18.dp)) }) }
            }
        }
        finder.status?.let { status ->
            Banner(status.text, kind = status.kind, actionLabel = when (status.action) {
                FinderAction.Settings -> "Settings"; FinderAction.Retry -> "Retry"; null -> null
            }) {
                when (status.action) {
                    FinderAction.Settings -> context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)))
                    FinderAction.Retry -> requestLocation(true)
                    null -> Unit
                }
            }
        }
        FieldGroupLabel("Address", Modifier.padding(top = Spacing.xs))
        AppTextField(state.stationArea, vm::onStationAreaChanged, "Area / locality", placeholder = "e.g. Kothrud")
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AppTextField(state.stationCity, vm::onStationCityChanged, "City", Modifier.weight(1.2f))
            AppTextField(state.stationPincode, vm::onStationPincodeChanged, "PIN code", Modifier.weight(1f),
                keyboardType = KeyboardType.Number, error = if (state.stationPincodeInvalid) "6 digits" else null)
        }
        AppTextField(state.stationState, vm::onStationStateChanged, "State")
        SupportingText(when {
            state.stationPlace?.hasCoordinates == true -> "Filled from map data (" + directory.attribution + "). Edit any part if it's wrong."
            finder.position != null && state.stationAddress.isBlank() -> "Tip: use “Find nearby” or the map to fill this in."
            else -> "Filled automatically when you pick a station."
        })
        finder.position?.takeIf { it.address.isNotBlank() && state.stationAddress != it.address }?.let { here ->
            TextButton({ vm.useAddressOf(here) }, contentPadding = PaddingValues(horizontal = Spacing.sm)) {
                Icon(Icons.Outlined.NearMe, null, Modifier.size(18.dp)); Spacer(Modifier.width(Spacing.sm))
                Text("Use my current area: " + here.address, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable private fun rememberStationController(state: DashboardUiState, vm: DashboardViewModel, active: Boolean): StationController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val directory = rememberStationDirectory()
    val latest by rememberUpdatedState(state)
    var pendingToken by remember { mutableStateOf<Long?>(null) }
    val finder = remember { StationController(directory) }
    fun hasPermission(name: String) = ContextCompat.checkSelfPermission(context, name) == PackageManager.PERMISSION_GRANTED
    fun allowed() = hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) || hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
    fun choose(place: StationPlace) {
        vm.chooseStation(place)
        finder.status = FinderStatus(place.name + " selected" + (place.distanceMeters?.let { " · " + distanceLabel(it) + " away" } ?: "") + ".", BannerKind.Success)
        if (place.pincode.isBlank() || place.area.isBlank() || !place.hasCoordinates) scope.launch {
            finder.resolving = true
            val completed = runCatching { directory.resolve(place) }.getOrNull()
            finder.resolving = false
            // Apply only if the user hasn't moved on to a different station meanwhile.
            if (completed != null && latest.stationPlace == place && completed != place) vm.chooseStation(completed)
        }
    }
    fun locate(token: Long) {
        finder.locating = true
        finder.status = FinderStatus(if (hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) "Getting a precise GPS fix…"
            else "Precise location is off, so results may be approximate. Getting your position…", BannerKind.Info)
        scope.launch {
            try {
                when (val result = lookUpStations(context, directory)) {
                    is StationLookup.NoFix -> { finder.status = FinderStatus(result.reason, BannerKind.Warning, FinderAction.Retry); finder.nearby = emptyList() }
                    is StationLookup.Found -> {
                        finder.fix = result.fix
                        finder.nearby = result.stations.take(10)
                        finder.position = result.position
                        val accuracy = "GPS ±" + result.fix.accuracyMeters.roundToInt() + " m"
                        val auto = StationMatch.autoSelect(result.fix, result.stations)?.let { runCatching { directory.resolve(it) }.getOrDefault(it) }
                        finder.status = when {
                            result.searchFailed -> {
                                val areaAdded = result.position?.address?.isNotBlank() == true && vm.setPlaceFromDevice(result.position, token)
                                FinderStatus("Couldn't reach the station service ($accuracy). Type the station name" +
                                    (if (areaAdded) "; your area was filled in." else "."), BannerKind.Warning, FinderAction.Retry)
                            }
                            auto != null && vm.setPlaceFromDevice(auto, token) ->
                                FinderStatus("You're at " + auto.name + " (" + distanceLabel(auto.distanceMeters) + ", " + accuracy + "). Not right? Pick another below.", BannerKind.Success)
                            result.fix.accuracyMeters > StationMatch.GOOD_ACCURACY_METERS ->
                                FinderStatus("Location is only accurate to ±" + result.fix.accuracyMeters.roundToInt() + " m, so nothing was filled in. Pick your station.", BannerKind.Info)
                            result.stations.isEmpty() -> {
                                val areaAdded = result.position?.address?.isNotBlank() == true && vm.setPlaceFromDevice(result.position, token)
                                FinderStatus("No fuel station mapped within 3 km ($accuracy). Type the station name" +
                                    (if (areaAdded) "; your area was filled in." else "."), BannerKind.Info)
                            }
                            else -> FinderStatus("Nearest station is " + distanceLabel(result.stations.first().distanceMeters) + " away ($accuracy). Pick the one you're at.", BannerKind.Info)
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                finder.status = FinderStatus("Couldn't reach the station service. Check your internet connection or type the station.", BannerKind.Warning, FinderAction.Retry)
            } finally { finder.locating = false }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val token = pendingToken
        if (result.values.any { it } && token != null) locate(token)
        else finder.status = FinderStatus("Location permission is off. Allow it to find nearby stations, or type the station.", BannerKind.Warning, FinderAction.Settings)
    }
    fun requestLocation(explicit: Boolean) {
        val token = (if (explicit) vm.beginExplicitLocationRequest() else vm.beginDeviceLocationRequest()) ?: return
        pendingToken = token
        if (allowed()) locate(token)
        else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    // A fresh blank create form looks up nearby stations once; edits and typed text never trigger it.
    // Only the first blank form of a visit may show the permission prompt; later automatic lookups
    // (after a save or a tab switch) run only when location is already allowed.
    finder.requestLocation = ::requestLocation
    finder.choose = ::choose
    var autoPermissionAsked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(active, state.editingFuelLogId, state.fuelLogs.size) {
        if (state.editingFuelLogId != null) { finder.status = null; return@LaunchedEffect }
        if (!active) return@LaunchedEffect
        val mayPrompt = !autoPermissionAsked
        autoPermissionAsked = true
        if (state.location.isBlank() && state.stationAddress.isBlank() && !finder.locating && (mayPrompt || allowed())) requestLocation(false)
    }
    return finder
}

/** A past record as a suggestion: its name and address parts, without re-running any lookup. */
private fun historyPlace(log: FuelLog): StationPlace {
    val shown = FuelRecordPresentation.station(log)
    val parts = if (listOf(log.stationArea, log.stationCity, log.stationPincode).any { it.isNotBlank() })
        AddressParts(log.stationArea, log.stationCity, log.stationState, log.stationPincode)
        else if (StationAddressFormat.isCoordinateText(shown.address)) AddressParts() else StationAddressFormat.split(shown.address)
    return StationPlace(name = shown.name, street = log.stationStreet, area = parts.area, city = parts.city, state = parts.state,
        pincode = parts.pincode, latitude = log.stationLatitude, longitude = log.stationLongitude, placeId = log.stationOsmId)
}

@Composable private fun FillSection(state: DashboardUiState, vm: DashboardViewModel, submitted: Boolean) {
    val context = LocalContext.current
    // The field the user did not type in recently is the calculated one.
    var recentEdits by remember(state.editingFuelLogId) { mutableStateOf(listOf<FuelPriceField>()) }
    fun edited(field: FuelPriceField) { recentEdits = (listOf(field) + recentEdits.filter { it != field }).take(2) }
    val allFilled = listOf(state.fuelVolume, state.fuelPrice, state.fuelTotalCost).all { it.isNotBlank() }
    fun calculated(field: FuelPriceField) = allFilled && recentEdits.size == 2 && field !in recentEdits
    fun numberError(value: String, label: String) = when {
        !submitted -> null
        value.isBlank() -> "Required"
        FuelLogFormPolicy.positiveFinite(value) == null -> "Enter a valid $label"
        else -> null
    }
    fun pickDateTime() {
        val c = Calendar.getInstance().apply { timeInMillis = state.fuelDateMillis.takeIf { it > 0 } ?: System.currentTimeMillis() }
        DatePickerDialog(context, { _, y, m, d ->
            TimePickerDialog(context, { _, hour, minute ->
                val picked = Calendar.getInstance().apply { clear(); set(y, m, d, hour, minute) }.timeInMillis
                vm.onFuelDateChanged(picked.coerceAtMost(System.currentTimeMillis()))
            }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), android.text.format.DateFormat.is24HourFormat(context)).show()
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).apply { datePicker.maxDate = System.currentTimeMillis() }.show()
    }
    val isNow = state.editingFuelLogId == null && !state.fuelDateUserSet
    val previousFill = remember(state.fuelLogs, state.editingFuelLogId, state.fuelDateMillis, state.fuelDateUserSet) {
        FuelLogFormPolicy.previousOdometer(state.fuelLogs, state.editingFuelLogId, if (isNow) System.currentTimeMillis() else state.fuelDateMillis)
    }
    AppCard {
        FieldGroupLabel("Fill details")
        Surface(onClick = ::pickDateTime, enabled = !state.isSavingFuel, shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = Spacing.lg), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Schedule, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.weight(1f).padding(start = Spacing.md)) {
                    SupportingText("Date & time")
                    Text(if (isNow) "Now" else dateTimeLabel(state.fuelDateMillis), style = MaterialTheme.typography.bodyLarge)
                }
                Text("Change", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
        AppTextField(state.odometerReading, vm::onOdometerChanged, "Odometer", suffix = "km", keyboardType = KeyboardType.Decimal,
            error = numberError(state.odometerReading, "reading") ?: state.odometerWarning?.let { "Check this reading" },
            supporting = previousFill?.let { "Previous fill: " + MetricFormat.distance(it.odometerReading) + " km on " + dateLabel(it.dateMillis) }
                ?: "The reading on your dashboard when you filled")
        state.odometerWarning?.let { Banner(it, kind = BannerKind.Warning) }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AppTextField(state.fuelVolume, { edited(FuelPriceField.VOLUME); vm.onFuelVolumeChanged(it) }, "Litres", Modifier.weight(1f),
                suffix = "L", keyboardType = KeyboardType.Decimal, error = numberError(state.fuelVolume, "quantity"),
                supporting = if (calculated(FuelPriceField.VOLUME)) "Calculated" else null)
            AppTextField(state.fuelPrice, { edited(FuelPriceField.PRICE); vm.onFuelPriceChanged(it) }, "Price per litre", Modifier.weight(1f),
                prefix = "₹", keyboardType = KeyboardType.Decimal, error = numberError(state.fuelPrice, "price"),
                supporting = if (calculated(FuelPriceField.PRICE)) "Calculated" else null)
        }
        AppTextField(state.fuelTotalCost, { edited(FuelPriceField.TOTAL); vm.onFuelTotalCostChanged(it) }, "Total paid",
            prefix = "₹", keyboardType = KeyboardType.Decimal, error = numberError(state.fuelTotalCost, "amount"),
            supporting = if (calculated(FuelPriceField.TOTAL)) "Calculated from litres × price" else "Enter any two of litres, price and total")
        SupportingText("Fuel type")
        val type = state.fuelFormType.trim()
        ChoiceChips((fuelTypes + listOfNotNull(type.takeIf { it.isNotBlank() && fuelTypes.none { f -> f.equals(it, true) } })), type, vm::onFuelTypeChanged)
    }
}

@Composable private fun TankSection(state: DashboardUiState, vm: DashboardViewModel, submitted: Boolean) {
    AppCard {
        FieldGroupLabel("Fuel gauge before filling")
        FuelGaugeSelector(state.meterLevel.toIntOrNull()?.takeIf { it in 0..8 }, { vm.onMeterLevelChanged(it.toString()) },
            isError = submitted && state.meterLevel.toIntOrNull()?.let { it in 0..8 } != true, enabled = !state.isSavingFuel)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth().clickable { vm.onFullTankChanged(!state.fullTank) }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Filled to full", style = MaterialTheme.typography.bodyLarge)
                SupportingText("The pump stopped automatically at full. Needed for full-tank mileage.")
            }
            Switch(state.fullTank, vm::onFullTankChanged)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        AppTextField(state.notes, vm::onNotesChanged, "Notes (optional)", singleLine = false, minLines = 1)
        SupportingText("Mileage: " + state.fuelFormMileageMethod.replace('_', ' ') +
            (state.draftMileageValue?.let { " · about " + number(it) + " km/L" } ?: " · calculated once enough fills are logged"))
    }
}

private fun LazyListScope.fuelHistory(
    state: DashboardUiState, filtered: List<FuelLog>, search: String, changeSearch: (String) -> Unit, sort: HistorySort,
    changeSort: (HistorySort) -> Unit, start: Long?, end: Long?, station: String, applyFilter: (Long?, Long?, String) -> Unit,
    export: () -> Unit, open: (String) -> Unit
) {
    item { HistoryControls(search, changeSearch, sort, changeSort, start, end, station,
        state.fuelLogs.map { FuelRecordPresentation.station(it).name }, applyFilter, filtered.size, state.fuelLogs.size, export) }
    if (filtered.isEmpty() && !state.isLoading) item {
        AppCard { EmptyState(Icons.Outlined.LocalGasStation, if (state.fuelLogs.isEmpty()) "No fuel records yet" else "No matching fuel records",
            if (state.fuelLogs.isEmpty()) "Add your first refill to start tracking." else "Try a different search or clear your filters.") }
    }
    // Month groups only make sense in date order.
    val grouped = if (sort == HistorySort.NEWEST_FIRST || sort == HistorySort.OLDEST_FIRST)
        filtered.groupBy { monthLabel(it.dateMillis) }.toList() else listOf("" to filtered)
    grouped.forEach { (month, logs) ->
        if (month.isNotBlank() && logs.isNotEmpty()) item(key = "month-$month") {
            Row(Modifier.padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text(month, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                SupportingText(money(logs.sumOf { it.fuelTotalCost.takeIf { v -> v.isFinite() } ?: 0.0 }) + " · " + logs.size + " fills")
            }
        }
        item(key = "group-$month") {
            GroupedList {
                logs.forEachIndexed { index, log ->
                    if (index > 0) InsetDivider()
                    val place = FuelRecordPresentation.station(log)
                    ListRow(place.name,
                        subtitle = listOfNotNull(place.address.takeIf { it.isNotBlank() },
                            shortDateTimeLabel(log.dateMillis) + " · " + MetricFormat.distance(log.odometerReading) + " km" +
                                (if (log.fullTank) " · Full tank" else "")).joinToString("\n"),
                        leading = Icons.Outlined.LocalGasStation,
                        trailing = money(log.fuelTotalCost),
                        trailingSupporting = number(log.fuelVolume) + " L",
                        onClick = { open(log.id) })
                }
            }
        }
    }
}

@Composable private fun FuelExportSheet(filtered: List<FuelLog>, all: List<FuelLog>, description: String, dismiss: () -> Unit) {
    var allRecords by remember { mutableStateOf(false) }
    var format by remember { mutableStateOf(ReportFormat.PDF) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = { if(!busy) dismiss() }) {
        Column(Modifier.padding(horizontal = Spacing.xxl).padding(bottom = Spacing.xxl), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text("Export fuel history", style = MaterialTheme.typography.titleLarge)
            FieldGroupLabel("Records")
            listOf(false, true).forEach { useAll ->
                Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(enabled = !busy) { allRecords = useAll }.heightIn(min = Spacing.touch),
                    verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(allRecords == useAll, { allRecords = useAll }, enabled = !busy)
                    Text(if(useAll) "All records (" + all.size + ")" else "Filtered records (" + filtered.size + ")")
                }
            }
            SupportingText(if(allRecords) "All records, newest first. Current filters are not applied." else description)
            FieldGroupLabel("Format")
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                ReportFormat.values().forEach { value -> FilterChip(format == value, { format = value }, label = { Text(value.name) }, enabled = !busy) }
            }
            error?.let { Banner(it, kind = BannerKind.Error) }
            PrimaryButton(if(busy) "Preparing export…" else "Create & share " + format.name, {
                busy = true; error = null
                scope.launch {
                    try {
                        val exporter = ReportExporter(context)
                        val rows = if(allRecords) all.sortedWith(compareByDescending<FuelLog> { it.dateMillis }.thenBy { it.id }) else filtered
                        val report = exporter.generateFuelReport(rows, "Vehiwallet fuel history",
                            if(allRecords) "All records" else "Filtered records · " + description, format)
                        exporter.share(context, report)
                    } catch(e: Exception) { if(e is CancellationException) throw e; error = e.message ?: "Couldn't generate export. Try again." }
                    finally { busy = false }
                }
            }, busy = busy, icon = Icons.Outlined.IosShare)
            SupportingText("Choose an app in Android's share sheet to send or save the file. Your stored records are not changed.")
        }
    }
}
