package com.example.ridesense.data

import com.example.ridesense.network.ApiService
import com.example.ridesense.network.EmergencyContactRequest
import com.example.ridesense.network.EmergencyContactResponse

class EmergencyContactRepository(private val api: ApiService) {

    suspend fun list(): ApiResult<List<EmergencyContactResponse>> =
        safeApiCall { api.listEmergencyContacts() }

    suspend fun add(name: String, phone: String, relationship: String): ApiResult<EmergencyContactResponse> =
        safeApiCall { api.addEmergencyContact(EmergencyContactRequest(name, phone, relationship)) }

    suspend fun update(
        id: Int,
        name: String,
        phone: String,
        relationship: String
    ): ApiResult<EmergencyContactResponse> =
        safeApiCall { api.updateEmergencyContact(id, EmergencyContactRequest(name, phone, relationship)) }

    suspend fun delete(id: Int): ApiResult<Unit> =
        safeApiCall { api.deleteEmergencyContact(id) }
}
