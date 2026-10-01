package com.servicescout.app.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.navigation.NavBackStackEntry
import com.servicescout.app.ui.admin.AdminRoutes
import com.servicescout.app.ui.customer.CustomerRoutes
import com.servicescout.app.ui.technician.TechnicianRoutes
import com.servicescout.app.ui.util.Motion

/*
 * Navigation motion from CLAUDE_CODE_UI_HANDOFF.md §3.6:
 * detail screens slide in from the right (350ms, emphasized decelerate) and reverse on back,
 * the new-request sheet slides up (400ms), tab switches fade (150ms), auth/result screens fade.
 */

private val tabRoutes = setOf(
    CustomerRoutes.HOME, CustomerRoutes.REQUESTS, CustomerRoutes.NOTIFICATIONS, CustomerRoutes.PROFILE,
    TechnicianRoutes.HOME, TechnicianRoutes.JOBS, TechnicianRoutes.EARNINGS, TechnicianRoutes.PROFILE,
    AdminRoutes.HOME, AdminRoutes.TECHNICIANS, AdminRoutes.BOOKINGS, AdminRoutes.MORE,
)
private val sheetRoutes = setOf("repair_request_new", "repair_request/{categoryJson}")
private val fadeRoutes = setOf("splash", "onboarding", "login", "booking_confirmation")

private val AnimatedContentTransitionScope<NavBackStackEntry>.from get() = initialState.destination.route
private val AnimatedContentTransitionScope<NavBackStackEntry>.to get() = targetState.destination.route

private fun AnimatedContentTransitionScope<NavBackStackEntry>.isFade() =
    (from in tabRoutes && to in tabRoutes) || to in fadeRoutes || from in fadeRoutes

private fun slideSpec() = tween<androidx.compose.ui.unit.IntOffset>(Motion.DetailSlideMs, easing = Motion.EmphasizedDecelerate)
private fun sheetSpec() = tween<androidx.compose.ui.unit.IntOffset>(Motion.SheetMs, easing = Motion.EmphasizedDecelerate)

fun AnimatedContentTransitionScope<NavBackStackEntry>.ssEnter(): EnterTransition = when {
    to in sheetRoutes -> slideIntoContainer(SlideDirection.Up, sheetSpec())
    isFade() -> fadeIn(tween(if (from in tabRoutes && to in tabRoutes) Motion.TabFadeMs else Motion.ResultFadeMs))
    else -> slideIntoContainer(SlideDirection.Start, slideSpec())
}

fun AnimatedContentTransitionScope<NavBackStackEntry>.ssExit(): ExitTransition = when {
    to in sheetRoutes -> fadeOut(tween(Motion.SheetMs))
    isFade() -> fadeOut(tween(if (from in tabRoutes && to in tabRoutes) Motion.TabFadeMs else Motion.ResultFadeMs))
    else -> slideOutOfContainer(SlideDirection.Start, slideSpec(), targetOffset = { it / 4 }) + fadeOut(tween(Motion.DetailSlideMs))
}

fun AnimatedContentTransitionScope<NavBackStackEntry>.ssPopEnter(): EnterTransition = when {
    from in sheetRoutes -> fadeIn(tween(Motion.SheetMs))
    isFade() -> fadeIn(tween(Motion.TabFadeMs))
    else -> slideIntoContainer(SlideDirection.End, slideSpec(), initialOffset = { it / 4 }) + fadeIn(tween(Motion.DetailSlideMs))
}

fun AnimatedContentTransitionScope<NavBackStackEntry>.ssPopExit(): ExitTransition = when {
    from in sheetRoutes -> slideOutOfContainer(SlideDirection.Down, sheetSpec())
    isFade() -> fadeOut(tween(Motion.TabFadeMs))
    else -> slideOutOfContainer(SlideDirection.End, slideSpec())
}
