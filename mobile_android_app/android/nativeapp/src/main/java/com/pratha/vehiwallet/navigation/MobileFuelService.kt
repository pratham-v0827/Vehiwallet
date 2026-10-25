@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.pratha.vehiwallet.navigation

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.pratha.vehiwallet.core.export.*
import com.pratha.vehiwallet.domain.model.*
import com.pratha.vehiwallet.feature.dashboard.*
import kotlinx.coroutines.*
import java.util.*
import kotlin.math.roundToInt

@Composable internal fun MobileFuel(state: DashboardUiState, vm: DashboardViewModel, back: () -> Unit, navigate: (String) -> Unit) {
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(state)
    var pendingToken by remember { mutableStateOf<Long?>(null) }
    var locationStatus by remember { mutableStateOf("") }
    var locationProblem by remember { mutableStateOf(false) }
    var permissionBlocked by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var nearby by remember { mutableStateOf<List<StationPlace>>(emptyList()) }
    var position by remember { mutableStateOf<StationPlace?>(null) }
    var showNearby by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var typing by remember { mutableStateOf(false) }
    fun hasPermission(name: String) = ContextCompat.checkSelfPermission(context, name) == PackageManager.PERMISSION_GRANTED
    fun locate(token: Long) {
        locating = true; locationProblem = false; permissionBlocked = false
        locationStatus = if (hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) "Getting a precise GPS fix…"
            else "Precise location is off, so results may be approximate. Getting your position…"
        scope.launch {
            try {
                when (val result = lookUpStations(context)) {
                    is StationLookup.NoFix -> { locationStatus = result.reason; locationProblem = true; nearby = emptyList() }
                    is StationLookup.Found -> {
                        nearby = result.stations.take(8)
                        position = result.position
                        showNearby = result.stations.isNotEmpty()
                        val accuracy = "GPS ±" + result.fix.accuracyMeters.roundToInt() + " m"
                        val auto = StationMatch.autoSelect(result.fix, result.stations)
                        locationStatus = when {
                            auto != null && vm.setPlaceFromDevice(auto, token) ->
                                "Selected the station " + distanceLabel(auto.distanceMeters) + " away ($accuracy). Not right? Pick another below."
                            result.fix.accuracyMeters > StationMatch.GOOD_ACCURACY_METERS ->
                                "Location is only accurate to ±" + result.fix.accuracyMeters.roundToInt() + " m, so nothing was filled in. Choose your station below."
                            result.stations.isEmpty() -> {
                                val here = result.position
                                val areaAdded = here != null && here.address.isNotBlank() && vm.setPlaceFromDevice(here, token)
                                locationProblem = result.searchFailed
                                (if (result.searchFailed) "Couldn't reach the station map service ($accuracy). Check your internet connection and type the station name"
                                 else "No fuel station found within 3 km ($accuracy). Type the station name") +
                                    (if (areaAdded) "; your current area was added." else ".")
                            }
                            else -> "Nearest station is " + distanceLabel(result.stations.first().distanceMeters) +
                                " away ($accuracy). Choose the one you're at below."
                        }
                    }
                }
            } catch(e: Exception) {
                if(e is CancellationException) throw e
                locationStatus = "Couldn't reach the map service. Check your internet connection or type the station."
                locationProblem = true
            } finally { locating = false }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val token = pendingToken
        if(result.values.any { it } && token != null) locate(token)
        else {
            locationStatus = "Location permission is off. Allow it in Settings to find nearby stations, or type the station."
            locationProblem = true; permissionBlocked = true
        }
    }
    fun requestLocation(explicit: Boolean) {
        val token = (if (explicit) vm.beginExplicitLocationRequest() else vm.beginDeviceLocationRequest()) ?: return
        pendingToken = token
        if(hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) || hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)) locate(token)
        else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    fun choose(place: StationPlace) {
        vm.chooseStation(place)
        showNearby = false
        locationStatus = place.name + " selected" + (place.distanceMeters?.let { " · " + distanceLabel(it) + " away" } ?: "") + "."
        locationProblem = false
        if (place.address.isBlank() || place.pincode.isBlank()) scope.launch {
            val completed = runCatching { completeAddress(context, place) }.getOrNull() ?: return@launch
            // Apply only if the user hasn't moved on to a different station meanwhile.
            if (latest.stationPlace == place && completed != place) vm.chooseStation(completed)
        }
    }
    // A fresh blank create form looks up nearby stations once; edits and typed text never trigger it.
    // Only the first blank form of a visit may show the permission prompt; later automatic lookups
    // (after a save or a tab switch) run only when location is already allowed.
    var autoPermissionAsked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(tab, state.editingFuelLogId, state.fuelLogs.size) {
        if (tab != 0 || state.editingFuelLogId != null) return@LaunchedEffect
        val mayPrompt = !autoPermissionAsked
        autoPermissionAsked = true
        val allowed = hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) || hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (state.location.isBlank() && state.stationAddress.isBlank() && !locating && (mayPrompt || allowed)) requestLocation(false)
    }
    LaunchedEffect(state.editingFuelLogId) { typing = false; suggestions = emptyList(); if (state.editingFuelLogId != null) { locationStatus = ""; showNearby = false } }
    LaunchedEffect(state.location, typing, nearby, state.fuelLogs) {
        if(!typing || state.location.trim().length < 2) { suggestions = emptyList(); return@LaunchedEffect }
        delay(250)
        val query = state.location.trim()
        suggestions = (nearby.map { it.name } + state.fuelLogs.map { FuelRecordPresentation.station(it).name })
            .filter { it.isNotBlank() && it.contains(query, true) && !it.equals(query, true) }
            .distinctBy { it.lowercase(Locale.ROOT) }.take(5)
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
    val dateText = if (state.editingFuelLogId == null && !state.fuelDateUserSet) "Now" else dateTimeLabel(state.fuelDateMillis)
    val previousFill = remember(state.fuelLogs, state.editingFuelLogId, state.fuelDateMillis, state.fuelDateUserSet) {
        val reference = if (state.editingFuelLogId == null && !state.fuelDateUserSet) System.currentTimeMillis() else state.fuelDateMillis
        FuelLogFormPolicy.previousOdometer(state.fuelLogs, state.editingFuelLogId, reference)
    }
    // Add and History share one list; without this, History opens at the scroll offset left by the taller form.
    val listState = rememberLazyListState()
    LaunchedEffect(tab) { listState.scrollToItem(0) }
    ScreenList("Fuel", AppRoute.Fuel.route, { if(state.editingFuelLogId != null) returnFromEdit() else back() }, navigate, listState) {
        item { PrimaryTabRow(tab) {
            Tab(tab == 0, { tab = 0 }, text = { Text(if(state.editingFuelLogId == null) "Add entry" else "Edit entry") })
            Tab(tab == 1, { tab = 1 }, text = { Text("History") })
        } }
        if(state.isLoading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if(tab == 0) {
            item { Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if(state.editingFuelLogId == null) "New fuel entry" else "Editing saved entry", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    AssistChip({ pickDateTime() }, label = { Text(dateText) }, enabled = !state.isSavingFuel,
                        leadingIcon = { Icon(Icons.Outlined.Schedule, "Change date and time", Modifier.size(18.dp)) })
                }
                // 1. Where — the station and its full address.
                Text("Fuel station", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(state.location, { typing = true; vm.onLocationChanged(it) }, Modifier.fillMaxWidth(),
                    label = { Text("Station name") }, singleLine = true, shape = RoundedCornerShape(10.dp),
                    isError = submitted && state.location.isBlank(),
                    supportingText = if (submitted && state.location.isBlank()) ({ Text("Required") }) else null,
                    trailingIcon = {
                        if (locating) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else IconButton({ requestLocation(true) }, enabled = !state.isSavingFuel) { Icon(Icons.Outlined.MyLocation, "Find nearby stations") }
                    })
                if(suggestions.isNotEmpty()) Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column { suggestions.forEach { suggestion ->
                        Text(suggestion, Modifier.fillMaxWidth().clickable {
                            typing = false
                            val match = nearby.firstOrNull { it.name.equals(suggestion, true) }
                            if (match != null) choose(match) else vm.onLocationChanged(suggestion)
                            suggestions = emptyList()
                        }.padding(12.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                    } }
                }
                OutlinedTextField(state.stationAddress, vm::onStationAddressChanged, Modifier.fillMaxWidth(),
                    label = { Text("Area, city, pincode") }, minLines = 1, maxLines = 3, shape = RoundedCornerShape(10.dp),
                    supportingText = { Text(state.stationPlace?.let { place ->
                        listOfNotNull(place.accuracyMeters?.let { "GPS ±" + it.roundToInt() + " m" },
                            place.distanceMeters?.let { distanceLabel(it) + " from you" }).joinToString(" · ").ifBlank { "From map data" }
                    } ?: "Filled automatically from GPS; you can edit it") })
                if (locationStatus.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(if (locationProblem) Icons.Outlined.LocationOff else Icons.Outlined.LocationOn, null, Modifier.size(18.dp),
                        tint = if (locationProblem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    Text(locationStatus, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    if (permissionBlocked) TextButton({
                        context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            android.net.Uri.fromParts("package", context.packageName, null)))
                    }) { Text("Settings") }
                }
                if (nearby.isNotEmpty()) {
                    TextButton({ showNearby = !showNearby }) {
                        Text((if (showNearby) "Hide" else "Show") + " nearby stations (" + nearby.size + ")")
                    }
                    if (showNearby) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        nearby.forEach { place ->
                            val selected = state.stationPlace?.osmId == place.osmId && place.osmId.isNotBlank()
                            Surface(Modifier.fillMaxWidth().clickable(enabled = !state.isSavingFuel) { choose(place) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer) {
                                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp).heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (selected) Icons.Outlined.CheckCircle else Icons.Outlined.LocalGasStation, null, Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.primary)
                                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                        Text(place.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (place.address.isNotBlank()) Caption(place.address)
                                    }
                                    Text(distanceLabel(place.distanceMeters), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        position?.takeIf { it.address.isNotBlank() }?.let { here ->
                            TextButton({ vm.onStationAddressChanged(here.address); showNearby = false }) { Text("Use my current area instead: " + here.address, maxLines = 2) }
                        }
                    }
                }
                HorizontalDivider()
                // 2. What — odometer and the purchase.
                OutlinedTextField(state.odometerReading, vm::onOdometerChanged, Modifier.fillMaxWidth(), label = { Text("Odometer · km") },
                    singleLine = true, shape = RoundedCornerShape(10.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = state.odometerWarning != null || (submitted && FuelLogFormPolicy.positiveFinite(state.odometerReading) == null),
                    supportingText = { Text(previousFill?.let { "Previous fill: " + MetricFormat.distance(it.odometerReading) + " km on " + dateLabel(it.dateMillis) }
                        ?: "Reading on the dashboard when you filled") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactField(state.fuelVolume, vm::onFuelVolumeChanged, "Litres", Modifier.weight(1f), true, true, submitted)
                    CompactField(state.fuelPrice, vm::onFuelPriceChanged, "₹ per litre", Modifier.weight(1f), true, true, submitted)
                }
                CompactField(state.fuelTotalCost, vm::onFuelTotalCostChanged, "Total paid · ₹", numeric = true, required = true, submitted = submitted)
                Caption("Enter any two of litres, price and total; the third is calculated.")
                CompactField(state.fuelFormType, vm::onFuelTypeChanged, "Fuel type (Petrol, Diesel, CNG…)")
                HorizontalDivider()
                // 3. Tank — gauge level and full tank.
                Text("Fuel gauge before filling", style = MaterialTheme.typography.labelLarge)
                Caption("Bars showing on the gauge: 0 = empty, 8 = full.")
                if (submitted && state.meterLevel.toIntOrNull()?.let { it in 0..8 } != true)
                    Text("Select the gauge level", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                listOf((0..4).toList(), (5..8).toList()).forEach { levels ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        levels.forEach { level ->
                            FilterChip(state.meterLevel == level.toString(), { vm.onMeterLevelChanged(level.toString()) },
                                label = { Text(level.toString(), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp))
                        }
                        if(levels.size == 4) Spacer(Modifier.weight(1f))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Filled to full", fontWeight = FontWeight.Medium); Caption("Turn on when the pump stopped at full. Needed for full-tank mileage.") }
                    Switch(state.fullTank, vm::onFullTankChanged)
                }
                CompactField(state.notes, vm::onNotesChanged, "Notes (optional)")
                Caption("Mileage method: " + state.fuelFormMileageMethod.replace('_', ' ') +
                    (state.draftMileageValue?.let { " · Estimate " + number(it) + " km/L" } ?: " · Calculated when enough readings are available"))
                if(state.isError && state.message != null) Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                Button({ submitted = true; typing = false; vm.addFuelLog() }, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    enabled = !state.isSavingFuel && !state.isLoading) {
                    Text(when {
                        state.isSavingFuel -> "Saving…"
                        state.odometerWarning != null -> "Save anyway"
                        state.editingFuelLogId == null -> "Save fuel entry"
                        else -> "Save changes"
                    })
                }
                if(state.editingFuelLogId != null) TextButton({ returnFromEdit(); submitted = false }, enabled = !state.isSavingFuel) { Text("Cancel editing") }
            } }
        } else {
            item { HistoryControls(search, { search = it }, HistorySort.valueOf(sort), { sort = it.name }, start, end, station,
                state.fuelLogs.map { FuelRecordPresentation.station(it).name }, { a, b, c -> start = a; end = b; station = c },
                filtered.size, state.fuelLogs.size, { export = true }) }
            if(filtered.isEmpty() && !state.isLoading) item { EmptyState(if(state.fuelLogs.isEmpty()) "No fuel records yet" else "No matching fuel records",
                if(state.fuelLogs.isEmpty()) "Add your first refill to start tracking." else "Try a different search or clear your filters.") }
            items(filtered, key = { it.id }) { log ->
                val place = FuelRecordPresentation.station(log)
                Panel(Modifier.clickable { detailId = log.id }) {
                    Row {
                        Column(Modifier.weight(1f)) {
                            Text(place.name, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            place.address.takeIf { it.isNotBlank() }?.let { Caption(it) }
                            Caption(dateTimeLabel(log.dateMillis) + " · " + MetricFormat.distance(log.odometerReading) + " km")
                        }
                        Text(money(log.fuelTotalCost), fontWeight = FontWeight.SemiBold)
                    }
                    Caption(number(log.fuelVolume) + " L · " + money(log.fuelPrice) + "/L · " + (log.mileageValue?.let { number(it) + " km/L" } ?: "Mileage pending"))
                    Row(verticalAlignment = Alignment.CenterVertically) { Caption(if(log.fullTank) "Full tank" else "Partial refill"); Spacer(Modifier.weight(1f)); IconButton({ openEdit(log) }) { Icon(Icons.Outlined.Edit, "Edit fuel record") } }
                    if(log.notes.isNotBlank()) Text(log.notes, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    detailId?.let { id -> state.fuelLogs.find { it.id == id }?.let { log -> FuelRecordDetails(log, state.fuelLogs, { detailId = null }, { openEdit(log) }) } }
    if(export) FuelExportSheet(filtered, state.fuelLogs, "Search: " + search.ifBlank { "none" } + "; station: " + station.ifBlank { "all" } +
        "; dates: " + (start?.let(::dateLabel) ?: "any") + " – " + (end?.let(::dateLabel) ?: "any") + "; " + sortLabel(HistorySort.valueOf(sort))) { export = false }
}

@Composable private fun FuelExportSheet(filtered: List<FuelLog>, all: List<FuelLog>, description: String, dismiss: () -> Unit) {
    var allRecords by remember { mutableStateOf(false) }
    var format by remember { mutableStateOf(ReportFormat.PDF) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = { if(!busy) dismiss() }) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Export fuel history", style = MaterialTheme.typography.titleLarge)
            listOf(false, true).forEach { useAll ->
                Row(Modifier.fillMaxWidth().clickable(enabled = !busy) { allRecords = useAll }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(allRecords == useAll, { allRecords = useAll }, enabled = !busy)
                    Text(if(useAll) "All records (" + all.size + ")" else "Filtered records (" + filtered.size + ")")
                }
            }
            Caption(if(allRecords) "All records, newest first. Current filters are not applied." else description)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportFormat.values().forEach { value -> FilterChip(format == value, { format = value }, label = { Text(value.name) }, enabled = !busy) }
            }
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button({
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
            }, Modifier.fillMaxWidth(), enabled = !busy) { Text(if(busy) "Preparing export…" else "Create & share " + format.name) }
            Caption("Choose an app in Android's share sheet to send or save the file. Your stored records are not changed.")
        }
    }
}

@Composable internal fun MobileService(state: DashboardUiState, vm: DashboardViewModel, back: () -> Unit, navigate: (String) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var submitted by remember { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(HistorySort.NEWEST_FIRST.name) }
    var start by rememberSaveable { mutableStateOf<Long?>(null) }
    var end by rememberSaveable { mutableStateOf<Long?>(null) }
    var station by rememberSaveable { mutableStateOf("") }
    val zone = TimeZone.getDefault()
    val filtered = remember(state.serviceLogs, search, sort, start, end, station) {
        HistoryQuery(search, HistoryDateRange(start?.let { HistoryDate.fromMillis(it, zone) }, end?.let { HistoryDate.fromMillis(it, zone) }),
            HistorySort.valueOf(sort)).filterService(state.serviceLogs, zone).filter { station.isBlank() || station.equals(it.stationName.trim(), ignoreCase = true) }
    }
    ScreenList("Service", AppRoute.Service.route, back, navigate) {
        item { PrimaryTabRow(tab) {
            Tab(tab == 0, { tab = 0 }, text = { Text("Add service") })
            Tab(tab == 1, { tab = 1 }, text = { Text("History") })
        } }
        if(state.isLoading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if(tab == 0) item { Panel {
            SectionTitle("Service details")
            Caption("Recorded with today's date when saved.")
            CompactField(state.serviceStation, vm::onServiceStationChanged, "Service station", required = true, submitted = submitted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactField(state.serviceOdometer, vm::onServiceOdometerChanged, "Odometer · km", Modifier.weight(1f), true, true, submitted)
                CompactField(state.serviceAmount, vm::onServiceAmountChanged, "Amount · ₹", Modifier.weight(1f), true, true, submitted)
            }
            CompactField(state.serviceNotes, vm::onServiceNotesChanged, "Notes (optional)")
            if(state.isError && state.message != null) Text(state.message, color = MaterialTheme.colorScheme.error)
            Button({ submitted = true; vm.addServiceLog() }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !state.isLoading && !state.isSavingService) { Text(if(state.isSavingService) "Saving…" else "Save service entry") }
        } } else {
            item { HistoryControls(search, { search = it }, HistorySort.valueOf(sort), { sort = it.name }, start, end, station,
                state.serviceLogs.map { it.stationName }, { a, b, c -> start = a; end = b; station = c }, filtered.size, state.serviceLogs.size) }
            if(filtered.isEmpty() && !state.isLoading) item { EmptyState("No service records found", "Add a service entry or adjust your search and filters.") }
            items(filtered, key = { it.id }) { log -> Panel {
                Row { Text(log.stationName, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 2); Text(money(log.amount), fontWeight = FontWeight.SemiBold) }
                Caption(dateLabel(log.dateMillis) + " · " + number(log.odometer) + " km")
                if(log.notes.isNotBlank()) Text(log.notes, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            } }
        }
    }
}
