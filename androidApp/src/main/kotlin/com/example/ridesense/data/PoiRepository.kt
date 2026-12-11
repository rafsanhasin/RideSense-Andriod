package com.example.ridesense.data

import com.example.ridesense.network.ApiService
import com.example.ridesense.network.PoiCreateRequest
import com.example.ridesense.network.PoiResponse

class PoiRepository(private val api: ApiService) {

    suspend fun addPoi(type: String, name: String, latitude: Double, longitude: Double): ApiResult<PoiResponse> =
        safeApiCall { api.addPoi(PoiCreateRequest(type, name, latitude, longitude)) }

    suspend fun getNearby(
        lat: Double,
        lng: Double,
        radiusKm: Double = 2.0,
        type: String? = null
    ): ApiResult<List<PoiResponse>> =
        safeApiCall { api.getNearbyPois(lat, lng, radiusKm, type) }
}
