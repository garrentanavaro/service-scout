package com.servicescout.app.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.model.ChatMessage
import com.servicescout.app.data.repository.ChatRepository
import com.servicescout.app.data.repository.ChatTarget
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChatState(
    val messages: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    /** False once the job is over: the chat can still be read. */
    val canSend: Boolean = true,
    val isSending: Boolean = false,
    val sendFailed: Boolean = false,
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val repository: ChatRepository
) : ViewModel() {
    private val _state = MutableStateFlow(ChatState())
    val state: StateFlow<ChatState> = _state

    fun load(target: ChatTarget) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, loadFailed = false)
            _state.value = try {
                val thread = repository.getMessages(target)
                _state.value.copy(messages = thread.messages, canSend = thread.canSend, isLoading = false)
            } catch (e: Exception) {
                _state.value.copy(isLoading = false, loadFailed = true)
            }
        }
    }

    /** One poll: fetches messages newer than the last one we have. A missed poll is fine, the next one catches up. */
    fun poll(target: ChatTarget) {
        viewModelScope.launch {
            val after = _state.value.messages.lastOrNull()?.createdAt
            val thread = runCatching { repository.getMessages(target, after) }.getOrNull() ?: return@launch
            val known = _state.value.messages.map { it.id }.toSet()
            val fresh = thread.messages.filter { it.id !in known }
            _state.value = _state.value.copy(messages = _state.value.messages + fresh, canSend = thread.canSend, loadFailed = false)
        }
    }

    /** Sends [text]; calls back true so the screen can clear the input. */
    fun send(target: ChatTarget, text: String, onSent: () -> Unit) {
        val content = text.trim()
        if (content.isEmpty() || _state.value.isSending) return
        viewModelScope.launch {
            _state.value = _state.value.copy(isSending = true, sendFailed = false)
            try {
                val message = repository.send(target, content)
                val messages = _state.value.messages
                _state.value = _state.value.copy(
                    messages = if (messages.any { it.id == message.id }) messages else messages + message,
                    isSending = false,
                )
                onSent()
            } catch (e: Exception) {
                _state.value = _state.value.copy(isSending = false, sendFailed = true)
            }
        }
    }
}
