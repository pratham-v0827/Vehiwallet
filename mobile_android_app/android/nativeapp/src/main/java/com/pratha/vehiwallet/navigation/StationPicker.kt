package com.pratha.vehiwallet.navigation

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import com.pratha.vehiwallet.R
import com.pratha.vehiwallet.core.designsystem.component.*
import com.pratha.vehiwallet.core.designsystem.theme.Spacing
import com.pratha.vehiwallet.data.places.Http
import com.pratha.vehiwallet.data.places.StationDirectory
import com.pratha.vehiwallet.domain.model.StationPlace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.events.DelayedMapListener
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.io.File

/** A point the map should show; [version] changes force a move even to the same point. */
private data class CameraTarget(val latitude: Double, val longitude: Double, val version: Int)

/**
 * Full-screen station picker: a map with tappable pumps, a search box and a nearest-first list.
 * Panning the map offers "Search this area". [origin] is the device position when known.
 */
@Composable
internal fun StationPickerDialog(
    directory: StationDirectory,
    origin: DeviceFix?,
    initialStations: List<StationPlace>,
    selected: StationPlace?,
    onPick: (StationPlace) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val start = origin?.let { it.latitude to it.longitude }
        ?: selected?.takeIf { it.hasCoordinates }?.let { it.latitude!! to it.longitude!! }
        ?: initialStations.firstOrNull { it.hasCoordinates }?.let { it.latitude!! to it.longitude!! }
        ?: (20.5937 to 78.9629) // centre of India when nothing is known yet
    var stations by remember { mutableStateOf(initialStations) }
    var choice by remember { mutableStateOf(selected?.takeIf { s -> initialStations.any { it.placeId == s.placeId } } ?: selected) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var resolving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var searchedAt by remember { mutableStateOf(start) }
    var mapCenter by remember { mutableStateOf(start) }
    var camera by remember { mutableStateOf(CameraTarget(start.first, start.second, 0)) }
    val listState = rememberLazyListState()

    fun searchArea(lat: Double, lon: Double) {
        loading = true; error = null; searchedAt = lat to lon
        scope.launch {
            try {
                stations = directory.nearby(lat, lon, 5_000).map { s ->
                    if (origin == null || !s.hasCoordinates) s
                    else s.copy(distanceMeters = com.pratha.vehiwallet.data.places.haversineMeters(origin.latitude, origin.longitude, s.latitude!!, s.longitude!!))
                }
                if (stations.isEmpty()) error = "No fuel stations mapped here. Try another area or zoom out."
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                error = "Couldn't load stations. Check your internet connection and try again."
            } finally { loading = false }
        }
    }
    fun select(place: StationPlace) {
        choice = place
        if (place.hasCoordinates) camera = CameraTarget(place.latitude!!, place.longitude!!, camera.version + 1)
        else scope.launch { // an autocomplete prediction: fetch its position before showing it on the map
            runCatching { directory.resolve(place) }.getOrNull()?.takeIf { it.hasCoordinates }?.let { resolved ->
                choice = resolved
                stations = listOf(resolved) + stations.filterNot { it.placeId == resolved.placeId }
                camera = CameraTarget(resolved.latitude!!, resolved.longitude!!, camera.version + 1)
            }
        }
        val index = stations.indexOfFirst { it.placeId == place.placeId && place.placeId.isNotBlank() }
        if (index >= 0) scope.launch { listState.animateScrollToItem(index) }
    }
    // The fix may arrive after the picker opened: centre on it and load nearby pumps unless the user is searching.
    LaunchedEffect(origin) {
        if (origin == null || query.isNotBlank()) return@LaunchedEffect
        if (stations.isEmpty() || haversine(origin.latitude to origin.longitude, searchedAt) > 400) {
            camera = CameraTarget(origin.latitude, origin.longitude, camera.version + 1)
            searchArea(origin.latitude, origin.longitude)
        }
    }
    LaunchedEffect(query) {
        if (query.trim().length < 2) return@LaunchedEffect
        delay(350)
        loading = true; error = null
        try {
            stations = directory.suggest(query, mapCenter.first, mapCenter.second)
            if (stations.isEmpty()) error = "No stations match “" + query.trim() + "”."
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            error = "Couldn't search stations. Check your internet connection."
        } finally { loading = false }
    }
    val movedAway = haversine(mapCenter, searchedAt) > 400

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        AppScaffold("Choose fuel station", onBack = onDismiss,
            bottomBar = {
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                    Column(Modifier.navigationBarsPadding().padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        PrimaryButton(if (choice == null) "Select a station" else "Use " + choice!!.name, {
                            val picked = choice ?: return@PrimaryButton
                            resolving = true
                            scope.launch {
                                val resolved = runCatching { directory.resolve(picked) }.getOrDefault(picked)
                                resolving = false
                                onPick(resolved.copy(distanceMeters = picked.distanceMeters ?: resolved.distanceMeters))
                            }
                        }, enabled = choice != null, busy = resolving, icon = Icons.Outlined.Check)
                        SupportingText("Map data " + directory.attribution, Modifier.align(Alignment.CenterHorizontally))
                    }
                }
            }) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                AppTextField(query, { query = it }, "Search stations", Modifier.padding(horizontal = Spacing.screen),
                    placeholder = "Indian Oil, HP, Shell…", leadingIcon = Icons.Outlined.Search,
                    trailing = if (query.isNotEmpty()) ({ IconButton({ query = ""; searchArea(mapCenter.first, mapCenter.second) }) {
                        Icon(Icons.Outlined.Close, "Clear search") } }) else null)
                if (origin == null && stations.isEmpty() && query.isBlank()) Banner("Finding your location… You can also search for a station by name.",
                    Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.xs), BannerKind.Info)
                Box(Modifier.fillMaxWidth().weight(1.15f).padding(top = Spacing.sm).clipToBounds()) {
                    if (directory.usesGoogleMap) GoogleStationMap(stations, choice, origin, camera, ::select) { lat, lon -> mapCenter = lat to lon }
                    else OsmStationMap(stations, choice, origin, camera, ::select) { lat, lon -> mapCenter = lat to lon }
                    if (movedAway && !loading) FilledTonalButton({ query = ""; searchArea(mapCenter.first, mapCenter.second) },
                        Modifier.align(Alignment.TopCenter).padding(top = Spacing.md)) {
                        Icon(Icons.Outlined.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(Spacing.sm)); Text("Search this area")
                    }
                    if (origin != null) SmallFloatingActionButton({ camera = CameraTarget(origin.latitude, origin.longitude, camera.version + 1) },
                        Modifier.align(Alignment.BottomEnd).padding(Spacing.md), containerColor = MaterialTheme.colorScheme.surface) {
                        Icon(Icons.Outlined.MyLocation, "Show my location")
                    }
                    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
                }
                Column(Modifier.weight(1f)) {
                    Row(Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (query.isBlank()) "Nearest first" else "Results", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        if (stations.isNotEmpty()) SupportingText(stations.size.toString() + " stations")
                    }
                    error?.let { Banner(it, Modifier.padding(horizontal = Spacing.screen), BannerKind.Warning) }
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        items(stations, key = { it.placeId.ifBlank { it.name + it.latitude } }) { place ->
                            val isChoice = choice?.let { it.placeId == place.placeId && it.placeId.isNotBlank() } == true
                            ListRow(place.name,
                                Modifier.background(if (isChoice) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface),
                                subtitle = place.locality.ifBlank { place.address },
                                leading = if (isChoice) Icons.Outlined.CheckCircle else Icons.Outlined.LocalGasStation,
                                leadingContainer = if (isChoice) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                                leadingTint = if (isChoice) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                                trailing = distanceLabel(place.distanceMeters).ifBlank { null },
                                onClick = { select(place) })
                        }
                    }
                }
            }
        }
    }
}

