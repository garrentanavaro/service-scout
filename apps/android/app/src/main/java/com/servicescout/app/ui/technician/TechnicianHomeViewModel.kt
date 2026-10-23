package com.servicescout.app.ui.technician

import com.servicescout.app.ui.util.userMessage
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.TechnicianBooking
import com.servicescout.app.data.model.TechnicianProfile
import com.servicescout.app.data.repository.TechnicianRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TechnicianHomeState(
    val profile: TechnicianProfile? = null,
    val bookings: List<TechnicianBooking> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val isTogglingAvailability: Boolean = false,
    val isActing: Boolean = false,
    val actionError: String? = null
)

@HiltViewModel
class TechnicianHomeViewModel @Inject constructor(
    private val repository: TechnicianRepository
) : ViewModel() {
    private val _state = MutableStateFlow(TechnicianHomeState())
    val state: StateFlow<TechnicianHomeState> = _state

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = TechnicianHomeState(isLoading = true)
            try {
                val profile = repository.getProfile()
                val bookings = repository.getBookings()
                _state.value = TechnicianHomeState(profile = profile, bookings = bookings)
            } catch (e: Exception) {
                _state.value = TechnicianHomeState(error = userMessage(e))
            }
        }
    }

    fun accept(id: String) = act { repository.acceptBooking(id) }
    fun decline(id: String) = act { repository.declineBooking(id) }
    fun proposeTime(id: String, proposedAt: String) = act { repository.proposeTime(id, proposedAt) }

    private fun act(block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isActing = true, actionError = null)
            try {
                block()
                val bookings = repository.getBookings()
                _state.value = _state.value.copy(bookings = bookings, isActing = false)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isActing = false, actionError = userMessage(e))
            }
        }
    }

    fun clearActionError() {
        _state.value = _state.value.copy(actionError = null)
    }

    fun toggleAvailability(current: Boolean) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isTogglingAvailability = true)
            try {
                val updated = repository.updateAvailability(!current)
                _state.value = _state.value.copy(profile = updated, isTogglingAvailability = false)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isTogglingAvailability = false, actionError = userMessage(e))
            }
        }
    }
}
