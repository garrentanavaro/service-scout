package com.servicescout.app.ui.technician

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicescout.app.R
import com.servicescout.app.data.model.ExtraCharge
import com.servicescout.app.data.model.MAX_TIME_PROPOSALS
import com.servicescout.app.data.model.TechnicianBooking
import com.servicescout.app.data.model.TechnicianProfile
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.customer.firstName
import com.servicescout.app.ui.customer.pickBookingDateTime
import com.servicescout.app.ui.customer.toApiIso
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters
import com.servicescout.app.ui.util.distanceKmOrNull
import java.util.Calendar

/** Distance from the technician's work location to the request, when both are known. */
/** Stopped at the check (a required extra charge was declined) and not yet closed by the technician. */
val TechnicianBooking.awaitingCheckClose: Boolean
    get() = status == "STOPPED" && events.none { it.type == "CHECK_CLOSED" }

/** The extra charge waiting for the customer's answer, if any. */
val TechnicianBooking.pendingExtraCharge: ExtraCharge? get() = extraCharges.firstOrNull { it.status == "PENDING" }

/** The required charge the customer declined, which stopped the job. */
val TechnicianBooking.stoppingCharge: ExtraCharge? get() = extraCharges.lastOrNull { it.status == "DECLINED" && it.required }

fun TechnicianBooking.distanceFrom(profile: TechnicianProfile?): Double? =
    distanceKmOrNull(profile?.latitude, profile?.longitude, repairRequest.latitude, repairRequest.longitude)

/** False once the technician has used all their time proposals; they can only accept or decline. */
val TechnicianBooking.canProposeTime: Boolean get() = proposalCount < MAX_TIME_PROPOSALS

private fun TechnicianBooking.whenLine(km: Double?): String =
    listOfNotNull(Formatters.dateTime(scheduledAt), km?.let { Formatters.distance(it) }).joinToString(" · ")

/**
 * Card body for an incoming request (T1 stack, T3 list). Collapsed: who, what, when, price.
 * Expanded: the customer's words and the three answers.
 */
@Composable
fun IncomingRequestCard(
    booking: TechnicianBooking,
    distanceKm: Double?,
    expanded: Boolean,
    onAccept: () -> Unit,
    onPropose: () -> Unit,
    onDecline: () -> Unit,
    enabled: Boolean = true,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AvatarSphere(booking.customer.name, size = 40.dp, photoUrl = booking.customer.avatarUrl)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "${booking.customer.name} · ${booking.repairRequest.category.name}",
                style = AppType.RowTitle,
                color = AppColors.InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(booking.whenLine(distanceKm), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary, maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        Text(Formatters.rupiah(booking.totalPrice), style = AppType.RowTitle.copy(fontWeight = FontWeight.Bold), color = AppColors.InkPrimary)
    }
    if (!expanded) return
    Spacer(Modifier.height(12.dp))
    Text("“${booking.repairRequest.description}”", style = AppType.BodyMuted, maxLines = 3, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        // Secondary here: the Online FAB is the screen's Primary action
        PillButton(stringResource(R.string.action_accept), onAccept, kind = ButtonKind.Secondary, size = ButtonSize.Small, enabled = enabled)
        PillButton(stringResource(R.string.propose_time), onPropose, kind = ButtonKind.Text, size = ButtonSize.Small, enabled = enabled && booking.canProposeTime)
        Spacer(Modifier.weight(1f))
        PillButton(stringResource(R.string.action_decline), onDecline, kind = ButtonKind.DangerText, size = ButtonSize.Small, enabled = enabled)
    }
}

/** Which confirmation sheet is open for a request. */
sealed interface RequestPrompt {
    val booking: TechnicianBooking
    data class Accept(override val booking: TechnicianBooking) : RequestPrompt
    data class Decline(override val booking: TechnicianBooking) : RequestPrompt
    data class Propose(override val booking: TechnicianBooking, val at: Calendar) : RequestPrompt
}

@Stable
class RequestPrompts {
    var current by mutableStateOf<RequestPrompt?>(null)

    fun accept(booking: TechnicianBooking) { current = RequestPrompt.Accept(booking) }
    fun decline(booking: TechnicianBooking) { current = RequestPrompt.Decline(booking) }

    /** Native date → time pickers (today allowed, must be in the future), then the "Suggest …?" sheet. */
    fun propose(context: Context, booking: TechnicianBooking) {
        if (!booking.canProposeTime) return
        val start = Calendar.getInstance().apply {
            Formatters.parseIso(booking.scheduledAt)?.let { time = it }
        }
        pickBookingDateTime(context, start, minDaysAhead = 0) { current = RequestPrompt.Propose(booking, it) }
    }

    fun dismiss() { current = null }
}

@Composable
fun rememberRequestPrompts() = remember { RequestPrompts() }

/** Sheets for Accept / Decline / Suggest time (T1 inline actions and T2). */
@Composable
fun RequestPromptSheets(
    prompts: RequestPrompts,
    context: Context,
    loading: Boolean,
    onAccept: (String) -> Unit,
    onDecline: (String) -> Unit,
    onPropose: (String, String) -> Unit,
) {
    when (val p = prompts.current) {
        is RequestPrompt.Accept -> ConfirmSheet(
            title = stringResource(R.string.accept_confirm_title, firstName(p.booking.customer.name)),
            body = stringResource(R.string.accept_confirm_body, Formatters.dateTime(p.booking.scheduledAt)),
            confirmText = stringResource(R.string.action_accept),
            loading = loading,
            onConfirm = { onAccept(p.booking.id); prompts.dismiss() },
            onDismiss = { prompts.dismiss() },
        )
        is RequestPrompt.Decline -> ConfirmSheet(
            title = stringResource(R.string.decline_confirm_title),
            body = stringResource(R.string.decline_confirm_body, firstName(p.booking.customer.name)),
            confirmText = stringResource(R.string.action_decline),
            confirmKind = ButtonKind.Secondary,
            loading = loading,
            onConfirm = { onDecline(p.booking.id); prompts.dismiss() },
            onDismiss = { prompts.dismiss() },
        )
        is RequestPrompt.Propose -> ConfirmSheet(
            title = stringResource(R.string.suggest_title, Formatters.dateTime(p.at.time)),
            body = stringResource(R.string.suggest_body, firstName(p.booking.customer.name), Formatters.dateTime(p.booking.scheduledAt)) +
                " " + stringResource(R.string.suggest_round, p.booking.proposalCount + 1, MAX_TIME_PROPOSALS),
            confirmText = stringResource(R.string.send_suggestion),
            dismissText = stringResource(R.string.pick_another_time),
            // The API rejects times in the past
            confirmEnabled = p.at.timeInMillis > System.currentTimeMillis(),
            loading = loading,
            onConfirm = { onPropose(p.booking.id, p.at.toApiIso()); prompts.dismiss() },
            onDismiss = { prompts.dismiss() },
            onSecondary = { prompts.propose(context, p.booking) },
        )
        null -> Unit
    }
}
