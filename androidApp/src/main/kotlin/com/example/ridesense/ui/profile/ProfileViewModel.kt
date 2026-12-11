package com.example.ridesense.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ridesense.data.ApiResult
import com.example.ridesense.data.AuthRepository
import com.example.ridesense.network.UpdateUserRequest
import com.example.ridesense.network.UserResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ProfileUiState(
    val isLoading: Boolean = false,
    val user: UserResponse? = null,
    val errorMessage: String? = null,
    val saveSuccess: Boolean = false,
    /** Null while unknown (still loading the first profile fetch). */
    val isProfileComplete: Boolean? = null
)

class ProfileViewModel(private val repository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    fun loadProfile() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, saveSuccess = false)
            when (val result = repository.fetchProfile()) {
                is ApiResult.Success -> _uiState.value = ProfileUiState(
                    user = result.data,
                    isProfileComplete = result.data.isProfileComplete()
                )
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = result.message
                )
            }
        }
    }

    /** Onboarding: the phone number is entered here, once. */
    fun completeProfile(phone: String, motorcycleModel: String, gender: String, dateOfBirth: String) {
        if (phone.isBlank() || motorcycleModel.isBlank() || gender.isBlank() || dateOfBirth.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "All fields are required to continue")
            return
        }
        submit(
            UpdateUserRequest(
                phone = phone,
                motorcycleModel = motorcycleModel,
                gender = gender,
                dateOfBirth = dateOfBirth
            )
        )
    }

    /**
     * Profile screen edits. Phone is deliberately NOT sent: it's read-only after
     * onboarding, and a null field is omitted from the JSON body entirely.
     */
    fun updateProfile(motorcycleModel: String, gender: String, dateOfBirth: String) {
        if (motorcycleModel.isBlank() || gender.isBlank() || dateOfBirth.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Motorcycle model, gender and date of birth are required")
            return
        }
        submit(
            UpdateUserRequest(
                motorcycleModel = motorcycleModel,
                gender = gender,
                dateOfBirth = dateOfBirth
            )
        )
    }

    private fun submit(body: UpdateUserRequest) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, saveSuccess = false)
            when (val result = repository.updateProfile(body)) {
                is ApiResult.Success -> {
                    // PATCH responses can be partial, so re-read the canonical profile
                    // and let the UI reflect what the server actually has.
                    val fresh = (repository.fetchProfile() as? ApiResult.Success)?.data ?: result.data
                    _uiState.value = ProfileUiState(
                        user = fresh,
                        isProfileComplete = fresh.isProfileComplete(),
                        saveSuccess = true
                    )
                }
                is ApiResult.Error -> _uiState.value =
                    _uiState.value.copy(isLoading = false, errorMessage = result.message)
            }
        }
    }
}

class ProfileViewModelFactory(private val repository: AuthRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return ProfileViewModel(repository) as T
    }
}
