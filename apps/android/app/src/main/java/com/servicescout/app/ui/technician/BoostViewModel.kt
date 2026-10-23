package com.servicescout.app.ui.technician

import com.servicescout.app.ui.util.userMessage
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.PromotionOverview
import com.servicescout.app.data.repository.TechnicianRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BoostState(
    val overview: PromotionOverview? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
    val isStarting: Boolean = false,
    val startFailed: Boolean = false,
    /** One-shot: the end of a boost that just got paid, for the toast. */
    val activatedUntil: String? = null,
)

@HiltViewModel
class BoostViewModel @Inject constructor(
    private val repository: TechnicianRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(BoostState())
    val state: StateFlow<BoostState> = _state

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            _state.value = try {
                _state.value.copy(overview = repository.getPromotions(), isLoading = false)
            } catch (e: Exception) {
                _state.value.copy(isLoading = false, error = userMessage(e))
            }
        }
    }

    /** Asks Midtrans about the open payment page (no webhook locally), quietly. */
    fun refresh() {
        val before = _state.value.overview ?: return
        viewModelScope.launch {
            try {
                val pending = before.pending
                val after = if (pending != null) repository.refreshPromotion(pending.id) else repository.getPromotions()
                val activated = after.active?.endsAt?.takeIf { pending != null && after.pending == null && it != before.active?.endsAt }
                _state.value = _state.value.copy(overview = after, activatedUntil = activated ?: _state.value.activatedUntil)
            } catch (_: Exception) {
                // Keep what is on screen; the next resume or poll tries again
            }
        }
    }

    /** Opens (or reuses) the Midtrans page for [plan]; [onOpen] gets its address. */
    fun start(plan: String, onOpen: (String) -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isStarting = true, startFailed = false)
            try {
                val session = repository.startPromotion(plan)
                val url = session.redirectUrl ?: error("No payment page")
                _state.value = _state.value.copy(overview = repository.getPromotions(), isStarting = false)
                onOpen(url)
            } catch (_: Exception) {
                _state.value = _state.value.copy(isStarting = false, startFailed = true)
            }
        }
    }

    fun consumeActivated() {
        _state.value = _state.value.copy(activatedUntil = null)
    }
}
