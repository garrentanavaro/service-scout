package com.servicescout.app.ui.technician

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
    val isTogglingAvailability: Boolean = false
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
                _state.value = TechnicianHomeState(error = e.message)
            }
        }
    }

    fun toggleAvailability(current: Boolean) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isTogglingAvailability = true)
            try {
                val updated = repository.updateAvailability(!current)
                _state.value = _state.value.copy(profile = updated, isTogglingAvailability = false)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isTogglingAvailability = false, error = e.message)
            }
        }
    }
}
