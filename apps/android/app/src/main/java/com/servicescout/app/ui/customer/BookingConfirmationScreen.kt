package com.servicescout.app.ui.customer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.model.Booking
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.BottomActionPanel
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.PreviewData
import com.servicescout.app.ui.components.StatusChip
import com.servicescout.app.ui.components.bookingStatusOf
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.glossySphere
import com.servicescout.app.ui.notifications.AskForNotifications
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters

@Composable
fun BookingConfirmationScreen(
    onGoHome: () -> Unit,
    onSeeRequests: () -> Unit,
) {
    val viewModel: BookingViewModel = hiltViewModel()
    val booking by viewModel.confirmedBooking.collectAsState()

    // This screen gets its own ViewModel, so fetch the booking that was just created
    LaunchedEffect(Unit) { viewModel.loadLatestBooking() }
    // The technician's answer comes later, so this is when notifications clearly help
    AskForNotifications()

    RequestSentContent(booking, onGoHome, onSeeRequests)
}

/** C7 Request sent: hourglass sphere (not a check — nothing is confirmed yet), summary, two actions. */
@Composable
private fun RequestSentContent(booking: Booking?, onGoHome: () -> Unit, onSeeRequests: () -> Unit) {
    val techName = booking?.technician?.user?.name
    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = AppSpacing.ScreenMargin),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(96.dp))
            Box(
                Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .glossySphere(AppColors.Butter),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.HourglassTop, null, tint = AppColors.HeroInk, modifier = Modifier.size(40.dp)) }
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.request_sent_title), style = AppType.Title.copy(fontSize = 26.sp, lineHeight = 32.sp), color = AppColors.InkPrimary)
            Spacer(Modifier.height(8.dp))
            Text(
                if (booking != null && techName != null) {
                    stringResource(R.string.request_sent_body, firstName(techName), Formatters.dateTime(booking.scheduledAt))
                } else {
                    stringResource(R.string.request_sent_body_generic)
                },
                style = AppType.BodyMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(32.dp))
            if (booking != null) {
                FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarSphere(techName.orEmpty(), size = 40.dp, photoUrl = booking?.technician?.user?.avatarUrl)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(techName.orEmpty(), style = AppType.RowTitle, color = AppColors.InkPrimary)
                            Text(
                                listOfNotNull(booking.repairRequest?.category?.name, Formatters.dateTime(booking.scheduledAt)).joinToString(" · "),
                                style = AppType.Micro.copy(fontSize = 12.sp),
                                color = AppColors.InkSecondary,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.status), style = AppType.Body, color = AppColors.InkSecondary, modifier = Modifier.weight(1f))
                        StatusChip(bookingStatusOf(booking.status))
                    }
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = AppColors.Hairline)
                    Spacer(Modifier.height(14.dp))
                    PriceBreakdown(booking.totalPrice, divider = false)
                }
            }
            Spacer(Modifier.height(180.dp))
        }
        BottomActionPanel(Modifier.align(Alignment.BottomCenter)) {
            PillButton(stringResource(R.string.back_to_home), onGoHome, Modifier.fillMaxWidth())
            PillButton(stringResource(R.string.see_my_requests), onSeeRequests, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
        }
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun RequestSentPreview() {
    RequestSentContent(PreviewData.booking("PENDING_ACCEPTANCE"), {}, {})
}