private fun haversine(a: Pair<Double, Double>, b: Pair<Double, Double>) =
    com.pratha.vehiwallet.data.places.haversineMeters(a.first, a.second, b.first, b.second)

@Composable
private fun OsmStationMap(
    stations: List<StationPlace>, selected: StationPlace?, origin: DeviceFix?, camera: CameraTarget,
    onSelect: (StationPlace) -> Unit, onMoved: (Double, Double) -> Unit
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val latestSelect by rememberUpdatedState(onSelect)
    val latestMoved by rememberUpdatedState(onMoved)
    val map = remember {
        configureOsmdroid(context)
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            minZoomLevel = 4.0; maxZoomLevel = 19.5
            controller.setZoom(15.0)
            controller.setCenter(GeoPoint(camera.latitude, camera.longitude))
            if (dark) overlayManager.tilesOverlay.setColorFilter(darkTiles())
            addMapListener(DelayedMapListener(object : MapListener {
                override fun onScroll(event: ScrollEvent?): Boolean { latestMoved(mapCenter.latitude, mapCenter.longitude); return false }
                override fun onZoom(event: ZoomEvent?): Boolean { latestMoved(mapCenter.latitude, mapCenter.longitude); return false }
            }, 300))
        }
    }
    val icons = remember { MarkerIcons(context) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) { Lifecycle.Event.ON_RESUME -> map.onResume(); Lifecycle.Event.ON_PAUSE -> map.onPause(); else -> Unit }
        }
        lifecycle.addObserver(observer); map.onResume()
        onDispose { lifecycle.removeObserver(observer); map.onPause(); map.onDetach() }
    }
    LaunchedEffect(camera) { if (camera.version > 0) map.controller.animateTo(GeoPoint(camera.latitude, camera.longitude), 16.0, 450L) }
    AndroidView({ map }, Modifier.fillMaxSize()) { view ->
        view.overlays.removeAll { it is Marker }
        origin?.let { here ->
            view.overlays.add(Marker(view).apply {
                position = GeoPoint(here.latitude, here.longitude); icon = icons.me
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER); title = "You are here"; setInfoWindow(null)
            })
        }
        stations.filter { it.hasCoordinates }.sortedBy { it.placeId == selected?.placeId }.forEach { place ->
            val isSelected = selected != null && place.placeId == selected.placeId && place.placeId.isNotBlank()
            view.overlays.add(Marker(view).apply {
                position = GeoPoint(place.latitude!!, place.longitude!!)
                icon = if (isSelected) icons.selected else icons.station
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = place.name; setInfoWindow(null)
                setOnMarkerClickListener { _, _ -> latestSelect(place); true }
            })
        }
        view.invalidate()
    }
}

