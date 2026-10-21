package com.servicescout.app.ui.customer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.servicescout.app.R
import com.servicescout.app.data.model.MAX_TIME_PROPOSALS
import com.servicescout.app.data.model.RepairRequest
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.CategoryIcon
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.DisplayStatus
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FilterPill
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.HeroRing
import com.servicescout.app.ui.components.InfoCard
import com.servicescout.app.ui.components.InfoTone
import com.servicescout.app.ui.components.InputField
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.PreviewData
import com.servicescout.app.ui.components.PrimaryCta
import com.servicescout.app.ui.components.RatingStars
import com.servicescout.app.ui.components.StarPicker
import com.servicescout.app.ui.components.StatusChip
import com.servicescout.app.ui.components.TimelineState
import com.servicescout.app.ui.components.TimelineStep
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.isOpen
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.components.requestStatusOf
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.theme.floatingShadow
import com.servicescout.app.ui.util.Formatters

private enum class PendingConfirm { CancelBooking, CancelRequest }

@Composable
fun RepairRequestDetailScreen(
    requestId: String,
    onBack: () -> Unit,
    onFindTechnician: (String) -> Unit,
) {
    val viewModel: RepairRequestDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    var confirm by remember { mutableStateOf<PendingConfirm?>(null) }
    var reviewing by remember { mutableStateOf(false) }
    val toastState = rememberToastState()
    val thanksText = stringResource(R.string.review_thanks)

    LaunchedEffect(requestId) { viewModel.load(requestId) }

    val request = state.request
    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(request?.let { requestTitle(it) }, onBack = onBack)
            when {
                request == null && state.isLoading -> LoadingPattern(Modifier.padding(top = 8.dp))
                request == null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load(requestId) }) }
                else -> BookingDetailContent(
                    request = request,
                    onAccept = { b -> viewModel.acceptProposal(b, request.id) },
                    onKeep = { b -> viewModel.rejectProposal(b, request.id) },
                    onCancelBooking = { confirm = PendingConfirm.CancelBooking },
                    onCancelRequest = { confirm = PendingConfirm.CancelRequest },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (request != null) {
            val status = requestStatusOf(request)
            if (request.isOpen) {
                PrimaryCta(
                    stringResource(if (status == DisplayStatus.ChooseTechnician) R.string.find_a_technician else R.string.find_another_technician),
                    onClick = { onFindTechnician(request.id) },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            } else if (status == DisplayStatus.Completed && request.latestBooking?.review == null) {
                PrimaryCta(
                    stringResource(R.string.rate_technician, firstName(request.technicianName)),
                    onClick = { reviewing = true },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
    }

    val booking = request?.latestBooking
    when (confirm) {
        PendingConfirm.CancelBooking -> if (request != null && booking != null) {
            CancelBookingSheet(
                technicianFirstName = firstName(request.technicianName),
                onCancel = { reason -> viewModel.cancelBooking(booking.id, request.id, reason); confirm = null },
                onDismiss = { confirm = null },
            )
        }
        PendingConfirm.CancelRequest -> if (request != null) {
            ConfirmSheet(
                title = stringResource(R.string.cancel_request_confirm_title),
                body = stringResource(R.string.cancel_request_confirm_body),
                confirmText = stringResource(R.string.cancel_request),
                confirmKind = ButtonKind.Secondary,
                dismissText = stringResource(R.string.keep_it),
                onConfirm = { viewModel.cancelRequest(request.id); confirm = null },
                onDismiss = { confirm = null },
            )
        }
        null -> Unit
    }

    if (reviewing && request != null && booking != null) {
        ReviewSheet(
            technicianFirstName = firstName(request.technicianName),
            submitting = state.isSubmittingReview,
            onSubmit = { rating, comment, onFailed ->
                viewModel.submitReview(booking.id, request.id, rating, comment) { ok ->
                    if (ok) {
                        reviewing = false
                        toastState.show(thanksText, ToastTone.Primary)
                    } else {
                        onFailed()
                    }
                }
            },
            onDismiss = { reviewing = false },
        )
    }
}

/** C9 Cancel booking: optional reason chips. Keeping the booking is the Primary action. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CancelBookingSheet(
    technicianFirstName: String,
    onCancel: (reason: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val reasons = listOf(
        stringResource(R.string.cancel_reason_found_other),
        stringResource(R.string.cancel_reason_changed_mind),
        stringResource(R.string.cancel_reason_time),
        stringResource(R.string.cancel_reason_other),
    )
    var reason by remember { mutableStateOf<String?>(null) }
    ConfirmSheet(
        title = stringResource(R.string.cancel_booking_confirm_title),
        body = stringResource(R.string.cancel_booking_confirm_body, technicianFirstName),
        confirmText = stringResource(R.string.keep_my_booking),
        onConfirm = onDismiss,
        onDismiss = onDismiss,
        dismissText = stringResource(R.string.cancel_booking),
        dismissKind = ButtonKind.DangerText,
        onSecondary = { onCancel(reason) },
    ) {
        Text(stringResource(R.string.cancel_reason_label), style = AppType.Label, color = AppColors.InkSecondary)
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            reasons.forEach { r ->
                FilterPill(r, selected = reason == r, onClick = { reason = if (reason == r) null else r }, outlined = true)
            }
        }
    }
}

/** Review a finished job: 1–5 stars (required) and an optional comment. */
@Composable
private fun ReviewSheet(
    technicianFirstName: String,
    submitting: Boolean,
    onSubmit: (rating: Int, comment: String, onFailed: () -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    var rating by remember { mutableIntStateOf(0) }
    var comment by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    ConfirmSheet(
        title = stringResource(R.string.review_title, technicianFirstName),
        body = stringResource(R.string.review_body),
        confirmText = stringResource(R.string.submit_review),
        confirmEnabled = rating > 0,
        loading = submitting,
        onConfirm = { failed = false; onSubmit(rating, comment) { failed = true } },
        onDismiss = onDismiss,
    ) {
        StarPicker(rating, { rating = it }, Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(14.dp))
        InputField(
            comment,
            { comment = it.take(REVIEW_MAX_CHARS) },
            label = stringResource(R.string.review_comment_label),
            placeholder = stringResource(R.string.review_comment_placeholder),
            singleLine = false,
            minLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        if (failed) {
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.review_failed), style = AppType.Label, color = AppColors.Ember[0])
        }
    }
}

private const val REVIEW_MAX_CHARS = 500

/** C9 Booking detail. One layout; chip, ring, cards and actions change with the combined status. */
@Composable
private fun BookingDetailContent(
    request: RepairRequest,
    onAccept: (String) -> Unit,
    onKeep: (String) -> Unit,
    onCancelBooking: () -> Unit,
    onCancelRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = requestStatusOf(request)
    val booking = request.latestBooking
    val techName = request.technicianName
    val first = firstName(techName)
    var showDeclined by remember(request.id) { mutableStateOf(true) }

    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
    ) {
        Spacer(Modifier.height(4.dp))

        if (status == DisplayStatus.NewTimeProposed && booking?.proposedAt != null) {
            ProposalHero(
                technicianFirstName = first,
                proposedAt = booking.proposedAt,
                originalAt = booking.scheduledAt,
                proposalCount = booking.proposalCount,
                onAccept = { onAccept(booking.id) },
                onKeep = { onKeep(booking.id) },
            )
        }
        if (status == DisplayStatus.DeclinedByTechnician && showDeclined) {
            InfoCard(
                InfoTone.Ember,
                Icons.Outlined.EventBusy,
                stringResource(R.string.declined_title, first),
                body = stringResource(R.string.declined_body),
                onDismiss = { showDeclined = false },
            )
        }

        // Hero: chip + ring + time (or next step)
        FloatingCard(Modifier.fillMaxWidth(), hero = true) {
            StatusChip(status)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeroRing(status.ringProgress, stringResource(R.string.ring_step, status.step ?: 0), diameter = 104.dp)
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    if (booking != null && status != DisplayStatus.DeclinedByTechnician && status != DisplayStatus.ChooseTechnician) {
                        Text(Formatters.time(booking.scheduledAt), style = AppType.ScoreXL, color = AppColors.HeroInk)
                        Text(Formatters.date(booking.scheduledAt), style = AppType.Title, color = AppColors.InkPrimary)
                        val line = when (status) {
                            DisplayStatus.AwaitingConfirmation ->
                                if (booking.proposalCount >= MAX_TIME_PROPOSALS) stringResource(R.string.line_no_proposals_left, first)
                                else stringResource(R.string.line_awaiting, first)
                            DisplayStatus.NewTimeProposed -> stringResource(R.string.line_original_time)
                            DisplayStatus.Scheduled -> stringResource(R.string.line_scheduled, first)
                            DisplayStatus.InProgress -> stringResource(R.string.line_in_progress, first)
                            DisplayStatus.Completed -> stringResource(R.string.line_completed)
                            DisplayStatus.BookingCancelled -> stringResource(
                                when {
                                    !request.isOpen -> R.string.line_booking_cancelled
                                    booking.cancelledBy == "ADMIN" -> R.string.line_booking_cancelled_admin
                                    else -> R.string.line_booking_cancelled_open
                                },
                            )
                            else -> stringResource(R.string.line_request_cancelled)
                        }
                        Text(line, style = AppType.BodyMuted)
                    } else {
                        Text(
                            stringResource(
                                when (status) {
                                    DisplayStatus.DeclinedByTechnician -> R.string.choose_another_technician
                                    DisplayStatus.RequestCancelled -> R.string.status_request_cancelled
                                    else -> R.string.choose_a_technician
                                }
                            ),
                            style = AppType.RowTitle.copy(fontSize = 17.sp),
                            color = AppColors.InkPrimary,
                        )
                        Text(
                            stringResource(if (status == DisplayStatus.RequestCancelled) R.string.line_request_cancelled else R.string.details_saved),
                            style = AppType.BodyMuted,
                        )
                    }
                }
            }
            when {
                status == DisplayStatus.AwaitingConfirmation -> {
                    Spacer(Modifier.height(8.dp))
                    PillButton(stringResource(R.string.cancel_booking), onCancelBooking, kind = ButtonKind.DangerText, size = ButtonSize.Small)
                }
                // Open again (new, declined, or booking cancelled): the whole request can be dropped
                request.isOpen -> {
                    Spacer(Modifier.height(8.dp))
                    PillButton(stringResource(R.string.cancel_request), onCancelRequest, kind = ButtonKind.DangerText, size = ButtonSize.Small)
                }
            }
        }

        // Technician card once the job is on (chat arrives in Phase 5)
        if (techName != null && status in setOf(DisplayStatus.Scheduled, DisplayStatus.InProgress, DisplayStatus.Completed)) {
            FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AvatarSphere(techName, size = 48.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(techName, style = AppType.RowTitle, color = AppColors.InkPrimary)
                        booking?.technician?.user?.phone?.let { Text(it, style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary) }
                    }
                    PillButton(stringResource(R.string.chat), {}, kind = ButtonKind.Secondary, size = ButtonSize.Small, enabled = false)
                }
            }
        }

        booking?.review?.let { review ->
            FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.your_review), horizontalAlignment = Alignment.Start) {
                RatingStars(review.rating, size = 22.dp)
                if (!review.comment.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text("“${review.comment}”", style = AppType.Body, color = AppColors.InkPrimary)
                }
            }
        }

        YourRequestCard(request)
        TimelineCard(request, status, first)

        if (booking != null && status != DisplayStatus.DeclinedByTechnician) {
            FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.cost), horizontalAlignment = Alignment.Start) {
                PriceBreakdown(priceFromTotal(booking.totalPrice))
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.payment_soon), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
            }
        }
        Spacer(Modifier.height(140.dp))
    }
}

