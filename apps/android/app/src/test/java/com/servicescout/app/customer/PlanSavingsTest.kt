package com.servicescout.app.customer

import com.servicescout.app.data.model.MaintenancePlan
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.ui.customer.fullPlanUnits
import com.servicescout.app.ui.customer.planSavingPercent
import com.servicescout.app.ui.customer.regularPrice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlanSavingsTest {
    private val ac = ServiceCategory("ac", "AC", null, 150_000.0)
    private val heater = ServiceCategory("wh", "Water Heater", null, 100_000.0)
    private fun plan(price: Double, units: Int, period: String = "YEAR", vararg categories: ServiceCategory) =
        MaintenancePlan("p", "Plan", null, price, period, visits = 4, maxUnits = units, categories = categories.toList())

    @Test
    fun `a full plan takes its services in turn up to the unit limit`() {
        val units = fullPlanUnits(plan(1_290_000.0, 3, "YEAR", ac, heater))
        assertEquals(listOf("AC", "Water Heater", "AC 2"), units.map { it.name })
        assertEquals(1_600_000.0, regularPrice(plan(1_290_000.0, 3, "YEAR", ac, heater), units), 0.0)
    }

    @Test
    fun `the Home plan saves 10 percent against booking four AC cleanings`() {
        assertEquals(10, planSavingPercent(plan(540_000.0, 1, "YEAR", ac)))
    }

    @Test
    fun `no saving line for monthly plans or plans that cost more`() {
        assertNull(planSavingPercent(plan(450_000.0, 10, "MONTH", ac)))
        assertNull(planSavingPercent(plan(700_000.0, 1, "YEAR", ac)))
    }
}
