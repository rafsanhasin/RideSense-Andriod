package com.example.ridesense.ui.trip

import androidx.compose.ui.graphics.Color

enum class RiskLevel { SAFE, WARNING, RISKY }

/**
 * Placeholder thresholds for a simple, self-contained risk heuristic based
 * on three live signals:
 *  - speed (km/h, from GPS)
 *  - gyroscope angular-velocity magnitude (rad/s), EXPONENTIALLY SMOOTHED
 *    in SensorDataCollector — sharp, *sustained* turns/swerving, not a
 *    single noisy sample from road vibration
 *  - linear-acceleration magnitude (m/s^2, gravity already removed by the
 *    platform), also smoothed — hard braking, rapid acceleration, or an
 *    impact, again sustained rather than momentary
 *
 * Moderated from an earlier pass that compared raw, unsmoothed single
 * samples against much tighter numbers — that combination was the real
 * cause of "too sensitive": ordinary handlebar vibration could spike a raw
 * instantaneous gyro/accel reading well past a tight threshold on its own.
 * Smoothing (see SMOOTHING_ALPHA in SensorDataCollector.kt) requires a
 * reading to be sustained, and these thresholds were raised to match.
 *
 * Still NOT a validated crash-detection model — real motion-based
 * detection needs calibration against actual ride data. Two knobs, both
 * app-side only right now:
 *  - the numbers below (immediate, no backend involved)
 *  - SMOOTHING_ALPHA in SensorDataCollector.kt (lower = calmer)
 * The backend's GET /api/config/thresholds exists (TripRepository.getThresholds())
 * but isn't wired into this calculation — its field names were never
 * confirmed against a real response, the same class of mistake that broke
 * /user and /pois/nearby earlier, so it isn't trusted blind here. Share a
 * real response from that endpoint and it can be wired in properly.
 */
object RiskThresholds {
    const val SPEED_WARNING_KMH = 60.0
    const val SPEED_RISKY_KMH = 90.0
    const val GYRO_WARNING_RAD_S = 2.5
    const val GYRO_RISKY_RAD_S = 5.0
    const val ACCEL_WARNING_MPS2 = 4.0
    const val ACCEL_RISKY_MPS2 = 8.0
}

fun classifyRisk(speedKmh: Double, gyroMagnitude: Double, linearAccelMagnitude: Double): RiskLevel = when {
    speedKmh >= RiskThresholds.SPEED_RISKY_KMH ||
        gyroMagnitude >= RiskThresholds.GYRO_RISKY_RAD_S ||
        linearAccelMagnitude >= RiskThresholds.ACCEL_RISKY_MPS2 ->
        RiskLevel.RISKY
    speedKmh >= RiskThresholds.SPEED_WARNING_KMH ||
        gyroMagnitude >= RiskThresholds.GYRO_WARNING_RAD_S ||
        linearAccelMagnitude >= RiskThresholds.ACCEL_WARNING_MPS2 ->
        RiskLevel.WARNING
    else -> RiskLevel.SAFE
}

/** Strong color — used for the speed gauge ring and status text. */
fun RiskLevel.accentColor(): Color = when (this) {
    RiskLevel.SAFE -> Color(0xFF2E7D32)
    RiskLevel.WARNING -> Color(0xFFF9A825)
    RiskLevel.RISKY -> Color(0xFFC62828)
}

/** Soft tint — used for the full-screen background so text stays readable. */
fun RiskLevel.backgroundTint(): Color = when (this) {
    RiskLevel.SAFE -> Color(0xFFE8F5E9)
    RiskLevel.WARNING -> Color(0xFFFFF8E1)
    RiskLevel.RISKY -> Color(0xFFFFEBEE)
}

fun RiskLevel.label(): String = when (this) {
    RiskLevel.SAFE -> "Safe"
    RiskLevel.WARNING -> "Moderate risk"
    RiskLevel.RISKY -> "High risk"
}
