package com.servicescout.app.notifications

import com.servicescout.app.data.remote.AppNotification
import com.servicescout.app.push.PushRoute
import com.servicescout.app.ui.notifications.TYPE_TECHNICIAN_AVAILABLE
import com.servicescout.app.ui.notifications.notificationFromPush
import com.servicescout.app.ui.notifications.notificationRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRoutesTest {
    private fun update(type: String, bookingId: String? = "b1", requestId: String? = "r1", visitId: String? = null) =
        AppNotification("1", type, null, "2026-11-19T03:00:00.000Z", bookingId, requestId, "AC", "Budi Santoso", visitId)

    @Test
    fun `a customer opens the request, or the plans for a plan visit`() {
        assertEquals("repair_request_detail/r1", notificationRoute(update("ACCEPTED"), forTechnician = false))
        assertEquals("maintenance_plans", notificationRoute(update("PLAN_STARTED", null, null, "v1"), forTechnician = false))
    }

    @Test
    fun `a free technician opens the matches at the wider radius`() {
        assertEquals("matching/r1?widen=true", notificationRoute(update(TYPE_TECHNICIAN_AVAILABLE), forTechnician = false))
    }

    @Test
    fun `a technician opens the new request, the job or the plan visit`() {
        assertEquals("tech_request_detail/b1", notificationRoute(update("BOOKED"), forTechnician = true))
        assertEquals("tech_job_detail/b1", notificationRoute(update("PAID"), forTechnician = true))
        assertEquals("tech_plan_visit/v1", notificationRoute(update("PLAN_RESCHEDULE_REQUESTED", null, null, "v1"), forTechnician = true))
    }

    @Test
    fun `every route a push can open is allowed, and nothing else`() {
        listOf(update("ACCEPTED") to false, update(TYPE_TECHNICIAN_AVAILABLE) to false, update("PLAN_STARTED", null, null) to false,
            update("BOOKED") to true, update("PAID") to true, update("PLAN_STARTED", null, null, "v1") to true,
        ).forEach { (n, forTechnician) -> assertTrue(PushRoute.isAllowed(notificationRoute(n, forTechnician))) }

        assertTrue(PushRoute.isAllowed("chat/b1?name=Budi"))
        assertFalse(PushRoute.isAllowed("admin_home"))
        assertFalse(PushRoute.isAllowed("login"))
    }

    @Test
    fun `a push's text fields become a typed update`() {
        val n = notificationFromPush(
            mapOf("id" to "e1", "type" to "PLAN_STARTED", "actorRole" to "", "visitNumber" to "2", "visitsTotal" to "4", "categoryName" to "Family", "name" to "Budi"),
        )
        assertNull(n.actorRole)
        assertEquals(2, n.visitNumber)
        assertEquals(4, n.visitsTotal)
        assertNull(n.bookingId)
    }
}
