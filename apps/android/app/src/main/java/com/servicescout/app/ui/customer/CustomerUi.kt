package com.servicescout.app.ui.customer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.servicescout.app.R
import com.servicescout.app.data.model.Booking
import com.servicescout.app.data.model.RepairRequest
import com.servicescout.app.ui.components.DisplayStatus
import com.servicescout.app.ui.components.requestStatusOf
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters

/** Service fee rate shown to customers; mirrors SERVICE_FEE_RATE in services/api booking.service.ts. */
const val SERVICE_FEE_RATE = 0.05

fun firstName(name: String?): String = name?.trim()?.split(" ")?.firstOrNull().orEmpty()

val RepairRequest.latestBooking: Booking? get() = bookings?.firstOrNull()

val RepairRequest.technicianName: String? get() = latestBooking?.technician?.user?.name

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

/** Service price + 5% fee = total. Totals from the backend are split back into the two lines. */
data class PriceSplit(val service: Double, val fee: Double, val total: Double)

fun priceFromService(service: Double) = PriceSplit(service, service * SERVICE_FEE_RATE, service * (1 + SERVICE_FEE_RATE))

fun priceFromTotal(total: Double): PriceSplit {
    val service = total / (1 + SERVICE_FEE_RATE)
    return PriceSplit(service, total - service, total)
}

@Composable
fun PriceBreakdown(price: PriceSplit, modifier: Modifier = Modifier, divider: Boolean = true, feeLabel: String? = null) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PriceRow(stringResource(R.string.price_service), Formatters.rupiah(price.service))
        PriceRow(feeLabel ?: stringResource(R.string.price_fee), Formatters.rupiah(price.fee))
        if (divider) HorizontalDivider(color = AppColors.Hairline)
        PriceRow(stringResource(R.string.price_total), Formatters.rupiah(price.total), bold = true)
    }
}

@Composable
private fun PriceRow(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            style = if (bold) AppType.RowTitle else AppType.Body,
            color = if (bold) AppColors.InkPrimary else AppColors.InkSecondary,
        )
        Text(
            value,
            style = if (bold) AppType.RowTitle.copy(fontWeight = FontWeight.Bold) else AppType.Body,
            color = AppColors.InkPrimary,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}
