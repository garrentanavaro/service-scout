package com.servicescout.app.ui.customer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.SavedTechnician
import com.servicescout.app.data.repository.CustomerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class SavedTechniciansState {
    object Loading : SavedTechniciansState()
    data class Success(val technicians: List<SavedTechnician>) : SavedTechniciansState()
    object Error : SavedTechniciansState()
}

@HiltViewModel
class SavedTechniciansViewModel @Inject constructor(
    private val repository: CustomerRepository
) : ViewModel() {
    private val _state = MutableStateFlow<SavedTechniciansState>(SavedTechniciansState.Loading)
    val state: StateFlow<SavedTechniciansState> = _state

    fun load() {
        viewModelScope.launch {
            if (_state.value !is SavedTechniciansState.Success) _state.value = SavedTechniciansState.Loading
            _state.value = try {
                SavedTechniciansState.Success(repository.getSavedTechnicians())
            } catch (_: Exception) {
                SavedTechniciansState.Error
            }
        }
    }

    /** Takes the technician off the list right away and puts them back if the server says no. */
    fun remove(technician: SavedTechnician) {
        val before = (_state.value as? SavedTechniciansState.Success)?.technicians ?: return
        _state.value = SavedTechniciansState.Success(before.filterNot { it.id == technician.id })
        viewModelScope.launch {
            try {
                repository.setFavorite(technician.id, saved = false)
            } catch (_: Exception) {
                _state.value = SavedTechniciansState.Success(before)
            }
        }
    }
}
