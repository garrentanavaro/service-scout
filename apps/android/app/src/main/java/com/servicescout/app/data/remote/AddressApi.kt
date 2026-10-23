package com.servicescout.app.data.remote

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

/** A customer's saved place (Home, Office...). Exactly one is the default while any exist. */
@Serializable
data class SavedAddress(
    val id: String,
    val label: String,
    val address: String,
    val note: String? = null,
    val latitude: Double,
    val longitude: Double,
    val isDefault: Boolean = false,
)

@Serializable
data class SaveAddressRequest(
    val label: String,
    val address: String,
    val note: String?,
    val latitude: Double,
    val longitude: Double,
    val isDefault: Boolean = false,
)

/** Only the fields that change; [isDefault] can only be set to true (the old default then clears). */
@Serializable
data class UpdateAddressRequest(
    val label: String? = null,
    val address: String? = null,
    val note: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isDefault: Boolean? = null,
)

interface AddressApi {
    @GET("addresses")
    suspend fun list(): List<SavedAddress>

    @POST("addresses")
    suspend fun create(@Body body: SaveAddressRequest): SavedAddress

    @PATCH("addresses/{id}")
    suspend fun update(@Path("id") id: String, @Body body: UpdateAddressRequest): SavedAddress

    @DELETE("addresses/{id}")
    suspend fun delete(@Path("id") id: String): Response<Unit>
}
