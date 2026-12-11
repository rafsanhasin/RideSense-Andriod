package com.example.ridesense.data

import android.content.Context
import android.location.Geocoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** Result of a successful forward geocode (address text -> coordinates). */
data class GeocodedLocation(val latitude: Double, val longitude: Double, val formattedAddress: String?)

/**
 * Coordinates -> human-readable address. Uses the platform's own Geocoder,
 * not tied to any map provider (works the same regardless of which map SDK
 * the app uses). Best-effort: returns null if nothing is found or the
 * device has no geocoding backend available.
 */
suspend fun reverseGeocodeAddress(context: Context, latitude: Double, longitude: Double): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            @Suppress("DEPRECATION")
            Geocoder(context, Locale.getDefault())
                .getFromLocation(latitude, longitude, 1)
                ?.firstOrNull()
                ?.getAddressLine(0)
        }.getOrNull()
    }

/**
 * Free-text address -> coordinates. Best-effort: returns null if the query
 * doesn't resolve to anything (misspelling, too vague, no geocoding backend
 * available, etc.) — callers should show a "couldn't find that address"
 * message rather than assume this always succeeds.
 */
suspend fun forwardGeocodeAddress(context: Context, query: String): GeocodedLocation? =
    withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext null
        runCatching {
            @Suppress("DEPRECATION")
            Geocoder(context, Locale.getDefault())
                .getFromLocationName(query, 1)
                ?.firstOrNull()
                ?.let { GeocodedLocation(it.latitude, it.longitude, it.getAddressLine(0)) }
        }.getOrNull()
    }
