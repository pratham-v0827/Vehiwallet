@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.pratha.vehiwallet.navigation

import android.app.DatePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pratha.vehiwallet.R
import com.pratha.vehiwallet.core.designsystem.component.*
import com.pratha.vehiwallet.core.designsystem.theme.NumericStyle
import com.pratha.vehiwallet.core.designsystem.theme.Radius
import com.pratha.vehiwallet.core.designsystem.theme.Spacing
import com.pratha.vehiwallet.core.export.*
import com.pratha.vehiwallet.domain.model.*
import com.pratha.vehiwallet.feature.dashboard.*
import com.pratha.vehiwallet.feature.profile.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

internal fun rangeLabel(range: HistoryDateRange): String {
    val format = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
    fun label(date: HistoryDate) = format.format(GregorianCalendar(date.year, date.month - 1, date.day).time)
    return (range.start?.let(::label) ?: "First record") + " – " + (range.end?.let(::label) ?: "today")
}

@Composable internal fun BrandTitle() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Image(painterResource(R.drawable.vehiwallet_logo), null, Modifier.size(30.dp).clip(CircleShape), contentScale = ContentScale.Crop)
        Text("VehiWallet", style = MaterialTheme.typography.titleLarge)
    }
}

/** Home: this month's spend, quick actions, six-month metrics and recent activity. */
@Composable internal fun MobileHome(state: DashboardUiState, navigate: (String) -> Unit, refresh: () -> Unit) {
    val localDay = today()
    val zone = TimeZone.getDefault()
    val month = remember(state.fuelLogs, state.serviceLogs, state.otherCharges, localDay, zone.id) {
        MobileInsights.monthly(state.fuelLogs, state.serviceLogs, state.otherCharges, localDay, zone)
    }
    val sixMonths = remember(state.fuelLogs, state.serviceLogs, state.otherCharges, localDay, zone.id) {
        MobileInsights.forRange(state.fuelLogs, state.serviceLogs, state.otherCharges, InsightTimeRange.MONTHS_6, localDay, zone)
    }
    val current = month.current
    val monthlyFuel = state.fuelLogs.filter { current.dates.contains(it.dateMillis, zone) }
    val volume = monthlyFuel.sumOf { it.fuelVolume }
    val stories = buildList {
        add(Triple("This month", money(current.spend.total), "Vehicle spend so far this month: fuel, service and other charges."))
        add(Triple("Fuel spend", money(current.spend.fuel), monthlyFuel.size.toString() + " fills · " + number(volume) + " L purchased"))
        current.distance.kilometers?.let { add(Triple("Distance", MetricFormat.distance(it) + " km", current.distance.label)) }
        current.costPerKm?.let { add(Triple("Cost per km", money(it), "Fuel cost of the drives that ended this month, divided by their distance.")) }
        state.stats.latestMileage?.let { add(Triple("Mileage", number(it) + " km/L", "Latest calculated mileage across your fuel history.")) }
        add(Triple("Service", money(current.spend.service), current.serviceLogCount.toString() + " service records this month"))
        add(Triple("Recap", money(current.spend.total), "Month to date: " + current.fuelLogCount + " fills · " +
            number(volume) + " L purchased\nPrevious complete month: " + money(month.prior.spend.total) +
            "\nThe periods differ in length, so this is not a like-for-like comparison."))
    }
    var recapOpen by remember { mutableStateOf(false) }
    val firstName = state.userName.trim().substringBefore(' ')
    val locale = LocalLocale.current.platformLocale
    AppScaffold("VehiWallet", titleContent = { BrandTitle() },
        actions = { IconButton(refresh, enabled = !state.isLoading) { Icon(Icons.Outlined.Refresh, "Refresh") } },
        bottomBar = { AppBottomBar(AppRoute.Dashboard.route, navigate) }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, top = Spacing.xs, bottom = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            item {
                Column(Modifier.padding(vertical = Spacing.xs)) {
                    Text(greeting() + if (firstName.isBlank()) "" else ", $firstName", style = MaterialTheme.typography.headlineSmall)
                    SupportingText(SimpleDateFormat("EEEE, d MMMM", locale).format(Date()))
                }
            }
            if (state.isLoading) item { LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape)) }
            item { MonthSummaryCard(current, month.prior, onRecap = { recapOpen = true }) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    QuickAction("Add fuel", Icons.Outlined.LocalGasStation, Modifier.weight(1f)) { navigate(AppRoute.Fuel.route) }
                    QuickAction("Add service", Icons.Outlined.Build, Modifier.weight(1f)) { navigate(AppRoute.Service.route) }
                    QuickAction("Add expense", Icons.AutoMirrored.Outlined.ReceiptLong, Modifier.weight(1f)) { navigate(AppRoute.Other.route) }
                }
            }
            item { SectionHeader("Last 6 months", Modifier.padding(top = Spacing.sm), "View insights") { navigate(AppRoute.Analytics.route) } }
            item { StatGrid(listOf(
                { m -> StatTile("Distance covered", MetricFormat.distance(sixMonths.distance.kilometers) + " km", m, Icons.Outlined.Route) },
                { m -> StatTile("Cost / km", money(sixMonths.costPerKm), m, Icons.Outlined.Speed, "Fuel only") },
                { m -> StatTile("Fuel used", number(sixMonths.consumedFuel) + " L", m, Icons.Outlined.WaterDrop, "Estimated") },
                { m -> StatTile("Fuel spend", money(sixMonths.spend.fuel), m, Icons.Outlined.LocalGasStation, sixMonths.fuelLogCount.toString() + " fills") }
            )) }
            item { CalculationNote(sixMonths) }
            val activities = (state.fuelLogs.map { Activity(it.dateMillis, FuelRecordPresentation.station(it).name, "Fuel", it.fuelTotalCost, Icons.Outlined.LocalGasStation) } +
                state.serviceLogs.map { Activity(it.dateMillis, it.stationName.ifBlank { "Service" }, "Service", it.amount, Icons.Outlined.Build) } +
                state.otherCharges.map { Activity(it.dateMillis, it.categoryName.ifBlank { "Expense" }, "Expense", it.amount, Icons.AutoMirrored.Outlined.ReceiptLong) })
                .sortedByDescending { it.date }.take(6)
            item { SectionHeader("Recent activity", Modifier.padding(top = Spacing.sm),
                if (state.fuelLogs.isNotEmpty()) "Fuel history" else null) { navigate(AppRoute.Fuel.route) } }
            if (activities.isEmpty() && !state.isLoading) item {
                AppCard { EmptyState(Icons.Outlined.DirectionsCar, "Your journey starts here",
                    "Add your first fuel fill to see distance, cost per km and mileage.", actionLabel = "Add fuel") { navigate(AppRoute.Fuel.route) } }
            }
            if (activities.isNotEmpty()) item {
                GroupedList {
                    activities.forEachIndexed { index, a ->
                        if (index > 0) InsetDivider()
                        ListRow(a.title, subtitle = a.kind + " · " + shortDateTimeLabel(a.date), leading = a.icon, trailing = money(a.amount))
                    }
                }
            }
        }
    }
    if (recapOpen) InsightStories(stories, 0) { recapOpen = false }
}

