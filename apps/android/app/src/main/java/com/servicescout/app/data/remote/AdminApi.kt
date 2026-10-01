package com.servicescout.app.data.remote

import com.servicescout.app.data.model.Booking
import com.servicescout.app.data.model.ServiceCategory
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

@Serializable
data class AdminServiceDto(val category: ServiceCategory, val price: Double)

@Serializable
data class AdminTechnicianDto(
    val id: String,
    val userId: String,
    val name: String,
    val email: String,
    val phone: String,
    val bio: String? = null,
    val serviceAreas: List<String> = emptyList(),
    val basePrice: Double,
    val verificationStatus: String,
    val isAvailable: Boolean,
    val rating: Double,
    val totalReviews: Int,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val joinedAt: String,
    val jobsDone: Int,
    val services: List<AdminServiceDto> = emptyList(),
)

@Serializable
data class AdminCategoryDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val basePrice: Double,
    val technicianCount: Int,
)

@Serializable
data class AdminPlatformDto(val customers: Int, val technicians: Int, val categories: Int)

@Serializable
data class VerificationRequest(val status: String)

@Serializable
data class CategoryRequest(val name: String, val description: String?, val basePrice: Double)

/** ADMIN-only endpoints (services/api/src/routes/admin.routes.ts). */
interface AdminApi {
    @GET("admin/technicians")
    suspend fun getTechnicians(): List<AdminTechnicianDto>

    @PATCH("admin/technicians/{id}/verification")
    suspend fun setVerification(@Path("id") id: String, @Body body: VerificationRequest): AdminTechnicianDto

    @GET("admin/bookings")
    suspend fun getBookings(): List<Booking>

    @PATCH("admin/bookings/{id}/cancel")
    suspend fun cancelBooking(@Path("id") id: String): Booking

    @GET("admin/categories")
    suspend fun getCategories(): List<AdminCategoryDto>

    @POST("admin/categories")
    suspend fun createCategory(@Body body: CategoryRequest): AdminCategoryDto

    @PATCH("admin/categories/{id}")
    suspend fun updateCategory(@Path("id") id: String, @Body body: CategoryRequest): AdminCategoryDto

    @GET("admin/platform")
    suspend fun getPlatform(): AdminPlatformDto
}
