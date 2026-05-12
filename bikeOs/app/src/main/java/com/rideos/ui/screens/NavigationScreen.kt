package com.rideos.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mappls.sdk.maps.geometry.LatLng
import com.rideos.ui.components.BikeButton
import com.rideos.ui.components.MapplsMapView
import com.rideos.utils.PlaceSuggestion
import com.rideos.utils.RoutePlanner
import com.rideos.utils.RouteResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NavigationScreen(
    onBack: () -> Unit,
    currentLatitude: Double,
    currentLongitude: Double
) {
    var destination     by remember { mutableStateOf<LatLng?>(null) }
    var routeResult     by remember { mutableStateOf<RouteResult?>(null) }
    var isNavigating    by remember { mutableStateOf(false) }
    var isCalculating   by remember { mutableStateOf(false) }

    // Search state
    var searchQuery     by remember { mutableStateOf("") }
    var suggestions     by remember { mutableStateOf<List<PlaceSuggestion>>(emptyList()) }
    var isSearching     by remember { mutableStateOf(false) }
    var searchExpanded  by remember { mutableStateOf(false) }
    var isResolvingPlace by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    var searchJob by remember { mutableStateOf<Job?>(null) }

    val sourceLatLng = LatLng(currentLatitude, currentLongitude)

    // ── Helper: calculate route to a destination (by lat/lng) ─────────────
    fun calculateRoute(dest: LatLng) {
        destination = dest
        routeResult = null
        isCalculating = true
        scope.launch {
            val result = RoutePlanner.fetchRoute(sourceLatLng, dest)
            routeResult = result
            isCalculating = false
            isNavigating = false // show the preview first
        }
    }

    // ── Helper: calculate route to a destination by eLoc code ─────────────
    fun calculateRouteByEloc(eLoc: String) {
        // Use a placeholder destination until the route comes back
        routeResult = null
        isCalculating = true
        scope.launch {
            val result = RoutePlanner.fetchRouteByEloc(sourceLatLng, eLoc)
            // Extract destination from last point in the route
            val lastPoint = result.points.lastOrNull()
            destination = lastPoint
            routeResult = result
            isCalculating = false
            isNavigating = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {

        // ── FULL-SCREEN MAP ───────────────────────────────────────────────
        MapplsMapView(
            modifier = Modifier.fillMaxSize(),
            latitude = currentLatitude,
            longitude = currentLongitude,
            routePoints = routeResult?.points ?: emptyList(),
            destinationPoint = destination,
            zoom = 15.0,
            onMapClick = { latLng ->
                if (!isNavigating) {
                    searchQuery = ""
                    suggestions = emptyList()
                    searchExpanded = false
                    calculateRoute(latLng)
                }
            }
        )

        // ── BACK BUTTON (top-left) ────────────────────────────────────────
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
        ) {
            BikeButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                label = "Back",
                onClick = {
                    if (isNavigating) {
                        isNavigating = false
                    } else {
                        onBack()
                    }
                },
                modifier = Modifier.size(96.dp)
            )
        }

        // ── SEARCH BAR OVERLAY (top-start) ──────────────────────────────
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 12.dp, start = 120.dp, end = 12.dp)
                .fillMaxWidth()
        ) {
            Card(
                elevation = CardDefaults.cardElevation(8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { query ->
                        searchQuery = query
                        searchExpanded = query.isNotEmpty()
                        searchJob?.cancel()
                        if (query.isNotEmpty()) {
                            searchJob = scope.launch {
                                delay(300)
                                isSearching = true
                                suggestions = RoutePlanner.fetchSuggestions(query)
                                isSearching = false
                            }
                        } else {
                            suggestions = emptyList()
                        }
                    },
                    placeholder = { Text("Search or tap map to set destination") },
                    trailingIcon = {
                        when {
                            isSearching -> CircularProgressIndicator(
                                modifier = Modifier.size(20.dp), strokeWidth = 2.dp
                            )
                            searchQuery.isNotEmpty() -> IconButton(onClick = {
                                searchQuery = ""; suggestions = emptyList(); searchExpanded = false
                            }) { Icon(Icons.Default.Clear, "Clear") }
                            else -> Icon(Icons.Default.Search, "Search")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    )
                )
            }

            // Suggestion dropdown
            if (searchExpanded && suggestions.isNotEmpty()) {
                Card(
                    elevation = CardDefaults.cardElevation(8.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    LazyColumn {
                        items(suggestions) { place ->
                            DropdownMenuItem(
                                text = {
                                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                        Text(place.name, fontWeight = FontWeight.SemiBold)
                                        if (place.address.isNotEmpty())
                                            Text(place.address,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary)
                                    }
                                },
                                onClick = {
                                    searchQuery = place.name
                                    suggestions = emptyList()
                                    searchExpanded = false
                                    if (place.eLoc.isNotEmpty()) {
                                        calculateRouteByEloc(place.eLoc)
                                    } else {
                                        android.util.Log.w("NavigationScreen",
                                            "No eLoc for '${place.name}' — cannot route")
                                    }
                                }
                            )
                            Divider()
                        }
                    }
                }
            }
        }

        // ── CALCULATING SPINNER ───────────────────────────────────────────
        if (isCalculating || isResolvingPlace) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        shape = MaterialTheme.shapes.medium
                    )
                    .padding(24.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(if (isResolvingPlace) "Finding location…" else "Calculating route…")
                }
            }
        }

        // ── ROUTE PREVIEW / NAVIGATION BOTTOM BAR ────────────────────────
        if (!isCalculating && routeResult != null) {
            val route = routeResult!!
            val distKm = String.format("%.1f", route.totalDistanceMeters / 1000)
            val mins   = (route.totalTimeSeconds / 60).toInt()

            if (!isNavigating) {
                // Animated pulse for the Start button
                val infiniteTransition = rememberInfiniteTransition(label = "startPulse")
                val startScale by infiniteTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = 1.08f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(600, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "startScale"
                )

                // Preview bar — "Start Navigation" (sunlight-readable colors)
                val cardBg    = Color(0xFF1A1A1A)   // deep charcoal
                val textWhite = Color(0xFFFFFFFF)
                val textGray  = Color(0xFFAAAAAA)
                val amber     = Color(0xFFFFCC00)   // bright amber — max contrast in sunlight
                val black     = Color(0xFF000000)

                Card(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(12.dp),
                    elevation = CardDefaults.cardElevation(12.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$distKm km  ·  $mins min",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = textWhite
                            )
                            Text(
                                text = "via fastest route",
                                style = MaterialTheme.typography.bodyMedium,
                                color = textGray
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Button(
                            onClick = { isNavigating = true },
                            modifier = Modifier
                                .height(56.dp)
                                .scale(startScale),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = amber,
                                contentColor   = black
                            )
                        ) {
                            Icon(Icons.Default.Navigation, null, tint = black)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Start",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = black
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { destination = null; routeResult = null },
                            modifier = Modifier.height(56.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = textWhite)
                        ) {
                            Icon(Icons.Default.Close, null, tint = textWhite)
                        }
                    }
                }
            } else {
                // Navigation mode — turn instruction at top
                val instruction = route.instructions.firstOrNull()
                Card(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(top = 80.dp, start = 12.dp, end = 12.dp),
                    elevation = CardDefaults.cardElevation(8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.TurnRight, null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = instruction?.let { "${it.distanceMeters} m" } ?: "$distKm km left",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                text = instruction?.text ?: "Head straight",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                // End navigation button
                Box(modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)) {
                    BikeButton(
                        icon = Icons.Default.Close,
                        label = "End",
                        onClick = { isNavigating = false; destination = null; routeResult = null },
                        isDanger = true,
                        modifier = Modifier.size(96.dp)
                    )
                }
            }
        }

        // ── HINT label (shown when no destination yet) ────────────────────
        if (destination == null && !isCalculating) {
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                ),
                elevation = CardDefaults.cardElevation(4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.TouchApp, null,
                        tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Tap the map or search to set destination",
                        style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}