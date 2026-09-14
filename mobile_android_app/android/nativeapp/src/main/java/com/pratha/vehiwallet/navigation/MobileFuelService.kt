@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.pratha.vehiwallet.navigation

import android.Manifest
import android.app.DatePickerDialog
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.pratha.vehiwallet.core.export.*
import com.pratha.vehiwallet.domain.model.*
import com.pratha.vehiwallet.feature.dashboard.*
import kotlinx.coroutines.*
import java.util.*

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
            HistorySort.valueOf(sort)).filterFuel(state.fuelLogs, zone).filter { station.isBlank() || it.stationName == station }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(state)
    var pendingToken by remember { mutableStateOf<Long?>(null) }
    var locationHint by remember { mutableStateOf("") }
    var locating by remember { mutableStateOf(false) }
    var nearby by remember { mutableStateOf<List<String>>(emptyList()) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var typing by remember { mutableStateOf(false) }
    fun locate(token: Long) {
        locating = true
        locationHint = "Finding nearby fuel stations…"
        scope.launch {
            try {
                val stations = findNearbyStations(context)
                nearby = stations.map { it.label }
                if(latest.editingFuelLogId == null && latest.location.isBlank()) {
                    stations.firstOrNull()?.let { vm.setLocationFromDevice(it.label, token) }
                    locationHint = if(stations.isEmpty()) "No nearby station found. Enter a station manually."
                        else "Nearest mapped station suggested. Check the name before saving."
                }
            } catch(e: Exception) {
                if(e is CancellationException) throw e
                locationHint = "Location unavailable. You can enter a station manually."
            } finally { locating = false }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val token = pendingToken
        if(result.values.any { it } && token != null) locate(token)
        else locationHint = "Location permission declined. Enter a station manually."
    }
    fun requestLocation() {
        val token = vm.beginDeviceLocationRequest() ?: return
        pendingToken = token
        if(ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) locate(token)
        else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    // Only a genuinely blank create form requests location. Edits and user-entered text never do.
    LaunchedEffect(Unit) { if(state.editingFuelLogId == null && state.location.isBlank()) requestLocation() }
    LaunchedEffect(state.editingFuelLogId) { typing = false; suggestions = emptyList(); locationHint = "" }
    LaunchedEffect(state.location, typing, nearby, state.fuelLogs) {
        if(!typing || state.location.trim().length < 2) { suggestions = emptyList(); return@LaunchedEffect }
        delay(250)
        val query = state.location.trim()
        suggestions = (nearby + state.fuelLogs.map { it.stationName.ifBlank { it.location } })
            .filter { it.isNotBlank() && it.contains(query, true) && !it.equals(query, true) }.distinct().take(5)
    }
    fun pickDate() {
        val c = Calendar.getInstance().apply { timeInMillis = state.fuelDateMillis.takeIf { it > 0 } ?: System.currentTimeMillis() }
        DatePickerDialog(context, { _, y, m, d ->
            vm.onFuelDateChanged(Calendar.getInstance().apply { set(y, m, d); set(Calendar.MILLISECOND, 0) }.timeInMillis)
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).apply { datePicker.maxDate = System.currentTimeMillis() }.show()
    }
    ScreenList("Fuel", AppRoute.Fuel.route, { if(state.editingFuelLogId != null) returnFromEdit() else back() }, navigate) {
        item { PrimaryTabRow(tab) {
            Tab(tab == 0, { tab = 0 }, text = { Text(if(state.editingFuelLogId == null) "Add entry" else "Edit entry") })
            Tab(tab == 1, { tab = 1 }, text = { Text("History") })
        } }
        if(state.isLoading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if(tab == 0) {
            item { Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if(state.editingFuelLogId == null) "New fuel entry" else "Editing saved entry", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    TextButton(::pickDate, enabled = !state.isSavingFuel) { Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(18.dp)); Text(dateLabel(state.fuelDateMillis)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactField(state.odometerReading, vm::onOdometerChanged, "Odometer · km", Modifier.weight(1f), true, true, submitted)
                    CompactField(state.fuelFormType, vm::onFuelTypeChanged, "Fuel type", Modifier.weight(1f), submitted = submitted)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactField(state.fuelVolume, vm::onFuelVolumeChanged, "Volume · L", Modifier.weight(1f), true, true, submitted)
                    CompactField(state.fuelPrice, vm::onFuelPriceChanged, "Price · ₹/L", Modifier.weight(1f), true, true, submitted)
                }
                CompactField(state.fuelTotalCost, vm::onFuelTotalCostChanged, "Total paid · ₹", numeric = true, required = true, submitted = submitted)
                CompactField(state.location, { typing = true; vm.onLocationChanged(it) }, "Station / location", required = true, submitted = submitted)
                if(suggestions.isNotEmpty()) Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column { suggestions.forEach { suggestion ->
                        Text(suggestion, Modifier.fillMaxWidth().clickable { typing = false; vm.onLocationChanged(suggestion); suggestions = emptyList() }.padding(12.dp),
                            style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                    } }
                }
                if(state.editingFuelLogId == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Caption(if(locating) "Finding nearby stations…" else "Suggestions: nearby mapped stations + your history")
                        if(state.location.isBlank()) IconButton(::requestLocation, enabled = !locating) { Icon(Icons.Outlined.MyLocation, "Find nearest station") }
                    }
                } else Caption("Saved station retained. Type to change it; device location will not replace it.")
                if(locationHint.isNotBlank()) Caption(locationHint)
                Text("Fuel level before refill", style = MaterialTheme.typography.labelLarge)
                // Two rows preserve 48 dp targets, including on narrow devices and large font scales.
                listOf((0..4).toList(), (5..8).toList()).forEach { levels ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        levels.forEach { level ->
                            FilterChip(state.meterLevel == level.toString(), { vm.onMeterLevelChanged(level.toString()) },
                                label = { Text(level.toString()) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp))
                        }
                        if(levels.size == 4) Spacer(Modifier.weight(1f))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Full tank", fontWeight = FontWeight.Medium); Caption("Filled to the tank's normal full level") }
                    Switch(state.fullTank, vm::onFullTankChanged)
                }
                CompactField(state.notes, vm::onNotesChanged, "Notes (optional)")
                Caption("Mileage method: " + state.fuelFormMileageMethod.replace('_', ' ') +
                    (state.draftMileageValue?.let { " · Estimate " + number(it) + " km/L" } ?: " · Calculated when enough readings are available"))
                if(state.isError && state.message != null) Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                Button({ submitted = true; typing = false; vm.addFuelLog() }, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    enabled = !state.isSavingFuel && !state.isLoading) {
                    Text(if(state.isSavingFuel) "Saving…" else if(state.editingFuelLogId == null) "Save fuel entry" else "Save changes")
                }
                if(state.editingFuelLogId != null) TextButton({ returnFromEdit(); submitted = false }, enabled = !state.isSavingFuel) { Text("Cancel editing") }
            } }
        } else {
            item { HistoryControls(search, { search = it }, HistorySort.valueOf(sort), { sort = it.name }, start, end, station,
                state.fuelLogs.map { it.stationName }, { a, b, c -> start = a; end = b; station = c },
                filtered.size, state.fuelLogs.size, { export = true }) }
            if(filtered.isEmpty() && !state.isLoading) item { EmptyState(if(state.fuelLogs.isEmpty()) "No fuel records yet" else "No matching fuel records",
                if(state.fuelLogs.isEmpty()) "Add your first refill to start tracking." else "Try a different search or clear your filters.") }
            items(filtered, key = { it.id }) { log ->
                Panel(Modifier.clickable { detailId = log.id }) {
                    Row {
                        Column(Modifier.weight(1f)) {
                            Text(FuelRecordPresentation.station(log).name, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            FuelRecordPresentation.station(log).address.takeIf { it.isNotBlank() }?.let { Caption(it) }
                            Caption(dateLabel(log.dateMillis) + " · " + MetricFormat.distance(log.odometerReading) + " km")
                        }
                        Text(money(log.fuelTotalCost), fontWeight = FontWeight.SemiBold)
                    }
                    Caption(number(log.fuelVolume) + " L · " + money(log.fuelPrice) + "/L · " + (log.mileageValue?.let { number(it) + " km/L" } ?: "Mileage pending"))
                    Row { Caption(if(log.fullTank) "Full tank" else "Partial refill"); Spacer(Modifier.weight(1f)); IconButton({ openEdit(log) }) { Icon(Icons.Outlined.Edit, "Edit fuel record") } }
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
            HistorySort.valueOf(sort)).filterService(state.serviceLogs, zone).filter { station.isBlank() || station == it.stationName }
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
