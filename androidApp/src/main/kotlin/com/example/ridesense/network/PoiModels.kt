package com.example.ridesense.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class PoiCreateRequest(
    @Json(name = "type") val type: String,
    @Json(name = "name") val name: String,
    @Json(name = "latitude") val latitude: Double,
    @Json(name = "longitude") val longitude: Double
)

@JsonClass(generateAdapter = true)
data class PoiResponse(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "type") val type: String? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "latitude") val latitude: Double? = null,
    @Json(name = "longitude") val longitude: Double? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "source") val source: String? = null
)

/** Common POI types offered in the "Add POI" picker. Free text also accepted by the backend. */
object PoiTypes {
    val OPTIONS = listOf("fuel", "mechanic", "hospital", "police", "parking", "rest_stop")
}
