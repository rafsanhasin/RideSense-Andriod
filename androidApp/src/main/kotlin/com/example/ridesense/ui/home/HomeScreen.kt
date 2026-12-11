package com.example.ridesense.ui.home

import android.Manifest
import androidx.annotation.RequiresPermission
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.tasks.await
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.spatialk.geojson.Feature
import org.maplibre.spatialk.geojson.FeatureCollection
import org.maplibre.spatialk.geojson.Point
import org.maplibre.spatialk.geojson.Position

// OpenFreeMap: genuinely free vector tiles, no account, no token, no billing.
private const val MAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
private val DEFAULT_POSITION = Position(latitude = 23.8103, longitude = 90.4125) // Dhaka, used until a fix is available

@RequiresPermission(anyOf = [Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION])
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onStartTrip: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenContacts: () -> Unit,
    onOpenGroups: () -> Unit,
    onOpenPois: () -> Unit
) {
    val context = LocalContext.current
    var currentPosition by remember { mutableStateOf<Position?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }
    val stats by viewModel.uiState.collectAsState()

    val mapState = rememberMapState(
        baseStyle = BaseStyle.Uri(MAP_STYLE_URL),
        initialCameraPosition = CameraPosition(target = DEFAULT_POSITION, zoom = 14.0)
    ) {
        currentPosition?.let { pos ->
            val markerSource =
                rememberGeoJsonSource(GeoJsonData.Features(FeatureCollection(Feature(Point(pos), null))))
            CircleLayer(
                id = "current-location",
                source = markerSource,
                radius = const(8.dp),
                color = const(Color(0xFF1E88E5))
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadStats()
        val client = LocationServices.getFusedLocationProviderClient(context)
        val location = runCatching { client.lastLocation.await() }.getOrNull()
        currentPosition = location?.let { Position(latitude = it.latitude, longitude = it.longitude) }
            ?: DEFAULT_POSITION
    }

    LaunchedEffect(currentPosition) {
        currentPosition?.let {
            mapState.animateCamera(update = CameraUpdate(target = it, zoom = 15.0))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("RideSense") },
                actions = {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Menu")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(text = { Text("Profile") }, onClick = { menuExpanded = false; onOpenProfile() })
                        DropdownMenuItem(text = { Text("Emergency Contacts") }, onClick = { menuExpanded = false; onOpenContacts() })
                        DropdownMenuItem(text = { Text("Groups") }, onClick = { menuExpanded = false; onOpenGroups() })
                        DropdownMenuItem(text = { Text("Points of Interest") }, onClick = { menuExpanded = false; onOpenPois() })
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onStartTrip) { Text("Start Trip") }
        },
        floatingActionButtonPosition = FabPosition.Center
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Card(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatColumn(label = "Total trips", value = stats.totalTrips.toString())
                    StatColumn(
                        label = "Rating",
                        value = stats.globalRating?.let { "%.1f".format(it) } ?: "—"
                    )
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                if (currentPosition == null) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                } else {
                    MaplibreMap(modifier = Modifier.fillMaxSize(), state = mapState)
                }
            }
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}
