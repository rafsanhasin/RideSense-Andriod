package com.example.ridesense.ui.trip

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ridesense.data.ApiResult
import com.example.ridesense.data.TripRepository
import com.example.ridesense.data.TripStateStore
import com.example.ridesense.network.SensorBatchRequest
import com.example.ridesense.network.TripResponse
import kotlinx.coroutines.Dispatchers
import com.example.ridesense.network.AccelerationReading
import com.example.ridesense.network.GyroscopeReading
import com.example.ridesense.network.LocationPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val UPLOAD_INTERVAL_MS = 3000L
private const val UPLOAD_CALL_TIMEOUT_MS = 8000L
private const val MAX_PENDING_SAMPLES = 3000 // per stream; ~a few minutes of outage at normal sensor rates
// Each request sends at most this many items per stream, regardless of how large the
// backlog has grown — without this cap, a failing upload's retry merges with newly
// collected data and resends everything next cycle, so a failure that's caused by
// payload size (or a slow server) makes every subsequent attempt even more likely to
// fail: fail -> bigger payload -> more likely to fail -> bigger still. Chunking breaks
// that spiral; the backlog drains over several small requests instead of one that keeps
// growing and never succeeds.
private const val MAX_BATCH_SIZE_PER_STREAM = 150
// Used instead of the normal 3s cadence whenever there's backlog left after an attempt,
// so catching up after an outage happens in a burst rather than one chunk every 3s.
private const val CATCHUP_INTERVAL_MS = 750L

enum class TripPhase { IDLE, CREATING, ACTIVE, COMPLETING, ENDED, ERROR }

data class TripUiState(
    val phase: TripPhase = TripPhase.IDLE,
    val trip: TripResponse? = null,
    val plannedDestLat: Double = 0.0,
    val plannedDestLng: Double = 0.0,
    val elapsedSeconds: Long = 0L,
    val currentSpeedKmh: Double = 0.0,
    val riskLevel: RiskLevel = RiskLevel.SAFE,
    val lastUploadOk: Boolean = true,
    val consecutiveUploadFailures: Int = 0,
    /** Samples collected but not yet successfully uploaded — never silently dropped. */
    val pendingSampleCount: Int = 0,
    val sosSending: Boolean = false,
    val sosSent: Boolean = false,
    val errorMessage: String? = null
)