private data class Activity(val date: Long, val title: String, val kind: String, val amount: Double, val icon: ImageVector)

@Composable private fun MonthSummaryCard(current: PeriodInsights, prior: PeriodInsights, onRecap: () -> Unit) {
    // Solid brand colour in light mode; the tonal container in dark mode, where solid teal is glaring.
    val dark = isSystemInDarkTheme()
    val container = if (dark) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary
    val onPrimary = if (dark) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimary
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(Radius.xl), color = container, contentColor = onPrimary) {
        Column(Modifier.padding(Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text("Spent this month", style = MaterialTheme.typography.labelLarge, color = onPrimary.copy(alpha = 0.8f))
            Text(money(current.spend.total ?: 0.0), style = MaterialTheme.typography.displaySmall)
            Text("Last month " + money(prior.spend.total ?: 0.0), style = MaterialTheme.typography.bodySmall, color = onPrimary.copy(alpha = 0.8f))
            HorizontalDivider(Modifier.padding(vertical = Spacing.sm), color = onPrimary.copy(alpha = 0.2f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                listOf("Fuel" to current.spend.fuel, "Service" to current.spend.service, "Other" to current.spend.other).forEach { (label, value) ->
                    Column(Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = onPrimary.copy(alpha = 0.75f))
                        Text(money(value ?: 0.0), style = MaterialTheme.typography.titleSmall.merge(NumericStyle))
                    }
                }
            }
            TextButton(onRecap, Modifier.offset(x = (-12).dp), colors = ButtonDefaults.textButtonColors(contentColor = onPrimary)) {
                Text("Monthly recap", fontWeight = FontWeight.SemiBold)
                Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp))
            }
        }
    }
}

