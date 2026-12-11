package com.example.ridesense.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {

    // NOTE: Every endpoint below is namespaced under "api/", matching the
    // confirmed route `.../public/api/trips/1`. oauth/token is the one
    // exception — Passport registers it outside the api group.

    @POST("api/signup-otp")
    suspend fun sendSignupOtp(@Body body: SignupOtpRequest): Response<Unit>

    @POST("api/signup")
    suspend fun signup(@Body body: SignupRequest): Response<Unit>

    @POST("oauth/token")
    suspend fun getToken(@Body body: TokenRequest): Response<TokenResponse>

    @GET("api/user")
    suspend fun getUser(): Response<UserResponse>

    @PATCH("api/user")
    suspend fun updateUser(@Body body: UpdateUserRequest): Response<UserResponse>

    @POST("api/logout")
    suspend fun logout(): Response<Unit>

    // --- Emergency contacts ---

    @POST("api/emergency-contacts")
    suspend fun addEmergencyContact(@Body body: EmergencyContactRequest): Response<EmergencyContactResponse>

    @GET("api/emergency-contacts")
    suspend fun listEmergencyContacts(): Response<List<EmergencyContactResponse>>

    @PATCH("api/emergency-contacts/{id}")
    suspend fun updateEmergencyContact(
        @Path("id") id: Int,
        @Body body: EmergencyContactRequest
    ): Response<EmergencyContactResponse>

    @DELETE("api/emergency-contacts/{id}")
    suspend fun deleteEmergencyContact(@Path("id") id: Int): Response<Unit>

    // --- Config ---

    @GET("api/config/thresholds")
    suspend fun getThresholds(): Response<ThresholdsResponse>

    // --- Trips ---

    @POST("api/trips")
    suspend fun createTrip(@Body body: TripCreateRequest): Response<TripResponse>

    @GET("api/trips")
    suspend fun getAllTrips(): Response<List<TripResponse>>

    @GET("api/trips/{id}")
    suspend fun getTrip(@Path("id") id: Int): Response<TripResponse>

    /** Marks a trip complete by recording where it actually ended. */
    @PATCH("api/trips/{id}")
    suspend fun completeTrip(@Path("id") id: Int, @Body body: TripCompleteRequest): Response<TripResponse>

    @POST("api/trips/{id}/sensor-batch")
    suspend fun sendSensorBatch(@Path("id") tripId: Int, @Body body: SensorBatchRequest): Response<Unit>

    @POST("api/trips/{id}/accident-alerts")
    suspend fun createAccidentAlert(
        @Path("id") tripId: Int,
        @Body body: AccidentAlertRequest
    ): Response<AccidentAlertResponse>

    @PATCH("api/accident-alerts/{id}")
    suspend fun updateAccidentAlert(
        @Path("id") id: Int,
        @Body body: AccidentAlertUpdateRequest
    ): Response<AccidentAlertResponse>

    @GET("api/accident-alerts/{id}")
    suspend fun getAccidentAlert(@Path("id") id: Int): Response<AccidentAlertResponse>

    // --- POIs ---

    @POST("api/pois")
    suspend fun addPoi(@Body body: PoiCreateRequest): Response<PoiResponse>

    @GET("api/pois/nearby")
    suspend fun getNearbyPois(
        @Query("lat") lat: Double,
        @Query("lng") lng: Double,
        @Query("radius") radiusKm: Double,
        @Query("type") type: String? = null
    ): Response<List<PoiResponse>>

    // --- Groups ---

    @POST("api/groups")
    suspend fun createGroup(@Body body: GroupCreateRequest): Response<GroupResponse>

    @GET("api/groups")
    suspend fun getAllGroups(): Response<List<GroupResponse>>

    @POST("api/groups/{id}/invite")
    suspend fun inviteToGroup(@Path("id") groupId: Int, @Body body: GroupInviteRequest): Response<Unit>

    @PATCH("api/groups/{id}/respond")
    suspend fun respondToGroupInvite(
        @Path("id") groupId: Int,
        @Body body: GroupRespondRequest
    ): Response<Unit>

    @GET("api/groups/{id}/members")
    suspend fun getGroupMembers(@Path("id") groupId: Int): Response<List<GroupMemberResponse>>

    @DELETE("api/groups/{id}/leave")
    suspend fun leaveGroup(@Path("id") groupId: Int): Response<Unit>
}
