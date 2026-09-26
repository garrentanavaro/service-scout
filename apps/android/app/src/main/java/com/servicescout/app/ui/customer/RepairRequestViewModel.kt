package com.servicescout.app.ui.customer

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.CreateRepairRequestBody
import com.servicescout.app.data.model.RepairRequest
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

    fun submit(categoryId: String, description: String, latitude: Double, longitude: Double) {
        viewModelScope.launch {
            _state.value = RepairRequestState.Loading
            try {
                val body = CreateRepairRequestBody(
                    categoryId = categoryId,
                    description = description,
                    photoUrl = _uploadedPhotoUrl.value,
                    latitude = latitude,
                    longitude = longitude
                )
                val result = repository.createRepairRequest(body)
                _state.value = RepairRequestState.Success(result)
            } catch (e: Exception) {
                _state.value = RepairRequestState.Error(e.message ?: "Failed to submit request")
            }
        }
    }
}