@Composable private fun QuickAction(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    AppCard(modifier, onClick = onClick, contentPadding = PaddingValues(vertical = Spacing.md, horizontal = Spacing.xs), spacing = Spacing.xs) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            IconBadge(icon, size = 36.dp)
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun InsightStories(stories: List<Triple<String, String, String>>, start: Int, close: () -> Unit) {
    val pager = rememberPagerState(initialPage = start) { stories.size }
    val scope = rememberCoroutineScope()
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.safeDrawingPadding().padding(Spacing.xl)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Monthly recap", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    IconButton(close) { Icon(Icons.Outlined.Close, "Close insights") }
                }
                Row(Modifier.padding(vertical = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(stories.size) { index ->
                        Box(Modifier.weight(1f).height(4.dp).clip(CircleShape)
                            .background(if (index <= pager.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest))
                    }
                }
                HorizontalPager(pager, Modifier.weight(1f)) { page ->
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
                        SupportingText((page + 1).toString() + " of " + stories.size)
                        Spacer(Modifier.height(Spacing.md))
                        Text(stories[page].first, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stories[page].second, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(Spacing.lg))
                        Text(stories[page].third, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton({ scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }, enabled = pager.currentPage > 0) { Text("Previous") }
                    Button({ if (pager.currentPage == stories.lastIndex) close() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) {
                        Text(if (pager.currentPage == stories.lastIndex) "Done" else "Next")
                    }
                }
            }
        }
    }
}

@Composable internal fun MobileAnalytics(state: DashboardUiState, back: (() -> Unit)?, navigate: (String) -> Unit) {
    var selected by rememberSaveable { mutableStateOf(InsightTimeRange.MONTHS_6.name) }
    val range = InsightTimeRange.valueOf(selected)
    val zone = TimeZone.getDefault()
    val locale = LocalLocale.current.platformLocale
    val localDay = today()
    val period = remember(state.fuelLogs, state.serviceLogs, state.otherCharges, range, localDay, zone.id) {
        MobileInsights.forRange(state.fuelLogs, state.serviceLogs, state.otherCharges, range, localDay, zone)
    }
    val fuel = state.fuelLogs.filter { period.dates.contains(it.dateMillis, zone) }.sortedBy { it.dateMillis }
    val spendRows = (fuel.map { it.dateMillis to it.fuelTotalCost } +
        state.serviceLogs.filter { period.dates.contains(it.dateMillis, zone) }.map { it.dateMillis to it.amount } +
        state.otherCharges.filter { period.dates.contains(it.dateMillis, zone) }.map { it.dateMillis to it.amount })
        .groupBy { SimpleDateFormat("yyyy-MM", Locale.US).format(Date(it.first)) }.toSortedMap()
        .map { (key, rows) -> SimpleDateFormat("MMM yy", locale).format(SimpleDateFormat("yyyy-MM", Locale.US).parse(key)!!) to rows.sumOf { it.second } }
    val averageMileage = fuel.mapNotNull { it.mileageValue?.takeIf { value -> value.isFinite() && value > 0 } }.takeIf { it.isNotEmpty() }?.average()
    ScreenList("Insights", AppRoute.Analytics.route, back, navigate) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                items(InsightTimeRange.values()) { value ->
                    FilterChip(selected == value.name, { selected = value.name }, label = { Text(value.label) })
                }
            }
        }
        item { SupportingText(rangeLabel(period.dates)) }
        if (state.isLoading) item { LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape)) }
        item { StatGrid(listOf(
            { m -> StatTile("Vehicle spend", money(period.spend.total), m, Icons.Outlined.AccountBalanceWallet, "Fuel " + money(period.spend.fuel)) },
            { m -> StatTile("Distance covered", MetricFormat.distance(period.distance.kilometers) + " km", m, Icons.Outlined.Route) },
            { m -> StatTile("Cost / km", money(period.costPerKm), m, Icons.Outlined.Speed, "Fuel only") },
            { m -> StatTile("Fuel used", number(period.consumedFuel) + " L", m, Icons.Outlined.WaterDrop, "Estimated · " + period.fuelLogCount + " fills") },
            { m -> StatTile("Average mileage", number(averageMileage) + " km/L", m, Icons.Outlined.Eco) },
            { m -> StatTile("Service spend", money(period.spend.service), m, Icons.Outlined.Build, "Other " + money(period.spend.other)) }
        )) }
        item { CalculationNote(period) }
        item { InteractiveChart("Vehicle spend · " + range.label, spendRows, "₹") }
        item { InteractiveChart("Expense breakdown · " + range.label,
            listOf("Fuel" to period.spend.fuel, "Service" to period.spend.service, "Other" to period.spend.other).mapNotNull { (label, value) -> value?.let { label to it } }, "₹") }
        item { InteractiveChart("Mileage · " + range.label, fuel.mapNotNull { log -> log.mileageValue?.let { shortDate(log.dateMillis) to it } }, "km/L") }
        item { InteractiveChart("Fuel price · " + range.label, fuel.map { shortDate(it.dateMillis) to it.fuelPrice }, "₹/L") }
        item { InteractiveChart("Fuel purchased · " + range.label, fuel.map { shortDate(it.dateMillis) to it.fuelVolume }, "L") }
        item { InteractiveChart("Daily observed distance · " + range.label,
            MobileInsights.dailyDistance(state.fuelLogs, state.serviceLogs, period.dates, zone).mapNotNull { row ->
                row.distance.kilometers?.let { rangeLabel(HistoryDateRange(row.date, row.date)).substringBefore(" –") to it }
            }, "km") }
        item { SupportingText("Daily distance needs two fuel readings on the same day; days without readings are unknown, not zero. " +
            "Purchase charts include your latest fill.") }
    }
}

