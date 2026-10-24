package com.servicescout.app.data.repository

import com.servicescout.app.data.remote.ForgotPasswordResponse
import com.servicescout.app.data.model.Booking
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.data.model.TechnicianDocument
import com.servicescout.app.data.remote.AdminApi
import com.servicescout.app.data.remote.DocumentReviewRequest
import com.servicescout.app.data.remote.PricingSettings
import com.servicescout.app.data.remote.AdminPlansDto
import com.servicescout.app.data.remote.PlanRequest
import com.servicescout.app.data.model.MaintenancePlan
import com.servicescout.app.data.remote.AdminCategoryDto
import com.servicescout.app.data.remote.AdminTechnicianDto
import com.servicescout.app.data.remote.AdminUser
import com.servicescout.app.data.remote.AdminUserDetail
import com.servicescout.app.data.remote.SuspendRequest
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

    override suspend fun users(): List<AdminUser> = api.getUsers()

    override suspend fun user(id: String): AdminUserDetail = api.getUser(id)

    override suspend fun suspendUser(id: String, reason: String?, minutes: Int?, indefinite: Boolean): AdminUserDetail =
        api.suspendUser(id, SuspendRequest(reason, durationMinutes = if (indefinite) null else minutes, indefinite = if (indefinite) true else null))

    override suspend fun liftSuspension(id: String): AdminUserDetail = api.liftSuspension(id)

    override suspend fun sendPasswordReset(id: String): ForgotPasswordResponse = api.sendPasswordReset(id)

    override suspend fun reviewDocument(documentId: String, status: String, note: String?): TechnicianDocument =
        api.reviewDocument(documentId, DocumentReviewRequest(status, note))

    override suspend fun pricing(): PricingSettings = api.getPricing()

    override suspend fun savePricing(settings: PricingSettings): PricingSettings = api.updatePricing(settings)

    override suspend fun plans(): AdminPlansDto = api.getPlans()

    override suspend fun savePlan(id: String?, plan: PlanRequest): MaintenancePlan =
        if (id == null) api.createPlan(plan) else api.updatePlan(id, plan)

    override suspend fun platform(): AdminPlatform =
        api.getPlatform().let {
            AdminPlatform(it.customers, it.technicians, it.categories, it.paidJobs, it.gmv, it.revenue, it.revenueCommission, it.revenueBoosts, it.revenuePlans)
        }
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
    isCertified = isCertified,
    promotedUntil = promotedUntil,
    documents = documents,
)

private fun AdminCategoryDto.toModel() =
    AdminCategory(ServiceCategory(id, name, description, basePrice), technicianCount)
