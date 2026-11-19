package com.servicescout.app.ui.technician

import com.servicescout.app.ui.util.userMessage
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.TechnicianDocument
import com.servicescout.app.data.repository.TechnicianRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Every document in the order T8 and AD3 show them: the required ones, then the optional ones. */
val DOCUMENT_TYPES = REQUIRED_DOCUMENTS + OPTIONAL_DOCUMENTS

data class DocumentsState(
    val documents: List<TechnicianDocument> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    /** The type being uploaded right now, if any. */
    val uploading: String? = null,
    /** PENDING / APPROVED / REJECTED; null until the profile has loaded. */
    val verificationStatus: String? = null,
    val submittedAt: String? = null,
    val isSubmitting: Boolean = false,
) {
    fun document(type: String) = documents.firstOrNull { it.type == type }
}

@HiltViewModel
class VerificationDocumentsViewModel @Inject constructor(
    private val repository: TechnicianRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(DocumentsState())
    val state: StateFlow<DocumentsState> = _state

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            _state.value = try {
                val profile = repository.getProfile()
                _state.value.copy(
                    documents = profile.documents.ifEmpty { repository.getDocuments() },
                    verificationStatus = profile.verificationStatus,
                    submittedAt = profile.documentsSubmittedAt,
                    isLoading = false,
                )
            } catch (e: Exception) {
                _state.value.copy(isLoading = false, error = userMessage(e))
            }
        }
    }

    /** Removes one portfolio photo. */
    fun removePhoto(url: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = try {
                val doc = repository.removePortfolioPhoto(url)
                _state.value = _state.value.copy(documents = _state.value.documents.filterNot { it.type == "PORTFOLIO" } + listOfNotNull(doc))
                true
            } catch (_: Exception) {
                false
            }
            onDone(ok)
        }
    }

    /** T8 "Submit for review", once every required document is in. */
    fun submit(onDone: (Boolean) -> Unit) {
        if (_state.value.isSubmitting) return
        viewModelScope.launch {
            _state.value = _state.value.copy(isSubmitting = true)
            val ok = try {
                _state.value = _state.value.copy(submittedAt = repository.submitDocuments())
                true
            } catch (_: Exception) {
                false
            }
            _state.value = _state.value.copy(isSubmitting = false)
            onDone(ok)
        }
    }

    /** Uploads the picked photo as [type]; a new upload always goes back to review. */
    fun upload(context: Context, type: String, uri: Uri, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(uploading = type)
            val ok = try {
                val doc = repository.uploadDocument(context, type, uri)
                _state.value = _state.value.copy(documents = _state.value.documents.filterNot { it.type == type } + doc)
                true
            } catch (_: Exception) {
                false
            }
            _state.value = _state.value.copy(uploading = null)
            onDone(ok)
        }
    }
}