private fun shortDate(millis: Long) = if (millis <= 0) "—" else SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(millis))

/** Bar chart in a card. Tap a bar to read its value; share exports a PNG of up to 200 points. */
@Composable internal fun InteractiveChart(title: String, points: List<Pair<String, Double>>, unit: String) {
    val valid = points.filter { it.second.isFinite() }
    var selected by remember(title, points) { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    AppCard(spacing = Spacing.sm) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                SupportingText(selected?.let { valid[it].first + " · " + number(valid[it].second) + " " + unit } ?: ("Values in " + unit))
            }
            IconButton({
                busy = true; error = null
                scope.launch {
                    try {
                        val exporter = ReportExporter(context)
                        exporter.share(context, exporter.generateChartPng("$title ($unit)", valid))
                    } catch (e: Exception) { error = e.message ?: "Couldn't create the chart image." }
                    finally { busy = false }
                }
            }, enabled = !busy && valid.isNotEmpty() && valid.size <= 200) { Icon(Icons.Outlined.Share, "Share chart as PNG") }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
        if (valid.isEmpty()) Text("No data for this period.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xl), textAlign = TextAlign.Center)
        else {
            val max = (valid.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1.0)
            Box(Modifier.fillMaxWidth().height(176.dp)) {
                // Light guide lines at 0, 50 and 100% of the tallest bar.
                Canvas(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 36.dp).fillMaxHeight()) {
                    listOf(0f, 0.5f, 1f).forEach { f ->
                        val y = size.height * (1 - f)
                        drawLine(colors.outlineVariant, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(), pathEffect = if (f == 0f) null else PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                    }
                }
                LazyRow(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    items(valid.size) { index ->
                        val point = valid[index]
                        val isSelected = selected == index
                        Column(Modifier.width(52.dp).fillMaxHeight().clip(RoundedCornerShape(Radius.sm)).clickable { selected = index },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            Text(compact(point.second), style = MaterialTheme.typography.labelSmall, maxLines = 1,
                                color = if (isSelected) colors.primary else colors.onSurfaceVariant)
                            Box(Modifier.width(24.dp).height((122 * (point.second / max).coerceIn(0.0, 1.0)).dp.coerceAtLeast(3.dp))
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(if (isSelected) colors.tertiary else colors.primary.copy(alpha = if (selected == null) 1f else 0.55f)))
                            Text(point.first, style = MaterialTheme.typography.labelSmall, maxLines = 2, textAlign = TextAlign.Center,
                                modifier = Modifier.height(36.dp).padding(top = Spacing.xs))
                        }
                    }
                }
            }
            SupportingText("Tap a bar for details" + (if (valid.size > 6) " · swipe for more" else "") +
                (if (valid.size > 200) " · image export supports up to 200 points" else ""))
        }
        error?.let { Banner(it, kind = BannerKind.Error) }
    }
}

