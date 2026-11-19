package com.servicescout.app.data.repository

import android.content.Context
import android.net.Uri
import com.servicescout.app.data.model.*
import com.servicescout.app.data.model.BookingReview
import com.servicescout.app.data.model.ReviewRequest
import com.servicescout.app.data.remote.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CustomerRepository @Inject constructor(
    private val categoryApi: CategoryApi,
    private val repairRequestApi: RepairRequestApi,
    private val bookingApi: BookingApi,
    private val technicianApi: TechnicianApi,
    private val uploadApi: UploadApi
) {
    suspend fun getCategories(): List<ServiceCategory> = categoryApi.getCategories()

    suspend fun createRepairRequest(body: CreateRepairRequestBody): RepairRequest =
        repairRequestApi.createRepairRequest(body)

    suspend fun getMyRepairRequests(): List<RepairRequest> = repairRequestApi.getMyRepairRequests()

    suspend fun getRepairRequest(id: String): RepairRequest = repairRequestApi.getRepairRequest(id)

    suspend fun getMatches(requestId: String, radiusKm: Int? = null): List<TechnicianMatch> =
        repairRequestApi.getMatches(requestId, radiusKm)

    /** True once the API has noted it. */
    suspend fun watchRequest(requestId: String): Boolean = repairRequestApi.watchRequest(requestId).isSuccessful

    suspend fun cancelRequest(id: String): RepairRequest = repairRequestApi.cancelRequest(id)

    suspend fun createBooking(body: BookingRequest): Booking = bookingApi.createBooking(body)

    suspend fun getMyBookings(): List<Booking> = bookingApi.getMyBookings()

    suspend fun getBooking(id: String): Booking = bookingApi.getBooking(id)

    suspend fun cancelBooking(bookingId: String, reason: String? = null): Booking =
        bookingApi.cancelBooking(bookingId, CancelBookingRequest(reason))

    suspend fun acceptProposal(bookingId: String): Booking = bookingApi.acceptProposal(bookingId)

    suspend fun rejectProposal(bookingId: String): Booking = bookingApi.rejectProposal(bookingId)

    suspend fun getLiveLocation(bookingId: String): LiveLocation = bookingApi.getLocation(bookingId)

    /** Starts (or reopens) the Midtrans payment and returns the page to open. */
    suspend fun startPayment(bookingId: String): PaymentSession = bookingApi.startPayment(bookingId)

    /** Asks the server to check the payment with Midtrans; returns the booking with the latest status. */
    suspend fun refreshPayment(bookingId: String): Booking = bookingApi.refreshPayment(bookingId)

    suspend fun answerExtraCharge(bookingId: String, chargeId: String, approve: Boolean): Booking =
        if (approve) bookingApi.approveExtraCharge(bookingId, chargeId) else bookingApi.declineExtraCharge(bookingId, chargeId)

    suspend fun createReview(bookingId: String, rating: Int, comment: String?): BookingReview =
        bookingApi.createReview(bookingId, ReviewRequest(rating, comment))

    suspend fun getTechnician(id: String): TechnicianDetail = technicianApi.getTechnician(id)

    suspend fun getReviews(technicianId: String): ReviewsResponse =
        technicianApi.getReviews(technicianId)

    suspend fun getSavedTechnicians(): List<SavedTechnician> = technicianApi.getFavorites()

    /** Saves or removes the technician and returns the new state. */
    suspend fun setFavorite(technicianId: String, saved: Boolean): Boolean =
        (if (saved) technicianApi.saveFavorite(technicianId) else technicianApi.removeFavorite(technicianId)).isFavorite

    suspend fun uploadPhoto(context: Context, uri: Uri): String = uploadApi.uploadImage(context, uri)

    /** A profile photo: cropped square and made small before uploading. */
    suspend fun uploadAvatar(context: Context, uri: Uri): String = uploadApi.uploadSquareImage(context, uri)
}
