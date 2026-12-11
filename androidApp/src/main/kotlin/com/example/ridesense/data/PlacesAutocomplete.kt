package com.example.ridesense.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class AddressSuggestion(
    val label: String,
    val latitude: Double,
    val longitude: Double
)

// A plain, separate client — deliberately NOT the app's main OkHttpClient from
// NetworkModule, since that one attaches this app's Bearer token and expects
// this app's response envelope. Photon is an unrelated public host.
private val photonClient = OkHttpClient()

/**
 * Address autocomplete via Photon (photon.komoot.io) — a free, open-source
 * geocoder built on OpenStreetMap data, no API key, no account. Chosen
 * deliberately over Nominatim: Nominatim's usage policy explicitly forbids
 * client-side autocomplete ("you must not implement such a service on the
 * client side using the API"); Photon is the policy-compliant alternative,
 * purpose-built for search-as-you-type.
 *
 * Please keep this light per Photon's fair-use terms — the caller
 * (TripSetupScreen) debounces so this fires well under once per keystroke,
 * not on every character typed.
 */
suspend fun fetchAddressSuggestions(
    query: String,
    biasLat: Double? = null,
    biasLng: Double? = null,
    limit: Int = 5
): List<AddressSuggestion> = withContext(Dispatchers.IO) {
    if (query.isBlank()) return@withContext emptyList()

    runCatching {
        val urlBuilder = "https://photon.komoot.io/api/".toHttpUrl().newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("limit", limit.toString())
        if (biasLat != null && biasLng != null) {
            urlBuilder.addQueryParameter("lat", biasLat.toString())
            urlBuilder.addQueryParameter("lon", biasLng.toString())
        }
        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("User-Agent", "RideSense-Android")
            .build()

        photonClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                emptyList()
            } else {
                val body = response.body?.string()
                val features = body?.let { JSONObject(it).optJSONArray("features") }
                if (features == null) {
                    emptyList()
                } else {
                    (0 until features.length()).mapNotNull { i ->
                        val feature = features.getJSONObject(i)
                        val coords = feature.optJSONObject("geometry")?.optJSONArray("coordinates")
                        if (coords == null || coords.length() < 2) {
                            null
                        } else {
                            // GeoJSON order is [longitude, latitude].
                            val lon = coords.getDouble(0)
                            val lat = coords.getDouble(1)
                            val label = buildLabel(feature.optJSONObject("properties"))
                            if (label.isBlank()) null else AddressSuggestion(label, lat, lon)
                        }
                    }
                }
            }
        }
    }.getOrElse { emptyList() }
}

private fun buildLabel(props: JSONObject?): String {
    if (props == null) return ""
    return listOfNotNull(
        props.optString("name").takeIf { it.isNotBlank() },
        props.optString("street").takeIf { it.isNotBlank() },
        props.optString("city").takeIf { it.isNotBlank() },
        props.optString("state").takeIf { it.isNotBlank() },
        props.optString("country").takeIf { it.isNotBlank() }
    ).distinct().joinToString(", ")
}
