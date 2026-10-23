package com.servicescout.app.data.repository

import com.servicescout.app.data.remote.AddressApi
import com.servicescout.app.data.remote.SaveAddressRequest
import com.servicescout.app.data.remote.SavedAddress
import com.servicescout.app.data.remote.UpdateAddressRequest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AddressRepository @Inject constructor(private val api: AddressApi) {
    suspend fun list(): List<SavedAddress> = api.list()

    suspend fun create(request: SaveAddressRequest): SavedAddress = api.create(request)

    suspend fun update(id: String, request: UpdateAddressRequest): SavedAddress = api.update(id, request)

    suspend fun makeDefault(id: String): SavedAddress = api.update(id, UpdateAddressRequest(isDefault = true))

    suspend fun delete(id: String) {
        val response = api.delete(id)
        if (!response.isSuccessful) throw retrofit2.HttpException(response)
    }
}
