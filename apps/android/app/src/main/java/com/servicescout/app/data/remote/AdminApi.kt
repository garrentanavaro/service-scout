package com.servicescout.app.data.remote

import com.servicescout.app.data.model.Booking
import com.servicescout.app.data.model.MaintenancePlan
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.data.model.TechnicianDocument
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
    val isCertified: Boolean = false,
    val promotedUntil: String? = null,
    val documents: List<TechnicianDocument> = emptyList(),
)

/** AD9: percentages in whole points (15 = +15%). The standard prices themselves live on the categories. */
@Serializable
data class PricingSettings(
    val certifiedPct: Double = 15.0,
    val topRatedPct: Double = 10.0,
    val topRatedMinRating: Double = 4.8,
    val topRatedMinReviews: Int = 20,
    val newTechPct: Double = -10.0,
    val newTechMaxJobs: Int = 5,
    val maxTotalPct: Double = 25.0,
)

/** AD10: every plan with its subscriber count, plus totals. [revenue] = all plans paid so far. */
@Serializable
data class AdminPlansDto(
    val plans: List<MaintenancePlan> = emptyList(),
    val activeSubscribers: Int = 0,
    val revenue: Double = 0.0,
    /** Share of plans renewed out of those that came up for renewal (0..1); null until one has. */
    val renewalRate: Double? = null,
)

@Serializable
data class PlanRequest(
    val name: String,
    val description: String?,
    val price: Double,
    val period: String,
    val visits: Int,
    val maxUnits: Int,
    val categoryIds: List<String>,
    val active: Boolean,
)

/** [note] is required with REUPLOAD: it tells the technician what to fix. */
@Serializable
data class DocumentReviewRequest(val status: String, val note: String? = null)

@Serializable
data class AdminCategoryDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val basePrice: Double,
    val technicianCount: Int,
)

/** AD1 Platform: counts plus money paid through Midtrans ([gmv] = customers' spend, [revenue] = ServiceScout's share). */
@Serializable
data class AdminPlatformDto(
    val customers: Int,
    val technicians: Int,
    val categories: Int,
    val paidJobs: Int = 0,
    val gmv: Double = 0.0,
    val revenue: Double = 0.0,
    val revenueCommission: Double = 0.0,
    val revenueBoosts: Double = 0.0,
    val revenuePlans: Double = 0.0,
)

/** A customer or technician on the admin Users screen (AD7). */
@Serializable
data class AdminUser(
    val id: String,
    val name: String,
    val email: String,
    val phone: String,
    /** CUSTOMER or TECHNICIAN */
    val role: String,
    val joinedAt: String,
    val isSuspended: Boolean = false,
    val suspendedAt: String? = null,
    /** End of a timed suspension; null when indefinite or not suspended. */
    val suspendedUntil: String? = null,
    val suspendedIndefinitely: Boolean = false,
    val suspensionReason: String? = null,
    /** Customers: bookings made. Technicians: jobs completed. */
    val bookingCount: Int = 0,
    val technicianId: String? = null,
    val verificationStatus: String? = null,
    val rating: Double? = null,
    val totalReviews: Int? = null,
    val serviceArea: String? = null,
    val avatarUrl: String? = null,
) {
    val isTechnician: Boolean get() = role == "TECHNICIAN"
}

@Serializable
data class AdminUserBooking(
    val id: String,
    val categoryName: String,
    /** The technician for a customer, the customer for a technician. */
    val counterpartName: String,
    val scheduledAt: String,
    val totalPrice: Double,
    val status: String,
    val cancelledBy: String? = null,
)

/** User detail: the list row plus stats and the latest 3 bookings. */
@Serializable
data class AdminUserDetail(
    val id: String,
    val name: String,
    val email: String,
    val phone: String,
    val role: String,
    val joinedAt: String,
    val isSuspended: Boolean = false,
    val suspendedAt: String? = null,
    val suspendedUntil: String? = null,
    val suspendedIndefinitely: Boolean = false,
    val suspensionReason: String? = null,
    val bookingCount: Int = 0,
    val technicianId: String? = null,
    val verificationStatus: String? = null,
    val rating: Double? = null,
    val totalReviews: Int? = null,
    val serviceArea: String? = null,
    /** Customers only: total of their completed bookings, and reviews they wrote. */
    val totalSpent: Double? = null,
    val reviewsGiven: Int? = null,
    val recentBookings: List<AdminUserBooking> = emptyList(),
    val avatarUrl: String? = null,
) {
    val isTechnician: Boolean get() = role == "TECHNICIAN"
}

/** Send [durationMinutes] for a timed suspension, or [indefinite] = true. */
@Serializable
data class SuspendRequest(val reason: String?, val durationMinutes: Int? = null, val indefinite: Boolean? = null)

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

    @GET("admin/users")
    suspend fun getUsers(): List<AdminUser>

    @GET("admin/users/{id}")
    suspend fun getUser(@Path("id") id: String): AdminUserDetail

    @PATCH("admin/users/{id}/suspend")
    suspend fun suspendUser(@Path("id") id: String, @Body body: SuspendRequest): AdminUserDetail

    @PATCH("admin/users/{id}/lift-suspension")
    suspend fun liftSuspension(@Path("id") id: String): AdminUserDetail

    /** AD7: emails the user a code to set a new password. */
    @POST("admin/users/{id}/send-password-reset")
    suspend fun sendPasswordReset(@Path("id") id: String): ForgotPasswordResponse

    @GET("admin/platform")
    suspend fun getPlatform(): AdminPlatformDto

    @PATCH("admin/documents/{id}")
    suspend fun reviewDocument(@Path("id") id: String, @Body body: DocumentReviewRequest): TechnicianDocument

    @GET("admin/pricing")
    suspend fun getPricing(): PricingSettings

    @GET("admin/plans")
    suspend fun getPlans(): AdminPlansDto

    @POST("admin/plans")
    suspend fun createPlan(@Body body: PlanRequest): MaintenancePlan

    @PATCH("admin/plans/{id}")
    suspend fun updatePlan(@Path("id") id: String, @Body body: PlanRequest): MaintenancePlan

    @PATCH("admin/pricing")
    suspend fun updatePricing(@Body body: PricingSettings): PricingSettings
}
