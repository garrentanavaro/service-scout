package com.servicescout.app.ui.technician

import com.servicescout.app.ui.util.userMessage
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
    val saveSuccess: Boolean = false,
    val isLocating: Boolean = false,
    /** One-shot result of setting the work location: true saved, false failed, null nothing to show. */
    val locationSaved: Boolean? = null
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
                _state.value = TechnicianProfileState(error = userMessage(e))
            }
        }
    }

    /** Re-reads the profile without a loading state (back from T8 / T9, where documents or the boost changed). */
    fun refresh() {
        if (_state.value.profile == null) return
        viewModelScope.launch {
            try {
                _state.value = _state.value.copy(profile = repository.getProfile())
            } catch (_: Exception) {
                // Keep what is on screen
            }
        }
    }

    /** PATCH answers without prices and documents, so read the full profile back (prices follow the services). */
    private suspend fun withDetails(updated: TechnicianProfile): TechnicianProfile =
        try { repository.getProfile() } catch (_: Exception) { updated.copy(pricing = _state.value.profile?.pricing, documents = _state.value.profile?.documents.orEmpty()) }

    // Prices are no longer typed in: they come from the standard prices and the pricing rules
    fun save(bio: String?, serviceAreas: List<String>, categoryIds: List<String>) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSaving = true, saveError = null, saveSuccess = false)
            try {
                val updated = repository.updateProfile(
                    UpdateProfileRequest(
                        bio = bio?.ifBlank { null },
                        serviceAreas = serviceAreas,
                        categoryIds = categoryIds
                    )
                )
                _state.value = _state.value.copy(profile = withDetails(updated), isSaving = false, saveSuccess = true)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isSaving = false, saveError = userMessage(e))
            }
        }
    }

    /** Called while the screen waits for a GPS fix, so the button can show progress. */
    fun setLocating(locating: Boolean) {
        _state.value = _state.value.copy(isLocating = locating)
    }

    /** Saves the work location on its own, without touching unsaved form edits. */
    fun saveWorkLocation(latitude: Double, longitude: Double) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLocating = true, locationSaved = null)
            try {
                val updated = repository.updateProfile(UpdateProfileRequest(latitude = latitude, longitude = longitude))
                _state.value = _state.value.copy(profile = withDetails(updated), isLocating = false, locationSaved = true)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLocating = false, locationSaved = false)
            }
        }
    }

    fun locationFailed() {
        _state.value = _state.value.copy(isLocating = false, locationSaved = false)
    }

    fun consumeLocationResult() {
        _state.value = _state.value.copy(locationSaved = null)
    }
}
