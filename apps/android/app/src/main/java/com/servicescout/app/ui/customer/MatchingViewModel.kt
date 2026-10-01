package com.servicescout.app.ui.customer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.RepairRequest
import com.servicescout.app.data.model.TechnicianMatch
import com.servicescout.app.data.repository.CustomerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class MatchingState {
    object Loading : MatchingState()
    data class Success(val matches: List<TechnicianMatch>) : MatchingState()
    data class Error(val message: String) : MatchingState()
}

@HiltViewModel
class MatchingViewModel @Inject constructor(
    private val repository: CustomerRepository
) : ViewModel() {
    private val _state = MutableStateFlow<MatchingState>(MatchingState.Loading)
    val state: StateFlow<MatchingState> = _state

    private val _request = MutableStateFlow<RepairRequest?>(null)
    val request: StateFlow<RepairRequest?> = _request

    fun loadMatches(requestId: String) {
        viewModelScope.launch {
            try {
                _request.value = repository.getRepairRequest(requestId)
            } catch (_: Exception) {
                // Quote is optional on the processing screen
            }
        }
        viewModelScope.launch {
            _state.value = MatchingState.Loading
            try {
                val matches = repository.getMatches(requestId)
                _state.value = MatchingState.Success(matches)
            } catch (e: Exception) {
                _state.value = MatchingState.Error(e.message ?: "Failed to load matches")
            }
        }
    }
}
