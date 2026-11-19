package com.servicescout.app.data.repository

import com.servicescout.app.data.model.*
import android.content.Context
import android.net.Uri
import com.servicescout.app.data.remote.TechnicianDashboardApi
import com.servicescout.app.data.remote.UploadApi
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TechnicianRepository @Inject constructor(
    private val api: TechnicianDashboardApi,
    private val uploadApi: UploadApi,
) {
    suspend fun getProfile(): TechnicianProfile = api.getProfile()
    suspend fun updateProfile(body: UpdateProfileRequest): TechnicianProfile = api.updateProfile(body)
    suspend fun updateAvailability(isAvailable: Boolean): TechnicianProfile =
        api.updateAvailability(UpdateAvailabilityRequest(isAvailable))
    suspend fun getBookings(): List<TechnicianBooking> = api.getBookings()
    suspend fun getBookingById(id: String): TechnicianBooking = api.getBookingById(id)
    suspend fun getEarnings(): EarningsSummary = api.getEarnings()
    suspend fun acceptBooking(id: String): TechnicianBooking = api.acceptBooking(id)
    suspend fun declineBooking(id: String): TechnicianBooking = api.declineBooking(id)
    suspend fun proposeTime(id: String, proposedAt: String): TechnicianBooking =
        api.proposeTime(id, ProposeTimeRequest(proposedAt))
    /** [latitude]/[longitude] are null when the technician didn't share their location. */
    suspend fun onTheWay(id: String, latitude: Double?, longitude: Double?): TechnicianBooking =
        api.onTheWay(id, if (latitude != null && longitude != null) OnTheWayRequest(latitude, longitude) else OnTheWayRequest())
    suspend fun updateLocation(id: String, latitude: Double, longitude: Double): LiveLocation =
        api.updateLocation(id, LocationRequest(latitude, longitude))
    suspend fun startJob(id: String): TechnicianBooking = api.startJob(id)
    suspend fun completeJob(id: String, work: List<String>, note: String?, photos: List<JobPhotoRequest>): TechnicianBooking =
        api.completeJob(id, CompleteJobRequest(work, note, photos))
    suspend fun uploadPhoto(context: Context, uri: Uri): String = uploadApi.uploadImage(context, uri)

    suspend fun addExtraCharge(id: String, item: String, amount: Long, required: Boolean, note: String?): TechnicianBooking =
        api.addExtraCharge(id, ExtraChargeRequest(item, amount, required, note))

    suspend fun closeCheckVisit(id: String): TechnicianBooking = api.closeCheckVisit(id)

    suspend fun getDocuments(): List<TechnicianDocument> = api.getDocuments()

    /** Removes one portfolio photo; null once the last one is gone. */
    suspend fun removePortfolioPhoto(url: String): TechnicianDocument? = api.removePortfolioPhoto(url).document

    /** T8 "Submit for review": the ISO time it was sent. */
    suspend fun submitDocuments(): String? = api.submitDocuments().documentsSubmittedAt
    /** Uploads the photo, then files it as [type] (ID_CARD, CERTIFICATE, SELFIE); it goes back to review. */
    suspend fun uploadDocument(context: Context, type: String, uri: Uri): TechnicianDocument =
        api.uploadDocument(type, DocumentUploadRequest(uploadApi.uploadImage(context, uri)))

    suspend fun getPromotions(): PromotionOverview = api.getPromotions()
    suspend fun startPromotion(plan: String): PromotionSession = api.startPromotion(PromotionRequest(plan))
    suspend fun refreshPromotion(id: String): PromotionOverview = api.refreshPromotion(id)

    suspend fun getPlanVisits(): PlanVisitsOverview = api.getPlanVisits()
    suspend fun getPlanVisit(id: String): PlanVisitDetail = api.getPlanVisit(id)
    suspend fun startPlanVisit(id: String): PlanVisitDetail = api.startPlanVisit(id)
    suspend fun completePlanVisit(id: String, note: String?): PlanVisitDetail = api.completePlanVisit(id, CompleteVisitRequest(note))
    suspend fun answerReschedule(id: String, accept: Boolean): PlanVisitDetail = api.answerReschedule(id, if (accept) "accept" else "decline")
    suspend fun takePlan(subscriptionId: String): PlanVisitsOverview = api.takePlan(subscriptionId)
}
