package com.servicescout.app.data.repository

import com.servicescout.app.data.model.RescheduleVisitRequest
import com.servicescout.app.data.model.CustomerSubscription
import com.servicescout.app.data.model.MaintenancePlan
import com.servicescout.app.data.model.PlanUnit
import com.servicescout.app.data.model.SubscribeRequest
import com.servicescout.app.data.model.SubscriptionSession
import com.servicescout.app.data.remote.PlanApi
import javax.inject.Inject
import javax.inject.Singleton

/** Maintenance plans for customers (C15). */
@Singleton
class PlanRepository @Inject constructor(
    private val api: PlanApi,
) {
    suspend fun plans(): List<MaintenancePlan> = api.getPlans()

    /** The active plan, one waiting for payment, or null. */
    suspend fun mine(): CustomerSubscription? = api.getMine().subscription

    suspend fun subscribe(
        planId: String, units: List<PlanUnit>, address: String, latitude: Double?, longitude: Double?, firstVisitAt: String,
    ): SubscriptionSession = api.subscribe(SubscribeRequest(planId, units, address, latitude, longitude, firstVisitAt))

    /** Asks the server to check the Midtrans payment, then returns the plan. */
    suspend fun refresh(id: String): CustomerSubscription = api.refresh(id)

    /** C15 "Renew": the Midtrans page to open. */
    suspend fun renew(id: String): String = api.renew(id).redirectUrl ?: error("No payment page")

    /** Moves a visit, or asks the plan's technician to; returns the plan as it is now. */
    suspend fun reschedule(visitId: String, scheduledAt: String): CustomerSubscription? = api.reschedule(visitId, RescheduleVisitRequest(scheduledAt)).subscription
}
