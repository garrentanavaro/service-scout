package com.servicescout.app.ui.customer

import com.servicescout.app.ui.util.userMessage
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.CreateRepairRequestBody
import com.servicescout.app.data.model.RepairRequest
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.data.repository.CustomerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class RepairRequestState {
    object Idle : RepairRequestState()
    object Loading : RepairRequestState()
    data class Success(val request: RepairRequest) : RepairRequestState()
    data class Error(val message: String) : RepairRequestState()
}

@HiltViewModel
class RepairRequestViewModel @Inject constructor(
    private val repository: CustomerRepository
) : ViewModel() {
    private val _state = MutableStateFlow<RepairRequestState>(RepairRequestState.Idle)
    val state: StateFlow<RepairRequestState> = _state

    private val _uploadedPhotoUrl = MutableStateFlow<String?>(null)
    val uploadedPhotoUrl: StateFlow<String?> = _uploadedPhotoUrl

    private val _isUploading = MutableStateFlow(false)
    val isUploading: StateFlow<Boolean> = _isUploading

    // UI state for the category row in the creation sheet (C2)
    private val _categories = MutableStateFlow<List<ServiceCategory>>(emptyList())
    val categories: StateFlow<List<ServiceCategory>> = _categories

    init { loadCategories() }

    fun loadCategories() {
        viewModelScope.launch {
            try {
                _categories.value = repository.getCategories()
            } catch (_: Exception) {
                // Non-blocking: the screen falls back to the category passed in, if any
            }
        }
    }

    fun clearPhoto() {
        _uploadedPhotoUrl.value = null
    }

    fun uploadPhoto(context: Context, uri: Uri) {
        viewModelScope.launch {
            _isUploading.value = true
            try {
                val url = repository.uploadPhoto(context, uri)
                _uploadedPhotoUrl.value = "http://10.0.2.2:4000" + url
            } catch (e: Exception) {
                // Photo upload failure is non-blocking; allow form submission without photo
            } finally {
                _isUploading.value = false
            }
        }
    }

    fun submit(categoryId: String, description: String, latitude: Double, longitude: Double, address: String? = null, addressNote: String? = null) {
        viewModelScope.launch {
            _state.value = RepairRequestState.Loading
            try {
                val body = CreateRepairRequestBody(
                    categoryId = categoryId,
                    description = description,
                    photoUrl = _uploadedPhotoUrl.value,
                    latitude = latitude,
                    longitude = longitude,
                    address = address,
                    addressNote = addressNote,
                )
                val result = repository.createRepairRequest(body)
                _state.value = RepairRequestState.Success(result)
            } catch (e: Exception) {
                _state.value = RepairRequestState.Error(userMessage(e))
            }
        }
    }
}
