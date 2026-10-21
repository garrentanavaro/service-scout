package com.servicescout.app.data.remote

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST

@Serializable
data class UserDto(val id: String, val email: String, val name: String, val role: String, val phone: String? = null)

@Serializable
data class AuthResponse(val token: String, val user: UserDto)

@Serializable
data class RegisterRequest(val email: String, val phone: String, val password: String, val name: String, val role: String)

@Serializable
data class LoginRequest(val emailOrPhone: String, val password: String)

@Serializable
data class MeResponse(val user: UserDto)

@Serializable
data class UpdateMeRequest(val name: String? = null, val phone: String? = null)

@Serializable
data class ChangePasswordRequest(val currentPassword: String, val newPassword: String)

interface AuthApi {
    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): AuthResponse

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse

    @GET("auth/me")
    suspend fun getMe(): MeResponse

    @PATCH("auth/me")
    suspend fun updateMe(@Body request: UpdateMeRequest): MeResponse

    @PATCH("auth/password")
    suspend fun changePassword(@Body request: ChangePasswordRequest): Response<Unit>
}
