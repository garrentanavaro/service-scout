package com.servicescout.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class ServiceCategory(
    val id: String,
    val name: String,
    val description: String? = null,
    val basePrice: Double
)

@Serializable
data class RepairRequest(
    val id: String,
    val customerId: String,
    val categoryId: String,
    val description: String,
    val photoUrl: String? = null,
    val latitude: Double,
    val longitude: Double,
    val status: String,
    val createdAt: String,
    val updatedAt: String,
    val category: ServiceCategory,
    val bookings: List<Booking>? = null,
    /** Picked on the map (C2); null for requests made before the picker. */
    val address: String? = null,
    val addressNote: String? = null
)

@Serializable
data class CreateRepairRequestBody(
    val categoryId: String,
    val description: String,
    val photoUrl: String? = null,
    val latitude: Double,
    val longitude: Double,
    val address: String? = null,
    val addressNote: String? = null,
)

@Serializable
data class TechnicianMatch(
    val id: String,
    val userId: String,
    val name: String,
    /** Profile photo ("/uploads/..."); null shows initials. */
    val avatarUrl: String? = null,
    val bio: String? = null,
    val rating: Double,
    val totalReviews: Int,
    val basePrice: Double,
    val distanceKm: Double,
    val serviceCategories: List<String>,
    /** Saved with the heart. Saved technicians come back first in matching. */
    val isFavorite: Boolean = false,
    /** Has an accepted certificate (AD3). */
    val isCertified: Boolean = false,
    /** Has a paid boost running (T9). Only breaks ties after rating in matching. */
    val isPromoted: Boolean = false,
    /** Bought the Verified badge (T9). */
    val isVerified: Boolean = false,
    /** How [basePrice] was built from the category's standard price; null outside matching. */
    val pricing: TechnicianPricing? = null,
)

/** One pricing rule that applies to a technician: CERTIFIED, TOP_RATED or NEW, in percent (15 = +15%). */
@Serializable
data class PriceAdjustment(val key: String, val percent: Double)

/** Standard price + adjustments (capped) = the technician's price, rounded to Rp 1.000. */
@Serializable
data class TechnicianPricing(
    val standardPrice: Double,
    val adjustments: List<PriceAdjustment> = emptyList(),
    val totalPercent: Double = 0.0,
    val finalPrice: Double,
)

@Serializable
data class BookingRequest(
    val repairRequestId: String,
    val technicianId: String,
    val scheduledAt: String
)

/** Same cap as the API: a technician can suggest a new time this many times per booking. */
val MAX_TIME_PROPOSALS: Int get() = com.servicescout.app.data.repository.RemoteConfig.current.maxTimeProposals

@Serializable
data class ProposeTimeRequest(
    val proposedAt: String
)

@Serializable
data class TechnicianDetail(
    val id: String,
    val userId: String,
    val bio: String? = null,
    val verificationStatus: String,
    val basePrice: Double,
    val rating: Double,
    val totalReviews: Int,
    val isAvailable: Boolean,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val user: TechnicianUser? = null,
    val services: List<TechnicianServiceItem>? = null,
    val isFavorite: Boolean = false,
)

/** C16 Saved technicians row (GET /favorites). */
@Serializable
data class SavedTechnician(
    val id: String,
    val userId: String,
    val name: String,
    val bio: String? = null,
    val rating: Double,
    val totalReviews: Int,
    val basePrice: Double,
    val isAvailable: Boolean,
    val serviceCategories: List<String> = emptyList(),
    /** Finished jobs this technician did for the signed-in customer. */
    val completedWithYou: Int = 0,
    val savedAt: String,
    val isCertified: Boolean = false,
    val avatarUrl: String? = null,
)

/** Reply to saving / removing a saved technician. */
@Serializable
data class FavoriteState(val technicianId: String, val isFavorite: Boolean)

