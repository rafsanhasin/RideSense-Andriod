package com.example.ridesense.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class SignupOtpRequest(
    @Json(name = "full_name") val fullName: String,
    @Json(name = "email") val email: String
)

@JsonClass(generateAdapter = true)
data class SignupRequest(
    @Json(name = "full_name") val fullName: String,
    @Json(name = "email") val email: String,
    @Json(name = "otp") val otp: Int,
    @Json(name = "password") val password: String
)

@JsonClass(generateAdapter = true)
data class TokenRequest(
    @Json(name = "grant_type") val grantType: String,
    @Json(name = "client_id") val clientId: String,
    @Json(name = "client_secret") val clientSecret: String,
    @Json(name = "username") val username: String? = null,
    @Json(name = "password") val password: String? = null,
    @Json(name = "refresh_token") val refreshToken: String? = null,
    @Json(name = "scope") val scope: String = ""
)

@JsonClass(generateAdapter = true)
data class TokenResponse(
    @Json(name = "token_type") val tokenType: String,
    @Json(name = "expires_in") val expiresIn: Long,
    @Json(name = "access_token") val accessToken: String,
    @Json(name = "refresh_token") val refreshToken: String
)

@JsonClass(generateAdapter = true)
data class UserResponse(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val fullName: String? = null,
    @Json(name = "email") val email: String? = null,
    @Json(name = "phone") val phone: String? = null,
    @Json(name = "motorcycle_model") val motorcycleModel: String? = null,
    @Json(name = "gender") val gender: String? = null,
    @Json(name = "date_of_birth") val dateOfBirth: String? = null,
    @Json(name = "profile_photo_url") val profilePhotoUrl: String? = null,
    @Json(name = "location_sharing_enabled") val locationSharingEnabled: Int? = null,
    @Json(name = "profile_completed") val profileCompleted: Int? = null,
    @Json(name = "total_trips") val totalTrips: Int? = null,
    @Json(name = "global_rating") val globalRating: Double? = null
) {
    /**
     * Prefers the backend's explicit `profile_completed` flag when present —
     * that's the authoritative source. Falls back to checking the individual
     * required fields only if the backend response doesn't include the flag
     * at all (e.g. an older API version).
     */
    fun isProfileComplete(): Boolean {
        profileCompleted?.let { return it == 1 }
        return !phone.isNullOrBlank() &&
            !motorcycleModel.isNullOrBlank() &&
            !gender.isNullOrBlank() &&
            !dateOfBirth.isNullOrBlank()
    }
}

@JsonClass(generateAdapter = true)
data class UpdateUserRequest(
    @Json(name = "full_name") val fullName: String? = null,
    @Json(name = "phone") val phone: String? = null,
    @Json(name = "motorcycle_model") val motorcycleModel: String? = null,
    @Json(name = "gender") val gender: String? = null,
    @Json(name = "date_of_birth") val dateOfBirth: String? = null,
    @Json(name = "profile_photo_url") val profilePhotoUrl: String? = null,
    @Json(name = "location_sharing_enabled") val locationSharingEnabled: Int? = null
)

/** Generic shape for surfacing backend error messages in the UI. */
@JsonClass(generateAdapter = true)
data class ApiErrorResponse(
    @Json(name = "message") val message: String? = null,
    @Json(name = "error") val error: String? = null,
    @Json(name = "error_description") val errorDescription: String? = null
)
