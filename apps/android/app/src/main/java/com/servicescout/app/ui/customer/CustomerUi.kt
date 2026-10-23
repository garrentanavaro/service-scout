package com.servicescout.app.ui.customer

import com.servicescout.app.data.repository.RemoteConfig
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.servicescout.app.R
import com.servicescout.app.data.model.Booking
import com.servicescout.app.data.model.ExtraCharge
import com.servicescout.app.data.model.RepairRequest
import com.servicescout.app.ui.components.DisplayStatus
import com.servicescout.app.ui.components.requestStatusOf
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters

/**
 * ServiceScout's commission (0.12 = 12%) on jobs, approved extras and plan visits, from GET /config.
 * It comes out of what the technician earns: the customer pays the technician's price, nothing on top.
 */
val COMMISSION_RATE: Double get() = RemoteConfig.current.commissionRate

/** Commission on a stopped job's check fee (0.08 = 8%). */
val CHECK_COMMISSION_RATE: Double get() = RemoteConfig.current.checkCommissionRate

/** Visit & check fee when a required extra charge is declined, from the API's GET /config. */
val CHECK_FEE: Double get() = RemoteConfig.current.checkFee

/** "12%" and "8%" for commission labels. */
val commissionPercentText: String get() = Formatters.percentPlain(COMMISSION_RATE * 100)
val checkCommissionPercentText: String get() = Formatters.percentPlain(CHECK_COMMISSION_RATE * 100)

/** What the technician keeps from what the customer paid: 88% of a job, 92% of a check fee (same rule as the API). */
fun technicianEarning(total: Double, checkVisit: Boolean = false): Double =
    total * (1 - if (checkVisit) CHECK_COMMISSION_RATE else COMMISSION_RATE)

/** "4.7" for the plan-visit rule (technicians rated this or higher). */
val planMinRatingText: String get() = Formatters.rating(RemoteConfig.current.planMinRating)

/** The extra charge waiting for the customer's answer, if any (one at a time). */
val Booking.pendingExtraCharge: ExtraCharge? get() = extraCharges.firstOrNull { it.status == "PENDING" }

/** The required charge the customer declined, which stopped the job. */
val Booking.stoppingCharge: ExtraCharge? get() = extraCharges.lastOrNull { it.status == "DECLINED" && it.required }

/**
 * C9 Cost: service price, approved extras and the total from the backend (no booking fee).
 * A stopped job shows the visit & check fee and the declined part instead.
 */
@Composable
fun BookingCost(booking: Booking, modifier: Modifier = Modifier) {
    val stopped = booking.status == "STOPPED"
    val approved = booking.extraCharges.filter { it.status == "APPROVED" }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (stopped) {
            PriceRow(stringResource(R.string.check_fee), Formatters.rupiah(CHECK_FEE))
            booking.stoppingCharge?.let { PriceRow(it.item, stringResource(R.string.extra_declined), valueColor = AppColors.InkSecondary) }
        } else {
            PriceRow(stringResource(R.string.price_service), Formatters.rupiah(booking.servicePrice))
            approved.forEach { PriceRow(stringResource(R.string.extra_approved_line, it.item), Formatters.rupiah(it.amount)) }
        }
        HorizontalDivider(color = AppColors.Hairline)
        PriceRow(stringResource(R.string.price_total), Formatters.rupiah(booking.totalPrice), bold = true)
    }
}

fun firstName(name: String?): String = name?.trim()?.split(" ")?.firstOrNull().orEmpty()

val RepairRequest.latestBooking: Booking? get() = bookings?.firstOrNull()

val RepairRequest.technicianName: String? get() = latestBooking?.technician?.user?.name
val RepairRequest.technicianPhoto: String? get() = latestBooking?.technician?.user?.avatarUrl

/** Title used across C1/C8/C9 ("AC repair"). Requests have no title field of their own. */
@Composable
fun requestTitle(request: RepairRequest): String = stringResource(R.string.request_title, request.category.name)

/** Most relevant active request for the home hero: needs-action first, then in progress, scheduled, awaiting. */
fun pickHeroRequest(requests: List<RepairRequest>): Pair<RepairRequest, DisplayStatus>? {
    val priority = mapOf(
        DisplayStatus.NewTimeProposed to 0,
        DisplayStatus.InProgress to 1,
        DisplayStatus.OnTheWay to 1,
        DisplayStatus.Scheduled to 2,
        DisplayStatus.AwaitingConfirmation to 3,
    )
    return requests
        .map { it to requestStatusOf(it) }
        .filter { it.second.isActive }
        .sortedWith(
            compareBy<Pair<RepairRequest, DisplayStatus>> { priority[it.second] ?: 9 }
                .thenBy { Formatters.parseIso(it.first.latestBooking?.scheduledAt)?.time ?: Long.MAX_VALUE }
        )
        .firstOrNull()
}

/** What the customer sees: the technician's price, no booking fee, the same total. */
@Composable
fun PriceBreakdown(total: Double, modifier: Modifier = Modifier, divider: Boolean = true) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PriceRow(stringResource(R.string.price_service), Formatters.rupiah(total))
        PriceRow(stringResource(R.string.price_booking_fee), stringResource(R.string.price_free), valueColor = AppColors.Primary)
        if (divider) HorizontalDivider(color = AppColors.Hairline)
        PriceRow(stringResource(R.string.price_total), Formatters.rupiah(total), bold = true)
    }
}

/** What technicians and admins see: what the customer pays, ServiceScout's commission, what the technician keeps. */
@Composable
fun EarningsBreakdown(total: Double, modifier: Modifier = Modifier, checkVisit: Boolean = false, earnerLabel: String = stringResource(R.string.you_earn)) {
    val earned = technicianEarning(total, checkVisit)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PriceRow(stringResource(R.string.price_customer_pays), Formatters.rupiah(total))
        PriceRow(
            stringResource(R.string.price_commission, if (checkVisit) checkCommissionPercentText else commissionPercentText),
            "− " + Formatters.rupiah(total - earned),
        )
        HorizontalDivider(color = AppColors.Hairline)
        PriceRow(earnerLabel, Formatters.rupiah(earned), bold = true)
    }
}

/** Label on the left, amount on the right; [bold] for totals. */
@Composable
fun PriceRow(label: String, value: String, bold: Boolean = false, valueColor: Color = AppColors.InkPrimary) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            style = if (bold) AppType.RowTitle else AppType.Body,
            color = if (bold) AppColors.InkPrimary else AppColors.InkSecondary,
            modifier = Modifier.weight(1f, fill = false),
        )
        Text(
            value,
            style = if (bold) AppType.RowTitle.copy(fontWeight = FontWeight.Bold) else AppType.Body,
            color = valueColor,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}