@Composable
private fun ProposalHero(
    technicianFirstName: String,
    proposedAt: String,
    originalAt: String,
    proposalCount: Int,
    onAccept: () -> Unit,
    onKeep: () -> Unit,
) {
    // Older bookings (before the counter existed) report 0; the open proposal is at least the first one
    val round = proposalCount.coerceIn(1, MAX_TIME_PROPOSALS)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(AppShapes.CardXL)
            .background(AppColors.Heat.copy(alpha = 0.16f))
            .padding(AppSpacing.HeroPadding),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Schedule, null, tint = AppColors.InkPrimary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.proposal_title, technicianFirstName), style = AppType.RowTitle.copy(fontSize = 17.sp), color = AppColors.InkPrimary)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(Formatters.time(proposedAt), style = AppType.ScoreXL, color = AppColors.HeroInk)
            Spacer(Modifier.width(12.dp))
            Text(Formatters.date(proposedAt), style = AppType.Title, color = AppColors.InkPrimary, modifier = Modifier.padding(bottom = 6.dp))
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(R.string.proposal_round, round, MAX_TIME_PROPOSALS),
                style = AppType.Micro.copy(fontSize = 12.sp),
                color = AppColors.InkSecondary,
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .clip(AppShapes.Pill)
                    .background(AppColors.Surface.copy(alpha = 0.65f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            if (round >= MAX_TIME_PROPOSALS) stringResource(R.string.proposal_last, technicianFirstName)
            else stringResource(R.string.original_time, Formatters.dateTime(originalAt)),
            style = AppType.Micro.copy(fontSize = 12.sp),
            color = AppColors.InkSecondary,
        )
        Spacer(Modifier.height(16.dp))
        PillButton(stringResource(R.string.proposal_accept), onAccept, Modifier.fillMaxWidth())
        Spacer(Modifier.height(4.dp))
        PillButton(stringResource(R.string.proposal_keep), onKeep, Modifier.fillMaxWidth(), kind = ButtonKind.Text, size = ButtonSize.Small)
    }
}

