package com.servicescout.app.ui.technician

import com.servicescout.app.ui.util.userMessage
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.EarningsSummary
import com.servicescout.app.data.repository.TechnicianRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EarningsState(
    val summary: EarningsSummary? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class EarningsViewModel @Inject constructor(
    private val repository: TechnicianRepository
) : ViewModel() {
    private val _state = MutableStateFlow(EarningsState())
    val state: StateFlow<EarningsState> = _state

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = EarningsState(isLoading = true)
            try {
                _state.value = EarningsState(summary = repository.getEarnings())
            } catch (e: Exception) {
                _state.value = EarningsState(error = userMessage(e))
            }
        }
    }
}
