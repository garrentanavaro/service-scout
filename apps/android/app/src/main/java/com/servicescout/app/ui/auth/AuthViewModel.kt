package com.servicescout.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.data.remote.LoginRequest
import com.servicescout.app.data.remote.RegisterRequest
import com.servicescout.app.data.remote.UserDto
import com.servicescout.app.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import retrofit2.HttpException
import javax.inject.Inject

sealed class AuthUiState {
    object Idle : AuthUiState()
    object Loading : AuthUiState()
    data class Success(val user: UserDto) : AuthUiState()
    data class Error(val message: String) : AuthUiState()
}

/**
 * Parses the actual error message from a Retrofit HttpException response body.
 * Backend returns: { "error": { "code": "...", "message": "..." } }
 * Falls back to the HTTP status message if parsing fails.
 */
fun parseApiError(e: Exception): String {
    if (e is HttpException) {
        try {
            val errorBody = e.response()?.errorBody()?.string()
            if (!errorBody.isNullOrBlank()) {
                val json = JSONObject(errorBody)
                val errorObj = json.optJSONObject("error")
                if (errorObj != null) {
                    return errorObj.optString("message", e.message())
                }
            }
        } catch (_: Exception) {}
        return "Server error: ${e.code()} ${e.message()}"
    }
    return e.message ?: "Unknown error"
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val repository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun register(request: RegisterRequest) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                val response = repository.register(request)
                _uiState.value = AuthUiState.Success(response.user)
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Error(parseApiError(e))
            }
        }
    }

    fun login(request: LoginRequest) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                val response = repository.login(request)
                _uiState.value = AuthUiState.Success(response.user)
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Error(parseApiError(e))
            }
        }
    }

    fun getMe(onSuccess: (UserDto) -> Unit, onError: () -> Unit) {
        viewModelScope.launch {
            try {
                val response = repository.getMe()
                onSuccess(response.user)
            } catch (e: Exception) {
                onError()
            }
        }
    }

    fun logout(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.logout()
            _uiState.value = AuthUiState.Idle
            onComplete()
        }
    }

    fun setOnboardingDone() {
        viewModelScope.launch {
            repository.setOnboardingDone()
        }
    }

    val isOnboardingDone = repository.isOnboardingDone
    val authToken = repository.authToken
}
