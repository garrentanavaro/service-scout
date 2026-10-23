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

data class ActiveJobsState(
    val scheduled: List<TechnicianBooking> = emptyList(),
    val inProgress: List<TechnicianBooking> = emptyList(),
    val profile: TechnicianProfile? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class ActiveJobsViewModel @Inject constructor(
    private val repository: TechnicianRepository
) : ViewModel() {
    private val _state = MutableStateFlow(ActiveJobsState())
    val state: StateFlow<ActiveJobsState> = _state

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = ActiveJobsState(isLoading = true)
            try {
                val all = repository.getBookings()
                val profile = runCatching { repository.getProfile() }.getOrNull()
                _state.value = ActiveJobsState(
                    profile = profile,
                    scheduled = all.filter { it.status == "SCHEDULED" },
                    // On the way counts as started; a stopped job stays here until it's closed as a check visit
                    inProgress = all.filter { it.status == "IN_PROGRESS" || it.status == "ON_THE_WAY" || it.awaitingCheckClose }
                )
            } catch (e: Exception) {
                _state.value = ActiveJobsState(error = userMessage(e))
            }
        }
    }
}