// Used by technician dashboard profile screen
@Serializable
data class TechnicianProfile(
    val id: String,
    val userId: String,
    val bio: String? = null,
    val verificationStatus: String,
    val serviceAreas: List<String> = emptyList(),
    val basePrice: Double,
    val rating: Double,
    val totalReviews: Int,
    val isAvailable: Boolean,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val user: TechnicianUser,
    val services: List<TechnicianServiceItem>? = null,
    val isCertified: Boolean = false,
    val isPromoted: Boolean = false,
    val promotedUntil: String? = null,
    val documents: List<TechnicianDocument> = emptyList(),
    /** T8 "Submit for review"; null until the technician sends their documents. */
    val documentsSubmittedAt: String? = null,
    /** Left out by PATCH /technician/profile; only GET returns it. */
    val pricing: ProfilePricing? = null,
)

/** T7 "Your prices": the rules that apply to this technician and what each service comes out to. */
@Serializable
data class ProfilePricing(
    val adjustments: List<PriceAdjustment> = emptyList(),
    val totalPercent: Double = 0.0,
    val prices: List<ServicePrice> = emptyList(),
)

@Serializable
data class ServicePrice(val categoryId: String, val categoryName: String, val standardPrice: Double, val price: Double)

/** T8 / AD3: type ID_CARD | CERTIFICATE | SELFIE, status PENDING | ACCEPTED | REUPLOAD ([note] says why). */
@Serializable
data class TechnicianDocument(
    val id: String,
    val type: String,
    val url: String,
    val status: String,
    val note: String? = null,
    val createdAt: String,
    val reviewedAt: String? = null,
    /** PORTFOLIO only: every photo, [url] is the first. */
    val photos: List<String> = emptyList(),
)

/** DELETE /technician/documents/PORTFOLIO/photos: the portfolio left, or null after its last photo. */
@Serializable
data class PortfolioAfterRemove(val document: TechnicianDocument? = null)

@Serializable
data class DocumentUploadRequest(val url: String)

/** T9: the boost plans, the boost running now, a payment page still open, and whether this technician may buy. */
@Serializable
data class PromotionOverview(
    val plans: List<PromotionPlan> = emptyList(),
    val active: ActivePromotion? = null,
    val pending: PendingPromotion? = null,
    val canBuy: Boolean = false,
    val sandbox: Boolean = true,
    val badge: BadgeOffer? = null,
)

/** T9 Verified badge: its price, when the running one ends (null = none), and whether this technician may buy it. */
@Serializable
data class BadgeOffer(val price: Double, val endsAt: String? = null, val canBuy: Boolean = false)

@Serializable
data class DocumentsSubmitted(val documentsSubmittedAt: String? = null)

@Serializable
data class PromotionPlan(val plan: String, val days: Int, val price: Double)

@Serializable
data class ActivePromotion(val id: String, val plan: String, val startsAt: String? = null, val endsAt: String? = null, val method: String? = null)

@Serializable
data class PendingPromotion(val id: String, val plan: String, val price: Double, val redirectUrl: String? = null)

@Serializable
data class PromotionRequest(val plan: String)

/** POST /technician/promotions: the Midtrans page to open. */
@Serializable
data class PromotionSession(val promotionId: String, val orderId: String, val redirectUrl: String? = null, val sandbox: Boolean = true)

@Serializable
data class UpdateProfileRequest(
    val bio: String? = null,
    val serviceAreas: List<String>? = null,
    val categoryIds: List<String>? = null,
    // Work location; null fields aren't sent, so a normal profile save leaves it unchanged
    val latitude: Double? = null,
    val longitude: Double? = null
)

@Serializable
data class CancelBookingRequest(val reason: String? = null)

@Serializable
data class UpdateAvailabilityRequest(val isAvailable: Boolean)

@Serializable
data class TechnicianUser(
    val id: String,
    val name: String,
    val email: String = "", // left out by the public technician profile (GET /technicians/:id)
    val phone: String? = null,
    val avatarUrl: String? = null,
)

@Serializable
data class TechnicianServiceItem(
    val id: String,
    val categoryId: String,
    val customPrice: Double? = null,
    val category: ServiceCategory
)

@Serializable
data class Review(
    val id: String,
    val rating: Int,
    val comment: String? = null,
    val createdAt: String,
    val customer: ReviewCustomer? = null
)

@Serializable
data class ReviewCustomer(val id: String, val name: String)

@Serializable
data class ReviewsResponse(
    val reviews: List<Review>,
    val total: Int,
    val page: Int,
    val totalPages: Int
)

