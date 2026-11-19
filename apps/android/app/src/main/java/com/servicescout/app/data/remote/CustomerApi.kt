package com.servicescout.app.data.remote

import com.servicescout.app.data.model.*
import okhttp3.MultipartBody
import retrofit2.http.*

interface CategoryApi {
    @GET("categories")
    suspend fun getCategories(): List<ServiceCategory>
}

interface RepairRequestApi {
    @POST("repair-requests")
    suspend fun createRepairRequest(@Body body: CreateRepairRequestBody): RepairRequest

    @GET("repair-requests")
    suspend fun getMyRepairRequests(): List<RepairRequest>

    @GET("repair-requests/{id}")
    suspend fun getRepairRequest(@Path("id") id: String): RepairRequest

    /** [radiusKm] null = the server's default radius; C4 passes the wider one. */
    @GET("repair-requests/{id}/matches")
    suspend fun getMatches(@Path("id") id: String, @Query("radiusKm") radiusKm: Int? = null): List<TechnicianMatch>

    @PATCH("repair-requests/{id}/cancel")
    suspend fun cancelRequest(@Path("id") id: String): RepairRequest

    /** C4 "Notify me": one push when a technician who can take this request comes online. */
    @POST("repair-requests/{id}/watch")
    suspend fun watchRequest(@Path("id") id: String): retrofit2.Response<Unit>
}

interface BookingApi {
    @POST("bookings")
    suspend fun createBooking(@Body body: BookingRequest): Booking

    @POST("bookings/{id}/review")
    suspend fun createReview(@Path("id") id: String, @Body body: ReviewRequest): BookingReview

    @GET("bookings")
    suspend fun getMyBookings(): List<Booking>

    @GET("bookings/{id}")
    suspend fun getBooking(@Path("id") id: String): Booking

    @PATCH("bookings/{id}/cancel")
    suspend fun cancelBooking(@Path("id") id: String, @Body body: CancelBookingRequest): Booking

    @PATCH("bookings/{id}/accept-proposal")
    suspend fun acceptProposal(@Path("id") id: String): Booking

    @PATCH("bookings/{id}/reject-proposal")
    suspend fun rejectProposal(@Path("id") id: String): Booking

    @GET("bookings/{id}/location")
    suspend fun getLocation(@Path("id") id: String): LiveLocation

    @POST("bookings/{id}/pay")
    suspend fun startPayment(@Path("id") id: String): PaymentSession

    @POST("bookings/{id}/pay/refresh")
    suspend fun refreshPayment(@Path("id") id: String): Booking

    @PATCH("bookings/{id}/extra-charges/{chargeId}/approve")
    suspend fun approveExtraCharge(@Path("id") id: String, @Path("chargeId") chargeId: String): Booking

    @PATCH("bookings/{id}/extra-charges/{chargeId}/decline")
    suspend fun declineExtraCharge(@Path("id") id: String, @Path("chargeId") chargeId: String): Booking
}

/** Booking chat, used by both the customer and the technician of a booking. */
/** One update on a booking, from the reader's side (GET /notifications). [name] is the other person on the booking. */
@kotlinx.serialization.Serializable
data class AppNotification(
    val id: String,
    val type: String,
    val actorRole: String? = null,
    val createdAt: String,
    /** Booking updates; null for plan visits. */
    val bookingId: String? = null,
    val requestId: String? = null,
    /** The category, or the plan's name for PLAN_ updates. */
    val categoryName: String,
    val name: String,
    /** Plan visit updates (types starting with PLAN_). */
    val visitId: String? = null,
    val subscriptionId: String? = null,
    val visitNumber: Int? = null,
    val visitsTotal: Int? = null,
)

interface NotificationApi {
    @GET("notifications")
    suspend fun list(): List<AppNotification>
}

/** Maintenance plans (C15): the plans, and the customer's own plan. */
interface PlanApi {
    @GET("plans")
    suspend fun getPlans(): List<MaintenancePlan>

    @GET("subscriptions/me")
    suspend fun getMine(): MySubscription

    @POST("subscriptions")
    suspend fun subscribe(@Body body: SubscribeRequest): SubscriptionSession

    @POST("subscriptions/{id}/refresh")
    suspend fun refresh(@Path("id") id: String): CustomerSubscription

    @POST("subscriptions/{id}/renew")
    suspend fun renew(@Path("id") id: String): com.servicescout.app.data.model.RenewalSession

    @PATCH("subscriptions/visits/{id}/reschedule")
    suspend fun reschedule(@Path("id") visitId: String, @Body body: RescheduleVisitRequest): MySubscription
}

interface ChatApi {
    @GET("bookings/{id}/messages")
    suspend fun getMessages(@Path("id") bookingId: String, @Query("after") after: String? = null): ChatThread

    @POST("bookings/{id}/messages")
    suspend fun sendMessage(@Path("id") bookingId: String, @Body body: SendMessageRequest): ChatMessage

