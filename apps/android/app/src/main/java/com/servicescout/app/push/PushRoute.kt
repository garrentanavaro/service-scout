package com.servicescout.app.push

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What a tapped notification wants to open. The nav graph takes it once the user is past splash and login. */
object PushRoute {
    const val EXTRA_ROUTE = "com.servicescout.app.extra.ROUTE"
    /** Which notification it was, so the same tap isn't opened again when the screen is recreated. */
    const val EXTRA_PUSH_ID = "com.servicescout.app.extra.PUSH_ID"

    // MainActivity is exported, so any app could send it an extra: only these screens can be opened this way
    private val allowed = listOf(
        "repair_request_detail/", "matching/", "maintenance_plans", "chat/",
        "tech_plan_visit/", "tech_request_detail/", "tech_job_detail/",
    )

    private val _pending = MutableStateFlow<String?>(null)
    val pending: StateFlow<String?> = _pending

    fun isAllowed(route: String) = allowed.any { route.startsWith(it) }

    fun open(route: String?) {
        if (route != null && isAllowed(route)) _pending.value = route
    }

    fun clear() {
        _pending.value = null
    }

    /** The chat on screen right now: its messages appear there, so they need no notification. */
    @Volatile
    var openChatId: String? = null
}
