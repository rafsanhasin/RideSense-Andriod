package com.example.ridesense.ui.groups

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ridesense.data.ApiResult
import com.example.ridesense.data.GroupRepository
import com.example.ridesense.network.GroupMemberResponse
import com.example.ridesense.network.GroupResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class GroupsUiState(
    val isLoading: Boolean = false,
    val groups: List<GroupResponse> = emptyList(),
    val selectedGroupMembers: List<GroupMemberResponse> = emptyList(),
    val selectedGroupId: Int? = null,
    val errorMessage: String? = null
)

class GroupViewModel(private val repository: GroupRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(GroupsUiState())
    val uiState: StateFlow<GroupsUiState> = _uiState.asStateFlow()

    fun loadGroups() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            when (val result = repository.getAllGroups()) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(isLoading = false, groups = result.data)
                is ApiResult.Error -> _uiState.value =
                    _uiState.value.copy(isLoading = false, errorMessage = result.message)
            }
        }
    }

    fun createGroup(name: String) {
        if (name.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Group name is required")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            when (val result = repository.createGroup(name)) {
                is ApiResult.Success -> loadGroups()
                is ApiResult.Error -> _uiState.value =
                    _uiState.value.copy(isLoading = false, errorMessage = result.message)
            }
        }
    }

    fun invite(groupId: Int, phone: String) {
        viewModelScope.launch {
            when (val result = repository.invite(groupId, userId = null, phone = phone)) {
                is ApiResult.Success -> viewMembers(groupId)
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(errorMessage = result.message)
            }
        }
    }

    fun viewMembers(groupId: Int) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(selectedGroupId = groupId, isLoading = true)
            when (val result = repository.getMembers(groupId)) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    selectedGroupMembers = result.data
                )
                is ApiResult.Error -> _uiState.value =
                    _uiState.value.copy(isLoading = false, errorMessage = result.message)
            }
        }
    }

    fun leaveGroup(groupId: Int) {
        viewModelScope.launch {
            when (val result = repository.leave(groupId)) {
                is ApiResult.Success -> loadGroups()
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(errorMessage = result.message)
            }
        }
    }
}

class GroupViewModelFactory(private val repository: GroupRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return GroupViewModel(repository) as T
    }
}
