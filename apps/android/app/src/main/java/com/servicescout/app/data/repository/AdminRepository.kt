package com.servicescout.app.data.repository

import com.servicescout.app.data.model.Booking
import com.servicescout.app.data.model.BookingRepairRequest
import com.servicescout.app.data.model.BookingTechnician
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.data.model.TechnicianUser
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
)

data class AdminCategory(val category: ServiceCategory, val technicianCount: Int)

data class AdminPlatform(val customers: Int, val technicians: Int, val categories: Int)

/**
 * Admin data source. The backend has no admin endpoints yet ("Needs backend"),
 * so the app binds [FakeAdminRepository]; swap the binding in di/AdminModule.kt once the API exists.
 * Suggested endpoints are listed in FIGMA_BRIEF.md §6.4.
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
}

/** In-memory sample data that matches the Figma demo content. Changes last until the app process ends. */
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
            listOf(ac to 150000.0, fridge to 130000.0), listOf("Jakarta Timur", "Bekasi"), 150000.0, "PENDING", iso(-2 * day), false, false, 0.0, 0, 0),
        AdminTechnician("t-lina", "Lina Marlina", "lina.marlina@gmail.com", "+62 813-2222-3333", null,
            listOf(washer to 110000.0), listOf("Depok"), 110000.0, "PENDING", iso(-1 * day), true, false, 0.0, 0, 0),
        AdminTechnician("t-rudi", "Rudi Hartono", "rudi.hartono@gmail.com", "+62 814-3333-4444", "Water heater installs and repairs.",
            listOf(heater to 100000.0), listOf("Jakarta Barat"), 100000.0, "PENDING", iso(-5 * hour), true, false, 0.0, 0, 0),
        AdminTechnician("t-agus", "Agus Salim", "agus.salim@gmail.com", "+62 815-4444-5555", null,
            listOf(ac to 140000.0), listOf("Bekasi"), 140000.0, "PENDING", iso(-3 * day), true, false, 0.0, 0, 0),
        AdminTechnician("t-budi", "Budi Santoso", "budi.santoso@gmail.com", "+62 812-3456-7890", "Experienced appliance repair technician with 8 years in Jakarta",
            listOf(ac to 150000.0, fridge to 130000.0, washer to 120000.0, heater to 100000.0), listOf("Jakarta Selatan", "Jakarta Pusat"), 150000.0,
            "APPROVED", iso(-200 * day), true, true, 4.8, 25, 54),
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

    override suspend fun platform(): AdminPlatform =
        AdminPlatform(customers = 48, technicians = technicianList.count { it.verificationStatus == "APPROVED" }, categories = categoryList.size)
}
