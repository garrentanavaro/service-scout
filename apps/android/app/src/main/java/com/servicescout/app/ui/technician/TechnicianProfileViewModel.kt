package com.servicescout.app.ui.technician

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.*
import com.servicescout.app.data.repository.CustomerRepository
import com.servicescout.app.data.repository.TechnicianRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TechnicianProfileState(
    val profile: TechnicianProfile? = null,
    val allCategories: List<ServiceCategory> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val saveError: String? = null,
    val saveSuccess: Boolean = false
)

@HiltViewModel
class TechnicianProfileViewModel @Inject constructor(
    private val repository: TechnicianRepository,
    private val customerRepository: CustomerRepository
) : ViewModel() {
    private val _state = MutableStateFlow(TechnicianProfileState())
    val state: StateFlow<TechnicianProfileState> = _state

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = TechnicianProfileState(isLoading = true)
            try {
                val profile = repository.getProfile()
                val categories = customerRepository.getCategories()
                _state.value = TechnicianProfileState(profile = profile, allCategories = categories)
            } catch (e: Exception) {
                _state.value = TechnicianProfileState(error = e.message)
            }
        }
    }

    fun save(bio: String?, serviceAreas: List<String>, basePrice: Double?, categoryIds: List<String>) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSaving = true, saveError = null, saveSuccess = false)
            try {
                val updated = repository.updateProfile(
                    UpdateProfileRequest(
                        bio = bio?.ifBlank { null },
                        serviceAreas = serviceAreas,
                        basePrice = basePrice,
                        categoryIds = categoryIds
                    )
                )
                _state.value = _state.value.copy(profile = updated, isSaving = false, saveSuccess = true)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isSaving = false, saveError = e.message ?: "Save failed")
            }
        }
    }
}