@Composable
private fun YourRequestCard(request: RepairRequest) {
    FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.your_request), horizontalAlignment = Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryIcon(request.category.name, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(request.category.name, style = AppType.RowTitle, color = AppColors.InkPrimary)
                Text(
                    stringResource(R.string.requested_at, Formatters.dateTime(request.createdAt)),
                    style = AppType.Micro.copy(fontSize = 12.sp),
                    color = AppColors.InkSecondary,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("“${request.description}”", style = AppType.Quote.copy(textAlign = androidx.compose.ui.text.style.TextAlign.Start, fontSize = 17.sp, lineHeight = 22.sp), color = AppColors.InkPrimary)
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(AppColors.SurfaceSunken),
                contentAlignment = Alignment.Center,
            ) {
                if (request.photoUrl != null) {
                    AsyncImage(model = request.photoUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(Icons.Outlined.Image, null, tint = AppColors.InkTertiary)
                }
            }
            Spacer(Modifier.width(10.dp))
            Row(
                Modifier.clip(AppShapes.Pill).background(AppColors.PrimarySoft).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.LocationOn, null, tint = AppColors.Primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.dock_location_pinned), style = AppType.Body, color = AppColors.Primary)
            }
        }
    }
}

@Composable
private fun TimelineCard(request: RepairRequest, status: DisplayStatus, first: String) {
    val booking = request.latestBooking
    val step = status.step ?: 1
    fun stateOf(index: Int): TimelineState = when {
        status == DisplayStatus.Completed -> TimelineState.Done
        index == 1 -> TimelineState.Done
        index < step -> TimelineState.Done
        index == step -> TimelineState.Current
        else -> TimelineState.Upcoming
    }
    FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.timeline), horizontalAlignment = Alignment.Start) {
        TimelineStep(stateOf(1), stringResource(R.string.step_requested), subtitle = Formatters.dateTime(request.createdAt))
        TimelineStep(
            stateOf(2),
            stringResource(R.string.step_sent),
            subtitle = when (status) {
                DisplayStatus.AwaitingConfirmation ->
                    if ((booking?.proposalCount ?: 0) >= MAX_TIME_PROPOSALS) stringResource(R.string.sub_proposals_used, first, MAX_TIME_PROPOSALS)
                    else stringResource(R.string.sub_waiting_for, first)
                DisplayStatus.NewTimeProposed -> stringResource(R.string.sub_suggested, first)
                else -> null
            },
        )
        TimelineStep(stateOf(3), stringResource(R.string.step_confirmed), subtitle = booking?.let { Formatters.dateTime(it.scheduledAt) })
        TimelineStep(stateOf(4), stringResource(R.string.step_in_progress))
        TimelineStep(stateOf(5), stringResource(R.string.step_done), isLast = true)
    }
}

@Preview(widthDp = 360, heightDp = 1400)
@Composable
private fun DetailAwaitingPreview() {
    Column(Modifier.canvasBackground()) {
        BookingDetailContent(PreviewData.request(bookingStatus = "PENDING_ACCEPTANCE"), {}, {}, {}, {})
    }
}

@Preview(widthDp = 360, heightDp = 1400)
@Composable
private fun DetailProposalPreview() {
    Column(Modifier.canvasBackground()) {
        BookingDetailContent(PreviewData.request(bookingStatus = "RESCHEDULE_PROPOSED", proposedAt = "2026-10-03T03:00:00.000Z"), {}, {}, {}, {})
    }
}

@Preview(widthDp = 360, heightDp = 1400)
@Composable
private fun DetailDeclinedPreview() {
    Column(Modifier.canvasBackground()) {
        BookingDetailContent(PreviewData.request(requestStatus = "PENDING", bookingStatus = "CANCELLED"), {}, {}, {}, {})
    }
}
