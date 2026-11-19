package com.servicescout.app.ui.notifications

import com.servicescout.app.data.remote.AppNotification
import com.servicescout.app.ui.customer.CustomerRoutes

/** Sent when a technician who can take a watched request comes online (C4 "Notify me"). */
const val TYPE_TECHNICIAN_AVAILABLE = "TECHNICIAN_AVAILABLE"

/** The screen an update opens, from the notification list and from a push alike. */
fun notificationRoute(n: AppNotification, forTechnician: Boolean): String = when {
    forTechnician && n.visitId != null -> "tech_plan_visit/${n.visitId}"
    forTechnician && n.type == "BOOKED" -> "tech_request_detail/${n.bookingId}"
    forTechnician -> "tech_job_detail/${n.bookingId}"
    // The technician may be outside the normal radius, so the list opens at the wider one
    n.type == TYPE_TECHNICIAN_AVAILABLE -> "matching/${n.requestId}?widen=true"
    n.requestId != null -> "repair_request_detail/${n.requestId}"
    else -> CustomerRoutes.PLANS
}

/** A push's fields, which are all strings, as the same update the list shows. */
fun notificationFromPush(data: Map<String, String>): AppNotification = AppNotification(
    id = data["id"].orEmpty(),
    type = data["type"].orEmpty(),
    actorRole = data["actorRole"]?.takeIf { it.isNotBlank() },
    createdAt = data["createdAt"].orEmpty(),
    bookingId = data["bookingId"],
    requestId = data["requestId"],
    categoryName = data["categoryName"].orEmpty(),
    name = data["name"].orEmpty(),
    visitId = data["visitId"],
    subscriptionId = data["subscriptionId"],
    visitNumber = data["visitNumber"]?.toIntOrNull(),
    visitsTotal = data["visitsTotal"]?.toIntOrNull(),
)
