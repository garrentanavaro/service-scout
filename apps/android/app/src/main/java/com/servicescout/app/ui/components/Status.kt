package com.servicescout.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.servicescout.app.R
import com.servicescout.app.data.model.RepairRequest
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppType

/**
 * The single status a user sees per request (FIGMA_BRIEF.md §4.1, handoff §3.2).
 * Derived from the real backend enums; no new enum values are sent to or expected from the API.
 */
enum class DisplayStatus(@StringRes val label: Int, private val tone: () -> Color, val step: Int?) {
    ChooseTechnician(R.string.status_choose_technician, { AppColors.InkTertiary }, 1),
    AwaitingConfirmation(R.string.status_awaiting_confirmation, { AppColors.Accent }, 2),
    NewTimeProposed(R.string.status_new_time_proposed, { AppColors.Heat }, 2),
    Scheduled(R.string.status_scheduled, { AppColors.Ice[0] }, 3),
    // Still step 3 of the ring: the visit is confirmed and the technician is driving over
    OnTheWay(R.string.status_on_the_way, { AppColors.Ice[1] }, 3),
    InProgress(R.string.status_in_progress, { AppColors.Mint[1] }, 4),
    // The customer declined a required extra charge: the visit ended as a paid check
    JobStopped(R.string.status_stopped, { AppColors.Ember[0] }, 4),
    Completed(R.string.status_completed, { AppColors.Primary }, 5),
    DeclinedByTechnician(R.string.status_declined_by_technician, { AppColors.Ember[0] }, 1),
    BookingCancelled(R.string.status_booking_cancelled, { AppColors.Ember[0] }, null),
    RequestCancelled(R.string.status_request_cancelled, { AppColors.Ember[0] }, null);

    /** Looked up on use so it follows Light / Dark. */
    val color: Color get() = tone()

    /** Booking still needs something to happen (shown in hero rings and counters). */
    val isActive: Boolean
        get() = this == AwaitingConfirmation || this == NewTimeProposed || this == Scheduled || this == OnTheWay || this == InProgress

    /** Progress of the 5-step booking ring (Requested → Waiting → Scheduled → In progress → Done). */
    val ringProgress: Float get() = (step ?: 0) / 5f
}

/** Maps a raw booking status string from the backend. */
fun bookingStatusOf(status: String): DisplayStatus = when (status) {
    "PENDING_ACCEPTANCE" -> DisplayStatus.AwaitingConfirmation
    "RESCHEDULE_PROPOSED" -> DisplayStatus.NewTimeProposed
    "SCHEDULED" -> DisplayStatus.Scheduled
    "ON_THE_WAY" -> DisplayStatus.OnTheWay
    "IN_PROGRESS" -> DisplayStatus.InProgress
    "STOPPED" -> DisplayStatus.JobStopped
    "COMPLETED" -> DisplayStatus.Completed
    "CANCELLED" -> DisplayStatus.BookingCancelled
    else -> DisplayStatus.AwaitingConfirmation
}

/**
 * Combined status for a repair request and its latest booking.
 * A cancelled booking says who cancelled it (`cancelledBy`). Bookings cancelled before that
 * field existed fall back to the old rule: only a technician decline reopened the request.
 */
fun requestStatusOf(request: RepairRequest): DisplayStatus {
    if (request.status == "CANCELLED") return DisplayStatus.RequestCancelled
    val latest = request.bookings?.firstOrNull() ?: return DisplayStatus.ChooseTechnician
    if (latest.status != "CANCELLED") return bookingStatusOf(latest.status)
    return when (latest.cancelledBy) {
        "TECHNICIAN" -> DisplayStatus.DeclinedByTechnician
        "CUSTOMER", "ADMIN" -> DisplayStatus.BookingCancelled
        else -> if (request.status == "PENDING") DisplayStatus.DeclinedByTechnician else DisplayStatus.BookingCancelled
    }
}

/** The request is open again (no booking, declined, or the customer cancelled the booking) and can be booked or cancelled. */
val RepairRequest.isOpen: Boolean get() = status == "PENDING"

/** Pill chip: status color at 16% background, 6dp dot, InkPrimary label (In progress uses MintInk). [Figma 7:160] */
@Composable
fun StatusChip(status: DisplayStatus, modifier: Modifier = Modifier) {
    ToneChip(
        stringResource(status.label),
        status.color,
        modifier,
        labelColor = if (status == DisplayStatus.InProgress) AppColors.MintInk else AppColors.InkPrimary,
    )
}

/** The same pill for labels that aren't booking statuses (Suspended, Verified, Active). */
@Composable
fun ToneChip(label: String, color: Color, modifier: Modifier = Modifier, labelColor: Color = AppColors.InkPrimary) {
    Row(
        modifier
            .clip(AppShapes.Pill)
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, style = AppType.Label, color = labelColor, maxLines = 1)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF1F3F1)
@Composable
private fun StatusChipPreview() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DisplayStatus.entries.forEach { StatusChip(it) }
    }
}
