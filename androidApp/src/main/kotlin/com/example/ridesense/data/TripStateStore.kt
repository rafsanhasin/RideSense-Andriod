package com.example.ridesense.data

import android.content.Context
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.tripDataStore by preferencesDataStore(name = "ridesense_active_trip")

data class PersistedTrip(
    val tripId: Int,
    val plannedDestLat: Double,
    val plannedDestLng: Double,
    val startedAtEpochMs: Long
)

/**
 * Persists which trip (if any) is currently active, so the app can resume
 * straight into the Active Trip screen after a back-press, app restart, or
 * even process death — instead of letting the rider start a second trip
 * while the first was never ended. Cleared only when a trip genuinely ends
 * locally (via TripViewModel.endTrip), regardless of whether the backend
 * completion sync itself succeeds — ending is a local decision; sync
 * failure is a separate, already-surfaced concern.
 */
class TripStateStore(private val context: Context) {
    private val tripIdKey = intPreferencesKey("active_trip_id")
    private val destLatKey = doublePreferencesKey("active_trip_dest_lat")
    private val destLngKey = doublePreferencesKey("active_trip_dest_lng")
    private val startedAtKey = longPreferencesKey("active_trip_started_at")

    suspend fun save(tripId: Int, destLat: Double, destLng: Double, startedAtEpochMs: Long) {
        context.tripDataStore.edit { prefs ->
            prefs[tripIdKey] = tripId
            prefs[destLatKey] = destLat
            prefs[destLngKey] = destLng
            prefs[startedAtKey] = startedAtEpochMs
        }
    }

    suspend fun get(): PersistedTrip? {
        val prefs = context.tripDataStore.data.first()
        val tripId = prefs[tripIdKey] ?: return null
        val destLat = prefs[destLatKey] ?: return null
        val destLng = prefs[destLngKey] ?: return null
        val startedAt = prefs[startedAtKey] ?: return null
        return PersistedTrip(tripId, destLat, destLng, startedAt)
    }

    suspend fun clear() {
        context.tripDataStore.edit { it.clear() }
    }
}
