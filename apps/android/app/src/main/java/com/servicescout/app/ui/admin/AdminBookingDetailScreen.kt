package com.servicescout.app.ui.admin

import com.servicescout.app.ui.customer.feePercentText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.model.Booking
import com.servicescout.app.data.repository.AdminTechnician
import com.servicescout.app.data.repository.FakeAdminRepository
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.CategoryIcon
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.DisplayStatus
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.HeroRing
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.StatusChip
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.bookingStatusOf
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.customer.PriceBreakdown
import com.servicescout.app.ui.customer.firstName
import com.servicescout.app.ui.customer.priceFromTotal
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.rememberToastState
import kotlinx.coroutines.runBlocking

@Composable
fun AdminBookingDetailScreen(
    bookingId: String,
    onBack: () -> Unit,
    onOpenTechnician: (String) -> Unit,
) {
    val viewModel: AdminViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    var confirmCancel by remember { mutableStateOf(false) }
    val booking = state.booking(bookingId)
    val toastState = rememberToastState()
    val cancelledText = stringResource(R.string.toast_booking_cancelled)
    val failedText = stringResource(R.string.toast_action_failed)

    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.booking), onBack = onBack)
            when {
                booking == null && state.isLoading -> LoadingPattern(Modifier.padding(top = 8.dp))
                booking == null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
                else -> AdminBookingContent(
                    booking = booking,
                    technician = state.technician(booking.technicianId),
                    onCancel = { confirmCancel = true },
                    onOpenTechnician = { onOpenTechnician(booking.technicianId) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp))
    }

    if (confirmCancel && booking != null) {
        ConfirmSheet(
            title = stringResource(R.string.cancel_booking_confirm_title),
            body = stringResource(R.string.cancel_booking_confirm_body, firstName(booking.technician?.user?.name)),
            confirmText = stringResource(R.string.cancel_booking),
            confirmKind = ButtonKind.Secondary,
            dismissText = stringResource(R.string.keep_it),
            loading = state.isActing,
            onConfirm = {
                confirmCancel = false
                viewModel.cancelBooking(booking.id) { ok -> if (ok) toastState.show(cancelledText, ToastTone.Primary) else toastState.show(failedText) }
            },
            onDismiss = { confirmCancel = false },
        )
    }
}

/** AD5 Booking detail: read-only status, customer + technician, request, cost; admin can cancel open bookings. */
@Composable
private fun AdminBookingContent(
    booking: Booking,
    technician: AdminTechnician?,
    onCancel: () -> Unit,
    onOpenTechnician: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = bookingStatusOf(booking.status)
    val techName = booking.technician?.user?.name.orEmpty()
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
    ) {
        Spacer(Modifier.height(4.dp))
        FloatingCard(Modifier.fillMaxWidth(), hero = true) {
            StatusChip(status)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeroRing(status.ringProgress, stringResource(R.string.ring_step, status.step ?: 0), diameter = 104.dp)
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text(Formatters.time(booking.scheduledAt), style = AppType.ScoreXL, color = AppColors.HeroInk)
                    Text(Formatters.date(booking.scheduledAt), style = AppType.Title, color = AppColors.InkPrimary)
                    if (status == DisplayStatus.NewTimeProposed && booking.proposedAt != null) {
                        Text(stringResource(R.string.proposal_short, firstName(techName), Formatters.dateTime(booking.proposedAt)), style = AppType.BodyMuted)
                    }
                }
            }
            if (status == DisplayStatus.AwaitingConfirmation || status == DisplayStatus.NewTimeProposed || status == DisplayStatus.Scheduled) {
                Spacer(Modifier.height(8.dp))
                PillButton(stringResource(R.string.cancel_booking), onCancel, kind = ButtonKind.DangerText, size = ButtonSize.Small)
            }
        }
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            Text(stringResource(R.string.customer), style = AppType.Label, color = AppColors.InkSecondary)
            Spacer(Modifier.height(8.dp))
            PersonRow(
                name = booking.customer?.name.orEmpty(),
                meta = listOfNotNull(booking.customer?.email, booking.customer?.phone).filter { it.isNotBlank() }.joinToString(" · "),
            )
            HorizontalDivider(color = AppColors.Hairline, modifier = Modifier.padding(vertical = 12.dp))
            Text(stringResource(R.string.technician), style = AppType.Label, color = AppColors.InkSecondary)
            Spacer(Modifier.height(8.dp))
            PersonRow(
                name = techName,
                meta = listOfNotNull(
                    booking.technician?.user?.phone,
                    technician?.takeIf { it.totalReviews > 0 }?.let { "★ ${Formatters.rating(it.rating)} (${it.totalReviews})" },
                ).joinToString(" · "),
                onClick = onOpenTechnician,
            )
        }
        booking.repairRequest?.let { request ->
            FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryIcon(request.category.name, size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(request.category.name, style = AppType.RowTitle, color = AppColors.InkPrimary)
                        Text(stringResource(R.string.requested_at, Formatters.dateTime(booking.createdAt)), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "“${request.description}”",
                    style = AppType.Quote.copy(textAlign = TextAlign.Start, fontSize = 17.sp, lineHeight = 22.sp),
                    color = AppColors.InkPrimary,
                )
            }
        }
        FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.cost), horizontalAlignment = Alignment.Start) {
            PriceBreakdown(priceFromTotal(booking.totalPrice), feeLabel = stringResource(R.string.price_platform_fee, feePercentText))
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun PersonRow(name: String, meta: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarSphere(name, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = AppType.RowTitle.copy(fontSize = 17.sp), color = AppColors.InkPrimary)
            if (meta.isNotBlank()) Text(meta, style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
        }
        if (onClick != null) Text("›", style = AppType.Title, color = AppColors.InkTertiary)
    }
}

@Preview(widthDp = 360, heightDp = 1100)
@Composable
private fun AdminBookingPreview() {
    val repo = FakeAdminRepository()
    val (booking, tech) = runBlocking { repo.bookings()[1] to repo.technicians().first { it.id == "t-budi" } }
    Column(Modifier.canvasBackground()) { AdminBookingContent(booking, tech, {}, {}) }
}
