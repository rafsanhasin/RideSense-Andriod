package com.example.ridesense.ui.poi

import android.Manifest
import androidx.annotation.RequiresPermission
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.ridesense.network.PoiTypes
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.tasks.await

private const val FALLBACK_LATITUDE = 23.8103 // Dhaka, used until a real fix is available
private const val FALLBACK_LONGITUDE = 90.4125

/**
 * Opens turn-by-turn navigation from the rider's current location to
 * (lat, lng) in the Google Maps app if it's installed, or in a browser
 * otherwise. No API key, no Google Cloud project, no billing — this is
 * launching the installed app via a plain Android Intent (or a public
 * maps.google.com URL as fallback), not embedding the Maps SDK. Those are
 * unrelated things: only embedding the SDK/JS API in your own app needs a
 * billed key, which is exactly what this avoids.
 */
private fun openNavigation(context: android.content.Context, lat: Double, lng: Double) {
    val navigationIntent = android.content.Intent(
        android.content.Intent.ACTION_VIEW,
        android.net.Uri.parse("google.navigation:q=$lat,$lng")
    ).apply { setPackage("com.google.android.apps.maps") }

    val canUseMapsApp = navigationIntent.resolveActivity(context.packageManager) != null
    val intent = if (canUseMapsApp) {
        navigationIntent
    } else {
        android.content.Intent(
            android.content.Intent.ACTION_VIEW,
            android.net.Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lng&travelmode=driving")
        )
    }
    runCatching { context.startActivity(intent) }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@RequiresPermission(anyOf = [Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION])
@Composable
fun PoiScreen(viewModel: PoiViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var currentLat by remember { mutableStateOf<Double?>(null) }
    var currentLng by remember { mutableStateOf<Double?>(null) }
    var name by remember { mutableStateOf("") }
    var typeExpanded by remember { mutableStateOf(false) }
    var selectedType by remember { mutableStateOf(PoiTypes.OPTIONS.first()) }
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val location = runCatching { client.lastLocation.await() }.getOrNull()
        // lastLocation is null whenever there's no cached fix yet (common on a fresh
        // emulator boot) — fall back to a default so nearby POIs are always requested,
        // same pattern as Home/TripSetup screens.
        currentLat = location?.latitude ?: FALLBACK_LATITUDE
        currentLng = location?.longitude ?: FALLBACK_LONGITUDE
        viewModel.loadNearby(currentLat!!, currentLng!!)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Points of interest") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp)
        ) {
            Text("Add a POI at your current location", style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp)
            )

            ExposedDropdownMenuBox(
                expanded = typeExpanded,
                onExpandedChange = { typeExpanded = it }
            ) {
                OutlinedTextField(
                    value = selectedType,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Type") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                DropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                    PoiTypes.OPTIONS.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            onClick = { selectedType = option; typeExpanded = false }
                        )
                    }
                }
            }

            state.errorMessage?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            if (state.addSuccess) {
                Text(
                    text = "Success — waiting for approval",
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp)
                )
                LaunchedEffect(Unit) {
                    kotlinx.coroutines.delay(4000)
                    viewModel.resetAddSuccess()
                }
            }

            Button(
                onClick = {
                    val lat = currentLat
                    val lng = currentLng
                    if (lat != null && lng != null) {
                        viewModel.addPoi(selectedType, name.trim(), lat, lng)
                        name = ""
                    }
                },
                enabled = !state.isLoading && currentLat != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) {
                Text("Add POI here")
            }

            Divider(modifier = Modifier.padding(vertical = 20.dp))

            Text("Nearby", style = MaterialTheme.typography.titleMedium)
            LazyColumn(modifier = Modifier.padding(top = 8.dp)) {
                items(state.nearby) { poi ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(poi.name ?: "", style = MaterialTheme.typography.bodyLarge)
                            Text(poi.type ?: "", style = MaterialTheme.typography.bodySmall)
                        }
                        val lat = poi.latitude
                        val lng = poi.longitude
                        if (lat != null && lng != null) {
                            androidx.compose.material3.TextButton(onClick = { openNavigation(context, lat, lng) }) {
                                Text("Navigate")
                            }
                        }
                    }
                    Divider()
                }
            }
        }
    }
}
