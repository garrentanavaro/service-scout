package com.servicescout.app.data.remote

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.POST
import retrofit2.http.Path

@Serializable
data class DeviceBody(val token: String)

/** The phones that get this account's push notifications. */
interface DeviceApi {
    @POST("devices")
    suspend fun register(@Body body: DeviceBody): Response<Unit>

    @DELETE("devices/{token}")
    suspend fun unregister(@Path("token") token: String): Response<Unit>
}
