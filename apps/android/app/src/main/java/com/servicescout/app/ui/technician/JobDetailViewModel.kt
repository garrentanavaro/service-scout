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

data class JobDetailState(
    val booking: TechnicianBooking? = null,
    val profile: TechnicianProfile? = null,
    val isLoading: Boolean = false,
    val isActing: Boolean = false,
    val error: String? = null,
    val actionError: String? = null,
    val isDone: Boolean = false
)

@HiltViewModel
class JobDetailViewModel @Inject constructor(
    private val repository: TechnicianRepository
) : ViewModel() {
    private val _state = MutableStateFlow(JobDetailState())
    val state: StateFlow<JobDetailState> = _state

    fun load(id: String) {
        viewModelScope.launch {
            _state.value = JobDetailState(isLoading = true)
            try {
                val booking = repository.getBookingById(id)
                val profile = runCatching { repository.getProfile() }.getOrNull()
                _state.value = JobDetailState(booking = booking, profile = profile)
            } catch (e: Exception) {
                _state.value = JobDetailState(error = e.message)
            }
        }
    }

    fun startJob(id: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isActing = true, actionError = null)
            try {
                val updated = repository.startJob(id)
                _state.value = _state.value.copy(booking = updated, isActing = false, isDone = true)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isActing = false, actionError = e.message ?: "Failed")
            }
        }
    }

    fun completeJob(id: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isActing = true, actionError = null)
            try {
                val updated = repository.completeJob(id)
                _state.value = _state.value.copy(booking = updated, isActing = false, isDone = true)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isActing = false, actionError = e.message ?: "Failed")
            }
        }
    }
}
