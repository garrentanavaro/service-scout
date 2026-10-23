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
    /** Matching looks this far around a request; C4 can widen it once to [widenRadiusKm]. */
    val matchRadiusKm: Int = 10,
    val widenRadiusKm: Int = 25,
    /** Where the map starts when the phone has no location yet (the service area). */
    val defaultLocation: ConfigLocation = ConfigLocation(),
    val support: SupportContacts = SupportContacts(),
)

@Serializable
data class ConfigLocation(val latitude: Double = -6.2088, val longitude: Double = 106.8456, val label: String = "Jakarta")

/** Help screen contacts; a null one has no button. [whatsapp] is digits only, e.g. "6281234567890". */
@Serializable
data class SupportContacts(val whatsapp: String? = null, val email: String? = null)

interface ConfigApi {
    @GET("config")
    suspend fun get(): AppConfig
}
