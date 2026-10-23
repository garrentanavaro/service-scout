package com.servicescout.app.ui.customer

import com.servicescout.app.ui.util.userMessage
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.LiveLocation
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
    val error: String? = null,
    val isSubmittingReview: Boolean = false,
    /** Latest technician position while the booking is ON_THE_WAY (polled). */
    val liveLocation: LiveLocation? = null,
    /** An Approve / Decline on an extra charge is on its way. */
    val isAnswering: Boolean = false,
    /** Starting the Midtrans payment (getting the page). */
    val isPaying: Boolean = false,
    val payFailed: Boolean = false,
    /** From the last payment start: Midtrans Sandbox (test money) or production. */
    val paymentSandbox: Boolean = true,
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
                _state.value = RepairRequestDetailState(error = userMessage(e))
            }
        }
    }

    /**
     * One poll of the live map. Once the technician has arrived (status no longer ON_THE_WAY),
     * the request is reloaded in place so the screen moves on to "In progress".
     */
    fun refreshLocation(bookingId: String, requestId: String) {
        viewModelScope.launch {
            val location = try { repository.getLiveLocation(bookingId) } catch (e: Exception) { return@launch }
            _state.value = _state.value.copy(liveLocation = location)
            if (location.status != "ON_THE_WAY") {
                val refreshed = try { repository.getRepairRequest(requestId) } catch (e: Exception) { null }
                if (refreshed != null) _state.value = _state.value.copy(request = refreshed)
            }
        }
    }

    /** Reloads the request in place (no loading flash), e.g. to pick up a new extra charge while the job is on. */
    fun refresh(requestId: String) {
        viewModelScope.launch {
            val refreshed = try { repository.getRepairRequest(requestId) } catch (e: Exception) { return@launch }
            _state.value = _state.value.copy(request = refreshed)
        }
    }

    /** Approves or declines an extra charge, then reloads; [onDone] gets false when the answer didn't go through. */
    fun answerExtraCharge(bookingId: String, chargeId: String, approve: Boolean, requestId: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isAnswering = true)
            val ok = try {
                repository.answerExtraCharge(bookingId, chargeId, approve)
                true
            } catch (e: Exception) {
                false
            }
            val refreshed = try { repository.getRepairRequest(requestId) } catch (e: Exception) { null }
            _state.value = _state.value.copy(request = refreshed ?: _state.value.request, isAnswering = false)
            onDone(ok)
        }
    }

    /** Gets the Midtrans payment page; [onPage] opens it. The booking turns PAID later, when Midtrans confirms. */
    fun startPayment(bookingId: String, requestId: String, onPage: (String) -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isPaying = true, payFailed = false)
            try {
                val session = repository.startPayment(bookingId)
                val refreshed = runCatching { repository.getRepairRequest(requestId) }.getOrNull()
                _state.value = _state.value.copy(request = refreshed ?: _state.value.request, isPaying = false, paymentSandbox = session.sandbox)
                session.redirectUrl?.let(onPage)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isPaying = false, payFailed = true)
            }
        }
    }

    /** One check with Midtrans (through the server); [onPaid] runs if the booking is now PAID. */
    fun refreshPayment(bookingId: String, requestId: String, onPaid: () -> Unit = {}) {
        viewModelScope.launch {
            val booking = runCatching { repository.refreshPayment(bookingId) }.getOrNull() ?: return@launch
            if (booking.paymentStatus == "PAID") {
                val refreshed = runCatching { repository.getRepairRequest(requestId) }.getOrNull()
                if (refreshed != null) _state.value = _state.value.copy(request = refreshed)
                onPaid()
            } else if (booking.payment?.status != _state.value.request?.latestBooking?.payment?.status) {
                refresh(requestId)
            }
        }
    }

    fun clearPayError() {
        _state.value = _state.value.copy(payFailed = false)
    }

    fun acceptProposal(bookingId: String, requestId: String) {
        viewModelScope.launch {
            try {
                repository.acceptProposal(bookingId)
                load(requestId)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = userMessage(e))
            }
        }
    }

    fun cancelBooking(bookingId: String, requestId: String, reason: String?) {
        viewModelScope.launch {
            try {
                repository.cancelBooking(bookingId, reason)
                load(requestId)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = userMessage(e))
            }
        }
    }

    fun cancelRequest(requestId: String) {
        viewModelScope.launch {
            try {
                repository.cancelRequest(requestId)
                load(requestId)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = userMessage(e))
            }
        }
    }

    /** Posts a review for a completed booking, then refreshes the request in place (no loading flash). */
    fun submitReview(bookingId: String, requestId: String, rating: Int, comment: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSubmittingReview = true)
            val ok = try {
                repository.createReview(bookingId, rating, comment.trim().ifBlank { null })
                true
            } catch (e: Exception) {
                false
            }
            val refreshed = try { repository.getRepairRequest(requestId) } catch (e: Exception) { null }
            _state.value = _state.value.copy(request = refreshed ?: _state.value.request, isSubmittingReview = false)
            onDone(ok)
        }
    }

    fun rejectProposal(bookingId: String, requestId: String) {
        viewModelScope.launch {
            try {
                repository.rejectProposal(bookingId)
                load(requestId)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = userMessage(e))
            }
        }
    }
}