private fun compact(value: Double): String = when {
    value >= 100_000 -> String.format(Locale.US, "%.1fL", value / 100_000)
    value >= 1_000 -> String.format(Locale.US, "%.1fk", value / 1_000)
    value >= 100 -> String.format(Locale.US, "%.0f", value)
    else -> String.format(Locale.US, "%.1f", value)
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

/** How the period's figures were measured; skipped readings are a warning with the fix location. */
@Composable internal fun CalculationNote(period: PeriodInsights) {
    var visible by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (period.skippedReadings > 0) Banner(
            (if (period.skippedReadings == 1) "1 fill was" else period.skippedReadings.toString() + " fills were") +
                " left out of the distance because the odometer is missing or out of sequence. Fix it in Fuel → History.",
            kind = BannerKind.Warning)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Info, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(Spacing.sm))
            SupportingText(when {
                period.distance.kilometers == null && period.fuelLogCount == 0 -> "No fuel fills in this period."
                period.distance.kilometers == null -> "Needs at least two fills with odometer readings to measure distance."
                else -> "Measured fill to fill, including the drive since your last fill before this period."
            }, Modifier.weight(1f))
        }
        TextButton({ visible = true }, contentPadding = PaddingValues(horizontal = Spacing.sm)) { Text("How these estimates work") }
    }
    if (visible) ModalBottomSheet(onDismissRequest = { visible = false }) {
        Column(Modifier.padding(horizontal = Spacing.xxl).padding(bottom = Spacing.xxl).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text("How estimates work", style = MaterialTheme.typography.titleLarge)
            SupportingText(rangeLabel(period.dates))
            Text(period.distance.label, style = MaterialTheme.typography.bodyMedium)
            Text(period.consumptionBasis, style = MaterialTheme.typography.bodyMedium)
            Text("Distance covered adds up each fill-to-fill drive that ends in this period, starting from your last fill before it.", style = MaterialTheme.typography.bodyMedium)
            Text("Cost/km divides what you paid for the fuel used on those drives by their distance. Service and other costs are excluded. It is an estimate, not a measured tank balance.", style = MaterialTheme.typography.bodyMedium)
            if (period.skippedReadings > 0) Text(period.skippedReadings.toString() + " fill(s) skipped: their odometer is missing or breaks the sequence. Their purchases still count towards fuel and cost.", style = MaterialTheme.typography.bodyMedium)
            PrimaryButton("Got it", { visible = false })
        }
    }
}