/** The customer's review of a finished job (one per booking). */
@Serializable
data class BookingReview(
    val id: String,
    val rating: Int,
    val comment: String? = null,
    val createdAt: String
)

@Serializable
data class ReviewRequest(val rating: Int, val comment: String? = null)

// Customer-facing Booking (from /bookings)
@Serializable
data class Booking(
    val id: String,
    val repairRequestId: String,
    val customerId: String,
    val technicianId: String,
    val scheduledAt: String,
    val proposedAt: String? = null,
    val proposedBy: String? = null,
    val proposalCount: Int = 0, // times the technician has suggested a new time (max MAX_TIME_PROPOSALS)
    val cancelledBy: String? = null, // "CUSTOMER", "TECHNICIAN" or "ADMIN"; null on bookings cancelled before this field existed
    val cancelReason: String? = null,
    val status: String,
    val totalPrice: Double,
    val paymentStatus: String,
    val createdAt: String,
    val updatedAt: String,
    val technician: BookingTechnician? = null,
    val customer: TechnicianUser? = null,
    val repairRequest: BookingRepairRequest? = null,
    val review: BookingReview? = null,
    /** Live location while ON_THE_WAY (cleared once the job starts). */
    val techLatitude: Double? = null,
    val techLongitude: Double? = null,
    val techLocationAt: String? = null,
    /** Finish-job report: what was done, a note, and before/after photos. */
    val completionWork: List<String> = emptyList(),
    val completionNote: String? = null,
    val photos: List<JobPhoto> = emptyList(),
    /** Status history, oldest first (BOOKED, ACCEPTED, ON_THE_WAY, STARTED, EXTRA_REQUESTED, STOPPED, COMPLETED, ...). */
    val events: List<BookingEvent> = emptyList(),
    /** The service itself, before extras and the 5% fee. */
    val servicePrice: Double = 0.0,
    /** Parts or work added during the job, oldest first. */
    val extraCharges: List<ExtraCharge> = emptyList(),
    /** The demo payment, once the customer has paid. */
    val payment: Payment? = null,
)

@Serializable
data class BookingTechnician(
    val id: String,
    val user: TechnicianUser? = null
)

@Serializable
data class BookingRepairRequest(
    val id: String,
    val description: String,
    val photoUrl: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val status: String? = null,
    val category: ServiceCategory,
    val customer: TechnicianUser? = null,
    val address: String? = null,
    val addressNote: String? = null,
)

// Technician-facing booking (from /technician/bookings)
@Serializable
data class TechnicianBooking(
    val id: String,
    val scheduledAt: String,
    val proposedAt: String? = null,
    val proposedBy: String? = null,
    val proposalCount: Int = 0,
    val status: String,
    val totalPrice: Double,
    val paymentStatus: String,
    val createdAt: String,
    val updatedAt: String,
    val customer: TechnicianUser,
    val repairRequest: BookingRepairRequest,
    val review: BookingReview? = null,
    /** Live location while ON_THE_WAY (cleared once the job starts). */
    val techLatitude: Double? = null,
    val techLongitude: Double? = null,
    val techLocationAt: String? = null,
    /** Finish-job report: what was done, a note, and before/after photos. */
    val completionWork: List<String> = emptyList(),
    val completionNote: String? = null,
    val photos: List<JobPhoto> = emptyList(),
    /** Status history, oldest first (BOOKED, ACCEPTED, ON_THE_WAY, STARTED, EXTRA_REQUESTED, STOPPED, COMPLETED, ...). */
    val events: List<BookingEvent> = emptyList(),
    /** The service itself, before extras and the 5% fee. */
    val servicePrice: Double = 0.0,
    /** Parts or work added during the job, oldest first. */
    val extraCharges: List<ExtraCharge> = emptyList(),
    /** The demo payment, once the customer has paid. */
    val payment: Payment? = null,
)

/** A part or extra work added during the job; [status] is PENDING, APPROVED or DECLINED. */
@Serializable
data class ExtraCharge(
    val id: String,
    val item: String,
    val note: String? = null,
    val amount: Double,
    val required: Boolean = false,
    val status: String,
    val createdAt: String,
    val decidedAt: String? = null,
)

