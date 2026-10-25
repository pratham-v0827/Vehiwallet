@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.pratha.vehiwallet.navigation

import android.app.DatePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pratha.vehiwallet.domain.model.*
import com.pratha.vehiwallet.feature.dashboard.*
import com.pratha.vehiwallet.feature.profile.*
import com.pratha.vehiwallet.core.export.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

internal fun money(value: Double?): String = MetricFormat.money(value)
internal fun number(value: Double?): String = MetricFormat.decimal(value)
internal fun dateLabel(value: Long): String = if(value <= 0) "—" else SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(value))
internal fun dateTimeLabel(value: Long): String = if(value <= 0) "—" else SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault()).format(Date(value))
internal fun today(): HistoryDate = HistoryDate.fromMillis(System.currentTimeMillis(), TimeZone.getDefault())

@Composable internal fun RefreshOnResume(refresh: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val latest by rememberUpdatedState(refresh)
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) latest() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

@Composable internal fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}
@Composable internal fun Caption(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
@Composable internal fun SectionTitle(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (action != null) TextButton(onAction) { Text(action) }
    }
}
@Composable internal fun MetricGrid(metrics: List<Pair<String, String>>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        metrics.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (title, value) ->
                    Panel(Modifier.weight(1f)) {
                        Caption(title)
                        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
@Composable internal fun EmptyState(title: String, detail: String) {
    Panel { Text(title, fontWeight = FontWeight.SemiBold); Caption(detail) }
}
@Composable internal fun CompactField(value: String, onChange: (String) -> Unit, label: String,
    modifier: Modifier = Modifier, numeric: Boolean = false, required: Boolean = false, submitted: Boolean = false) {
    val invalid = submitted && ((required && value.isBlank()) || (numeric && value.isNotBlank() &&
        (value.toDoubleOrNull()?.let { !it.isFinite() || it <= 0 } != false)))
    OutlinedTextField(value, onChange, modifier.fillMaxWidth(), label = { Text(label) },
        singleLine = true, shape = RoundedCornerShape(10.dp), isError = invalid,
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text),
        supportingText = if (invalid) ({ Text(if(value.isBlank()) "Required" else "Enter a valid positive number") }) else null)
}
@Composable internal fun ScreenList(title: String, route: String, back: () -> Unit, navigate: (String) -> Unit,
    listState: LazyListState = rememberLazyListState(), content: LazyListScope.() -> Unit) {
    Scaffold(topBar = { SimpleTopBar(title, back, true) }, bottomBar = { AppBottomBar(route, navigate) }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize().imePadding(), state = listState,
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable internal fun MobileHome(state: DashboardUiState, fuel: () -> Unit, service: () -> Unit,
    analytics: () -> Unit, refresh: () -> Unit, topBar: @Composable () -> Unit, bottomBar: @Composable () -> Unit) {
    val localDay = today()
    val zone = TimeZone.getDefault()
    val month = remember(state.fuelLogs, state.serviceLogs, state.otherCharges, localDay, zone.id) {
        MobileInsights.monthly(state.fuelLogs, state.serviceLogs, state.otherCharges, localDay, zone)
    }
    val sixMonths = remember(state.fuelLogs, state.serviceLogs, state.otherCharges, localDay, zone.id) {
        MobileInsights.forRange(state.fuelLogs, state.serviceLogs, state.otherCharges, InsightTimeRange.MONTHS_6, localDay, zone)
    }
    val current = month.current
    val monthlyFuel = state.fuelLogs.filter { current.dates.contains(it.dateMillis, TimeZone.getDefault()) }
    val volume = monthlyFuel.sumOf { it.fuelVolume }
    val stories = buildList {
        add(Triple("This month", money(current.spend.total), "Vehicle spend so far this month. Fuel + service + other charges."))
        add(Triple("Fuel spend", money(current.spend.fuel), monthlyFuel.size.toString() + " fills • " + number(volume) + " L purchased"))
        current.distance.kilometers?.let { add(Triple("Distance", number(it) + " km", current.distance.label)) }
        current.costPerKm?.let { add(Triple("Cost / km", money(it), "Estimated fuel purchase cost / fueling distance. Latest purchase excluded.")) }
        state.stats.latestMileage?.let { add(Triple("Mileage", number(it) + " km/L", "Latest calculated mileage across your fuel history.")) }
        add(Triple("Service", money(current.spend.service), current.serviceLogCount.toString() + " service records this month"))
        current.distance.kilometers?.let { add(Triple("Daily average", number(it / today().day) + " km/day", "Observed distance / elapsed calendar days. Not a complete travel diary.")) }
        add(Triple("Recap", money(current.spend.total), "Month to date: " + current.fuelLogCount + " fills • " +
            number(volume) + " L purchased\nPrevious complete month: " + money(month.prior.spend.total) +
            "\nPeriods differ in length; this is not a like-for-like comparison."))
    }
    var selectedStory by remember { mutableStateOf<Int?>(null) }
    Scaffold(topBar = topBar, bottomBar = bottomBar) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Your vehicle, at a glance", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold); Caption(dateLabel(System.currentTimeMillis())) }
                IconButton(refresh, enabled = !state.isLoading) { Icon(Icons.Outlined.Refresh, "Refresh dashboard") }
            } }
            if (state.isLoading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(stories.size) { index ->
                        Column(Modifier.width(78.dp).clickable { selectedStory = index }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(Modifier.size(60.dp), shape = CircleShape, color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)) {
                                Box(contentAlignment = Alignment.Center) { Icon(listOf(Icons.Outlined.CalendarMonth, Icons.Outlined.LocalGasStation,
                                    Icons.Outlined.Route, Icons.Outlined.Payments, Icons.Outlined.Speed, Icons.Outlined.Build)[index % 6], stories[index].first,
                                    tint = MaterialTheme.colorScheme.primary) }
                            }
                            Spacer(Modifier.height(7.dp))
                            Text(stories[index].first, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(fuel, Modifier.weight(1f).heightIn(min = 48.dp)) { Icon(Icons.Outlined.Add, null); Text("Fuel entry") }
                OutlinedButton(service, Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Service entry") }
            } }
            item { SectionTitle("Last 6 Months", "Analytics", analytics) }
            item { MetricGrid(listOf("Fuel spend" to money(sixMonths.spend.fuel), "Estimated consumed fuel" to (number(sixMonths.consumedFuel) + " L"),
                "Distance Covered" to (MetricFormat.distance(sixMonths.distance.kilometers) + " km"), "Cost / km" to money(sixMonths.costPerKm))) }
            item { CalculationNote(sixMonths) }
            item { SectionTitle("Recent activity") }
            val activities = (state.fuelLogs.map { Triple(it.dateMillis, "Fuel · " + FuelRecordPresentation.station(it).name, it.fuelTotalCost) } +
                state.serviceLogs.map { Triple(it.dateMillis, "Service · " + it.stationName, it.amount) } +
                state.otherCharges.map { Triple(it.dateMillis, it.categoryName, it.amount) }).sortedByDescending { it.first }.take(8)
            if (activities.isEmpty() && !state.isLoading) item { EmptyState("Your journey starts here", "Add a fuel or service entry to see activity and insights.") }
            items(activities) { (date, title, amount) -> Panel {
                Row { Text(title, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis); Text(money(amount), fontWeight = FontWeight.SemiBold) }
                Caption(dateLabel(date))
            } }
        }
    }
    selectedStory?.let { index -> InsightStories(stories, index) { selectedStory = null } }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun InsightStories(stories: List<Triple<String, String, String>>, start: Int, close: () -> Unit) {
    val pager = rememberPagerState(initialPage = start) { stories.size }
    val scope = rememberCoroutineScope()
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.safeDrawingPadding().padding(20.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("MONTHLY INSIGHTS", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    IconButton(close) { Icon(Icons.Outlined.Close, "Close insights") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(stories.size) { index ->
                        Box(Modifier.weight(1f).height(3.dp).background(if(index <= pager.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant))
                    }
                }
                HorizontalPager(pager, Modifier.weight(1f)) { page ->
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
                        Caption("Vehiwallet · " + (page + 1) + " / " + stories.size)
                        Spacer(Modifier.height(20.dp))
                        Text(stories[page].first, style = MaterialTheme.typography.headlineSmall)
                        Text(stories[page].second, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(20.dp))
                        Text(stories[page].third, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton({ scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }, enabled = pager.currentPage > 0) { Text("Previous") }
                    TextButton({ if(pager.currentPage == stories.lastIndex) close() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) { Text(if(pager.currentPage == stories.lastIndex) "Done" else "Next") }
                }
            }
        }
    }
}

@Composable internal fun MobileAnalytics(state: DashboardUiState, back: () -> Unit, navigate: (String) -> Unit) {
    var selected by rememberSaveable { mutableStateOf(InsightTimeRange.MONTHS_6.name) }
    val range = InsightTimeRange.valueOf(selected)
    val zone = TimeZone.getDefault()
    val localDay = today()
    val period = remember(state.fuelLogs, state.serviceLogs, state.otherCharges, range, localDay, zone.id) {
        MobileInsights.forRange(state.fuelLogs, state.serviceLogs, state.otherCharges, range, localDay, zone)
    }
    val fuel = state.fuelLogs.filter { period.dates.contains(it.dateMillis, zone) }.sortedBy { it.dateMillis }
    val spendRows = (fuel.map { it.dateMillis to it.fuelTotalCost } +
        state.serviceLogs.filter { period.dates.contains(it.dateMillis, zone) }.map { it.dateMillis to it.amount } +
        state.otherCharges.filter { period.dates.contains(it.dateMillis, zone) }.map { it.dateMillis to it.amount })
        .groupBy { SimpleDateFormat("yyyy-MM", Locale.US).format(Date(it.first)) }.toSortedMap()
        .map { it.key to it.value.sumOf { row -> row.second } }
    ScreenList("Analytics", AppRoute.Analytics.route, back, navigate) {
        item { SectionTitle(range.label) }
        item { LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(InsightTimeRange.values()) { value -> FilterChip(selected == value.name, { selected = value.name }, label = { Text(value.label) }) }
        } }
        item { Caption((period.dates.start?.toString() ?: "First record") + " — " + period.dates.end + " · local dates") }
        if (state.isLoading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        item { MetricGrid(listOf("Vehicle spend" to money(period.spend.total), "Fuel spend" to money(period.spend.fuel),
            "Distance Covered" to (MetricFormat.distance(period.distance.kilometers) + " km"), "Cost / km" to money(period.costPerKm),
            "Service spend" to money(period.spend.service), "Fuel fills" to period.fuelLogCount.toString(),
            "Estimated consumed fuel" to (number(period.consumedFuel) + " L"),
            "Average mileage" to (number(fuel.mapNotNull { it.mileageValue?.takeIf { value -> value.isFinite() && value > 0 } }.takeIf { it.isNotEmpty() }?.average()) + " km/L"))) }
        item { CalculationNote(period) }
        item { InteractiveChart("Vehicle spend · " + range.label, spendRows, "₹") }
        item { InteractiveChart("Expense breakdown · " + range.label,
            listOf("Fuel" to period.spend.fuel, "Service" to period.spend.service, "Other" to period.spend.other).mapNotNull { (label, value) -> value?.let { label to it } }, "₹") }
        item { InteractiveChart("Mileage · " + range.label, fuel.mapNotNull { log -> log.mileageValue?.let { dateLabel(log.dateMillis) to it } }, "km/L") }
        item { InteractiveChart("Fuel price · " + range.label, fuel.map { dateLabel(it.dateMillis) to it.fuelPrice }, "₹/L") }
        item { InteractiveChart("Fuel purchased · " + range.label, fuel.map { dateLabel(it.dateMillis) to it.fuelVolume }, "L") }
        item { InteractiveChart("Daily observed distance · " + range.label,
            MobileInsights.dailyDistance(state.fuelLogs, state.serviceLogs, period.dates, zone).mapNotNull { row ->
                row.distance.kilometers?.let { row.date.toString() to it }
            }, "km") }
        item { Caption("Daily distance requires two consistent fuel readings on the same day. Unlogged days are unknown, not zero. Purchased-fuel charts include the latest fill; the consumption metric uses the interval method stated above.") }
    }
}

@Composable internal fun InteractiveChart(title: String, points: List<Pair<String, Double>>, unit: String) {
    val valid = points.filter { it.second.isFinite() }
    var selected by remember(title, points) { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            IconButton({
                busy = true; error = null
                scope.launch {
                    try {
                        val exporter = ReportExporter(context)
                        exporter.share(context, exporter.generateChartPng(title + " (" + unit + ")", valid))
                    } catch (e: Exception) { error = e.message ?: "Couldn't generate chart image." }
                    finally { busy = false }
                }
            }, enabled = !busy && valid.isNotEmpty() && valid.size <= 200) { Icon(Icons.Outlined.Share, "Share chart as PNG") }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Caption("Values in " + unit)
        if (valid.isEmpty()) Caption("No data for this period.")
        else {
            val max = (valid.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1.0)
            LazyRow(Modifier.fillMaxWidth().height(160.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(valid.size) { index ->
                    val point = valid[index]
                    Column(Modifier.width(64.dp).fillMaxHeight().clickable { selected = index }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Text(number(point.second), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        Box(Modifier.width(32.dp).height((110 * (point.second / max).coerceIn(0.0, 1.0)).dp.coerceAtLeast(2.dp))
                            .background(if(selected == index) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)))
                        Text(point.first, style = MaterialTheme.typography.labelSmall, maxLines = 2, modifier = Modifier.height(34.dp))
                    }
                }
            }
            selected?.let { index -> Text(valid[index].first + " · " + number(valid[index].second) + " " + unit, style = MaterialTheme.typography.bodyMedium) }
            Caption("Tap a bar for details · swipe to explore" + if(valid.size > 200) " · image export supports up to 200 points; select a shorter period" else "")
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

internal fun sortLabel(sort: HistorySort): String = when(sort) {
    HistorySort.NEWEST_FIRST -> "Newest first"
    HistorySort.OLDEST_FIRST -> "Oldest first"
    HistorySort.ODOMETER_ASCENDING -> "Odometer: low to high"
    HistorySort.ODOMETER_DESCENDING -> "Odometer: high to low"
    HistorySort.COST_ASCENDING -> "Cost: low to high"
    HistorySort.COST_DESCENDING -> "Cost: high to low"
    HistorySort.STATION_ASCENDING -> "Station: A–Z"
}

@Composable private fun CalculationNote(period: PeriodInsights) {
    var visible by remember { mutableStateOf(false) }
    Column {
        Caption(when {
            period.distance.kilometers == null && period.fuelLogCount == 0 -> "No fuel fills in this period."
            period.distance.kilometers == null -> "Needs at least two fills with odometer readings to measure distance."
            else -> "Measured fill to fill, including the drive since your last fill before this period."
        })
        if (period.skippedReadings > 0) Text((if (period.skippedReadings == 1) "1 fill was" else period.skippedReadings.toString() + " fills were") +
            " left out of the distance because the odometer is missing or out of sequence. Fix it in Fuel → History.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        TextButton({ visible = true }) { Text("How these estimates work") }
    }
    if(visible) ModalBottomSheet(onDismissRequest = { visible = false }) {
        Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Fuel interval estimates", style = MaterialTheme.typography.titleLarge)
            Text((period.dates.start?.toString() ?: "First record") + " — " + period.dates.end)
            Text(period.distance.label)
            Text(period.consumptionBasis)
            Text("Distance covered adds up each fill-to-fill drive that ends in this period, starting from your last fill before it.")
            Text("Cost/km divides what you paid for the fuel used on those drives by their distance. Service and other costs are excluded. It is an estimate, not a measured tank balance.")
            if (period.skippedReadings > 0) Text(period.skippedReadings.toString() + " fill(s) skipped: their odometer is missing or breaks the sequence. Their purchases still count towards fuel and cost.")
            TextButton({ visible = false }) { Text("Got it") }
        }
    }
}

@Composable internal fun HistoryControls(search: String, changeSearch: (String) -> Unit, sort: HistorySort,
    changeSort: (HistorySort) -> Unit, start: Long?, end: Long?, station: String, stations: List<String>,
    applyFilter: (Long?, Long?, String) -> Unit, count: Int, total: Int, export: (() -> Unit)? = null) {
    var sheet by remember { mutableStateOf<String?>(null) }
    var draftStart by remember { mutableStateOf(start) }
    var draftEnd by remember { mutableStateOf(end) }
    var draftStation by remember { mutableStateOf(station) }
    val context = LocalContext.current
    fun pick(initial: Long?, result: (Long) -> Unit) {
        val c = Calendar.getInstance().apply { timeInMillis = initial ?: System.currentTimeMillis() }
        DatePickerDialog(context, { _, y, m, d ->
            result(Calendar.getInstance().apply { clear(); set(y, m, d) }.timeInMillis)
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(search, changeSearch, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Search records") }, placeholder = { Text("Station, date, odometer or notes", maxLines = 1, overflow = TextOverflow.Ellipsis) }, leadingIcon = { Icon(Icons.Outlined.Search, null) },
            trailingIcon = { if(search.isNotBlank()) IconButton({ changeSearch("") }) { Icon(Icons.Outlined.Close, "Clear search") } },
            shape = RoundedCornerShape(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ sheet = "Sort" }, Modifier.weight(1f)) { Icon(Icons.Outlined.Sort, null, Modifier.size(18.dp)); Text("Sort") }
            OutlinedButton({ draftStart = start; draftEnd = end; draftStation = station; sheet = "Filter" }, Modifier.weight(1f)) {
                Icon(Icons.Outlined.FilterList, null, Modifier.size(18.dp)); Text("Filter" + if(start != null || end != null || station.isNotEmpty()) " •" else "")
            }
            if(export != null) IconButton(export) { Icon(Icons.Outlined.FileDownload, "Export fuel records") }
        }
        Caption(count.toString() + " of " + total + " records · " + sortLabel(sort))
        if(start != null || end != null || station.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Caption((start?.let(::dateLabel) ?: "Any date") + " – " + (end?.let(::dateLabel) ?: "No end date") + if(station.isBlank()) "" else " · " + station)
            }
            TextButton({ applyFilter(null, null, "") }) { Text("Clear filters") }
        }
    }
    if(sheet != null) ModalBottomSheet(onDismissRequest = { sheet = null }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(sheet.orEmpty(), style = MaterialTheme.typography.titleLarge)
            if(sheet == "Sort") HistorySort.values().forEach { option ->
                Row(Modifier.fillMaxWidth().clickable { changeSort(option); sheet = null }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(sort == option, { changeSort(option); sheet = null }); Text(sortLabel(option))
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ pick(draftStart) { draftStart = it } }, Modifier.weight(1f)) { Text(draftStart?.let(::dateLabel) ?: "Start date") }
                    OutlinedButton({ pick(draftEnd) { draftEnd = it } }, Modifier.weight(1f)) { Text(draftEnd?.let(::dateLabel) ?: "End date") }
                }
                val invalid = draftStart != null && draftEnd != null && draftStart!! > draftEnd!!
                if(invalid) Text("Start date must be before end date.", color = MaterialTheme.colorScheme.error)
                Text("Station", style = MaterialTheme.typography.titleMedium)
                (listOf("") + stations.map { it.trim() }.filter { it.isNotBlank() }
                    .distinctBy { it.lowercase(Locale.ROOT) }.sortedBy { it.lowercase(Locale.ROOT) }).forEach { name ->
                    Row(Modifier.fillMaxWidth().clickable { draftStation = name }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(draftStation == name, { draftStation = name }); Text(name.ifBlank { "All stations" }, maxLines = 2)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton({ draftStart = null; draftEnd = null; draftStation = "" }) { Text("Reset") }
                    Button({ applyFilter(draftStart, draftEnd, draftStation); sheet = null }, Modifier.weight(1f), enabled = !invalid) { Text("Apply filters") }
                }
            }
        }
    }
}

@Composable internal fun MobileProfileSettings(state: ProfileUiState, vm: ProfileViewModel, back: () -> Unit, navigate: (String) -> Unit) {
    ScreenList("Profile Settings", AppRoute.Profile.route, back, navigate) {
        item { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(Modifier.size(48.dp), CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Person, null, tint = MaterialTheme.colorScheme.primary) }
            }
            Column { Text((state.firstName + " " + state.lastName).trim().ifBlank { "Your profile" }, fontWeight = FontWeight.SemiBold); Caption(state.email) }
        } }
        if(state.isLoading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        item { Panel {
            SectionTitle("Personal")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactField(state.firstName, vm::onFirstNameChanged, "First name", Modifier.weight(1f))
                CompactField(state.lastName, vm::onLastNameChanged, "Last name", Modifier.weight(1f))
            }
            CompactField(state.gender, vm::onGenderChanged, "Gender (optional)")
        } }
        item { Panel {
            SectionTitle("Vehicle")
            CompactField(state.vehicleModel, vm::onVehicleModelChanged, "Vehicle model")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactField(state.vehicleType, vm::onVehicleTypeChanged, "Vehicle type", Modifier.weight(1f))
                CompactField(state.fuelType, vm::onFuelTypeChanged, "Fuel type", Modifier.weight(1f))
            }
            CompactField(state.registrationNumber, vm::onRegistrationNumberChanged, "Registration number")
        } }
        item { Button(vm::saveProfile, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !state.isLoading) { Text("Save changes") } }
        item { Panel {
            listOf(Triple("Settings", AppRoute.Settings.route, Icons.Outlined.Settings),
                Triple("Help & FAQ", AppRoute.Help.route, Icons.Outlined.HelpOutline),
                Triple("Feedback & diagnostics", AppRoute.ReportIssue.route, Icons.Outlined.Feedback)).forEach { (label, route, icon) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { navigate(route) }, verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(label, Modifier.weight(1f).padding(start = 12.dp))
                    Icon(Icons.Outlined.ChevronRight, null)
                }
            }
        } }
    }
}
