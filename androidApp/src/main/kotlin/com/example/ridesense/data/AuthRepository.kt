package com.example.ridesense.data

import com.example.ridesense.Constants
import com.example.ridesense.network.ApiService
import com.example.ridesense.network.SignupOtpRequest
import com.example.ridesense.network.SignupRequest
import com.example.ridesense.network.TokenRequest
import com.example.ridesense.network.UpdateUserRequest
import com.example.ridesense.network.UserResponse
import kotlinx.coroutines.withTimeoutOrNull

class AuthRepository(
    private val api: ApiService,
    private val tokenManager: TokenManager
) {
    suspend fun sendSignupOtp(fullName: String, email: String): ApiResult<Unit> =
        safeApiCall { api.sendSignupOtp(SignupOtpRequest(fullName, email)) }

    suspend fun verifySignupOtp(
        fullName: String,
        email: String,
        otp: Int,
        password: String
    ): ApiResult<Unit> =
        safeApiCall { api.signup(SignupRequest(fullName, email, otp, password)) }

    /** Password-grant login. Stores tokens on success. */
    suspend fun login(email: String, password: String): ApiResult<Unit> {
        val result = safeApiCall {
            api.getToken(
                TokenRequest(
                    grantType = "password",
                    clientId = Constants.OAUTH_CLIENT_ID,
                    clientSecret = Constants.OAUTH_CLIENT_SECRET,
                    username = email,
                    password = password
                )
            )
        }
        return when (result) {
            is ApiResult.Success -> {
                tokenManager.saveTokens(result.data.accessToken, result.data.refreshToken)
                ApiResult.Success(Unit)
            }
            is ApiResult.Error -> result
        }
    }

    suspend fun refreshToken(): ApiResult<Unit> {
        val refresh = tokenManager.getRefreshToken() ?: return ApiResult.Error("No refresh token")
        val result = safeApiCall {
            api.getToken(
                TokenRequest(
                    grantType = "refresh_token",
                    clientId = Constants.OAUTH_CLIENT_ID,
                    clientSecret = Constants.OAUTH_CLIENT_SECRET,
                    refreshToken = refresh
                )
            )
        }
        return when (result) {
            is ApiResult.Success -> {
                tokenManager.saveTokens(result.data.accessToken, result.data.refreshToken)
                ApiResult.Success(Unit)
            }
            is ApiResult.Error -> result
        }
    }

    suspend fun fetchProfile(): ApiResult<UserResponse> = safeApiCall { api.getUser() }

    suspend fun updateProfile(body: UpdateUserRequest): ApiResult<UserResponse> =
        safeApiCall { api.updateUser(body) }

    /**
     * Revokes the token server-side (POST api/logout, which needs the Bearer
     * token — so it must run *before* the local token is cleared), then wipes
     * local tokens no matter what. The server call is time-boxed so a slow or
     * sleeping server can't leave the user stuck on the profile screen.
     */
    suspend fun logout(): ApiResult<Unit> {
        val result = withTimeoutOrNull(8_000) { safeApiCall { api.logout() } }
            ?: ApiResult.Error("Logout request timed out")
        tokenManager.clear()
        return result
    }
}
