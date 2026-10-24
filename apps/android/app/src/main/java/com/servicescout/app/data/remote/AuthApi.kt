package com.servicescout.app.data.remote

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST

@Serializable
data class UserDto(val id: String, val email: String, val name: String, val role: String, val phone: String? = null, val avatarUrl: String? = null)

@Serializable
data class AuthResponse(val token: String, val user: UserDto)

@Serializable
data class RegisterRequest(val email: String, val phone: String, val password: String, val name: String, val role: String)

@Serializable
data class LoginRequest(val emailOrPhone: String, val password: String)

@Serializable
data class MeResponse(val user: UserDto)

/** Sets the profile photo, or removes it with null (always sent, so null reaches the API). */
@Serializable
data class UpdatePhotoRequest(val avatarUrl: String?)

@Serializable
data class UpdateMeRequest(val name: String? = null, val phone: String? = null)

@Serializable
data class ChangePasswordRequest(val currentPassword: String, val newPassword: String)

/** A5 Forgot password. */
@Serializable
data class ForgotPasswordRequest(val email: String)

/** Where the code went (masked), how long it lasts, and when a new one can be asked for. */
@Serializable
/** [byEmail]: false when the server has no email setup and the code is in its log (local development). */
data class ForgotPasswordResponse(val sentTo: String, val expiresInMinutes: Int = 10, val resendInSeconds: Int = 60, val byEmail: Boolean = false)

@Serializable
data class VerifyResetCodeRequest(val email: String, val code: String)

@Serializable
data class ResetTokenResponse(val resetToken: String)

@Serializable
data class ResetPasswordRequest(val resetToken: String, val newPassword: String)

@Serializable
data class ResetPasswordResponse(val email: String)

interface AuthApi {
    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): AuthResponse

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse

    @GET("auth/me")
    suspend fun getMe(): MeResponse

    @PATCH("auth/me")
    suspend fun updateMe(@Body request: UpdateMeRequest): MeResponse

    @PATCH("auth/me")
    suspend fun updatePhoto(@Body request: UpdatePhotoRequest): MeResponse

    @PATCH("auth/password")
    suspend fun changePassword(@Body request: ChangePasswordRequest): Response<Unit>

    @POST("auth/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequest): ForgotPasswordResponse

    @POST("auth/verify-reset-code")
    suspend fun verifyResetCode(@Body request: VerifyResetCodeRequest): ResetTokenResponse

    @POST("auth/reset-password")
    suspend fun resetPassword(@Body request: ResetPasswordRequest): ResetPasswordResponse
}
