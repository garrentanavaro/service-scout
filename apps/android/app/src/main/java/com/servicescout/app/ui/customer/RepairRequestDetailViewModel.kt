package com.servicescout.app.ui.customer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.RepairRequest
import com.servicescout.app.data.repository.CustomerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RepairRequestDetailState(
    val request: RepairRequest? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class RepairRequestDetailViewModel @Inject constructor(
    private val repository: CustomerRepository
) : ViewModel() {
    private val _state = MutableStateFlow(RepairRequestDetailState())
    val state: StateFlow<RepairRequestDetailState> = _state

    fun load(id: String) {
        viewModelScope.launch {
            _state.value = RepairRequestDetailState(isLoading = true)
            try {
                val req = repository.getRepairRequest(id)
                _state.value = RepairRequestDetailState(request = req)
            } catch (e: Exception) {
                _state.value = RepairRequestDetailState(error = e.message)
            }
        }
    }

    fun acceptProposal(bookingId: String, requestId: String) {
        viewModelScope.launch {
            try {
                repository.acceptProposal(bookingId)
                load(requestId)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.message)
            }
        }
    }

    fun cancelBooking(bookingId: String, requestId: String) {
        viewModelScope.launch {
            try {
                repository.cancelBooking(bookingId)
                load(requestId)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.message)
            }
        }
    }

    fun cancelRequest(requestId: String) {
        viewModelScope.launch {
            try {
                repository.cancelRequest(requestId)
                load(requestId)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.message)
            }
        }
    }

    fun rejectProposal(bookingId: String, requestId: String) {
        viewModelScope.launch {
            try {
                repository.rejectProposal(bookingId)
                load(requestId)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.message)
            }
        }
    }
}
