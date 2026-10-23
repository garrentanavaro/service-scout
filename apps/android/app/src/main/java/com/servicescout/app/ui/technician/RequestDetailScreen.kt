package com.servicescout.app.ui.technician

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.servicescout.app.R
import com.servicescout.app.ui.customer.EarningsBreakdown
import com.servicescout.app.ui.components.AddressBlock
import com.servicescout.app.data.remote.mediaUrl
import com.servicescout.app.data.model.MAX_TIME_PROPOSALS
import com.servicescout.app.data.model.TechnicianBooking
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.BottomActionPanel
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.CategoryIcon
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.InfoCard
import com.servicescout.app.ui.components.InfoTone
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.PreviewData
import com.servicescout.app.ui.components.StatusChip
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.bookingStatusOf
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.customer.firstName
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters

@Composable
fun RequestDetailScreen(
    bookingId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: RequestDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val prompts = rememberRequestPrompts()

    LaunchedEffect(bookingId) { viewModel.load(bookingId) }
    LaunchedEffect(state.isDone) { if (state.isDone) onBack() }

    val booking = state.booking
    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(
                stringResource(if (booking == null || booking.status == "PENDING_ACCEPTANCE") R.string.new_request else R.string.request),
                onBack = onBack,
            )
            when {
                booking == null && state.isLoading -> LoadingPattern(Modifier.padding(top = 8.dp))
                booking == null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load(bookingId) }) }
                else -> RequestDetailContent(booking, booking.distanceFrom(state.profile), Modifier.weight(1f))
            }
        }
        // Answers only while the customer is still waiting (PENDING_ACCEPTANCE); otherwise read-only
        if (booking?.status == "PENDING_ACCEPTANCE") {
            BottomActionPanel(Modifier.align(Alignment.BottomCenter)) {
                state.actionError?.let {
                    Text(it, style = AppType.Label, color = AppColors.Ember[0], textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                if (!booking.canProposeTime) {
                    InfoCard(
                        InfoTone.Butter,
                        Icons.Outlined.Info,
                        stringResource(R.string.proposals_used_up_title),
                        // Opaque base: the tinted card sits over scrolling content
                        Modifier.clip(AppShapes.Inner).background(AppColors.Surface),
                        body = stringResource(R.string.proposals_used_up, MAX_TIME_PROPOSALS, firstName(booking.customer.name)),
                    )
                }
                PillButton(stringResource(R.string.action_accept), { prompts.accept(booking) }, Modifier.fillMaxWidth(), loading = state.isActing)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(stringResource(R.string.propose_time), { prompts.propose(context, booking) }, Modifier.weight(1f),
                        kind = ButtonKind.Secondary, enabled = !state.isActing && booking.canProposeTime)
                    PillButton(stringResource(R.string.action_decline), { prompts.decline(booking) }, Modifier.weight(1f),
                        kind = ButtonKind.DangerText, enabled = !state.isActing)
                }
            }
        }
    }

    RequestPromptSheets(
        prompts = prompts,
        context = context,
        loading = state.isActing,
        onAccept = { viewModel.accept(it) },
        onDecline = { viewModel.decline(it) },
        onPropose = { id, iso -> viewModel.proposeTime(id, iso) },
    )
}

/** T2 Request detail: customer, request (quote, photo, distance), requested time, price. */
@Composable
private fun RequestDetailContent(booking: TechnicianBooking, distanceKm: Double?, modifier: Modifier = Modifier) {
    val request = booking.repairRequest
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
    ) {
        Spacer(Modifier.height(4.dp))
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarSphere(booking.customer.name, size = 48.dp, photoUrl = booking.customer.avatarUrl)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(booking.customer.name, style = AppType.RowTitle.copy(fontSize = 17.sp), color = AppColors.InkPrimary)
                    booking.customer.phone?.let { Text(it, style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary) }
                    Spacer(Modifier.height(6.dp))
                    StatusChip(bookingStatusOf(booking.status))
                }
            }
        }
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryIcon(request.category.name, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(request.category.name, style = AppType.RowTitle, color = AppColors.InkPrimary)
                    Text(stringResource(R.string.sent_at, Formatters.dateTime(booking.createdAt)), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "“${request.description}”",
                style = AppType.Quote.copy(textAlign = TextAlign.Start, fontSize = 17.sp, lineHeight = 22.sp),
                color = AppColors.InkPrimary,
            )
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
                if (distanceKm != null) {
                    Spacer(Modifier.width(10.dp))
                    Row(
                        Modifier.clip(AppShapes.Pill).background(AppColors.PrimarySoft).padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.LocationOn, null, tint = AppColors.Primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.km_away, Formatters.distance(distanceKm)), style = AppType.Body, color = AppColors.Primary)
                    }
                }
            }
            if (!booking.repairRequest.address.isNullOrBlank() || !booking.repairRequest.addressNote.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                AddressBlock(booking.repairRequest.address, booking.repairRequest.addressNote)
            }
        }
        FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.requested_time)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Formatters.time(booking.scheduledAt), style = AppType.ScoreXL, color = AppColors.HeroInk)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(Formatters.date(booking.scheduledAt), style = AppType.Title, color = AppColors.InkPrimary)
                    Text(stringResource(R.string.preferred_time, firstName(booking.customer.name)), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
                }
            }
        }
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            // What this job pays the technician after ServiceScout's commission
            EarningsBreakdown(booking.totalPrice)
        }
        // Room to scroll the price card above the action panel (taller when the no-proposals note shows)
        Spacer(Modifier.height(if (booking.canProposeTime) 200.dp else 290.dp))
    }
}

@Preview(widthDp = 360, heightDp = 1000)
@Composable
private fun RequestDetailPreview() {
    Column(Modifier.canvasBackground()) {
        RequestDetailContent(PreviewData.techBooking("PENDING_ACCEPTANCE"), 2.1)
    }
}
