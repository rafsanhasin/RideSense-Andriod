package com.example.ridesense.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class TripCreateRequest(
    @Json(name = "start_lat") val startLat: Double,
    @Json(name = "start_lng") val startLng: Double,
    @Json(name = "dest_lat") val destLat: Double,
    @Json(name = "dest_lng") val destLng: Double
)

@JsonClass(generateAdapter = true)
data class TripResponse(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "start_lat") val startLat: Double? = null,
    @Json(name = "start_lng") val startLng: Double? = null,
    @Json(name = "dest_lat") val destLat: Double? = null,
    @Json(name = "dest_lng") val destLng: Double? = null,
    @Json(name = "created_at") val createdAt: String? = null,
    @Json(name = "score") val score: Double? = null,
    @Json(name = "distance_km") val distanceKm: Double? = null
)

@JsonClass(generateAdapter = true)
data class TripCompleteRequest(
    @Json(name = "dest_lat") val destLat: Double,
    @Json(name = "dest_lng") val destLng: Double,
    @Json(name = "dest_address") val destAddress: String? = null
)

// --- Sensor batch payload ---

@JsonClass(generateAdapter = true)
data class LocationPoint(
    @Json(name = "elapsed_ms") val elapsedMs: Long,
    @Json(name = "recorded_at") val recordedAt: String,
    @Json(name = "latitude") val latitude: Double,
    @Json(name = "longitude") val longitude: Double,
    @Json(name = "speed_kmh") val speedKmh: Double,
    @Json(name = "bearing") val bearing: Double,
    @Json(name = "accuracy_m") val accuracyM: Double
)

@JsonClass(generateAdapter = true)
data class GyroscopeReading(
    @Json(name = "elapsed_ms") val elapsedMs: Long,
    @Json(name = "yaw") val yaw: Double,
    @Json(name = "pitch") val pitch: Double,
    @Json(name = "roll") val roll: Double,
    @Json(name = "is_calibration_ref") val isCalibrationRef: Boolean
)

@JsonClass(generateAdapter = true)
data class AccelerationReading(
    @Json(name = "elapsed_ms") val elapsedMs: Long,
    @Json(name = "accel_x") val accelX: Double,
    @Json(name = "accel_y") val accelY: Double,
    @Json(name = "accel_z") val accelZ: Double
)

@JsonClass(generateAdapter = true)
data class TripEvent(
    @Json(name = "event_type") val eventType: String,
    @Json(name = "elapsed_ms") val elapsedMs: Long,
    @Json(name = "severity") val severity: Double
)

@JsonClass(generateAdapter = true)
data class SensorBatchRequest(
    @Json(name = "location_points") val locationPoints: List<LocationPoint>,
    @Json(name = "gyroscope_readings") val gyroscopeReadings: List<GyroscopeReading>,
    @Json(name = "acceleration_readings") val accelerationReadings: List<AccelerationReading>,
    @Json(name = "events") val events: List<TripEvent> = emptyList()
)

// --- Accident alerts ---

@JsonClass(generateAdapter = true)
data class AccidentAlertRequest(
    @Json(name = "elapsed_ms") val elapsedMs: Long,
    @Json(name = "latitude") val latitude: Double,
    @Json(name = "longitude") val longitude: Double,
    @Json(name = "trigger_reason") val triggerReason: String
)

@JsonClass(generateAdapter = true)
data class AccidentAlertUpdateRequest(
    @Json(name = "status") val status: String,
    @Json(name = "contacted_emergency_contact_id") val contactedEmergencyContactId: Int? = null
)

@JsonClass(generateAdapter = true)
data class AccidentAlertResponse(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "trip_id") val tripId: Int? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "trigger_reason") val triggerReason: String? = null,
    @Json(name = "latitude") val latitude: Double? = null,
    @Json(name = "longitude") val longitude: Double? = null
)

// --- Config thresholds (fetched, not yet used for detection logic) ---

@JsonClass(generateAdapter = true)
data class ThresholdsResponse(
    @Json(name = "hard_brake_threshold") val hardBrakeThreshold: Double? = null,
    @Json(name = "moderate_accel_threshold") val moderateAccelThreshold: Double? = null,
    @Json(name = "accident_g_force_threshold") val accidentGForceThreshold: Double? = null
)
