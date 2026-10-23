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

data class RequestDetailState(
    val booking: TechnicianBooking? = null,
    val profile: TechnicianProfile? = null,
    val isLoading: Boolean = false,
    val isActing: Boolean = false,
    val error: String? = null,
    val actionError: String? = null,
    val isDone: Boolean = false
)

@HiltViewModel
class RequestDetailViewModel @Inject constructor(
    private val repository: TechnicianRepository
) : ViewModel() {
    private val _state = MutableStateFlow(RequestDetailState())
    val state: StateFlow<RequestDetailState> = _state

    fun load(id: String) {
        viewModelScope.launch {
            _state.value = RequestDetailState(isLoading = true)
            try {
                val booking = repository.getBookingById(id)
                val profile = runCatching { repository.getProfile() }.getOrNull()
                _state.value = RequestDetailState(booking = booking, profile = profile)
            } catch (e: Exception) {
                _state.value = RequestDetailState(error = userMessage(e))
            }
        }
    }

    fun accept(id: String) = act { repository.acceptBooking(id) }
    fun decline(id: String) = act { repository.declineBooking(id) }
    fun proposeTime(id: String, proposedAt: String) = act { repository.proposeTime(id, proposedAt) }

    private fun act(block: suspend () -> TechnicianBooking) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isActing = true, actionError = null)
            try {
                val updated = block()
                _state.value = _state.value.copy(booking = updated, isActing = false, isDone = true)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isActing = false, actionError = userMessage(e))
            }
        }
    }
}
