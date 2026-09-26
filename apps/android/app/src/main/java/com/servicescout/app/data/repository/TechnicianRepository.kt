package com.servicescout.app.data.repository

import com.servicescout.app.data.model.*
import com.servicescout.app.data.remote.TechnicianDashboardApi
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TechnicianRepository @Inject constructor(
    private val api: TechnicianDashboardApi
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
    suspend fun startJob(id: String): TechnicianBooking = api.startJob(id)
    suspend fun completeJob(id: String): TechnicianBooking = api.completeJob(id)
}
