package com.servicescout.app.data.remote

import kotlinx.serialization.Serializable
import retrofit2.http.GET

/** Business rules from GET /config. The defaults are the app's fallback when the API can't be reached. */
@Serializable
data class AppConfig(
    val serviceFeeRate: Double = 0.05,
    val checkFee: Double = 50_000.0,
    val maxTimeProposals: Int = 3,
    val planMinRating: Double = 4.7,
)

interface ConfigApi {
    @GET("config")
    suspend fun get(): AppConfig
}
