package com.servicescout.app.ui.components

import com.servicescout.app.data.model.Booking
import com.servicescout.app.data.model.BookingRepairRequest
import com.servicescout.app.data.model.BookingTechnician
import com.servicescout.app.data.model.EarningEntry
import com.servicescout.app.data.model.EarningsSummary
import com.servicescout.app.data.model.RepairRequest
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.data.model.TechnicianBooking
import com.servicescout.app.data.model.TechnicianMatch
import com.servicescout.app.data.model.TechnicianProfile
import com.servicescout.app.data.model.TechnicianServiceItem
import com.servicescout.app.data.model.TechnicianUser

/** Demo data for @Preview only (CLAUDE_CODE_UI_HANDOFF.md §7). Never used at runtime. */
object PreviewData {
    val ac = ServiceCategory("cat-ac", "AC", "Air conditioner installation and repair", 150000.0)
    val washer = ServiceCategory("cat-wm", "Washing Machine", "Washing machine repair and maintenance", 120000.0)
    val fridge = ServiceCategory("cat-rf", "Refrigerator", "Refrigerator and freezer repair", 130000.0)
    val heater = ServiceCategory("cat-wh", "Water Heater", "Water heater installation and repair", 100000.0)
    val categories = listOf(ac, fridge, washer, heater)

    val rina = TechnicianUser("u-rina", "Rina Wijaya", "rina@servicescout.com", "081234567891")
    val budiUser = TechnicianUser("u-budi", "Budi Santoso", "budi@servicescout.com", "081234567892")

    const val requestText = "My AC is not cooling properly, makes loud noise"

    val budi = TechnicianMatch(
        id = "t-budi", userId = "u-budi", name = "Budi Santoso",
        bio = "Experienced appliance repair technician with 8 years in Jakarta",
        rating = 4.8, totalReviews = 25, basePrice = 150000.0, distanceKm = 2.1,
        serviceCategories = listOf("AC", "Refrigerator", "Washing Machine", "Water Heater"),
    )
    val andi = TechnicianMatch(
        id = "t-andi", userId = "u-andi", name = "Andi Pratama", bio = "AC and refrigerator specialist",
        rating = 4.6, totalReviews = 18, basePrice = 140000.0, distanceKm = 3.4, serviceCategories = listOf("AC", "Refrigerator"),
    )
    val joko = TechnicianMatch(
        id = "t-joko", userId = "u-joko", name = "Joko Susilo", bio = null,
        rating = 4.5, totalReviews = 9, basePrice = 160000.0, distanceKm = 1.2, serviceCategories = listOf("AC"),
    )
    val matches = listOf(budi, andi, joko)

    private val bookingRequest = BookingRepairRequest(
        id = "req-1", description = requestText, latitude = -6.22, longitude = 106.808, status = "MATCHED", category = ac,
    )

    fun booking(status: String, proposedAt: String? = null) = Booking(
        id = "b-1", repairRequestId = "req-1", customerId = "u-rina", technicianId = "t-budi",
        scheduledAt = "2026-10-02T07:00:00.000Z", proposedAt = proposedAt, proposedBy = proposedAt?.let { "u-budi" },
        status = status, totalPrice = 157500.0, paymentStatus = "PENDING",
        createdAt = "2026-10-01T02:12:00.000Z", updatedAt = "2026-10-01T02:12:00.000Z",
        technician = BookingTechnician("t-budi", budiUser), customer = rina, repairRequest = bookingRequest,
    )

    fun request(requestStatus: String = "MATCHED", bookingStatus: String? = "SCHEDULED", proposedAt: String? = null) = RepairRequest(
        id = "req-1", customerId = "u-rina", categoryId = ac.id, description = requestText,
        latitude = -6.22, longitude = 106.808, status = requestStatus,
        createdAt = "2026-10-01T02:12:00.000Z", updatedAt = "2026-10-01T02:12:00.000Z",
        category = ac, bookings = bookingStatus?.let { listOf(booking(it, proposedAt)) } ?: emptyList(),
    )

    val requests = listOf(
        request(bookingStatus = "SCHEDULED"),
        request(bookingStatus = "COMPLETED").copy(id = "req-2", category = washer, description = "Washer leaking water"),
        request(requestStatus = "PENDING", bookingStatus = null).copy(id = "req-3", category = fridge, description = "Fridge not cold"),
    )

    fun techBooking(status: String, id: String = "tb-1") = TechnicianBooking(
        id = id, scheduledAt = "2026-10-02T07:00:00.000Z", status = status, totalPrice = 157500.0,
        paymentStatus = "PENDING", createdAt = "2026-10-01T02:12:00.000Z", updatedAt = "2026-10-01T02:12:00.000Z",
        customer = rina, repairRequest = bookingRequest,
    )

    val techProfile = TechnicianProfile(
        id = "t-budi", userId = "u-budi", bio = budi.bio, verificationStatus = "APPROVED",
        serviceAreas = listOf("Jakarta Selatan", "Jakarta Pusat"), basePrice = 150000.0, rating = 4.8, totalReviews = 25,
        isAvailable = true, latitude = -6.2615, longitude = 106.8106, user = budiUser,
        services = categories.map { TechnicianServiceItem("ts-${it.id}", it.id, null, it) },
    )

    val earnings = EarningsSummary(
        total = 3_937_500.0, thisMonth = 1_260_000.0, completedCount = 25,
        bookings = listOf(
            EarningEntry("e1", "2026-09-29T08:00:00.000Z", 157500.0, "Rina Wijaya", "AC"),
            EarningEntry("e2", "2026-09-27T05:30:00.000Z", 126000.0, "Dewi Lestari", "Washing Machine"),
            EarningEntry("e3", "2026-09-24T03:00:00.000Z", 136500.0, "Agus Setiawan", "Refrigerator"),
        ),
    )
}
