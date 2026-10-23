package com.servicescout.app.data.remote

import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

/** A place from the address search: "Jl. Senopati No. 42" and "Kebayoran Baru, Jakarta Selatan · 12190". */
@Serializable
data class Place(val name: String = "", val area: String = "", val latitude: Double, val longitude: Double) {
    /** One line for the request: name and area together. */
    val fullAddress: String get() = listOf(name, area).filter { it.isNotBlank() }.joinToString(", ")
}

/** Address search for the map picker (C2), through the API's Nominatim proxy. */
interface GeoApi {
    @GET("geo/search")
    suspend fun search(@Query("q") query: String, @Query("lat") lat: Double?, @Query("lng") lng: Double?): List<Place>

    @GET("geo/reverse")
    suspend fun reverse(@Query("lat") lat: Double, @Query("lng") lng: Double): Place
}
