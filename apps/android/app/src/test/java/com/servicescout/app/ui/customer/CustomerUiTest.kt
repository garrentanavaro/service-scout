package com.servicescout.app.ui.customer

import com.servicescout.app.data.model.Booking
import com.servicescout.app.data.model.MAX_TIME_PROPOSALS
import com.servicescout.app.data.model.RepairRequest
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.data.remote.AppConfig
import com.servicescout.app.data.repository.RemoteConfig
import com.servicescout.app.ui.components.DisplayStatus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CustomerUiTest {
    @After
    fun defaults() {
        RemoteConfig.current = AppConfig()
    }

    @Test
    fun technicianKeepsTheirShareAfterTheCommission() {
        assertEquals(132_000.0, technicianEarning(150_000.0), 0.01)
        assertEquals(46_000.0, technicianEarning(50_000.0, checkVisit = true), 0.01)
        assertEquals("12%", commissionPercentText)
        assertEquals("8%", checkCommissionPercentText)
    }

    @Test
    fun followsNewRulesWithoutAnAppUpdate() {
        RemoteConfig.current = AppConfig(commissionRate = 0.25, checkCommissionRate = 0.1, checkFee = 60_000.0, maxTimeProposals = 2, planMinRating = 4.5)
        assertEquals(112_500.0, technicianEarning(150_000.0), 0.01)
        assertEquals(54_000.0, technicianEarning(CHECK_FEE, checkVisit = true), 0.01)
        assertEquals("25%", commissionPercentText)
        assertEquals(60_000.0, CHECK_FEE, 0.0)
        assertEquals(2, MAX_TIME_PROPOSALS)
        assertEquals("4.5", planMinRatingText)
    }

    @Test
    fun firstNameIsTheFirstWord() {
        assertEquals("Budi", firstName("Budi Santoso"))
        assertEquals("Rina", firstName("  Rina  Wijaya"))
        assertEquals("", firstName(null))
    }

    private val ac = ServiceCategory("c1", "AC", basePrice = 150_000.0)
    private fun request(id: String, status: String = "MATCHED", booking: String? = null, scheduledAt: String = "2026-10-25T03:00:00.000Z") = RepairRequest(
        id = id, customerId = "u1", categoryId = ac.id, description = "Not cooling", latitude = -6.2, longitude = 106.8,
        status = status, createdAt = "2026-10-20T03:00:00.000Z", updatedAt = "2026-10-20T03:00:00.000Z", category = ac,
        bookings = booking?.let {
            listOf(Booking(id = "b$id", repairRequestId = id, customerId = "u1", technicianId = "t1", scheduledAt = scheduledAt,
                status = it, totalPrice = 157_500.0, paymentStatus = "PENDING", createdAt = "2026-10-20T03:00:00.000Z", updatedAt = "2026-10-20T03:00:00.000Z"))
        },
    )

    @Test
    fun homeHeroShowsWhatNeedsTheCustomerFirst() {
        val requests = listOf(
            request("scheduled", booking = "SCHEDULED"),
            request("waiting", booking = "PENDING_ACCEPTANCE"),
            request("newTime", booking = "RESCHEDULE_PROPOSED"),
            request("working", booking = "IN_PROGRESS"),
        )
        assertEquals("newTime" to DisplayStatus.NewTimeProposed, pickHeroRequest(requests)!!.let { it.first.id to it.second })
        assertEquals("working", pickHeroRequest(requests.filter { it.id != "newTime" })!!.first.id)
    }

    @Test
    fun homeHeroPicksTheSoonestAmongEquals() {
        val later = request("later", booking = "SCHEDULED", scheduledAt = "2026-10-28T03:00:00.000Z")
        val sooner = request("sooner", booking = "SCHEDULED", scheduledAt = "2026-10-26T03:00:00.000Z")
        assertEquals("sooner", pickHeroRequest(listOf(later, sooner))!!.first.id)
    }

    @Test
    fun homeHeroIgnoresFinishedAndOpenRequests() {
        val requests = listOf(
            request("done", status = "COMPLETED", booking = "COMPLETED"),
            request("open", status = "PENDING"),
            request("cancelled", status = "CANCELLED"),
        )
        assertNull(pickHeroRequest(requests))
    }
}