/**
 * Dark map tiles: invert brightness, then rotate hue 180° so roads, parks and water keep their usual colours
 * instead of turning into their complements. Slightly dimmed to sit with the dark theme.
 */
private fun darkTiles(): ColorMatrixColorFilter {
    val invert = ColorMatrix(floatArrayOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f))
    val hue180 = ColorMatrix(floatArrayOf(
        -0.574f, 1.430f, 0.144f, 0f, 0f,
        0.426f, 0.430f, 0.144f, 0f, 0f,
        0.426f, 1.430f, -0.856f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f))
    val dim = ColorMatrix().apply { setScale(0.88f, 0.88f, 0.88f, 1f) }
    return ColorMatrixColorFilter(invert.apply { postConcat(hue180); postConcat(dim) })
}

private class MarkerIcons(context: Context) {
    val station: Drawable = ContextCompat.getDrawable(context, R.drawable.ic_map_station)!!
    val selected: Drawable = ContextCompat.getDrawable(context, R.drawable.ic_map_station_selected)!!
    val me: Drawable = ContextCompat.getDrawable(context, R.drawable.ic_map_me)!!
}

/** osmdroid caches tiles in app storage (no storage permission) and identifies the app to the tile server. */
private fun configureOsmdroid(context: Context) {
    Configuration.getInstance().apply {
        userAgentValue = Http.userAgent
        osmdroidBasePath = File(context.cacheDir, "osmdroid")
        osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")
    }
}

@Composable
private fun GoogleStationMap(
    stations: List<StationPlace>, selected: StationPlace?, origin: DeviceFix?, camera: CameraTarget,
    onSelect: (StationPlace) -> Unit, onMoved: (Double, Double) -> Unit
) {
    val state = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(LatLng(camera.latitude, camera.longitude), 15f) }
    LaunchedEffect(camera) { if (camera.version > 0) state.animate(CameraUpdateFactory.newLatLngZoom(LatLng(camera.latitude, camera.longitude), 16f), 450) }
    LaunchedEffect(state.isMoving) { if (!state.isMoving) onMoved(state.position.target.latitude, state.position.target.longitude) }
    GoogleMap(modifier = Modifier.fillMaxSize(), cameraPositionState = state,
        uiSettings = MapUiSettings(zoomControlsEnabled = false, myLocationButtonEnabled = false, mapToolbarEnabled = false)) {
        origin?.let { here ->
            Circle(center = LatLng(here.latitude, here.longitude), radius = here.accuracyMeters.coerceAtLeast(8.0),
                fillColor = androidx.compose.ui.graphics.Color(0x331A73E8), strokeColor = androidx.compose.ui.graphics.Color(0xFF1A73E8), strokeWidth = 3f)
        }
        stations.filter { it.hasCoordinates }.forEach { place ->
            key(place.placeId) {
                val isSelected = selected != null && place.placeId == selected.placeId
                Marker(state = rememberMarkerState(position = LatLng(place.latitude!!, place.longitude!!)), title = place.name,
                    snippet = place.locality, zIndex = if (isSelected) 1f else 0f,
                    icon = BitmapDescriptorFactory.defaultMarker(if (isSelected) BitmapDescriptorFactory.HUE_ORANGE else BitmapDescriptorFactory.HUE_CYAN),
                    onClick = { onSelect(place); false })
            }
        }
    }
}
