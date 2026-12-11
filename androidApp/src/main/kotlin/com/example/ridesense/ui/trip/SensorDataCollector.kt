package com.example.ridesense.ui.trip

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import com.example.ridesense.network.AccelerationReading
import com.example.ridesense.network.GyroscopeReading
import com.example.ridesense.network.LocationPoint
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Exponential-smoothing factor for the live gyro/accel signals that drive the
 * risk color (see RiskLevel.kt). Lower = calmer/less twitchy, higher = more
 * responsive but more prone to single-sample noise. 0.2 is a moderate default.
 */
private const val SMOOTHING_ALPHA = 0.2

/**
 * Buffers raw sensor + location samples while a trip is active. Call
 * [start] when the trip begins and [stop] when it ends; call
 * [drainSinceLastFlush] on a timer (every 3s) to pull everything collected
 * since the last drain, ready to send as one sensor-batch request.
 *
 * Sensor and location events are delivered on a dedicated background thread
 * (not the main thread) via a private HandlerThread — this is what makes
 * risk-level detection structurally independent of everything else the app
 * does (UI rendering, network uploads): it can never be delayed by main-
 * thread contention, regardless of how well-behaved that other work is.
 *
 * Not a foreground service — collection only runs while this screen/process
 * is alive. For true background tracking (app minimized), this would need
 * to move into a foreground Service with a persistent notification.
 */
class SensorDataCollector(private val context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
    private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    private var handlerThread: HandlerThread? = null
    private var handler: Handler? = null

    private val accelBuffer = CopyOnWriteArrayList<AccelerationReading>()
    private val gyroBuffer = CopyOnWriteArrayList<GyroscopeReading>()
    private val locationBuffer = CopyOnWriteArrayList<LocationPoint>()

    private var tripStartMs: Long = 0L
    private var firstGyroSample = true
    private var lastSpeedKmh: Double = 0.0

    // Smoothed (exponential moving average), not raw instantaneous samples — this is what
    // actually drives the live risk color. A single noisy spike from road vibration or a
    // pothole would otherwise flip the display instantly; smoothing requires an elevated
    // reading to be sustained, which is what "moderate sensitivity" really means here more
    // than the threshold numbers alone do. Lower SMOOTHING_ALPHA = calmer/less twitchy;
    // higher = more responsive but more prone to noise. 0.2 is a moderate middle ground.
    private var smoothedGyroMagnitude: Double = 0.0
    private var smoothedLinearAccelMagnitude: Double = 0.0

    /**
     * Fired on every new location or gyroscope sample — for real-time UI, not just the 3s
     * batch upload. Invoked on the background sensor thread, not the main thread; this is
     * safe because the only thing TripViewModel does with it is write to a StateFlow, which
     * is thread-safe and correctly observed by Compose regardless of the emitting thread.
     */
    var onLiveUpdate: ((speedKmh: Double, gyroMagnitude: Double, linearAccelMagnitude: Double) -> Unit)? = null

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            lastSpeedKmh = (loc.speed * 3.6).coerceAtLeast(0.0)
            locationBuffer.add(
                LocationPoint(
                    elapsedMs = elapsed(),
                    recordedAt = isoFormat.format(System.currentTimeMillis()),
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    speedKmh = lastSpeedKmh,
                    bearing = loc.bearing.toDouble(),
                    accuracyM = loc.accuracy.toDouble()
                )
            )
            onLiveUpdate?.invoke(lastSpeedKmh, smoothedGyroMagnitude, smoothedLinearAccelMagnitude)
        }
    }

    private fun elapsed(): Long = System.currentTimeMillis() - tripStartMs

    /**
     * @param tripStartMsOverride When resuming an already-in-progress trip (e.g. after the
     * app restarted while a trip was active), pass its original start time so elapsed_ms
     * stays correct relative to when the trip actually began, not this resume moment.
     * Omit for a brand-new trip, which starts its clock at zero now.
     */
    @SuppressLint("MissingPermission") // caller guarantees permission was granted before starting a trip
    fun start(tripStartMsOverride: Long? = null) {
        tripStartMs = tripStartMsOverride ?: System.currentTimeMillis()
        firstGyroSample = true
        smoothedGyroMagnitude = 0.0
        smoothedLinearAccelMagnitude = 0.0

        val thread = HandlerThread("RideSenseSensors").apply { start() }
        handlerThread = thread
        val bgHandler = Handler(thread.looper)
        handler = bgHandler

        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL, bgHandler)
        }
        sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL, bgHandler)
        }
        // Separate from TYPE_ACCELEROMETER above: this one has gravity removed by the
        // platform's own sensor fusion, so its magnitude reflects actual applied force
        // (hard braking / rapid acceleration / an impact) rather than a ~9.8 m/s^2
        // baseline from gravity alone. Used only for the live risk color below — the
        // raw TYPE_ACCELEROMETER stream above is still what's buffered and uploaded to
        // the backend's sensor-batch endpoint, unchanged.
        sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL, bgHandler)
        }

        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L).build()
        fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, thread.looper)
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        fusedLocationClient.removeLocationUpdates(locationCallback)
        handlerThread?.quitSafely()
        handlerThread = null
        handler = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> accelBuffer.add(
                AccelerationReading(
                    elapsedMs = elapsed(),
                    accelX = event.values[0].toDouble(),
                    accelY = event.values[1].toDouble(),
                    accelZ = event.values[2].toDouble()
                )
            )
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                val rawMagnitude = kotlin.math.sqrt(
                    event.values[0] * event.values[0] +
                        event.values[1] * event.values[1] +
                        event.values[2] * event.values[2]
                ).toDouble()
                smoothedLinearAccelMagnitude =
                    SMOOTHING_ALPHA * rawMagnitude + (1 - SMOOTHING_ALPHA) * smoothedLinearAccelMagnitude
                onLiveUpdate?.invoke(lastSpeedKmh, smoothedGyroMagnitude, smoothedLinearAccelMagnitude)
            }
            Sensor.TYPE_GYROSCOPE -> {
                gyroBuffer.add(
                    GyroscopeReading(
                        elapsedMs = elapsed(),
                        yaw = event.values[2].toDouble(),
                        pitch = event.values[1].toDouble(),
                        roll = event.values[0].toDouble(),
                        isCalibrationRef = firstGyroSample
                    )
                )
                firstGyroSample = false
                val rawMagnitude = kotlin.math.sqrt(
                    event.values[0] * event.values[0] +
                        event.values[1] * event.values[1] +
                        event.values[2] * event.values[2]
                ).toDouble()
                smoothedGyroMagnitude =
                    SMOOTHING_ALPHA * rawMagnitude + (1 - SMOOTHING_ALPHA) * smoothedGyroMagnitude
                onLiveUpdate?.invoke(lastSpeedKmh, smoothedGyroMagnitude, smoothedLinearAccelMagnitude)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    /** Last known latitude/longitude, if any location has been captured yet. */
    fun lastKnownLocation(): Pair<Double, Double>? = locationBuffer.lastOrNull()?.let { it.latitude to it.longitude }

    /** Returns everything buffered since the last call and clears the buffers. */
    fun drainSinceLastFlush(): Triple<List<LocationPoint>, List<GyroscopeReading>, List<AccelerationReading>> {
        val locations = locationBuffer.toList().also { locationBuffer.clear() }
        val gyro = gyroBuffer.toList().also { gyroBuffer.clear() }
        val accel = accelBuffer.toList().also { accelBuffer.clear() }
        return Triple(locations, gyro, accel)
    }

    fun elapsedMsNow(): Long = elapsed()
}
