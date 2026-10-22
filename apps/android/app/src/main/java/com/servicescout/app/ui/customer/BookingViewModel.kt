package com.servicescout.app.ui.customer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.Booking
import com.servicescout.app.data.model.BookingRequest
import com.servicescout.app.data.model.RepairRequest
import com.servicescout.app.data.model.ReviewsResponse
import com.servicescout.app.data.model.TechnicianDetail
import com.servicescout.app.data.repository.CustomerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

sealed class BookingState {
    object Idle : BookingState()
    object Loading : BookingState()
    data class Success(val booking: Booking) : BookingState()
    data class Error(val message: String) : BookingState()
}

data class TechnicianProfileState(
    val technician: TechnicianDetail? = null,
    val reviews: ReviewsResponse? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

data class BookingHistoryState(
    val bookings: List<Booking> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class BookingViewModel @Inject constructor(
    private val repository: CustomerRepository
) : ViewModel() {
    private val _bookingState = MutableStateFlow<BookingState>(BookingState.Idle)
    val bookingState: StateFlow<BookingState> = _bookingState

    private val _profileState = MutableStateFlow(TechnicianProfileState())
    val profileState: StateFlow<TechnicianProfileState> = _profileState

    private val _historyState = MutableStateFlow(BookingHistoryState())
    val historyState: StateFlow<BookingHistoryState> = _historyState

    private val _confirmedBooking = MutableStateFlow<Booking?>(null)
    val confirmedBooking: StateFlow<Booking?> = _confirmedBooking

    private val _repairRequest = MutableStateFlow<RepairRequest?>(null)
    val repairRequest: StateFlow<RepairRequest?> = _repairRequest

    /** Saved state of the technician on C5; null until the profile says. */
    private val _favorite = MutableStateFlow<Boolean?>(null)
    val favorite: StateFlow<Boolean?> = _favorite

    fun loadTechnicianProfile(technicianId: String) {
        viewModelScope.launch {
            _profileState.value = TechnicianProfileState(isLoading = true)
            try {
                val tech = repository.getTechnician(technicianId)
                _favorite.value = tech.isFavorite
                val reviews = repository.getReviews(technicianId)
                _profileState.value = TechnicianProfileState(technician = tech, reviews = reviews)
            } catch (e: Exception) {
                _profileState.value = TechnicianProfileState(error = e.message)
            }
        }
    }

    /** Flips the heart right away and puts it back if the server says no. */
    fun setFavorite(technicianId: String, saved: Boolean) {
        val before = _favorite.value
        _favorite.value = saved
        viewModelScope.launch {
            try {
                _favorite.value = repository.setFavorite(technicianId, saved)
            } catch (_: Exception) {
                _favorite.value = before
            }
        }
    }

    fun loadRepairRequest(requestId: String) {
        viewModelScope.launch {
            try {
                val request = repository.getRepairRequest(requestId)
                _repairRequest.value = request
            } catch (e: Exception) {
                // silently fail — UI will default to showing the book button
            }
        }
    }

    fun createBooking(repairRequestId: String, technicianId: String, scheduledAt: String) {
        viewModelScope.launch {
            _bookingState.value = BookingState.Loading
            try {
                // Guard: re-fetch request status before calling POST /bookings
                val request = repository.getRepairRequest(repairRequestId)
                if (request.status != "PENDING") {
                    _bookingState.value = BookingState.Error("This repair request has already been matched or cancelled.")
                    return@launch
                }
                val booking = repository.createBooking(BookingRequest(repairRequestId, technicianId, scheduledAt))
                _confirmedBooking.value = booking
                _bookingState.value = BookingState.Success(booking)
            } catch (e: HttpException) {
                // Parse structured error JSON from backend {"error":{"code":"BAD_REQUEST","message":"..."}}
                val errorMessage = try {
                    val errorBody = e.response()?.errorBody()?.string() ?: ""
                    val json = org.json.JSONObject(errorBody)
                    json.optJSONObject("error")?.optString("message") ?: e.message()
                } catch (_: Exception) {
                    e.message()
                }
                _bookingState.value = BookingState.Error(errorMessage ?: "Booking failed")
            } catch (e: Exception) {
                _bookingState.value = BookingState.Error(e.message ?: "Booking failed")
            }
        }
    }

    /** C7 summary: the newest booking (GET /bookings is ordered by createdAt desc). */
    fun loadLatestBooking() {
        viewModelScope.launch {
            try {
                _confirmedBooking.value = repository.getMyBookings().firstOrNull()
            } catch (_: Exception) {
                // Summary card is optional; the screen still shows the confirmation
            }
        }
    }

    fun loadBookingHistory() {
        viewModelScope.launch {
            _historyState.value = BookingHistoryState(isLoading = true)
            try {
                val bookings = repository.getMyBookings()
                _historyState.value = BookingHistoryState(bookings = bookings)
            } catch (e: Exception) {
                _historyState.value = BookingHistoryState(error = e.message)
            }
        }
    }

    fun acceptProposal(bookingId: String) {
        viewModelScope.launch {
            try {
                repository.acceptProposal(bookingId)
                loadBookingHistory()
            } catch (e: Exception) {
                _historyState.value = _historyState.value.copy(error = e.message)
            }
        }
    }

    fun rejectProposal(bookingId: String) {
        viewModelScope.launch {
            try {
                repository.rejectProposal(bookingId)
                loadBookingHistory()
            } catch (e: Exception) {
                _historyState.value = _historyState.value.copy(error = e.message)
            }
        }
    }
}
