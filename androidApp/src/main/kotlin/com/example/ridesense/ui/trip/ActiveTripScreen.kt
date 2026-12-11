package com.example.ridesense.ui.trip

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ridesense.ui.contacts.EmergencyContactViewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale

private const val GAUGE_MAX_KMH = 150f
private const val GAUGE_SWEEP_DEGREES = 270f
private const val GAUGE_START_ANGLE = 135f

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun ActiveTripScreen(
    viewModel: TripViewModel,
    contactViewModel: EmergencyContactViewModel,
    onTripEnded: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val contactsState by contactViewModel.uiState.collectAsState()
    val backgroundColor by animateColorAsState(targetValue = state.riskLevel.backgroundTint(), label = "risk_bg")
    val accentColor by animateColorAsState(targetValue = state.riskLevel.accentColor(), label = "risk_accent")

    // Loaded as soon as the trip starts, not when SOS fires — so contacts are
    // already available with zero extra latency at the moment they're actually needed.
    LaunchedEffect(Unit) { contactViewModel.load() }

    LaunchedEffect(state.phase) {
        if (state.phase == TripPhase.ENDED) onTripEnded()
    }

    // A trip in progress can't be left via back-press — this was the actual bug: without
    // this, backing out left the trip open on the backend while Home let a new one start,
    // orphaning the first trip's sensor uploads and creating two concurrent "active" trips.
    BackHandler(enabled = state.phase == TripPhase.ACTIVE || state.phase == TripPhase.COMPLETING) {
        Toast.makeText(context, "End your trip to go back", Toast.LENGTH_SHORT).show()
    }

    // ACTION_CALL dials directly (true one-tap) but needs the CALL_PHONE permission;
    // if it's ever denied, falls back to ACTION_DIAL, which needs no permission but
    // leaves one more tap (the dialer's own call button) for the rider to confirm.
    val callPermissionState = rememberPermissionState(android.Manifest.permission.CALL_PHONE)
    var pendingCallPhone by remember { mutableStateOf<String?>(null) }

    // Permission requests are async (an OS dialog, not a synchronous return value), so the
    // actual call happens here once the status updates, not inside the click handler itself.
    LaunchedEffect(callPermissionState.status) {
        val phone = pendingCallPhone
        if (phone != null && callPermissionState.status.isGranted) {
            pendingCallPhone = null
            runCatching { context.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$phone"))) }
        }
    }

    fun callContact(phone: String) {
        when {
            callPermissionState.status.isGranted ->
                runCatching { context.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$phone"))) }
            callPermissionState.status.shouldShowRationale ->
                // Already declined once — don't re-prompt and risk delaying the rider further;
                // go straight to the dialer, pre-filled, one tap away from calling.
                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) }
            else -> {
                pendingCallPhone = phone
                callPermissionState.launchPermissionRequest()
            }
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Trip in progress") }) },
        containerColor = backgroundColor
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundColor)
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            SpeedGauge(
                speedKmh = state.currentSpeedKmh,
                accentColor = accentColor,
                modifier = Modifier
                    .size(220.dp)
                    .padding(bottom = 8.dp)
            )

            Text(
                text = state.riskLevel.label(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
                modifier = Modifier.padding(bottom = 24.dp)
            )

            val minutes = state.elapsedSeconds / 60
            val seconds = state.elapsedSeconds % 60
            Text(
                text = "Elapsed %02d:%02d".format(minutes, seconds),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = uploadStatusText(state),
                style = MaterialTheme.typography.bodySmall,
                color = if (state.lastUploadOk) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.error
                },
                modifier = Modifier.padding(top = 4.dp, bottom = 32.dp)
            )

            if (state.sosSent) {
                Text(
                    text = "Alert sent. Stay where you are if you're hurt.",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                if (contactsState.contacts.isNotEmpty()) {
                    contactsState.contacts.forEach { contact ->
                        val phone = contact.phone
                        if (!phone.isNullOrBlank()) {
                            Button(
                                onClick = { callContact(phone) },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    "  Call ${contact.name ?: "contact"}${contact.relationship?.let { " ($it)" } ?: ""}",
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }
                    }
                } else if (!contactsState.isLoading) {
                    Text(
                        text = "No emergency contacts on file — add one from the menu.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                }
            }

            state.errorMessage?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
                )
            }

            Button(
                onClick = { viewModel.reportAccidentManually() },
                enabled = !state.sosSending && !state.sosSent,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                if (state.sosSending) {
                    CircularProgressIndicator(modifier = Modifier.padding(4.dp))
                } else {
                    Text("SOS — Report Accident")
                }
            }

            OutlinedButton(
                onClick = { viewModel.endTrip() },
                enabled = state.phase == TripPhase.ACTIVE,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) {
                if (state.phase == TripPhase.COMPLETING) {
                    CircularProgressIndicator(modifier = Modifier.padding(4.dp))
                } else {
                    Text("End Trip")
                }
            }
        }
    }
}

/** Honest status text: distinguishes "briefly behind" from "genuinely struggling, data queued". */
private fun uploadStatusText(state: TripUiState): String = when {
    state.lastUploadOk -> "Sensor data syncing"
    state.consecutiveUploadFailures >= 3 ->
        "Upload failing — ${state.pendingSampleCount} readings queued, retrying (data isn't lost)"
    else -> "Upload delayed, retrying…"
}

/**
 * Circular speedometer: a background track arc plus a foreground arc that
 * fills proportionally to current speed against GAUGE_MAX_KMH, with the
 * numeric speed centered inside.
 */
@Composable
private fun SpeedGauge(speedKmh: Double, accentColor: Color, modifier: Modifier = Modifier) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val fraction = (speedKmh.toFloat() / GAUGE_MAX_KMH).coerceIn(0f, 1f)

    Box(modifier = modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = size.minDimension * 0.09f
            val inset = strokeWidth / 2
            val arcSize = androidx.compose.ui.geometry.Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = GAUGE_START_ANGLE,
                sweepAngle = GAUGE_SWEEP_DEGREES,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
            drawArc(
                color = accentColor,
                startAngle = GAUGE_START_ANGLE,
                sweepAngle = GAUGE_SWEEP_DEGREES * fraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = speedKmh.toInt().toString(),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "km/h",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
