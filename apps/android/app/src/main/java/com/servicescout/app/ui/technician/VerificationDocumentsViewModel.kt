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

/** The three documents in the order T8 shows them. */
val DOCUMENT_TYPES = listOf("ID_CARD", "CERTIFICATE", "SELFIE")

data class DocumentsState(
    val documents: List<TechnicianDocument> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    /** The type being uploaded right now, if any. */
    val uploading: String? = null,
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
                _state.value.copy(documents = repository.getDocuments(), isLoading = false)
            } catch (e: Exception) {
                _state.value.copy(isLoading = false, error = userMessage(e))
            }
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
