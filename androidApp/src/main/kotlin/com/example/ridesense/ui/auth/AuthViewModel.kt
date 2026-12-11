package com.example.ridesense.ui.auth

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ridesense.data.ApiResult
import com.example.ridesense.data.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val success: Boolean = false
)

class AuthViewModel(private val repository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    // Held in memory only between the Signup screen and the OTP screen —
    // never persisted, never put in a nav route argument.
    private var pendingPassword: String = ""

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    fun resetSuccess() {
        _uiState.value = _uiState.value.copy(success = false)
    }

    fun sendSignupOtp(fullName: String, email: String, password: String) {
        if (fullName.isBlank() || email.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Full name and email are required")
            return
        }
        if (password.length < 6) {
            _uiState.value = _uiState.value.copy(errorMessage = "Password must be at least 6 characters")
            return
        }
        pendingPassword = password
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            when (val result = repository.sendSignupOtp(fullName, email)) {
                is ApiResult.Success -> _uiState.value = AuthUiState(success = true)
                is ApiResult.Error -> _uiState.value = AuthUiState(errorMessage = result.message)
            }
        }
    }

    /** Re-sends the OTP using the password already captured on the Signup screen. */
    fun resendSignupOtp(fullName: String, email: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            when (val result = repository.sendSignupOtp(fullName, email)) {
                is ApiResult.Success -> _uiState.value = AuthUiState(errorMessage = "OTP resent")
                is ApiResult.Error -> _uiState.value = AuthUiState(errorMessage = result.message)
            }
        }
    }

    fun verifyOtpAndSignup(fullName: String, email: String, otp: String) {
        val otpInt = otp.toIntOrNull()
        if (otpInt == null) {
            _uiState.value = _uiState.value.copy(errorMessage = "Enter a valid OTP")
            return
        }
        val password = pendingPassword
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            when (val signupResult = repository.verifySignupOtp(fullName, email, otpInt, password)) {
                is ApiResult.Error -> {
                    _uiState.value = AuthUiState(errorMessage = signupResult.message)
                    return@launch
                }
                is ApiResult.Success -> {
                    // Auto-login right after successful signup.
                    when (val loginResult = repository.login(email, password)) {
                        is ApiResult.Success -> _uiState.value = AuthUiState(success = true)
                        is ApiResult.Error -> {
                            // Signup worked but auto-login failed; send them to manual login.
                            _uiState.value = AuthUiState(
                                errorMessage = "Account created. Please log in (${loginResult.message})"
                            )
                        }
                    }
                }
            }
        }
    }

    fun login(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Email and password are required")
            return
        }
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            when (val result = repository.login(email, password)) {
                is ApiResult.Success -> _uiState.value = AuthUiState(success = true)
                is ApiResult.Error -> _uiState.value = AuthUiState(errorMessage = result.message)
            }
        }
    }

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            val result = repository.logout() // local tokens are cleared regardless of the network result
            if (result is ApiResult.Error) {
                Log.w("RideSenseAuth", "Server-side logout failed (signed out locally anyway): ${result.message}")
            }
            _uiState.value = AuthUiState()
            onDone()
        }
    }
}

class AuthViewModelFactory(private val repository: AuthRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return AuthViewModel(repository) as T
    }
}