class TripViewModel(
    application: Application,
    private val repository: TripRepository
) : AndroidViewModel(application) {

    private val collector = SensorDataCollector(application)
    private val tripStateStore = TripStateStore(application)

    private val _uiState = MutableStateFlow(TripUiState())
    val uiState: StateFlow<TripUiState> = _uiState.asStateFlow()

    private var uploadJob: Job? = null
    private var tickJob: Job? = null

    fun startTrip(startLat: Double, startLng: Double, destLat: Double, destLng: Double) {
        viewModelScope.launch {
            _uiState.value = TripUiState(phase = TripPhase.CREATING, plannedDestLat = destLat, plannedDestLng = destLng)
            when (val result = repository.createTrip(startLat, startLng, destLat, destLng)) {
                is ApiResult.Success -> {
                    val startedAtMs = System.currentTimeMillis()
                    _uiState.value = _uiState.value.copy(phase = TripPhase.ACTIVE, trip = result.data)
                    result.data.id?.let { tripStateStore.save(it, destLat, destLng, startedAtMs) }
                    beginTracking(result.data.id, startedAtMs)
                }
                is ApiResult.Error -> {
                    _uiState.value = _uiState.value.copy(phase = TripPhase.ERROR, errorMessage = result.message)
                }
            }
        }
    }

    /**
     * If a trip was left active (app backgrounded/killed, or the user backed out of the
     * Active Trip screen some other way), resumes tracking for it rather than letting the
     * app pretend no trip is running. Returns true if one was found and resumed.
     *
     * A plain suspend function — unlike this ViewModel's other public functions, which are
     * fire-and-forget for UI click handlers — because it's called directly from Splash's
     * existing linear sequence of suspend checks (auth, permissions, profile, ...), where
     * awaiting a boolean result is simpler than threading two more callbacks through it.
     */
    suspend fun resumeIfActive(): Boolean {
        val persisted = tripStateStore.get() ?: return false
        _uiState.value = TripUiState(
            phase = TripPhase.ACTIVE,
            trip = TripResponse(id = persisted.tripId),
            plannedDestLat = persisted.plannedDestLat,
            plannedDestLng = persisted.plannedDestLng,
            elapsedSeconds = ((System.currentTimeMillis() - persisted.startedAtEpochMs) / 1000).coerceAtLeast(0)
        )
        beginTracking(persisted.tripId, persisted.startedAtEpochMs)
        return true
    }

    private fun beginTracking(tripId: Int?, startedAtMs: Long) {
        collector.onLiveUpdate = { speedKmh, gyroMagnitude, linearAccelMagnitude ->
            val newLevel = classifyRisk(speedKmh, gyroMagnitude, linearAccelMagnitude)
            if (newLevel != _uiState.value.riskLevel) {
                // Logged only on change (not every sample) so it's easy to find in Logcat
                // (filter: RideSenseRisk) without flooding it — if a level gets "stuck", this
                // shows exactly what smoothed speed/gyro/accel values are pinning it there.
                android.util.Log.d(
                    "RideSenseRisk",
                    "Risk -> $newLevel (speedKmh=%.1f, gyroRadS=%.2f, accelMps2=%.2f)"
                        .format(speedKmh, gyroMagnitude, linearAccelMagnitude)
                )
            }
            _uiState.value = _uiState.value.copy(currentSpeedKmh = speedKmh, riskLevel = newLevel)
        }
        collector.start(tripStartMsOverride = startedAtMs)

        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                _uiState.value = _uiState.value.copy(elapsedSeconds = _uiState.value.elapsedSeconds + 1)
            }
        }

        val pendingLocations = mutableListOf<LocationPoint>()
        val pendingGyro = mutableListOf<GyroscopeReading>()
        val pendingAccel = mutableListOf<AccelerationReading>()

        uploadJob?.cancel()
        // Dispatchers.IO, not the viewModelScope default (Main.immediate) — this loop's own
        // work (network calls, list manipulation) should never be able to contend with the
        // main thread for CPU time, independent of whether that work is currently cheap.
        // _uiState is a StateFlow, safe to update from any thread; Compose observes it
        // correctly regardless of which dispatcher emitted the change.
        uploadJob = viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                // Freshly collected data always gets pulled in before each attempt, chunk or not.
                val (newLocations, newGyro, newAccel) = collector.drainSinceLastFlush()
                pendingLocations += newLocations
                pendingGyro += newGyro
                pendingAccel += newAccel

                // Cap total backlog in a prolonged outage; oldest samples drop first. This is the
                // one place data can still be lost — only after minutes of total connectivity loss.
                capPending(pendingLocations, MAX_PENDING_SAMPLES)
                capPending(pendingGyro, MAX_PENDING_SAMPLES)
                capPending(pendingAccel, MAX_PENDING_SAMPLES)

                val hasPending = pendingLocations.isNotEmpty() || pendingGyro.isNotEmpty() || pendingAccel.isNotEmpty()

                if (hasPending && tripId != null) {
                    // Only ever send the OLDEST up-to-150 items per stream, however large the
                    // backlog is — this is what actually fixes "stuck, N readings queued forever":
                    // request size is bounded no matter what, so it can't keep getting worse.
                    val chunkLocations = pendingLocations.take(MAX_BATCH_SIZE_PER_STREAM)
                    val chunkGyro = pendingGyro.take(MAX_BATCH_SIZE_PER_STREAM)
                    val chunkAccel = pendingAccel.take(MAX_BATCH_SIZE_PER_STREAM)

                    val batch = SensorBatchRequest(
                        locationPoints = chunkLocations,
                        gyroscopeReadings = chunkGyro,
                        accelerationReadings = chunkAccel
                    )

                    // Bounded independently of the shared OkHttp timeouts (tuned for a cold Render
                    // instance waking up, ~30s) — a single hung call shouldn't stall every retry that long.
                    val result = withTimeoutOrNull(UPLOAD_CALL_TIMEOUT_MS) {
                        repository.sendSensorBatch(tripId, batch)
                    }

                    when (result) {
                        is ApiResult.Success -> {
                            // Remove only what was actually sent — anything beyond this chunk stays
                            // queued for the next (catch-up) iteration.
                            pendingLocations.subList(0, chunkLocations.size).clear()
                            pendingGyro.subList(0, chunkGyro.size).clear()
                            pendingAccel.subList(0, chunkAccel.size).clear()
                            _uiState.value = _uiState.value.copy(
                                lastUploadOk = true,
                                consecutiveUploadFailures = 0,
                                pendingSampleCount = pendingLocations.size + pendingGyro.size + pendingAccel.size
                            )
                        }
                        is ApiResult.Error, null -> {
                            // null = timed out. Either way, this chunk stays queued and is retried
                            // next iteration — same bounded size, not merged with anything new yet.
                            _uiState.value = _uiState.value.copy(
                                lastUploadOk = false,
                                consecutiveUploadFailures = _uiState.value.consecutiveUploadFailures + 1,
                                pendingSampleCount = pendingLocations.size + pendingGyro.size + pendingAccel.size
                            )
                        }
                    }
                }

                val stillBacklogged =
                    pendingLocations.isNotEmpty() || pendingGyro.isNotEmpty() || pendingAccel.isNotEmpty()
                delay(if (stillBacklogged) CATCHUP_INTERVAL_MS else UPLOAD_INTERVAL_MS)
            }
        }
    }

    private fun <T> capPending(list: MutableList<T>, max: Int) {
        if (list.size > max) {
            // subList(...).clear() is one O(size) shift; the equivalent repeat{removeAt(0)}
            // loop this replaced was O(size) *per removal* — ruinous once a backlog reaches
            // into the thousands, and the actual cause of the "stuck" UI: that loop ran on
            // the main thread (see dispatcher note on the upload coroutine below), blocking
            // sensor event delivery — and therefore every risk-level update — behind it.
            list.subList(0, list.size - max).clear()
        }
    }

    /** Manual SOS — posts an accident alert with the last known location. No auto-detection yet. */
    fun reportAccidentManually() {
        val tripId = _uiState.value.trip?.id ?: return
        val (lat, lng) = collector.lastKnownLocation() ?: (0.0 to 0.0)
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(sosSending = true)
            val result = repository.reportAccident(
                tripId = tripId,
                elapsedMs = collector.elapsedMsNow(),
                latitude = lat,
                longitude = lng,
                triggerReason = "manual"
            )
            _uiState.value = when (result) {
                is ApiResult.Success -> _uiState.value.copy(sosSending = false, sosSent = true)
                is ApiResult.Error -> _uiState.value.copy(
                    sosSending = false,
                    errorMessage = result.message
                )
            }
        }
    }

    /**
     * Stops local tracking and reports where the trip actually ended via
     * PATCH /api/trips/{id}. Falls back to the last known GPS fix, or the
     * originally planned destination if no fix was ever captured.
     */
    fun endTrip() {
        val tripId = _uiState.value.trip?.id
        val plannedDestLat = _uiState.value.plannedDestLat
        val plannedDestLng = _uiState.value.plannedDestLng
        val (lastLat, lastLng) = collector.lastKnownLocation() ?: (plannedDestLat to plannedDestLng)

        uploadJob?.cancel()
        tickJob?.cancel()
        collector.stop()
        collector.onLiveUpdate = null

        if (tripId == null) {
            viewModelScope.launch { tripStateStore.clear() }
            _uiState.value = _uiState.value.copy(phase = TripPhase.ENDED)
            return
        }

        _uiState.value = _uiState.value.copy(phase = TripPhase.COMPLETING)
        viewModelScope.launch {
            val address = reverseGeocode(lastLat, lastLng)
            val result = repository.completeTrip(tripId, lastLat, lastLng, address)
            // Ending is a local decision the rider just made — clear the resume-state
            // regardless of whether the backend sync itself succeeded; that failure is
            // a separate, already-surfaced concern (errorMessage below).
            tripStateStore.clear()
            _uiState.value = when (result) {
                is ApiResult.Success -> _uiState.value.copy(phase = TripPhase.ENDED, trip = result.data)
                is ApiResult.Error -> _uiState.value.copy(
                    phase = TripPhase.ENDED,
                    errorMessage = "Trip stopped locally, but couldn't sync completion: ${result.message}"
                )
            }
        }
    }

    private suspend fun reverseGeocode(lat: Double, lng: Double): String? =
        com.example.ridesense.data.reverseGeocodeAddress(getApplication(), lat, lng)

    override fun onCleared() {
        super.onCleared()
        uploadJob?.cancel()
        tickJob?.cancel()
        collector.stop()
    }
}

class TripViewModelFactory(
    private val application: Application,
    private val repository: TripRepository
) : ViewModelProvider.Factory {
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return TripViewModel(application, repository) as T
    }
}
