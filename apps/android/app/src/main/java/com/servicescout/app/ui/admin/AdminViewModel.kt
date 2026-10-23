package com.servicescout.app.ui.admin

import com.servicescout.app.ui.util.userMessage
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.Booking
import com.servicescout.app.data.repository.AdminCategory
import com.servicescout.app.data.repository.AdminPlatform
import com.servicescout.app.data.repository.AdminRepository
import com.servicescout.app.data.repository.AdminTechnician
import com.servicescout.app.ui.util.Formatters
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AdminState(
    val technicians: List<AdminTechnician> = emptyList(),
    val bookings: List<Booking> = emptyList(),
    val categories: List<AdminCategory> = emptyList(),
    val platform: AdminPlatform? = null,
    val isSampleData: Boolean = false,
    val isLoading: Boolean = false,
    val isActing: Boolean = false,
    val error: String? = null,
) {
    val pending: List<AdminTechnician>
        get() = technicians.filter { it.verificationStatus == "PENDING" }
            .sortedBy { Formatters.parseIso(it.joinedAt)?.time ?: Long.MAX_VALUE } // oldest first

    fun technician(id: String) = technicians.firstOrNull { it.id == id }
    fun booking(id: String) = bookings.firstOrNull { it.id == id }
}

/** Shared by every admin screen; each screen reads the part it needs. */
@HiltViewModel
class AdminViewModel @Inject constructor(
    private val repository: AdminRepository
) : ViewModel() {
    private val _state = MutableStateFlow(AdminState())
    val state: StateFlow<AdminState> = _state

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                _state.value = AdminState(
                    technicians = repository.technicians(),
                    bookings = repository.bookings(),
                    categories = repository.categories(),
                    platform = repository.platform(),
                    isSampleData = repository.isSampleData,
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = userMessage(e))
            }
        }
    }

    fun setVerification(technicianId: String, status: String, onDone: (Boolean) -> Unit = {}) = act(onDone) {
        repository.setVerification(technicianId, status)
    }

    fun cancelBooking(bookingId: String, onDone: (Boolean) -> Unit = {}) = act(onDone) {
        repository.cancelBooking(bookingId)
    }

    /** AD3: accept a document, or ask for a new upload with a [note] for the technician. */
    fun reviewDocument(documentId: String, status: String, note: String?, onDone: (Boolean) -> Unit = {}) = act(onDone) {
        repository.reviewDocument(documentId, status, note)
    }

    fun saveCategory(id: String?, name: String, description: String?, basePrice: Double, onDone: (Boolean) -> Unit = {}) = act(onDone) {
        repository.saveCategory(id, name, description, basePrice)
    }

    private fun act(onDone: (Boolean) -> Unit, block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isActing = true)
            val ok = try {
                block()
                true
            } catch (_: Exception) {
                false
            }
            // Refresh everything the action may have changed; keep the old data if the refresh fails
            _state.value = try {
                _state.value.copy(
                    technicians = repository.technicians(),
                    bookings = repository.bookings(),
                    categories = repository.categories(),
                    platform = repository.platform(),
                    isActing = false,
                )
            } catch (_: Exception) {
                _state.value.copy(isActing = false)
            }
            onDone(ok)
        }
    }
}
