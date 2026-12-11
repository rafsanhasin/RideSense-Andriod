package com.example.ridesense.ui.contacts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ridesense.data.ApiResult
import com.example.ridesense.data.EmergencyContactRepository
import com.example.ridesense.network.EmergencyContactResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EmergencyContactsUiState(
    val isLoading: Boolean = false,
    val contacts: List<EmergencyContactResponse> = emptyList(),
    val errorMessage: String? = null
)

class EmergencyContactViewModel(private val repository: EmergencyContactRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(EmergencyContactsUiState())
    val uiState: StateFlow<EmergencyContactsUiState> = _uiState.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            when (val result = repository.list()) {
                is ApiResult.Success -> _uiState.value = EmergencyContactsUiState(contacts = result.data)
                is ApiResult.Error -> _uiState.value =
                    _uiState.value.copy(isLoading = false, errorMessage = result.message)
            }
        }
    }

    fun add(name: String, phone: String, relationship: String) {
        if (name.isBlank() || phone.isBlank() || relationship.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "All fields are required")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            when (val result = repository.add(name, phone, relationship)) {
                is ApiResult.Success -> load()
                is ApiResult.Error -> _uiState.value =
                    _uiState.value.copy(isLoading = false, errorMessage = result.message)
            }
        }
    }

    fun delete(id: Int) {
        viewModelScope.launch {
            when (val result = repository.delete(id)) {
                is ApiResult.Success -> load()
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(errorMessage = result.message)
            }
        }
    }
}

class EmergencyContactViewModelFactory(
    private val repository: EmergencyContactRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return EmergencyContactViewModel(repository) as T
    }
}
