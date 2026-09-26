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

    @GET("repair-requests/{id}/matches")
    suspend fun getMatches(@Path("id") id: String): List<TechnicianMatch>

    @PATCH("repair-requests/{id}/cancel")
    suspend fun cancelRequest(@Path("id") id: String): RepairRequest
}

interface BookingApi {
    @POST("bookings")
    suspend fun createBooking(@Body body: BookingRequest): Booking

    @GET("bookings")
    suspend fun getMyBookings(): List<Booking>

    @GET("bookings/{id}")
    suspend fun getBooking(@Path("id") id: String): Booking
}

interface TechnicianApi {
    @GET("technicians/{id}")
    suspend fun getTechnician(@Path("id") id: String): TechnicianDetail

    @GET("technicians/{id}/reviews")
    suspend fun getReviews(@Path("id") id: String): ReviewsResponse
}

interface UploadApi {
    @Multipart
    @POST("upload")
    suspend fun uploadPhoto(@Part photo: MultipartBody.Part): UploadResponse
}
