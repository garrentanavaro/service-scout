package com.servicescout.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.servicescout.app.data.remote.AuthApi
import com.servicescout.app.data.remote.AuthResponse
import com.servicescout.app.data.remote.ChangePasswordRequest
import com.servicescout.app.data.remote.ForgotPasswordRequest
import com.servicescout.app.data.remote.ForgotPasswordResponse
import com.servicescout.app.data.remote.ResetPasswordRequest
import com.servicescout.app.data.remote.VerifyResetCodeRequest
import com.servicescout.app.data.remote.UpdateMeRequest
import com.servicescout.app.data.remote.UpdatePhotoRequest
import com.servicescout.app.data.remote.LoginRequest
import com.servicescout.app.data.remote.MeResponse
import com.servicescout.app.data.remote.RegisterRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** When the signed-in account last opened its notifications. Reset on every login, so a new account starts fresh. */
val NOTIFICATIONS_SEEN_AT = stringPreferencesKey("notifications_seen_at")

@Singleton
class AuthRepository @Inject constructor(
    private val api: AuthApi,
    private val dataStore: DataStore<Preferences>
) {
    private val AUTH_TOKEN = stringPreferencesKey("auth_token")
    private val IS_ONBOARDING_DONE = booleanPreferencesKey("is_onboarding_done")

    val authToken: Flow<String?> = dataStore.data.map { preferences ->
        preferences[AUTH_TOKEN]
    }

    val isOnboardingDone: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[IS_ONBOARDING_DONE] ?: false
    }

    suspend fun setOnboardingDone() {
        dataStore.edit { preferences ->
            preferences[IS_ONBOARDING_DONE] = true
        }
    }

    suspend fun register(request: RegisterRequest): AuthResponse {
        val response = api.register(request)
        saveToken(response.token)
        return response
    }

    suspend fun login(request: LoginRequest): AuthResponse {
        val response = api.login(request)
        saveToken(response.token)
        return response
    }

    suspend fun getMe(): MeResponse {
        return api.getMe()
    }

    suspend fun updateMe(name: String, phone: String): MeResponse = api.updateMe(UpdateMeRequest(name, phone))

    /** [avatarUrl] comes from the upload endpoint; null removes the photo. */
    suspend fun updatePhoto(avatarUrl: String?): MeResponse = api.updatePhoto(UpdatePhotoRequest(avatarUrl))

    /** Throws HttpException when the current password is wrong (400). */
    suspend fun changePassword(current: String, new: String) {
        val response = api.changePassword(ChangePasswordRequest(current, new))
        if (!response.isSuccessful) throw retrofit2.HttpException(response)
    }

    // Forgot password (A5): no login involved, the user logs in with the new password afterwards
    suspend fun forgotPassword(email: String): ForgotPasswordResponse = api.forgotPassword(ForgotPasswordRequest(email))
    suspend fun verifyResetCode(email: String, code: String): String = api.verifyResetCode(VerifyResetCodeRequest(email, code)).resetToken
    suspend fun resetPassword(resetToken: String, newPassword: String): String = api.resetPassword(ResetPasswordRequest(resetToken, newPassword)).email

    suspend fun logout() {
        dataStore.edit { preferences ->
            preferences.remove(AUTH_TOKEN)
        }
    }

    private suspend fun saveToken(token: String) {
        dataStore.edit { preferences ->
            preferences[AUTH_TOKEN] = token
            preferences.remove(NOTIFICATIONS_SEEN_AT)
        }
    }

    suspend fun getToken(): String? {
        return authToken.first()
    }
}
