package com.servicescout.app.data.repository

import android.content.Context
import android.net.Uri
import com.servicescout.app.data.model.*
import com.servicescout.app.data.model.BookingReview
import com.servicescout.app.data.model.ReviewRequest
import com.servicescout.app.data.remote.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.FileOutputStream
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

    suspend fun getMatches(requestId: String): List<TechnicianMatch> =
        repairRequestApi.getMatches(requestId)

    suspend fun cancelRequest(id: String): RepairRequest = repairRequestApi.cancelRequest(id)

    suspend fun createBooking(body: BookingRequest): Booking = bookingApi.createBooking(body)

    suspend fun getMyBookings(): List<Booking> = bookingApi.getMyBookings()

    suspend fun getBooking(id: String): Booking = bookingApi.getBooking(id)

    suspend fun cancelBooking(bookingId: String, reason: String? = null): Booking =
        bookingApi.cancelBooking(bookingId, CancelBookingRequest(reason))

    suspend fun acceptProposal(bookingId: String): Booking = bookingApi.acceptProposal(bookingId)

    suspend fun rejectProposal(bookingId: String): Booking = bookingApi.rejectProposal(bookingId)

    suspend fun createReview(bookingId: String, rating: Int, comment: String?): BookingReview =
        bookingApi.createReview(bookingId, ReviewRequest(rating, comment))

    suspend fun getTechnician(id: String): TechnicianDetail = technicianApi.getTechnician(id)

    suspend fun getReviews(technicianId: String): ReviewsResponse =
        technicianApi.getReviews(technicianId)

    suspend fun uploadPhoto(context: Context, uri: Uri): String {
        val contentResolver = context.contentResolver
        val mimeType = contentResolver.getType(uri) ?: "image/jpeg"
        val ext = if (mimeType.contains("png")) ".png" else ".jpg"
        val tempFile = File.createTempFile("upload_", ext, context.cacheDir)
        contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { output -> input.copyTo(output) }
        }
        val requestBody = tempFile.asRequestBody(mimeType.toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("photo", tempFile.name, requestBody)
        val response = uploadApi.uploadPhoto(part)
        tempFile.delete()
        return response.url
    }
}