/** Search, sort, filter and export controls above a history list. Filter choices apply only on "Apply filters". */
@Composable internal fun HistoryControls(search: String, changeSearch: (String) -> Unit, sort: HistorySort,
    changeSort: (HistorySort) -> Unit, start: Long?, end: Long?, station: String, stations: List<String>,
    applyFilter: (Long?, Long?, String) -> Unit, count: Int, total: Int, export: (() -> Unit)? = null) {
    var sheet by remember { mutableStateOf<String?>(null) }
    var draftStart by remember { mutableStateOf(start) }
    var draftEnd by remember { mutableStateOf(end) }
    var draftStation by remember { mutableStateOf(station) }
    val context = LocalContext.current
    val filtered = start != null || end != null || station.isNotEmpty()
    fun pick(initial: Long?, result: (Long) -> Unit) {
        val c = Calendar.getInstance().apply { timeInMillis = initial ?: System.currentTimeMillis() }
        DatePickerDialog(context, { _, y, m, d ->
            result(Calendar.getInstance().apply { clear(); set(y, m, d) }.timeInMillis)
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        AppTextField(search, changeSearch, "Search records", placeholder = "Station, area, date or notes",
            leadingIcon = Icons.Outlined.Search,
            trailing = if (search.isNotBlank()) ({ IconButton({ changeSearch("") }) { Icon(Icons.Outlined.Close, "Clear search") } }) else null)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AssistChip({ sheet = "Sort" }, label = { Text("Sort") }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Sort, null, Modifier.size(18.dp)) })
            FilterChip(filtered, { draftStart = start; draftEnd = end; draftStation = station; sheet = "Filter" },
                label = { Text("Filter") }, leadingIcon = { Icon(Icons.Outlined.FilterList, null, Modifier.size(18.dp)) })
            Spacer(Modifier.weight(1f))
            if (export != null) IconButton(export) { Icon(Icons.Outlined.FileDownload, "Export fuel records") }
        }
        SupportingText(count.toString() + " of " + total + " records · " + sortLabel(sort))
        if (filtered) Row(verticalAlignment = Alignment.CenterVertically) {
            SupportingText((start?.let(::dateLabel) ?: "Any date") + " – " + (end?.let(::dateLabel) ?: "No end date") +
                if (station.isBlank()) "" else " · " + station, Modifier.weight(1f))
            TextButton({ applyFilter(null, null, "") }) { Text("Clear filters") }
        }
    }
    if (sheet != null) ModalBottomSheet(onDismissRequest = { sheet = null }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.xxl).padding(bottom = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(sheet.orEmpty(), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = Spacing.sm))
            if (sheet == "Sort") HistorySort.values().forEach { option ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm)).clickable { changeSort(option); sheet = null }.heightIn(min = Spacing.touch),
                    verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(sort == option, { changeSort(option); sheet = null }); Text(sortLabel(option))
                }
            } else {
                FieldGroupLabel("Date range")
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedButton({ pick(draftStart) { draftStart = it } }, Modifier.weight(1f)) { Text(draftStart?.let(::dateLabel) ?: "Start date") }
                    OutlinedButton({ pick(draftEnd) { draftEnd = it } }, Modifier.weight(1f)) { Text(draftEnd?.let(::dateLabel) ?: "End date") }
                }
                val invalid = draftStart != null && draftEnd != null && draftStart!! > draftEnd!!
                if (invalid) Text("Start date must be before end date.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                FieldGroupLabel("Station", Modifier.padding(top = Spacing.md))
                (listOf("") + stations.map { it.trim() }.filter { it.isNotBlank() }
                    .distinctBy { it.lowercase(Locale.ROOT) }.sortedBy { it.lowercase(Locale.ROOT) }).forEach { name ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm)).clickable { draftStation = name }.heightIn(min = Spacing.touch),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(draftStation == name, { draftStation = name }); Text(name.ifBlank { "All stations" }, maxLines = 2)
                    }
                }
                Row(Modifier.padding(top = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ draftStart = null; draftEnd = null; draftStation = "" }) { Text("Reset") }
                    Button({ applyFilter(draftStart, draftEnd, draftStation); sheet = null }, Modifier.weight(1f).heightIn(min = Spacing.touch), enabled = !invalid) { Text("Apply filters") }
                }
            }
        }
    }
}

@Composable internal fun MobileProfileSettings(state: ProfileUiState, vm: ProfileViewModel, back: () -> Unit, navigate: (String) -> Unit) {
    ScreenList("Profile Settings", AppRoute.Profile.route, back, navigate,
        footer = { SaveFooter("Save changes", vm::saveProfile, enabled = !state.isLoading) }) {
        if (state.isLoading) item { LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape)) }
        item { AppCard {
            FieldGroupLabel("About you")
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                AppTextField(state.firstName, vm::onFirstNameChanged, "First name", Modifier.weight(1f))
                AppTextField(state.lastName, vm::onLastNameChanged, "Last name", Modifier.weight(1f))
            }
            AppTextField(state.gender, vm::onGenderChanged, "Gender (optional)")
        } }
        item { AppCard {
            FieldGroupLabel("Vehicle")
            AppTextField(state.vehicleModel, vm::onVehicleModelChanged, "Vehicle model", placeholder = "e.g. Pulsar NS200")
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                AppTextField(state.vehicleType, vm::onVehicleTypeChanged, "Vehicle type", Modifier.weight(1f), placeholder = "Bike, car…")
                AppTextField(state.fuelType, vm::onFuelTypeChanged, "Fuel type", Modifier.weight(1f), placeholder = "Petrol")
            }
            AppTextField(state.registrationNumber, vm::onRegistrationNumberChanged, "Registration number", placeholder = "MH12 AB 1234")
        } }
    }
}

/** Sticky primary action above the navigation bar. */
@Composable internal fun SaveFooter(text: String, onClick: () -> Unit, enabled: Boolean = true, busy: Boolean = false) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            PrimaryButton(text, onClick, Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.md), enabled = enabled, busy = busy)
        }
    }
}
