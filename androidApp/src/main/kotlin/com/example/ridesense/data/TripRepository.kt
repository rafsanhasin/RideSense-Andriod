package com.example.ridesense.data

import com.example.ridesense.network.AccidentAlertRequest
import com.example.ridesense.network.AccidentAlertResponse
import com.example.ridesense.network.ApiService
import com.example.ridesense.network.SensorBatchRequest
import com.example.ridesense.network.ThresholdsResponse
import com.example.ridesense.network.TripCompleteRequest
import com.example.ridesense.network.TripCreateRequest
import com.example.ridesense.network.TripResponse

class TripRepository(private val api: ApiService) {

    suspend fun createTrip(
        startLat: Double,
        startLng: Double,
        destLat: Double,
        destLng: Double
    ): ApiResult<TripResponse> =
        safeApiCall { api.createTrip(TripCreateRequest(startLat, startLng, destLat, destLng)) }

    suspend fun completeTrip(
        tripId: Int,
        destLat: Double,
        destLng: Double,
        destAddress: String?
    ): ApiResult<TripResponse> =
        safeApiCall { api.completeTrip(tripId, TripCompleteRequest(destLat, destLng, destAddress)) }

    suspend fun getAllTrips(): ApiResult<List<TripResponse>> =
        safeApiCall { api.getAllTrips() }

    suspend fun getTrip(id: Int): ApiResult<TripResponse> =
        safeApiCall { api.getTrip(id) }

    suspend fun sendSensorBatch(tripId: Int, batch: SensorBatchRequest): ApiResult<Unit> =
        safeApiCall { api.sendSensorBatch(tripId, batch) }

    suspend fun reportAccident(
        tripId: Int,
        elapsedMs: Long,
        latitude: Double,
        longitude: Double,
        triggerReason: String = "manual"
    ): ApiResult<AccidentAlertResponse> =
        safeApiCall {
            api.createAccidentAlert(tripId, AccidentAlertRequest(elapsedMs, latitude, longitude, triggerReason))
        }

    suspend fun getThresholds(): ApiResult<ThresholdsResponse> =
        safeApiCall { api.getThresholds() }
}