    /** The same chat on a maintenance plan (My plan, T10). */
    @GET("subscriptions/{id}/messages")
    suspend fun getPlanMessages(@Path("id") subscriptionId: String, @Query("after") after: String? = null): ChatThread

    @POST("subscriptions/{id}/messages")
    suspend fun sendPlanMessage(@Path("id") subscriptionId: String, @Body body: SendMessageRequest): ChatMessage
}

interface TechnicianApi {
    @GET("technicians/{id}")
    suspend fun getTechnician(@Path("id") id: String): TechnicianDetail

    @GET("technicians/{id}/reviews")
    suspend fun getReviews(@Path("id") id: String): ReviewsResponse

    @GET("favorites")
    suspend fun getFavorites(): List<SavedTechnician>

    @PUT("favorites/{technicianId}")
    suspend fun saveFavorite(@Path("technicianId") technicianId: String): FavoriteState

    @DELETE("favorites/{technicianId}")
    suspend fun removeFavorite(@Path("technicianId") technicianId: String): FavoriteState
}

interface TechnicianDashboardApi {
    @GET("technician/profile")
    suspend fun getProfile(): TechnicianProfile

    @PATCH("technician/profile")
    suspend fun updateProfile(@Body body: UpdateProfileRequest): TechnicianProfile

    @PATCH("technician/availability")
    suspend fun updateAvailability(@Body body: UpdateAvailabilityRequest): TechnicianProfile

    @GET("technician/bookings")
    suspend fun getBookings(): List<TechnicianBooking>

    @GET("technician/bookings/{id}")
    suspend fun getBookingById(@Path("id") id: String): TechnicianBooking

    @GET("technician/earnings")
    suspend fun getEarnings(): EarningsSummary

    @GET("technician/documents")
    suspend fun getDocuments(): List<TechnicianDocument>

    @PUT("technician/documents/{type}")
    suspend fun uploadDocument(@Path("type") type: String, @Body body: DocumentUploadRequest): TechnicianDocument

    @DELETE("technician/documents/PORTFOLIO/photos")
    suspend fun removePortfolioPhoto(@Query("url") url: String): com.servicescout.app.data.model.PortfolioAfterRemove

    @POST("technician/documents/submit")
    suspend fun submitDocuments(): com.servicescout.app.data.model.DocumentsSubmitted

    @GET("technician/promotions")
    suspend fun getPromotions(): PromotionOverview

    @POST("technician/promotions")
    suspend fun startPromotion(@Body body: PromotionRequest): PromotionSession

    @POST("technician/promotions/{id}/refresh")
    suspend fun refreshPromotion(@Path("id") id: String): PromotionOverview

    @GET("technician/plan-visits")
    suspend fun getPlanVisits(): PlanVisitsOverview

    @GET("technician/plan-visits/{id}")
    suspend fun getPlanVisit(@Path("id") id: String): PlanVisitDetail

    @PATCH("technician/plan-visits/{id}/start")
    suspend fun startPlanVisit(@Path("id") id: String): PlanVisitDetail

    @PATCH("technician/plan-visits/{id}/complete")
    suspend fun completePlanVisit(@Path("id") id: String, @Body body: CompleteVisitRequest): PlanVisitDetail

    /** [answer] is "accept" or "decline". */
    @PATCH("technician/plan-visits/{id}/reschedule/{answer}")
    suspend fun answerReschedule(@Path("id") id: String, @Path("answer") answer: String): PlanVisitDetail

    @POST("technician/plans/{subscriptionId}/take")
    suspend fun takePlan(@Path("subscriptionId") subscriptionId: String): PlanVisitsOverview

    @PATCH("bookings/{id}/accept")
    suspend fun acceptBooking(@Path("id") id: String): TechnicianBooking

    @PATCH("bookings/{id}/decline")
    suspend fun declineBooking(@Path("id") id: String): TechnicianBooking

    @PATCH("bookings/{id}/propose-time")
    suspend fun proposeTime(@Path("id") id: String, @Body body: ProposeTimeRequest): TechnicianBooking

    @POST("bookings/{id}/extra-charges")
    suspend fun addExtraCharge(@Path("id") id: String, @Body body: ExtraChargeRequest): TechnicianBooking

    @PATCH("bookings/{id}/close-check")
    suspend fun closeCheckVisit(@Path("id") id: String): TechnicianBooking

    @PATCH("bookings/{id}/on-the-way")
    suspend fun onTheWay(@Path("id") id: String, @Body body: OnTheWayRequest): TechnicianBooking

    @PATCH("bookings/{id}/location")
    suspend fun updateLocation(@Path("id") id: String, @Body body: LocationRequest): LiveLocation

    @PATCH("bookings/{id}/start")
    suspend fun startJob(@Path("id") id: String): TechnicianBooking

    @PATCH("bookings/{id}/complete")
    suspend fun completeJob(@Path("id") id: String, @Body body: CompleteJobRequest): TechnicianBooking
}

interface UploadApi {
    @Multipart
    @POST("upload")
    suspend fun uploadPhoto(@Part photo: MultipartBody.Part): UploadResponse
}
