package com.servicescout.app.ui.customer

import com.servicescout.app.ui.util.userMessage
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.CustomerSubscription
import com.servicescout.app.data.model.MaintenancePlan
import com.servicescout.app.data.model.PlanUnit
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.data.repository.CustomerRepository
import com.servicescout.app.data.repository.PlanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlanState(
    val plans: List<MaintenancePlan> = emptyList(),
    val mine: CustomerSubscription? = null,
    /** For unit icons and names on My plan. */
    val categories: List<ServiceCategory> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val isStarting: Boolean = false,
    val startFailed: Boolean = false,
    /** One-shot: a renewal was just paid, for the toast. */
    val justRenewed: Boolean = false,
) {
    val isActive: Boolean get() = mine?.status == "ACTIVE"
    /** My plan shows while a plan runs, and for 30 days after it ended so it can be renewed. */
    val showMyPlan: Boolean get() = mine?.status == "ACTIVE" || mine?.status == "EXPIRED"
    val waitingPayment: CustomerSubscription? get() = mine?.takeIf { it.status == "PENDING_PAYMENT" }
    /** A renewal page still open on My plan. */
    val waitingRenewal: CustomerSubscription? get() = mine?.takeIf { it.renewal?.pending != null }
}

/** C15: plans, checkout (Midtrans) and My plan. Each screen gets its own instance. */
@HiltViewModel
class MaintenancePlanViewModel @Inject constructor(
    private val repository: PlanRepository,
    private val customerRepository: CustomerRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(PlanState())
    val state: StateFlow<PlanState> = _state

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            _state.value = try {
                _state.value.copy(
                    plans = repository.plans(),
                    mine = repository.mine(),
                    categories = runCatching { customerRepository.getCategories() }.getOrDefault(emptyList()),
                    isLoading = false,
                )
            } catch (e: Exception) {
                _state.value.copy(isLoading = false, error = userMessage(e))
            }
        }
    }

    /** Asks the server to check a plan still waiting for payment (no webhook locally), quietly. */
    fun refresh() {
        val waiting = _state.value.waitingPayment ?: _state.value.waitingRenewal ?: return
        viewModelScope.launch {
            try {
                val before = _state.value.mine?.renewal?.renewedTimes ?: 0
                val fresh = repository.refresh(waiting.id)
                _state.value = _state.value.copy(mine = fresh, justRenewed = _state.value.justRenewed || (fresh.renewal?.renewedTimes ?: 0) > before)
            } catch (_: Exception) {
                // Keep what is on screen; the next resume or poll tries again
            }
        }
    }

    /** Opens the Midtrans page for the plan; [onOpen] gets its address. */
    /** Moves [visitId] to [scheduledAt] (or asks the technician to); [onResult] gets null, or the API's message. */
    fun reschedule(visitId: String, scheduledAt: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            try {
                _state.value = _state.value.copy(mine = repository.reschedule(visitId, scheduledAt))
                onResult(null)
            } catch (e: Exception) {
                onResult(userMessage(e))
            }
        }
    }

    /** C15 "Renew": opens the Midtrans page; [onOpen] gets its address. */
    fun renew(onOpen: (String) -> Unit) {
        val sub = _state.value.mine ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(isStarting = true, startFailed = false)
            try {
                val url = repository.renew(sub.id)
                _state.value = _state.value.copy(mine = repository.mine(), isStarting = false)
                onOpen(url)
            } catch (_: Exception) {
                _state.value = _state.value.copy(isStarting = false, startFailed = true)
            }
        }
    }

    fun consumeRenewed() {
        _state.value = _state.value.copy(justRenewed = false)
    }

    fun subscribe(planId: String, units: List<PlanUnit>, address: String, latitude: Double?, longitude: Double?, firstVisitAt: String, onOpen: (String) -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isStarting = true, startFailed = false)
            try {
                val session = repository.subscribe(planId, units, address, latitude, longitude, firstVisitAt)
                val url = session.redirectUrl ?: error("No payment page")
                _state.value = _state.value.copy(mine = repository.mine(), isStarting = false)
                onOpen(url)
            } catch (_: Exception) {
                _state.value = _state.value.copy(isStarting = false, startFailed = true)
            }
        }
    }
}
