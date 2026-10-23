package com.servicescout.app.ui.technician

import com.servicescout.app.ui.util.userMessage
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.TechnicianBooking
import com.servicescout.app.data.repository.TechnicianRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RequestListState(
    val bookings: List<TechnicianBooking> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class RequestListViewModel @Inject constructor(
    private val repository: TechnicianRepository
) : ViewModel() {
    private val _state = MutableStateFlow(RequestListState())
    val state: StateFlow<RequestListState> = _state

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = RequestListState(isLoading = true)
            try {
                val all = repository.getBookings()
                _state.value = RequestListState(bookings = all.filter { it.status == "PENDING_ACCEPTANCE" })
            } catch (e: Exception) {
                _state.value = RequestListState(error = userMessage(e))
            }
        }
    }
}
