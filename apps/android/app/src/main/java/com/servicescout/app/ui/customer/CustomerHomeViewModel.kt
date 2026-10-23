package com.servicescout.app.ui.customer

import com.servicescout.app.ui.util.userMessage
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.RepairRequest
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.data.repository.CustomerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CustomerHomeState(
    val categories: List<ServiceCategory> = emptyList(),
    val myRequests: List<RepairRequest> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class CustomerHomeViewModel @Inject constructor(
    private val repository: CustomerRepository
) : ViewModel() {
    private val _state = MutableStateFlow(CustomerHomeState())
    val state: StateFlow<CustomerHomeState> = _state

    init { load() }

    fun acceptProposal(bookingId: String) = act { repository.acceptProposal(bookingId) }

    fun rejectProposal(bookingId: String) = act { repository.rejectProposal(bookingId) }

    private fun act(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                load()
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = userMessage(e))
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val categories = repository.getCategories()
                val requests = repository.getMyRepairRequests()
                _state.value = _state.value.copy(categories = categories, myRequests = requests, isLoading = false)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = userMessage(e))
            }
        }
    }
}
