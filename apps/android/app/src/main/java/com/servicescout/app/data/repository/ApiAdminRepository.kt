package com.servicescout.app.data.repository

import com.servicescout.app.data.model.Booking
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.data.remote.AdminApi
import com.servicescout.app.data.remote.AdminCategoryDto
import com.servicescout.app.data.remote.AdminTechnicianDto
import com.servicescout.app.data.remote.CategoryRequest
import com.servicescout.app.data.remote.VerificationRequest
import javax.inject.Inject
import javax.inject.Singleton

/** Admin data from the backend's /admin endpoints. */
@Singleton
class ApiAdminRepository @Inject constructor(
    private val api: AdminApi
) : AdminRepository {
    override val isSampleData = false

    override suspend fun technicians(): List<AdminTechnician> = api.getTechnicians().map { it.toModel() }

    override suspend fun setVerification(technicianId: String, status: String): AdminTechnician =
        api.setVerification(technicianId, VerificationRequest(status)).toModel()

    override suspend fun bookings(): List<Booking> = api.getBookings()

    override suspend fun cancelBooking(bookingId: String): Booking = api.cancelBooking(bookingId)

    override suspend fun categories(): List<AdminCategory> = api.getCategories().map { it.toModel() }

    override suspend fun saveCategory(id: String?, name: String, description: String?, basePrice: Double): AdminCategory {
        val body = CategoryRequest(name, description, basePrice)
        return (if (id == null) api.createCategory(body) else api.updateCategory(id, body)).toModel()
    }

    override suspend fun platform(): AdminPlatform =
        api.getPlatform().let { AdminPlatform(it.customers, it.technicians, it.categories) }
}

private fun AdminTechnicianDto.toModel() = AdminTechnician(
    id = id,
    name = name,
    email = email,
    phone = phone,
    bio = bio,
    services = services.map { it.category to it.price },
    serviceAreas = serviceAreas,
    basePrice = basePrice,
    verificationStatus = verificationStatus,
    joinedAt = joinedAt,
    hasWorkLocation = latitude != null && longitude != null,
    isAvailable = isAvailable,
    rating = rating,
    totalReviews = totalReviews,
    jobsDone = jobsDone,
)

private fun AdminCategoryDto.toModel() =
    AdminCategory(ServiceCategory(id, name, description, basePrice), technicianCount)
