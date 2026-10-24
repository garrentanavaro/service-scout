package com.servicescout.app.data.repository

import com.servicescout.app.data.remote.ForgotPasswordResponse
import com.servicescout.app.data.model.Booking
import com.servicescout.app.data.model.BookingRepairRequest
import com.servicescout.app.data.model.BookingTechnician
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.data.model.TechnicianDocument
import com.servicescout.app.data.remote.PricingSettings
import com.servicescout.app.data.remote.AdminPlansDto
import com.servicescout.app.data.remote.PlanRequest
import com.servicescout.app.data.model.MaintenancePlan
import com.servicescout.app.data.model.TechnicianUser
import com.servicescout.app.data.remote.AdminUser
import com.servicescout.app.data.remote.AdminUserBooking
import com.servicescout.app.data.remote.AdminUserDetail
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

/** A technician as the admin sees it (verification queue / review). */
data class AdminTechnician(
    val id: String,
    val name: String,
    val email: String,
    val phone: String,
    val bio: String?,
    /** Services with the technician's price for each. */
    val services: List<Pair<ServiceCategory, Double>>,
    val serviceAreas: List<String>,
    val basePrice: Double,
    /** PENDING | APPROVED | REJECTED, same values as the backend enum. */
    val verificationStatus: String,
    val joinedAt: String,
    val hasWorkLocation: Boolean,
    val isAvailable: Boolean,
    val rating: Double,
    val totalReviews: Int,
    val jobsDone: Int,
    val isCertified: Boolean = false,
    /** End of a running boost; null when not promoted. */
    val promotedUntil: String? = null,
    val documents: List<TechnicianDocument> = emptyList(),
)

data class AdminCategory(val category: ServiceCategory, val technicianCount: Int)

