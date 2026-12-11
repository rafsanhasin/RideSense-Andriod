package com.example.ridesense.ui.poi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ridesense.data.ApiResult
import com.example.ridesense.data.PoiRepository
import com.example.ridesense.network.PoiResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PoiUiState(
    val isLoading: Boolean = false,
    val nearby: List<PoiResponse> = emptyList(),
    val errorMessage: String? = null,
    val addSuccess: Boolean = false
)

class PoiViewModel(private val repository: PoiRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(PoiUiState())
    val uiState: StateFlow<PoiUiState> = _uiState.asStateFlow()

    fun loadNearby(lat: Double, lng: Double, type: String? = null) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            when (val result = repository.getNearby(lat, lng, type = type)) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    nearby = result.data
                )
                is ApiResult.Error -> _uiState.value =
                    _uiState.value.copy(isLoading = false, errorMessage = result.message)
            }
        }
    }

    fun addPoi(type: String, name: String, lat: Double, lng: Double) {
        if (name.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Name is required")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, addSuccess = false)
            when (val result = repository.addPoi(type, name, lat, lng)) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, addSuccess = true)
                    loadNearby(lat, lng)
                }
                is ApiResult.Error -> _uiState.value =
                    _uiState.value.copy(isLoading = false, errorMessage = result.message)
            }
        }
    }

    fun resetAddSuccess() {
        _uiState.value = _uiState.value.copy(addSuccess = false)
    }
}

class PoiViewModelFactory(private val repository: PoiRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return PoiViewModel(repository) as T
    }
}
