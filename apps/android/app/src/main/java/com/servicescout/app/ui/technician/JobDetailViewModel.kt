package com.servicescout.app.ui.technician

import com.servicescout.app.ui.util.userMessage
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.JobPhotoRequest
import com.servicescout.app.data.model.TechnicianBooking
import com.servicescout.app.data.model.TechnicianProfile
import com.servicescout.app.data.repository.TechnicianRepository
import com.servicescout.app.ui.auth.parseApiError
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
)

/** A photo picked for the finish-job report; [label] is BEFORE or AFTER. */
data class PickedPhoto(val uri: Uri, val label: String)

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
                _state.value = JobDetailState(error = userMessage(e))
            }
        }
    }

    /** Leaves for the customer; the location (if any) starts their live map. */
    fun onTheWay(id: String, latitude: Double?, longitude: Double?) = act { repository.onTheWay(id, latitude, longitude) }

    fun startJob(id: String) = act { repository.startJob(id) }

    /** Sent every few seconds while on the way. A missed update is fine: the next one follows. */
    fun shareLocation(id: String, latitude: Double, longitude: Double) {
        viewModelScope.launch { runCatching { repository.updateLocation(id, latitude, longitude) } }
    }

    /** Uploads the report photos, then finishes the job. Calls back false (and keeps the sheet open) on failure. */
    fun completeJob(context: Context, id: String, work: List<String>, note: String?, photos: List<PickedPhoto>, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isActing = true, actionError = null)
            try {
                val uploaded = photos.map { JobPhotoRequest(repository.uploadPhoto(context, it.uri), it.label) }
                val updated = repository.completeJob(id, work, note?.trim()?.ifBlank { null }, uploaded)
                _state.value = _state.value.copy(booking = updated, isActing = false)
                onDone(true)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isActing = false)
                onDone(false)
            }
        }
    }

    /** Reloads the job in place, e.g. to see the customer's answer to an extra charge. */
    fun refresh(id: String) {
        viewModelScope.launch {
            val booking = runCatching { repository.getBookingById(id) }.getOrNull() ?: return@launch
            _state.value = _state.value.copy(booking = booking)
        }
    }

    /** Sends a part or extra work to the customer for approval. Calls back false (and keeps the sheet open) on failure. */
    fun addExtraCharge(id: String, item: String, amount: Long, required: Boolean, note: String?, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isActing = true, actionError = null)
            try {
                val updated = repository.addExtraCharge(id, item.trim(), amount, required, note?.trim()?.ifBlank { null })
                _state.value = _state.value.copy(booking = updated, isActing = false)
                onDone(true)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isActing = false)
                onDone(false)
            }
        }
    }

    /** The customer declined a required charge: close the visit as a paid check. */
    fun closeCheckVisit(id: String) = act { repository.closeCheckVisit(id) }

    private fun act(block: suspend () -> TechnicianBooking) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isActing = true, actionError = null)
            try {
                val updated = block()
                _state.value = _state.value.copy(booking = updated, isActing = false)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isActing = false, actionError = parseApiError(e))
            }
        }
    }
}
