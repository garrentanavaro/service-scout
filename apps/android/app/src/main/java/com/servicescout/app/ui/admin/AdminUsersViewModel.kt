package com.servicescout.app.ui.admin

import com.servicescout.app.ui.util.userMessage
import com.servicescout.app.data.remote.ForgotPasswordResponse
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.remote.AdminUser
import com.servicescout.app.data.remote.AdminUserDetail
import com.servicescout.app.data.repository.AdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AdminUsersState(
    val users: List<AdminUser> = emptyList(),
    val isLoading: Boolean = false,
    val loadFailed: Boolean = false,
) {
    val customers: List<AdminUser> get() = users.filter { !it.isTechnician }
    val technicians: List<AdminUser> get() = users.filter { it.isTechnician }
}

data class AdminUserDetailState(
    val user: AdminUserDetail? = null,
    val isLoading: Boolean = false,
    val loadFailed: Boolean = false,
    val isActing: Boolean = false,
)

/** AD7 Users list. */
@HiltViewModel
class AdminUsersViewModel @Inject constructor(
    private val repository: AdminRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(AdminUsersState())
    val state: StateFlow<AdminUsersState> = _state

    fun load() {
        viewModelScope.launch {
            // Keep the current list on screen while refreshing (e.g. coming back from a detail)
            _state.value = _state.value.copy(isLoading = true, loadFailed = false)
            _state.value = try {
                AdminUsersState(users = repository.users())
            } catch (e: Exception) {
                _state.value.copy(isLoading = false, loadFailed = true)
            }
        }
    }
}

/** AD7 Customer / technician detail with suspend and lift. */
@HiltViewModel
class AdminUserDetailViewModel @Inject constructor(
    private val repository: AdminRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(AdminUserDetailState())
    val state: StateFlow<AdminUserDetailState> = _state

    fun load(id: String) {
        viewModelScope.launch {
            _state.value = AdminUserDetailState(isLoading = true)
            _state.value = try {
                AdminUserDetailState(user = repository.user(id))
            } catch (e: Exception) {
                AdminUserDetailState(loadFailed = true)
            }
        }
    }

    fun suspend(id: String, reason: String?, minutes: Int?, indefinite: Boolean, onDone: (Boolean) -> Unit) =
        act(onDone) { repository.suspendUser(id, reason, minutes, indefinite) }

    fun lift(id: String, onDone: (Boolean) -> Unit) = act(onDone) { repository.liftSuspension(id) }

    /** [onDone] gets the result, or the API's message (e.g. "Wait a minute before asking for a new code"). */
    fun sendPasswordReset(id: String, onDone: (ForgotPasswordResponse?, String?) -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isActing = true)
            try {
                onDone(repository.sendPasswordReset(id), null)
            } catch (e: Exception) {
                onDone(null, userMessage(e))
            } finally {
                _state.value = _state.value.copy(isActing = false)
            }
        }
    }

    private fun act(onDone: (Boolean) -> Unit, block: suspend () -> AdminUserDetail) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isActing = true)
            val updated = try { block() } catch (e: Exception) { null }
            _state.value = _state.value.copy(user = updated ?: _state.value.user, isActing = false)
            onDone(updated != null)
        }
    }
}
