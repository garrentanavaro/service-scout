package com.servicescout.app.ui.technician

import com.servicescout.app.ui.util.userMessage
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.PlanVisitDetail
import com.servicescout.app.data.model.PlanVisitsOverview
import com.servicescout.app.data.repository.TechnicianRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlanVisitsState(
    val overview: PlanVisitsOverview? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
    /** The plan being taken right now, if any. */
    val taking: String? = null,
)

/** T10 Plans tab: own visits and plans waiting for a technician. */
@HiltViewModel
class PlanVisitsViewModel @Inject constructor(
    private val repository: TechnicianRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(PlanVisitsState())
    val state: StateFlow<PlanVisitsState> = _state

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = _state.value.overview == null, error = null)
            _state.value = try {
                _state.value.copy(overview = repository.getPlanVisits(), isLoading = false)
            } catch (e: Exception) {
                _state.value.copy(isLoading = false, error = userMessage(e))
            }
        }
    }

    fun take(subscriptionId: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(taking = subscriptionId)
            val ok = try {
                _state.value = _state.value.copy(overview = repository.takePlan(subscriptionId))
                true
            } catch (_: Exception) {
                runCatching { _state.value = _state.value.copy(overview = repository.getPlanVisits()) }
                false
            }
            _state.value = _state.value.copy(taking = null)
            onDone(ok)
        }
    }
}

data class PlanVisitState(
    val visit: PlanVisitDetail? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
    val isActing: Boolean = false,
)

/** T10 Plan visit detail: start and finish the visit. */
@HiltViewModel
class PlanVisitDetailViewModel @Inject constructor(
    private val repository: TechnicianRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(PlanVisitState())
    val state: StateFlow<PlanVisitState> = _state

    fun load(id: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            _state.value = try {
                _state.value.copy(visit = repository.getPlanVisit(id), isLoading = false)
            } catch (e: Exception) {
                _state.value.copy(isLoading = false, error = userMessage(e))
            }
        }
    }

    fun start(id: String, onDone: (Boolean) -> Unit) = act(onDone) { repository.startPlanVisit(id) }

    fun complete(id: String, note: String?, onDone: (Boolean) -> Unit) = act(onDone) { repository.completePlanVisit(id, note) }

    fun answerReschedule(id: String, accept: Boolean, onDone: (Boolean) -> Unit) = act(onDone) { repository.answerReschedule(id, accept) }

    private fun act(onDone: (Boolean) -> Unit, block: suspend () -> PlanVisitDetail) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isActing = true)
            val ok = try {
                _state.value = _state.value.copy(visit = block())
                true
            } catch (_: Exception) {
                false
            }
            _state.value = _state.value.copy(isActing = false)
            onDone(ok)
        }
    }
}
