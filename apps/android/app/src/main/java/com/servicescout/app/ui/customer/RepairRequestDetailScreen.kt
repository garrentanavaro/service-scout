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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.servicescout.app.R
import com.servicescout.app.ui.components.AddressBlock
import com.servicescout.app.data.model.Booking
import com.servicescout.app.data.model.ExtraCharge
import com.servicescout.app.data.model.LiveLocation
import com.servicescout.app.data.remote.mediaUrl
import com.servicescout.app.ui.components.JobReportCard
import com.servicescout.app.ui.components.LiveMap
import com.servicescout.app.ui.components.hasJobReport
import com.servicescout.app.ui.util.distanceKmOrNull
import java.util.Date
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import com.servicescout.app.data.model.MAX_TIME_PROPOSALS
import com.servicescout.app.data.model.RepairRequest
import com.servicescout.app.data.model.ServiceCategory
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
import com.servicescout.app.ui.components.ToneChip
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

private enum class PendingConfirm { CancelBooking, CancelRequest, DeclineExtra }

@Composable
fun RepairRequestDetailScreen(
    requestId: String,
    onBack: () -> Unit,
    onFindTechnician: (String) -> Unit,
    onBookAgain: (ServiceCategory) -> Unit = {},
    onOpenChat: (bookingId: String, otherName: String) -> Unit = { _, _ -> },
    onPaid: (requestId: String) -> Unit = {},
) {
    val viewModel: RepairRequestDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    var confirm by remember { mutableStateOf<PendingConfirm?>(null) }
    var reviewing by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf(false) }
    // Set once a Midtrans page was opened from here, so a confirmed payment moves on to Success
    var watchingPayment by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val toastState = rememberToastState()
    val thanksText = stringResource(R.string.review_thanks)
    val first = firstName(state.request?.technicianName)
    val approvedText = stringResource(R.string.extra_approved_toast, first)
    val declinedText = stringResource(R.string.extra_declined_toast, first)
    val answerFailedText = stringResource(R.string.extra_answer_failed)

    LaunchedEffect(requestId) { viewModel.load(requestId) }

    // Midtrans: while a payment page is open, check back when the app returns and every PAYMENT_POLL_MS
    val pendingPage = state.request?.latestBooking?.takeIf { it.paymentStatus != "PAID" }?.payment?.takeIf { it.status == "PENDING" && it.redirectUrl != null }
    val pendingBookingId = pendingPage?.let { state.request?.latestBooking?.id }
    val goToSuccess = { watchingPayment = false; onPaid(requestId) }
    LifecycleResumeEffect(pendingBookingId) {
        pendingBookingId?.let { viewModel.refreshPayment(it, requestId) { if (watchingPayment) goToSuccess() } }
        onPauseOrDispose {}
    }
    LaunchedEffect(pendingBookingId) {
        if (pendingBookingId == null) return@LaunchedEffect
        while (isActive) {
            delay(PAYMENT_POLL_MS)
            viewModel.refreshPayment(pendingBookingId, requestId) { if (watchingPayment) goToSuccess() }
        }
    }

    // While the job is on, check for extra charges the technician sends (one poll every LIVE_POLL_MS)
    val inProgressBookingId = state.request?.latestBooking?.takeIf { it.status == "IN_PROGRESS" }?.id
    LaunchedEffect(inProgressBookingId) {
        if (inProgressBookingId == null) return@LaunchedEffect
        while (isActive) {
            delay(LIVE_POLL_MS)
            viewModel.refresh(requestId)
        }
    }
    fun answer(approve: Boolean, charge: ExtraCharge, bookingId: String) {
        viewModel.answerExtraCharge(bookingId, charge.id, approve, requestId) { ok ->
            when {
                !ok -> toastState.show(answerFailedText)
                approve -> toastState.show(approvedText, ToastTone.Primary)
                !charge.required -> toastState.show(declinedText)
            }
        }
    }

    // Live map: poll the technician's position while they are on the way
    val onTheWayBookingId = state.request?.latestBooking?.takeIf { it.status == "ON_THE_WAY" }?.id
    LaunchedEffect(onTheWayBookingId) {
        val bookingId = onTheWayBookingId ?: return@LaunchedEffect
        while (isActive) {
            viewModel.refreshLocation(bookingId, requestId)
            delay(LIVE_POLL_MS)
        }
    }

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
                    liveLocation = state.liveLocation,
                    answering = state.isAnswering,
                    onApproveExtra = { charge, bookingId -> answer(true, charge, bookingId) },
                    // A required charge stops the job, so it asks first; an optional one just drops off
                    onDeclineExtra = { charge, bookingId -> if (charge.required) confirm = PendingConfirm.DeclineExtra else answer(false, charge, bookingId) },
                    onBookAgain = { onBookAgain(request.category) },
                    onChat = { bookingId -> onOpenChat(bookingId, request.technicianName.orEmpty()) },
                    paymentSandbox = state.paymentSandbox,
                    onOpenPaymentPage = { url -> watchingPayment = true; openPaymentPage(context, url) },
                    onCheckPayment = { bookingId -> viewModel.refreshPayment(bookingId, request.id) { goToSuccess() } },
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
            } else if (status in setOf(DisplayStatus.Completed, DisplayStatus.JobStopped) && request.latestBooking?.paymentStatus != "PAID") {
                // Done (or stopped at the check): pay first, then rate
                PrimaryCta(
                    stringResource(R.string.pay_amount, Formatters.rupiah(request.latestBooking?.totalPrice ?: 0.0)),
                    onClick = { viewModel.clearPayError(); paying = true },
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
        PendingConfirm.DeclineExtra -> {
            val charge = booking?.pendingExtraCharge
            if (request != null && charge != null) {
                DeclineExtraSheet(
                    charge = charge,
                    technicianFirstName = first,
                    categoryName = request.category.name,
                    totalIfApproved = booking.totalPrice + charge.amount * (1 + SERVICE_FEE_RATE),
                    answering = state.isAnswering,
                    onApprove = { answer(true, charge, booking.id); confirm = null },
                    onDecline = { answer(false, charge, booking.id); confirm = null },
                    onDismiss = { confirm = null },
                )
            }
        }
        null -> Unit
    }

    if (paying && request != null && booking != null) {
        PaymentSheet(
            amount = booking.totalPrice,
            paying = state.isPaying,
            failed = state.payFailed,
            onContinue = {
                viewModel.startPayment(booking.id, request.id) { url ->
                    paying = false
                    watchingPayment = true
                    openPaymentPage(context, url)
                }
            },
            onDismiss = { if (!state.isPaying) paying = false },
        )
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

/** How often C9 asks for the Midtrans status while a payment page is open. */
private const val PAYMENT_POLL_MS = 5_000L

/** C9 Decline extra charge: declining a required part stops the job, and the customer pays the check fee instead. */
@Composable
private fun DeclineExtraSheet(
    charge: ExtraCharge,
    technicianFirstName: String,
    categoryName: String,
    totalIfApproved: Double,
    answering: Boolean,
    onApprove: () -> Unit,
    onDecline: () -> Unit,
    onDismiss: () -> Unit,
) {
    val checkTotal = CHECK_FEE * (1 + SERVICE_FEE_RATE)
    ConfirmSheet(
        title = stringResource(R.string.decline_extra_title, charge.item),
        body = stringResource(R.string.decline_extra_body, technicianFirstName, categoryName),
        confirmText = stringResource(R.string.approve_instead),
        onConfirm = onApprove,
        onDismiss = onDismiss,
        dismissText = stringResource(R.string.decline_and_stop),
        dismissKind = ButtonKind.DangerText,
        onSecondary = onDecline,
        loading = answering,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PriceRow(stringResource(R.string.check_fee), Formatters.rupiah(CHECK_FEE))
            PriceRow(stringResource(R.string.price_fee, feePercentText), Formatters.rupiah(checkTotal - CHECK_FEE))
            HorizontalDivider(color = AppColors.Hairline)
            PriceRow(stringResource(R.string.you_pay), Formatters.rupiah(checkTotal), bold = true)
            Text(
                stringResource(R.string.instead_of, Formatters.rupiah(totalIfApproved)),
                style = AppType.Micro.copy(fontSize = 12.sp),
                color = AppColors.InkSecondary,
                modifier = Modifier.align(Alignment.End),
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.decline_extra_note, categoryName), style = AppType.BodyMuted)
    }
}

/**
 * C9 Extra charge request: what the technician wants to add, why, and the new total.
 * Approve is the Primary action; a required charge spells out what declining means.
 */
@Composable
private fun ExtraChargeRequestCard(
    charge: ExtraCharge,
    booking: Booking,
    technicianFirstName: String,
    categoryName: String,
    answering: Boolean,
    onApprove: () -> Unit,
    onDecline: () -> Unit,
) {
    val fee = charge.amount * SERVICE_FEE_RATE
    Column(
        Modifier
            .fillMaxWidth()
            .clip(AppShapes.CardXL)
            .background(AppColors.Accent.copy(alpha = 0.14f))
            .padding(AppSpacing.HeroPadding),
    ) {
        Text(stringResource(R.string.extra_request_title, technicianFirstName), style = AppType.RowTitle.copy(fontSize = 17.sp), color = AppColors.InkPrimary)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ToneChip(
                stringResource(if (charge.required) R.string.extra_required else R.string.extra_optional),
                if (charge.required) AppColors.Heat else AppColors.Mint[1],
            )
            Spacer(Modifier.width(8.dp))
            Text(sentAgo(charge.createdAt), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
        }
        Spacer(Modifier.height(14.dp))
        Text(charge.item, style = AppType.Title, color = AppColors.InkPrimary)
        if (!charge.note.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text("“${charge.note}”", style = AppType.Body, color = AppColors.InkSecondary)
        }
        Spacer(Modifier.height(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PriceRow(stringResource(R.string.extra_original_total), Formatters.rupiah(booking.totalPrice))
            PriceRow(stringResource(R.string.extra_line, charge.item), "+ " + Formatters.rupiah(charge.amount))
            PriceRow(stringResource(R.string.price_fee, feePercentText), "+ " + Formatters.rupiah(fee))
            HorizontalDivider(color = AppColors.Hairline)
            PriceRow(stringResource(R.string.extra_new_total), Formatters.rupiah(booking.totalPrice + charge.amount + fee), bold = true)
        }
        Spacer(Modifier.height(14.dp))
        Text(
            if (charge.required) stringResource(R.string.extra_required_info, categoryName, technicianFirstName, Formatters.rupiah(CHECK_FEE))
            else stringResource(R.string.extra_optional_info, technicianFirstName),
            style = AppType.Micro.copy(fontSize = 12.sp),
            color = AppColors.InkSecondary,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(stringResource(R.string.approve), onApprove, Modifier.weight(1f), loading = answering)
            PillButton(stringResource(R.string.action_decline), onDecline, Modifier.weight(1f), kind = ButtonKind.Secondary, enabled = !answering)
        }
    }
}

@Composable
private fun sentAgo(iso: String): String {
    val at = Formatters.parseIso(iso) ?: return stringResource(R.string.extra_sent_now)
    val minutes = ((System.currentTimeMillis() - at.time) / 60_000).toInt()
    return if (minutes < 1) stringResource(R.string.extra_sent_now) else stringResource(R.string.extra_sent_ago, minutes)
}

/** C9 Booking detail. One layout; chip, ring, cards and actions change with the combined status. */
@Composable
private fun BookingDetailContent(
    request: RepairRequest,
    onAccept: (String) -> Unit,
    onKeep: (String) -> Unit,
    onCancelBooking: () -> Unit,
    onCancelRequest: () -> Unit,
    modifier: Modifier = Modifier,
    liveLocation: LiveLocation? = null,
    answering: Boolean = false,
    onApproveExtra: (ExtraCharge, String) -> Unit = { _, _ -> },
    onDeclineExtra: (ExtraCharge, String) -> Unit = { _, _ -> },
    onBookAgain: () -> Unit = {},
    onChat: (bookingId: String) -> Unit = {},
    paymentSandbox: Boolean = true,
    onOpenPaymentPage: (url: String) -> Unit = {},
    onCheckPayment: (bookingId: String) -> Unit = {},
) {
    val status = requestStatusOf(request)
    val booking = request.latestBooking
    val techName = request.technicianName
    val first = firstName(techName)
    var showDeclined by remember(request.id) { mutableStateOf(true) }
    // Where the technician is: the latest poll, else what came with the booking
    val techLat = liveLocation?.latitude ?: booking?.techLatitude
    val techLng = liveLocation?.longitude ?: booking?.techLongitude
    val techUpdatedAt = liveLocation?.updatedAt ?: booking?.techLocationAt
    val kmAway = if (status == DisplayStatus.OnTheWay) distanceKmOrNull(techLat, techLng, request.latitude, request.longitude) else null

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
                    if (kmAway != null) {
                        // On the way with a known position: a rough ETA instead of the booked time
                        val minutes = etaMinutes(kmAway)
                        Text(stringResource(R.string.eta_minutes, minutes), style = AppType.ScoreXL, color = AppColors.HeroInk)
                        Text(
                            stringResource(R.string.arriving_around, Formatters.time(Date(System.currentTimeMillis() + minutes * 60_000L))),
                            style = AppType.Title,
                            color = AppColors.InkPrimary,
                        )
                        Text(stringResource(R.string.line_on_the_way, first, Formatters.distance(kmAway)), style = AppType.BodyMuted)
                    } else if (booking != null && status != DisplayStatus.DeclinedByTechnician && status != DisplayStatus.ChooseTechnician) {
                        Text(Formatters.time(booking.scheduledAt), style = AppType.ScoreXL, color = AppColors.HeroInk)
                        Text(Formatters.date(booking.scheduledAt), style = AppType.Title, color = AppColors.InkPrimary)
                        val line = when (status) {
                            DisplayStatus.AwaitingConfirmation ->
                                if (booking.proposalCount >= MAX_TIME_PROPOSALS) stringResource(R.string.line_no_proposals_left, first)
                                else stringResource(R.string.line_awaiting, first)
                            DisplayStatus.NewTimeProposed -> stringResource(R.string.line_original_time)
                            DisplayStatus.Scheduled -> stringResource(R.string.line_scheduled, first)
                            DisplayStatus.OnTheWay -> stringResource(R.string.line_on_the_way_no_distance, first)
                            DisplayStatus.InProgress -> stringResource(R.string.line_in_progress, first)
                            DisplayStatus.JobStopped -> booking.stoppingCharge?.let { stringResource(R.string.line_stopped, it.item, first) }
                                ?: stringResource(R.string.line_stopped_plain)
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

        // The technician wants to add a part or extra work (C9 Extra charge request)
        val pending = booking?.takeIf { status == DisplayStatus.InProgress }?.pendingExtraCharge
        if (booking != null && pending != null) {
            ExtraChargeRequestCard(
                charge = pending,
                booking = booking,
                technicianFirstName = first,
                categoryName = request.category.name,
                answering = answering,
                onApprove = { onApproveExtra(pending, booking.id) },
                onDecline = { onDeclineExtra(pending, booking.id) },
            )
        }

        // A Midtrans payment page is open (or was left open): reopen it or check now
        val openPayment = booking?.takeIf { it.paymentStatus != "PAID" }?.payment?.takeIf { it.status == "PENDING" && it.redirectUrl != null }
        if (booking != null && openPayment?.redirectUrl != null) {
            WaitingPaymentCard(
                sandbox = paymentSandbox,
                onOpenPage = { onOpenPaymentPage(openPayment.redirectUrl) },
                onCheck = { onCheckPayment(booking.id) },
            )
        }

        // Stopped at the check: offer to book the repair again (C9 Job stopped)
        if (status == DisplayStatus.JobStopped) {
            FloatingCard(Modifier.fillMaxWidth(), contentPadding = AppSpacing.CardPaddingRoomy, horizontalAlignment = Alignment.Start) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.fixed_later_title), style = AppType.RowTitle, color = AppColors.InkPrimary)
                        Text(stringResource(R.string.fixed_later_body), style = AppType.BodyMuted)
                    }
                    Spacer(Modifier.width(12.dp))
                    PillButton(stringResource(R.string.book_again), onBookAgain, kind = ButtonKind.Secondary, size = ButtonSize.Small)
                }
            }
        }

        // Live map while the technician drives over (C9 On the way)
        if (status == DisplayStatus.OnTheWay) {
            FloatingCard(Modifier.fillMaxWidth(), contentPadding = AppSpacing.CardPaddingRoomy, horizontalAlignment = Alignment.Start) {
                LiveMap(
                    homeLat = request.latitude,
                    homeLng = request.longitude,
                    techLat = techLat,
                    techLng = techLng,
                    homeLabel = stringResource(R.string.map_you),
                    techLabel = techName,
                )
                Spacer(Modifier.height(10.dp))
                Text(liveCaption(techUpdatedAt, first), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
            }
        }

        // The technician's finish-job report (C9 Completed "What Budi did")
        if (status == DisplayStatus.Completed && booking != null && hasJobReport(booking.completionWork, booking.completionNote, booking.photos)) {
            JobReportCard(stringResource(R.string.what_tech_did, first), booking.completionWork, booking.completionNote, booking.photos, contentPadding = AppSpacing.CardPaddingRoomy)
        }

        // Technician card once the job is on, with chat (read-only once the job is over)
        if (techName != null && status in setOf(DisplayStatus.Scheduled, DisplayStatus.OnTheWay, DisplayStatus.InProgress, DisplayStatus.JobStopped, DisplayStatus.Completed)) {
            FloatingCard(Modifier.fillMaxWidth(), contentPadding = AppSpacing.CardPaddingRoomy, horizontalAlignment = Alignment.Start) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AvatarSphere(techName, size = 48.dp, photoUrl = request.technicianPhoto)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(techName, style = AppType.RowTitle, color = AppColors.InkPrimary)
                        booking?.technician?.user?.phone?.let { Text(it, style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary) }
                    }
                    PillButton(stringResource(R.string.chat), { booking?.let { onChat(it.id) } }, kind = ButtonKind.Secondary, size = ButtonSize.Small, enabled = booking != null)
                }
            }
        }

        booking?.review?.let { review ->
            FloatingCard(Modifier.fillMaxWidth(), contentPadding = AppSpacing.CardPaddingRoomy, title = stringResource(R.string.your_review), horizontalAlignment = Alignment.Start) {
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
            FloatingCard(Modifier.fillMaxWidth(), contentPadding = AppSpacing.CardPaddingRoomy, title = stringResource(R.string.cost), horizontalAlignment = Alignment.Start) {
                BookingCost(booking)
                Spacer(Modifier.height(10.dp))
                val approvedAt = booking.extraCharges.lastOrNull { it.status == "APPROVED" }?.decidedAt
                if (approvedAt != null && status != DisplayStatus.JobStopped) {
                    Text(stringResource(R.string.extra_approved_at, Formatters.time(approvedAt)), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
                    Spacer(Modifier.height(4.dp))
                }
                val payment = booking.payment
                Text(
                    when (payment?.status) {
                        "PAID" -> stringResource(R.string.paid_with, stringResource(payMethodLabel(payment.method)), payment.paidAt?.let { Formatters.dateTime(it) }.orEmpty())
                        "FAILED" -> stringResource(R.string.pay_last_failed)
                        else -> stringResource(R.string.pay_after_job)
                    },
                    style = AppType.Micro.copy(fontSize = 12.sp),
                    color = when (payment?.status) {
                        "PAID" -> AppColors.Mint[0]
                        "FAILED" -> AppColors.Ember[0]
                        else -> AppColors.InkSecondary
                    },
                )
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
    FloatingCard(Modifier.fillMaxWidth(), contentPadding = AppSpacing.CardPaddingRoomy, title = stringResource(R.string.your_request), horizontalAlignment = Alignment.Start) {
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
                    AsyncImage(model = mediaUrl(request.photoUrl), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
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
        if (!request.address.isNullOrBlank() || !request.addressNote.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            AddressBlock(request.address, request.addressNote)
        }
    }
}

/** How often the customer's live map asks for the technician's position. */
private const val LIVE_POLL_MS = 10_000L

/** Rough drive time across Jakarta at ~25 km/h; it's shown as "~", never as a promise. */
private fun etaMinutes(km: Double): Int = (km / 25.0 * 60).roundToInt().coerceAtLeast(1)

@Composable
private fun liveCaption(updatedAt: String?, technicianFirstName: String): String {
    val at = Formatters.parseIso(updatedAt) ?: return stringResource(R.string.live_waiting, technicianFirstName)
    val minutes = ((System.currentTimeMillis() - at.time) / 60_000).toInt()
    return if (minutes < 1) stringResource(R.string.live_updated_now) else stringResource(R.string.live_updated_ago, minutes)
}

/**
 * Status history: Requested → Sent → Confirmed → On the way → In progress → Done.
 * Finished steps show when they happened (from the booking's events); older bookings without events fall back to dates we know.
 */
@Composable
private fun TimelineCard(request: RepairRequest, status: DisplayStatus, first: String) {
    val booking = request.latestBooking
    fun eventAt(vararg types: String): String? = booking?.events?.lastOrNull { it.type in types }?.createdAt
    // The step the booking is in now; earlier steps are done
    val current = when (status) {
        DisplayStatus.Scheduled -> 3
        DisplayStatus.OnTheWay -> 4
        DisplayStatus.InProgress -> 5
        DisplayStatus.Completed, DisplayStatus.JobStopped -> 7
        else -> 2
    }
    fun stateOf(index: Int): TimelineState = when {
        index == 1 || index < current -> TimelineState.Done
        index == current -> TimelineState.Current
        else -> TimelineState.Upcoming
    }
    fun doneAt(index: Int, iso: String?): String? = if (stateOf(index) == TimelineState.Done) iso?.let { Formatters.dateTime(it) } else null

    FloatingCard(Modifier.fillMaxWidth(), contentPadding = AppSpacing.CardPaddingRoomy, title = stringResource(R.string.timeline), horizontalAlignment = Alignment.Start) {
        TimelineStep(stateOf(1), stringResource(R.string.step_requested), subtitle = Formatters.dateTime(request.createdAt))
        TimelineStep(
            stateOf(2),
            stringResource(R.string.step_sent),
            subtitle = when (status) {
                DisplayStatus.AwaitingConfirmation ->
                    if ((booking?.proposalCount ?: 0) >= MAX_TIME_PROPOSALS) pluralStringResource(R.plurals.sub_proposals_used, MAX_TIME_PROPOSALS, first, MAX_TIME_PROPOSALS)
                    else stringResource(R.string.sub_waiting_for, first)
                DisplayStatus.NewTimeProposed -> stringResource(R.string.sub_suggested, first)
                else -> doneAt(2, eventAt("BOOKED") ?: booking?.createdAt)
            },
        )
        TimelineStep(
            stateOf(3),
            stringResource(R.string.step_confirmed),
            // While scheduled, the useful time is the visit itself
            subtitle = if (status == DisplayStatus.Scheduled) booking?.let { Formatters.dateTime(it.scheduledAt) }
            else doneAt(3, eventAt("ACCEPTED", "PROPOSAL_ACCEPTED")) ?: booking?.let { Formatters.dateTime(it.scheduledAt) },
        )
        TimelineStep(stateOf(4), stringResource(R.string.step_on_the_way), subtitle = eventAt("ON_THE_WAY")?.let { Formatters.dateTime(it) })
        TimelineStep(stateOf(5), stringResource(R.string.step_in_progress), subtitle = eventAt("STARTED")?.let { Formatters.dateTime(it) })
        if (status == DisplayStatus.JobStopped) {
            TimelineStep(stateOf(6), stringResource(R.string.step_stopped), subtitle = doneAt(6, eventAt("STOPPED")), isLast = true)
        } else {
            TimelineStep(stateOf(6), stringResource(R.string.step_done), subtitle = doneAt(6, eventAt("COMPLETED")), isLast = true)
        }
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
