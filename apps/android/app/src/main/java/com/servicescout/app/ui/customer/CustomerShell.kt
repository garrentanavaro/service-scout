package com.servicescout.app.ui.customer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.servicescout.app.R
import com.servicescout.app.ui.components.BottomNav
import com.servicescout.app.ui.components.CenterFab
import com.servicescout.app.ui.components.FabKind
import com.servicescout.app.ui.components.NavTab
import com.servicescout.app.ui.components.canvasBackground

/** Customer tab routes. HOME and REQUESTS are the existing routes; the other two were added for C10/C11. */
object CustomerRoutes {
    const val HOME = "customer_home"
    const val REQUESTS = "booking_history"
    const val NOTIFICATIONS = "customer_notifications"
    const val PROFILE = "customer_profile"
    const val EDIT_PROFILE = "customer_edit_profile"
    const val SAVED_TECHNICIANS = "saved_technicians"
    const val SAVED_ADDRESSES = "saved_addresses"
    const val PLANS = "maintenance_plans"
    const val PLAN_CHECKOUT = "plan_checkout" // + "/{planId}"
    const val PLAN_SUBSCRIBED = "plan_subscribed"
    /** requestId in "technician_detail/…" when the profile is opened without a repair request (from Saved technicians). */
    const val NO_REQUEST = "none"
}

val customerTabs = listOf(
    NavTab(CustomerRoutes.HOME, Icons.Outlined.Home, R.string.nav_home),
    NavTab(CustomerRoutes.REQUESTS, Icons.AutoMirrored.Outlined.ListAlt, R.string.nav_requests),
    NavTab(CustomerRoutes.NOTIFICATIONS, Icons.Outlined.Notifications, R.string.nav_notifications),
    NavTab(CustomerRoutes.PROFILE, Icons.Outlined.Person, R.string.nav_profile),
)

/**
 * Canvas + fixed bottom nav with the centered "+" FAB (opens the new-request sheet).
 * Tab content scrolls underneath the nav; lists should end with AppSpacing.NavListEnd.
 */
@Composable
fun CustomerShell(
    activeRoute: String,
    onNavigateTab: (String) -> Unit,
    onNewRequest: () -> Unit,
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize().canvasBackground()) {
        content()
        BottomNav(
            tabs = customerTabs,
            activeRoute = activeRoute,
            onSelect = onNavigateTab,
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            CenterFab(FabKind.Add, onNewRequest, contentDescription = stringResource(R.string.fab_new_request))
        }
        overlay()
    }
}