/**
 * Payment for a finished or stopped booking, through Midtrans. [status] is PENDING (page open), PAID or FAILED;
 * [method] (QRIS, EWALLET, TRANSFER, CARD, OTHER) is known once paid. [provider] is DEMO for older in-app payments.
 */
@Serializable
data class Payment(
    val id: String,
    val orderId: String = "",
    val provider: String = "MIDTRANS",
    val method: String? = null,
    val amount: Double,
    val status: String,
    val redirectUrl: String? = null,
    val paidAt: String? = null,
)

/** POST /bookings/:id/pay: the Midtrans payment page to open. [sandbox] = test money only. */
@Serializable
data class PaymentSession(val orderId: String, val redirectUrl: String? = null, val sandbox: Boolean = true)

/** One chat message; [mine] is true when the signed-in user sent it. */
@Serializable
data class ChatMessage(val id: String, val senderId: String, val content: String, val createdAt: String, val mine: Boolean)

/** GET /bookings/:id/messages: the messages, and whether the chat is still open for writing. */
@Serializable
data class ChatThread(val canSend: Boolean, val messages: List<ChatMessage>)

@Serializable
data class SendMessageRequest(val content: String)

@Serializable
data class ExtraChargeRequest(val item: String, val amount: Long, val required: Boolean, val note: String? = null)

/** One status change in a booking's history. */
@Serializable
data class BookingEvent(val id: String, val type: String, val actorRole: String? = null, val createdAt: String)

/** A photo in the finish-job report; [label] is BEFORE, AFTER or null. */
@Serializable
data class JobPhoto(val id: String, val url: String, val label: String? = null)

/** GET /bookings/:id/location: where the technician is while on the way. */
@Serializable
data class LiveLocation(val status: String, val latitude: Double? = null, val longitude: Double? = null, val updatedAt: String? = null)

@Serializable
data class LocationRequest(val latitude: Double, val longitude: Double)

/** "On the way": the first location fix, or nothing (sent as {}) when location is off. */
@Serializable
data class OnTheWayRequest(val latitude: Double? = null, val longitude: Double? = null)

@Serializable
data class JobPhotoRequest(val url: String, val label: String? = null)

@Serializable
data class CompleteJobRequest(val work: List<String>, val note: String?, val photos: List<JobPhotoRequest>)

// Earnings
@Serializable
data class EarningsSummary(
    val total: Double,
    val thisMonth: Double,
    val completedCount: Int,
    val bookings: List<EarningEntry>
)

@Serializable
data class EarningEntry(
    val id: String,
    val completedAt: String,
    val totalPrice: Double,
    val customerName: String,
    val categoryName: String,
    val rating: Int? = null, // the customer's review, if they left one
    /** What the technician keeps: the total without the 5% fee. */
    val earned: Double = totalPrice,
    /** Stopped job paid as a visit & check fee. */
    val checkVisit: Boolean = false,
    /** A finished maintenance-plan visit ([categoryName] then reads "Family plan · visit 1 of 4"). */
    val planVisit: Boolean = false,
)

/** A maintenance plan (C15, AD10). [price] is per [period] (YEAR or MONTH); [visits] per period too. */
@Serializable
data class MaintenancePlan(
    val id: String,
    val name: String,
    val description: String? = null,
    val price: Double,
    val period: String,
    val visits: Int,
    val maxUnits: Int,
    val categoryIds: List<String> = emptyList(),
    val active: Boolean = true,
    val categories: List<ServiceCategory> = emptyList(),
    /** Admin list only: active subscribers. */
    val subscribers: Int = 0,
    /** C15 "Most popular": the plan most customers are on. */
    val popular: Boolean = false,
)

/** An appliance the plan covers, e.g. "Living room AC" (AC). */
@Serializable
data class PlanUnit(val name: String, val categoryId: String)

/** One visit of a plan: SCHEDULED, IN_PROGRESS or COMPLETED. */
@Serializable
data class PlanVisit(
    val id: String,
    val number: Int,
    val scheduledAt: String,
    val status: String,
    val payout: Double = 0.0,
    val note: String? = null,
    val completedAt: String? = null,
    /** A new time the customer asked for, waiting for the technician's answer. */
    val proposedAt: String? = null,
)

