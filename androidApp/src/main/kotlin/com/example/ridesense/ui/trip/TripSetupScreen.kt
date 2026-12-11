package com.example.ridesense.ui.trip

import android.Manifest
import androidx.annotation.RequiresPermission
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.ridesense.data.AddressSuggestion
import com.example.ridesense.data.fetchAddressSuggestions
import com.example.ridesense.data.forwardGeocodeAddress
import com.example.ridesense.data.reverseGeocodeAddress
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.interaction.ClickResult
import org.maplibre.compose.interaction.MapInteractions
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

private const val MAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
private val FALLBACK_POSITION = Position(latitude = 23.8103, longitude = 90.4125) // Dhaka
private const val SUGGESTION_DEBOUNCE_MS = 350L

/**
 * The trip's start point is always the rider's current location — fetched
 * automatically, not chosen by tapping. Set the destination by typing an
 * address (with live suggestions, like Google/Apple Maps — via Photon, see
 * data/PlacesAutocomplete.kt) or by tapping the map directly; each keeps
 * the other in sync.
 */
@RequiresPermission(anyOf = [Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION])
@Composable
fun TripSetupScreen(
    onBack: () -> Unit,
    onTripStarted: (startLat: Double, startLng: Double, destLat: Double, destLng: Double) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var currentPosition by remember { mutableStateOf<Position?>(null) }
    var destPosition by remember { mutableStateOf<Position?>(null) }
    var destinationAddress by remember { mutableStateOf("") }
    var isGeocoding by remember { mutableStateOf(false) }
    var addressError by remember { mutableStateOf<String?>(null) }
    var suggestions by remember { mutableStateOf<List<AddressSuggestion>>(emptyList()) }
    // Set right before any *programmatic* change to destinationAddress (selecting a
    // suggestion, a map tap's reverse-geocode, a successful manual search) so that
    // change doesn't immediately re-trigger a fresh suggestions fetch against itself.
    var suppressNextSuggestionFetch by remember { mutableStateOf(false) }

    val mapState = rememberMapState(
        baseStyle = BaseStyle.Uri(MAP_STYLE_URL),
        initialCameraPosition = CameraPosition(target = FALLBACK_POSITION, zoom = 14.0)
    ) {
        currentPosition?.let { pos ->
            val startSource =
                rememberGeoJsonSource(GeoJsonData.Features(FeatureCollection(Feature(Point(pos), null))))
            CircleLayer(
                id = "start-marker",
                source = startSource,
                radius = const(8.dp),
                color = const(Color(0xFF2E7D32)) // green: start (you)
            )
        }
        destPosition?.let { pos ->
            val destSource =
                rememberGeoJsonSource(GeoJsonData.Features(FeatureCollection(Feature(Point(pos), null))))
            CircleLayer(
                id = "dest-marker",
                source = destSource,
                radius = const(8.dp),
                color = const(Color(0xFFC62828)) // red: destination
            )
        }
    }

    /** Tapping the map sets the pin immediately, then fills in the address text best-effort. */
    fun selectDestination(position: Position) {
        destPosition = position
        addressError = null
        suggestions = emptyList()
        coroutineScope.launch {
            reverseGeocodeAddress(context, position.latitude, position.longitude)?.let {
                suppressNextSuggestionFetch = true
                destinationAddress = it
            }
        }
    }

    /** Picking a suggestion from the dropdown moves the pin to match. */
    fun selectSuggestion(suggestion: AddressSuggestion) {
        suppressNextSuggestionFetch = true
        destinationAddress = suggestion.label
        suggestions = emptyList()
        addressError = null
        val position = Position(latitude = suggestion.latitude, longitude = suggestion.longitude)
        destPosition = position
        coroutineScope.launch {
            mapState.animateCamera(update = CameraUpdate(target = position, zoom = 15.0))
        }
    }

    /** Fallback for when no suggestion was tapped: geocode the raw typed text directly. */
    fun searchDestinationAddress() {
        if (destinationAddress.isBlank()) return
        coroutineScope.launch {
            isGeocoding = true
            addressError = null
            val result = forwardGeocodeAddress(context, destinationAddress)
            isGeocoding = false
            if (result != null) {
                val position = Position(latitude = result.latitude, longitude = result.longitude)
                destPosition = position
                suggestions = emptyList()
                result.formattedAddress?.let {
                    suppressNextSuggestionFetch = true
                    destinationAddress = it
                }
                mapState.animateCamera(update = CameraUpdate(target = position, zoom = 15.0))
            } else {
                addressError = "Couldn't find that address"
            }
        }
    }

    // Debounced live suggestions: LaunchedEffect restarts (cancelling any pending
    // delay) on every keystroke, so only the last keystroke in a burst actually
    // reaches the network call — a few hundred ms after typing stops, not per character.
    LaunchedEffect(destinationAddress) {
        if (suppressNextSuggestionFetch) {
            suppressNextSuggestionFetch = false
            suggestions = emptyList()
            return@LaunchedEffect
        }
        if (destinationAddress.isBlank()) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(SUGGESTION_DEBOUNCE_MS)
        suggestions = fetchAddressSuggestions(
            query = destinationAddress,
            biasLat = currentPosition?.latitude,
            biasLng = currentPosition?.longitude
        )
    }

    LaunchedEffect(Unit) {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val location = runCatching { client.lastLocation.await() }.getOrNull()
        currentPosition = location?.let { Position(latitude = it.latitude, longitude = it.longitude) }
            ?: FALLBACK_POSITION
    }

    LaunchedEffect(currentPosition) {
        currentPosition?.let {
            mapState.animateCamera(update = CameraUpdate(target = it, zoom = 15.0))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Plan your trip") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                OutlinedTextField(
                    value = destinationAddress,
                    onValueChange = { destinationAddress = it; addressError = null },
                    label = { Text("Destination address") },
                    singleLine = true,
                    isError = addressError != null,
                    supportingText = addressError?.let { { Text(it) } },
                    trailingIcon = {
                        if (isGeocoding) {
                            CircularProgressIndicator(modifier = Modifier.padding(4.dp))
                        } else {
                            IconButton(onClick = { searchDestinationAddress() }) {
                                Icon(Icons.Filled.Search, contentDescription = "Search")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { searchDestinationAddress() }),
                    modifier = Modifier.fillMaxWidth()
                )

                if (suggestions.isNotEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Column {
                            suggestions.forEachIndexed { index, suggestion ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectSuggestion(suggestion) }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Filled.Place,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = suggestion.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(start = 12.dp)
                                    )
                                }
                                if (index != suggestions.lastIndex) Divider()
                            }
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                MaplibreMap(
                    modifier = Modifier.fillMaxSize(),
                    state = mapState,
                    interactions = MapInteractions {
                        callbacks {
                            click {
                                onEvent { event ->
                                    event.position?.let { selectDestination(it) }
                                    ClickResult.Consume
                                }
                            }
                        }
                    }
                )
            }

            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = when {
                        currentPosition == null -> "Finding your current location…"
                        destPosition == null -> "Type an address or tap the map to set your destination"
                        else -> "Ready to go"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Button(
                    onClick = {
                        val s = currentPosition
                        val d = destPosition
                        if (s != null && d != null) {
                            onTripStarted(s.latitude, s.longitude, d.latitude, d.longitude)
                        }
                    },
                    enabled = currentPosition != null && destPosition != null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Start Trip")
                }
            }
        }
    }
}
