package com.servicescout.app.ui.customer

import com.servicescout.app.ui.util.userMessage
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.RepairRequest
import com.servicescout.app.data.model.TechnicianMatch
import com.servicescout.app.data.repository.CustomerRepository
import com.servicescout.app.data.repository.RemoteConfig
import com.servicescout.app.push.PushRegistrar
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class MatchingState {
    object Loading : MatchingState()
    /** [widened]: searched the wider radius (C4 "Widen to 25 km"). */
    data class Success(val matches: List<TechnicianMatch>, val widened: Boolean = false) : MatchingState()
    data class Error(val message: String) : MatchingState()
}

enum class NotifyMeState { Idle, Sending, On, Failed, Blocked }

@HiltViewModel
class MatchingViewModel @Inject constructor(
    private val repository: CustomerRepository,
    private val push: PushRegistrar,
) : ViewModel() {
    private val _state = MutableStateFlow<MatchingState>(MatchingState.Loading)
    val state: StateFlow<MatchingState> = _state

    private val _request = MutableStateFlow<RepairRequest?>(null)
    val request: StateFlow<RepairRequest?> = _request

    private val _notifyMe = MutableStateFlow(NotifyMeState.Idle)
    val notifyMe: StateFlow<NotifyMeState> = _notifyMe

    /** Push can't work in a build without Firebase, so C4 doesn't offer it there. */
    val canNotify: Boolean get() = push.available

    fun watchRequest(requestId: String) {
        if (_notifyMe.value == NotifyMeState.Sending || _notifyMe.value == NotifyMeState.On) return
        viewModelScope.launch {
            _notifyMe.value = NotifyMeState.Sending
            val saved = try {
                repository.watchRequest(requestId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            _notifyMe.value = if (saved) NotifyMeState.On else NotifyMeState.Failed
        }
    }

    fun notificationsBlocked() {
        _notifyMe.value = NotifyMeState.Blocked
    }

    fun loadMatches(requestId: String, widen: Boolean = false) {
        viewModelScope.launch {
            try {
                _request.value = repository.getRepairRequest(requestId)
            } catch (_: Exception) {
                // Quote is optional on the processing screen
            }
        }
        viewModelScope.launch {
            _state.value = MatchingState.Loading
            try {
                val matches = repository.getMatches(requestId, if (widen) RemoteConfig.current.widenRadiusKm else null)
                _state.value = MatchingState.Success(matches, widened = widen)
            } catch (e: Exception) {
                _state.value = MatchingState.Error(userMessage(e))
            }
        }
    }

    /** Flips the heart right away and puts it back if the server says no. */
    fun toggleFavorite(technicianId: String) {
        val current = (_state.value as? MatchingState.Success)?.matches ?: return
        val saved = !(current.firstOrNull { it.id == technicianId }?.isFavorite ?: return)
        setFavorite(technicianId, saved)
        viewModelScope.launch {
            try {
                repository.setFavorite(technicianId, saved)
            } catch (_: Exception) {
                setFavorite(technicianId, !saved)
            }
        }
    }

    private fun setFavorite(technicianId: String, saved: Boolean) {
        val s = _state.value as? MatchingState.Success ?: return
        _state.value = s.copy(matches = s.matches.map { if (it.id == technicianId) it.copy(isFavorite = saved) else it })
    }
}