@Serializable
data class PlanTechnician(val id: String, val name: String, val rating: Double, val totalReviews: Int = 0, val avatarUrl: String? = null)

/** The customer's plan: PENDING_PAYMENT until Midtrans confirms, then ACTIVE until [endsAt]. */
@Serializable
data class CustomerSubscription(
    val id: String,
    val planId: String,
    val status: String,
    val price: Double,
    val visitsTotal: Int,
    val units: List<PlanUnit> = emptyList(),
    val address: String,
    val firstVisitAt: String,
    val orderId: String = "",
    val redirectUrl: String? = null,
    val method: String? = null,
    val paidAt: String? = null,
    val startsAt: String? = null,
    val endsAt: String? = null,
    val plan: MaintenancePlan,
    /** Null while ServiceScout is finding a top-rated technician. */
    val technician: PlanTechnician? = null,
    val visits: List<PlanVisit> = emptyList(),
    val sandbox: Boolean = true,
    val renewal: PlanRenewal? = null,
)

/** C15 "Renew": whether it's open now, today's price for another period, and a payment page still open. */
@Serializable
data class PlanRenewal(
    val canRenew: Boolean = false,
    val price: Double = 0.0,
    val visits: Int = 0,
    val pending: PendingRenewal? = null,
    val renewedTimes: Int = 0,
)

@Serializable
data class PendingRenewal(val id: String, val redirectUrl: String? = null)

@Serializable
data class RenewalSession(val renewalId: String, val orderId: String, val redirectUrl: String? = null, val sandbox: Boolean = true)

@Serializable
data class MySubscription(val subscription: CustomerSubscription? = null)

/** My plan "Reschedule": the new time for a visit, as UTC ISO-8601. */
@Serializable
data class RescheduleVisitRequest(val scheduledAt: String)

@Serializable
data class SubscribeRequest(
    val planId: String,
    val units: List<PlanUnit>,
    val address: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val firstVisitAt: String,
)

/** POST /subscriptions: the Midtrans page to open. */
@Serializable
data class SubscriptionSession(val subscriptionId: String, val orderId: String, val redirectUrl: String? = null, val sandbox: Boolean = true)

/** T10: one of the technician's upcoming plan visits. */
@Serializable
data class PlanVisitRow(
    val id: String,
    val number: Int,
    val visitsTotal: Int,
    val scheduledAt: String,
    val status: String,
    val payout: Double,
    val planName: String,
    val customerName: String,
    val units: Int,
    val proposedAt: String? = null,
)

/** T10: a paid plan that still needs a technician; the first top-rated technician to take it gets it. */
@Serializable
data class OpenPlan(
    val subscriptionId: String,
    val customerName: String,
    val planName: String,
    val address: String,
    val units: Int,
    val visitsTotal: Int,
    val nextVisitAt: String? = null,
    val payout: Double,
)

@Serializable
data class PlanVisitsOverview(
    val eligible: Boolean = false,
    val minRating: Double = 4.7,
    val visits: List<PlanVisitRow> = emptyList(),
    val open: List<OpenPlan> = emptyList(),
)

@Serializable
data class PlanVisitUnit(val name: String, val categoryId: String, val categoryName: String = "")

@Serializable
data class PlanVisitCustomer(val id: String, val name: String, val phone: String? = null, val avatarUrl: String? = null)

@Serializable
data class LastPlanVisit(val number: Int, val completedAt: String? = null, val note: String? = null)

/** T10 Plan visit detail. */
@Serializable
data class PlanVisitDetail(
    val id: String,
    val number: Int,
    val visitsTotal: Int,
    val scheduledAt: String,
    val status: String,
    val payout: Double,
    val planName: String,
    val note: String? = null,
    val completedAt: String? = null,
    val customer: PlanVisitCustomer,
    val address: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val distanceKm: Double? = null,
    val unitList: List<PlanVisitUnit> = emptyList(),
    val lastVisit: LastPlanVisit? = null,
    /** The plan, for its chat. */
    val subscriptionId: String = "",
    /** A new time the customer asked for; the technician accepts or declines. */
    val proposedAt: String? = null,
)

@Serializable
data class CompleteVisitRequest(val note: String? = null)

@Serializable
data class UploadResponse(val url: String)