data class AdminPlatform(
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

/**
 * Admin data source. The app binds [ApiAdminRepository] (backend /admin endpoints) in di/AdminModule.kt;
 * [FakeAdminRepository] keeps sample data for previews and offline demos.
 */
interface AdminRepository {
    /** True while the data is sample data (shown as a note on the dashboard). */
    val isSampleData: Boolean
    suspend fun technicians(): List<AdminTechnician>
    suspend fun setVerification(technicianId: String, status: String): AdminTechnician
    suspend fun bookings(): List<Booking>
    suspend fun cancelBooking(bookingId: String): Booking
    suspend fun categories(): List<AdminCategory>
    suspend fun saveCategory(id: String?, name: String, description: String?, basePrice: Double): AdminCategory
    suspend fun platform(): AdminPlatform
    suspend fun users(): List<AdminUser>
    suspend fun user(id: String): AdminUserDetail
    /** [minutes] null with [indefinite] = true suspends until an admin lifts it. */
    suspend fun suspendUser(id: String, reason: String?, minutes: Int?, indefinite: Boolean): AdminUserDetail
    suspend fun liftSuspension(id: String): AdminUserDetail
    /** Emails the user a password reset code; returns where it went ("rin•••••@…"). */
    suspend fun sendPasswordReset(id: String): ForgotPasswordResponse
    /** [status] ACCEPTED or REUPLOAD (with a [note] for the technician). */
    suspend fun reviewDocument(documentId: String, status: String, note: String?): TechnicianDocument
    suspend fun pricing(): PricingSettings
    suspend fun savePricing(settings: PricingSettings): PricingSettings
    suspend fun plans(): AdminPlansDto
    /** [id] null creates a plan. */
    suspend fun savePlan(id: String?, plan: PlanRequest): MaintenancePlan
}

/** In-memory sample data that matches the Figma demo content (previews, demos). Changes last until the app process ends. */
@Singleton
class FakeAdminRepository @Inject constructor() : AdminRepository {
    override val isSampleData = true

    private val hour = 60 * 60 * 1000L
    private val day = 24 * hour

    private fun iso(offsetMs: Long): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date(System.currentTimeMillis() + offsetMs))

    /** Today at [h]:[m] local time, as an ISO UTC timestamp. */
    private fun todayAt(h: Int, m: Int = 0): String {
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, h); set(java.util.Calendar.MINUTE, m)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }
        return iso(cal.timeInMillis - System.currentTimeMillis())
    }

    private val ac = ServiceCategory("cat-ac", "AC", "Air conditioner installation and repair", 150000.0)
    private val washer = ServiceCategory("cat-wm", "Washing Machine", "Washing machine repair and maintenance", 120000.0)
    private val fridge = ServiceCategory("cat-rf", "Refrigerator", "Refrigerator and freezer repair", 130000.0)
    private val heater = ServiceCategory("cat-wh", "Water Heater", "Water heater installation and repair", 100000.0)

    private val categoryList = mutableListOf(
        AdminCategory(ac, 9), AdminCategory(washer, 5), AdminCategory(fridge, 6), AdminCategory(heater, 3),
    )

    private val technicianList = mutableListOf(
        AdminTechnician("t-fajar", "Fajar Nugroho", "fajar.nugroho@gmail.com", "+62 812-1111-2222", "AC and fridge technician, 5 years in East Jakarta.",
            listOf(ac to 150000.0, fridge to 130000.0), listOf("Jakarta Timur", "Bekasi"), 150000.0, "PENDING", iso(-2 * day), false, false, 0.0, 0, 0,
            documents = listOf(
                TechnicianDocument("d-fajar-id", "ID_CARD", "", "PENDING", createdAt = iso(-2 * day)),
                TechnicianDocument("d-fajar-cert", "CERTIFICATE", "", "PENDING", createdAt = iso(-2 * day)),
                TechnicianDocument("d-fajar-selfie", "SELFIE", "", "PENDING", createdAt = iso(-2 * day)),
            )),
        AdminTechnician("t-lina", "Lina Marlina", "lina.marlina@gmail.com", "+62 813-2222-3333", null,
            listOf(washer to 110000.0), listOf("Depok"), 110000.0, "PENDING", iso(-1 * day), true, false, 0.0, 0, 0),
        AdminTechnician("t-rudi", "Rudi Hartono", "rudi.hartono@gmail.com", "+62 814-3333-4444", "Water heater installs and repairs.",
            listOf(heater to 100000.0), listOf("Jakarta Barat"), 100000.0, "PENDING", iso(-5 * hour), true, false, 0.0, 0, 0),
        AdminTechnician("t-agus", "Agus Salim", "agus.salim@gmail.com", "+62 815-4444-5555", null,
            listOf(ac to 140000.0), listOf("Bekasi"), 140000.0, "PENDING", iso(-3 * day), true, false, 0.0, 0, 0),
        AdminTechnician("t-budi", "Budi Santoso", "budi.santoso@gmail.com", "+62 812-3456-7890", "Experienced appliance repair technician with 8 years in Jakarta",
            listOf(ac to 150000.0, fridge to 130000.0, washer to 120000.0, heater to 100000.0), listOf("Jakarta Selatan", "Jakarta Pusat"), 150000.0,
            "APPROVED", iso(-200 * day), true, true, 4.8, 25, 54, isCertified = true, promotedUntil = iso(5 * day)),
        AdminTechnician("t-andi", "Andi Pratama", "andi.pratama@gmail.com", "+62 816-5555-6666", "AC and refrigerator specialist",
            listOf(ac to 140000.0, fridge to 130000.0), listOf("Jakarta Selatan"), 140000.0, "APPROVED", iso(-120 * day), true, true, 4.6, 18, 31),
        AdminTechnician("t-joko", "Joko Susilo", "joko.susilo@gmail.com", "+62 817-6666-7777", null,
            listOf(ac to 160000.0, heater to 100000.0), listOf("Jakarta Utara"), 160000.0, "APPROVED", iso(-90 * day), true, false, 4.5, 9, 14),
        AdminTechnician("t-hadi", "Hadi Wijaya", "hadi.wijaya@gmail.com", "+62 818-7777-8888", null,
            listOf(washer to 120000.0), listOf("Tangerang"), 120000.0, "REJECTED", iso(-30 * day), false, false, 0.0, 0, 0),
    )

    private fun user(id: String, name: String, phone: String) =
        TechnicianUser(id, name, "${name.lowercase().replace(" ", ".")}@gmail.com", phone)

    private fun booking(
        id: String, category: ServiceCategory, description: String, customer: String, technician: AdminTechnician,
        scheduledAt: String, status: String, total: Double, createdAt: String = iso(-6 * hour), proposedAt: String? = null,
    ) = Booking(
        id = id, repairRequestId = "req-$id", customerId = "c-$id", technicianId = technician.id,
        scheduledAt = scheduledAt, proposedAt = proposedAt, proposedBy = proposedAt?.let { technician.id },
        status = status, totalPrice = total, paymentStatus = "PENDING", createdAt = createdAt, updatedAt = createdAt,
        technician = BookingTechnician(technician.id, TechnicianUser(technician.id, technician.name, technician.email, technician.phone)),
        customer = user("c-$id", customer, "+62 812-0000-1234"),
        repairRequest = BookingRepairRequest("req-$id", description, null, -6.22, 106.808, "MATCHED", category),
    )

    private val budi get() = technicianList.first { it.id == "t-budi" }
    private val andi get() = technicianList.first { it.id == "t-andi" }
    private val joko get() = technicianList.first { it.id == "t-joko" }

    private val bookingList: MutableList<Booking> by lazy {
        mutableListOf(
            booking("b1", washer, "Washer leaking water from the bottom", "Hendra", budi, todayAt(9), "PENDING_ACCEPTANCE", 126000.0, createdAt = iso(-30 * hour)),
            booking("b2", ac, "My AC is not cooling properly, makes loud noise", "Rina Wijaya", budi, iso(1 * day), "RESCHEDULE_PROPOSED", 157500.0, proposedAt = iso(2 * day)),
            booking("b3", fridge, "Fridge not cold since yesterday", "Sari Putri", budi, todayAt(14), "SCHEDULED", 136500.0),
            booking("b4", heater, "No hot water in the shower", "Tono", andi, todayAt(8), "SCHEDULED", 105000.0),
            booking("b5", ac, "AC dripping water inside the room", "Maya", joko, todayAt(10), "IN_PROGRESS", 168000.0),
            booking("b6", ac, "AC smells musty", "Dewi Lestari", andi, todayAt(7), "COMPLETED", 147000.0),
            booking("b7", washer, "Drum won't spin", "Agus Setiawan", budi, todayAt(11), "COMPLETED", 126000.0),
            booking("b8", fridge, "Freezer frosting up", "Nina", joko, todayAt(13), "COMPLETED", 136500.0),
            booking("b9", washer, "Washer making grinding noise", "Yusuf", andi, todayAt(16), "PENDING_ACCEPTANCE", 126000.0, createdAt = iso(-2 * hour)),
            booking("b10", ac, "AC remote not working", "Lukas", budi, iso(3 * day), "SCHEDULED", 157500.0),
            booking("b11", heater, "Heater trips the breaker", "Citra", joko, iso(-2 * day), "CANCELLED", 105000.0),
        )
    }

    override suspend fun technicians(): List<AdminTechnician> = technicianList.toList()

    override suspend fun setVerification(technicianId: String, status: String): AdminTechnician {
        val index = technicianList.indexOfFirst { it.id == technicianId }
        require(index >= 0) { "Technician not found" }
        val updated = technicianList[index].copy(verificationStatus = status)
        technicianList[index] = updated
        return updated
    }

    override suspend fun bookings(): List<Booking> = bookingList.toList()

    override suspend fun cancelBooking(bookingId: String): Booking {
        val index = bookingList.indexOfFirst { it.id == bookingId }
        require(index >= 0) { "Booking not found" }
        val updated = bookingList[index].copy(status = "CANCELLED")
        bookingList[index] = updated
        return updated
    }

    override suspend fun categories(): List<AdminCategory> = categoryList.toList()

    override suspend fun saveCategory(id: String?, name: String, description: String?, basePrice: Double): AdminCategory {
        val index = categoryList.indexOfFirst { it.category.id == id }
        return if (index >= 0) {
            val updated = categoryList[index].copy(category = categoryList[index].category.copy(name = name, description = description, basePrice = basePrice))
            categoryList[index] = updated
            updated
        } else {
            AdminCategory(ServiceCategory("cat-${System.currentTimeMillis()}", name, description, basePrice), 0).also { categoryList.add(it) }
        }
    }

    // USERS (AD7): the Figma sample customers plus the sample technicians above
    private val customerList = mutableListOf(
        AdminUser("u-rina", "Rina Wijaya", "rina.wijaya@gmail.com", "+62 812-1234-5678", "CUSTOMER", iso(-36 * day), bookingCount = 12),
        AdminUser("u-hendra", "Hendra Saputra", "hendra.s@gmail.com", "+62 812-2222-1111", "CUSTOMER", iso(-30 * day), bookingCount = 3),
        AdminUser("u-sari", "Sari Putri", "sari.putri@yahoo.com", "+62 813-3333-2222", "CUSTOMER", iso(-60 * day), bookingCount = 7),
        AdminUser("u-tono", "Tono Nugraha", "tono.n@gmail.com", "+62 814-4444-3333", "CUSTOMER", iso(-70 * day), bookingCount = 2,
            isSuspended = true, suspendedAt = iso(-1 * day), suspendedIndefinitely = true, suspensionReason = "Fake bookings"),
        AdminUser("u-maya", "Maya Anggraini", "maya.a@gmail.com", "+62 815-5555-4444", "CUSTOMER", iso(-90 * day), bookingCount = 5),
        AdminUser("u-yusuf", "Yusuf Kurniawan", "yusuf.k@gmail.com", "+62 816-6666-5555", "CUSTOMER", iso(-95 * day), bookingCount = 1),
    )

    private fun AdminTechnician.asUser() = AdminUser(
        "u-$id", name, email, phone, "TECHNICIAN", joinedAt, bookingCount = jobsDone, technicianId = id,
        verificationStatus = verificationStatus, rating = rating, totalReviews = totalReviews, serviceArea = serviceAreas.firstOrNull(),
    )

    /** Suspend / lift changes, keyed by user id, laid over the sample rows. */
    private val userChanges = mutableMapOf<String, AdminUser>()

    private fun allUsers(): List<AdminUser> =
        (customerList + technicianList.map { it.asUser() }).map { userChanges[it.id] ?: it }

    override suspend fun users(): List<AdminUser> = allUsers()

    override suspend fun user(id: String): AdminUserDetail {
        val u = allUsers().first { it.id == id }
        val recent = bookingList.take(3).map {
            AdminUserBooking(
                it.id, it.repairRequest?.category?.name.orEmpty(),
                (if (u.isTechnician) it.customer?.name else it.technician?.user?.name).orEmpty(),
                it.scheduledAt, it.totalPrice, it.status, it.cancelledBy,
            )
        }
        return AdminUserDetail(
            u.id, u.name, u.email, u.phone, u.role, u.joinedAt, u.isSuspended, u.suspendedAt, u.suspendedUntil, u.suspendedIndefinitely,
            u.suspensionReason, u.bookingCount, u.technicianId, u.verificationStatus, u.rating, u.totalReviews, u.serviceArea,
            totalSpent = if (u.isTechnician) null else 2_100_000.0, reviewsGiven = if (u.isTechnician) null else 5, recentBookings = recent,
        )
    }

    override suspend fun suspendUser(id: String, reason: String?, minutes: Int?, indefinite: Boolean): AdminUserDetail {
        val u = allUsers().first { it.id == id }
        userChanges[id] = u.copy(
            isSuspended = true, suspendedAt = iso(0), suspendedIndefinitely = indefinite,
            suspendedUntil = if (indefinite) null else iso((minutes ?: 0) * 60_000L), suspensionReason = reason,
        )
        return user(id)
    }

    override suspend fun liftSuspension(id: String): AdminUserDetail {
        val u = allUsers().first { it.id == id }
        userChanges[id] = u.copy(isSuspended = false, suspendedAt = null, suspendedUntil = null, suspendedIndefinitely = false, suspensionReason = null)
        return user(id)
    }

    override suspend fun sendPasswordReset(id: String): ForgotPasswordResponse {
        val email = allUsers().first { it.id == id }.email
        return ForgotPasswordResponse(sentTo = email.take(3) + "•••••@" + email.substringAfter('@'), byEmail = true)
    }

    override suspend fun reviewDocument(documentId: String, status: String, note: String?): TechnicianDocument {
        val index = technicianList.indexOfFirst { t -> t.documents.any { it.id == documentId } }
        require(index >= 0) { "Document not found" }
        val tech = technicianList[index]
        val doc = tech.documents.first { it.id == documentId }.copy(status = status, note = note?.takeIf { status == "REUPLOAD" }, reviewedAt = iso(0))
        technicianList[index] = tech.copy(
            documents = tech.documents.map { if (it.id == documentId) doc else it },
            isCertified = if (doc.type == "CERTIFICATE") status == "ACCEPTED" else tech.isCertified,
        )
        return doc
    }

    private val planList = mutableListOf(
        MaintenancePlan("plan-home", "Home", null, 540000.0, "YEAR", 4, 1, listOf(ac.id), categories = listOf(ac), subscribers = 18),
        MaintenancePlan("plan-family", "Family", null, 1290000.0, "YEAR", 4, 3, listOf(ac.id, heater.id), categories = listOf(ac, heater), subscribers = 21),
        MaintenancePlan("plan-business", "Business", null, 450000.0, "MONTH", 1, 10, listOf(ac.id, washer.id, fridge.id, heater.id),
            categories = listOf(ac, washer, fridge, heater), subscribers = 3),
    )
    override suspend fun plans(): AdminPlansDto =
        AdminPlansDto(planList.toList(), planList.sumOf { it.subscribers }, 38_700_000.0)
    override suspend fun savePlan(id: String?, plan: PlanRequest): MaintenancePlan {
        val all = listOf(ac, washer, fridge, heater)
        val saved = MaintenancePlan(
            id ?: "plan-${System.currentTimeMillis()}", plan.name, plan.description, plan.price, plan.period, plan.visits, plan.maxUnits,
            plan.categoryIds, plan.active, all.filter { it.id in plan.categoryIds }, planList.firstOrNull { it.id == id }?.subscribers ?: 0,
        )
        val index = planList.indexOfFirst { it.id == id }
        if (index >= 0) planList[index] = saved else planList.add(saved)
        return saved
    }

    private var pricingSettings = PricingSettings()
    override suspend fun pricing(): PricingSettings = pricingSettings
    override suspend fun savePricing(settings: PricingSettings): PricingSettings = settings.also { pricingSettings = it }

    override suspend fun platform(): AdminPlatform =
        AdminPlatform(
            customers = 48, technicians = technicianList.count { it.verificationStatus == "APPROVED" }, categories = categoryList.size,
            paidJobs = 31, gmv = 7_420_000.0, revenue = 1_118_000.0, revenueCommission = 206_000.0, revenueBoosts = 396_000.0, revenuePlans = 516_000.0,
        )
}
