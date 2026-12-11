package com.example.ridesense.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GroupCreateRequest(
    @Json(name = "name") val name: String
)

@JsonClass(generateAdapter = true)
data class GroupResponse(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "owner_id") val ownerId: Int? = null
)

@JsonClass(generateAdapter = true)
data class GroupInviteRequest(
    @Json(name = "user_id") val userId: Int? = null,
    @Json(name = "phone") val phone: String? = null
)

@JsonClass(generateAdapter = true)
data class GroupRespondRequest(
    @Json(name = "status") val status: String // "accepted" or "declined"
)

@JsonClass(generateAdapter = true)
data class GroupMemberResponse(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "user_id") val userId: Int? = null,
    @Json(name = "full_name") val fullName: String? = null,
    @Json(name = "phone") val phone: String? = null,
    @Json(name = "status") val status: String? = null
)
