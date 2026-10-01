package com.servicescout.app.ui.technician

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.model.TechnicianBooking
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.BottomActionPanel
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.CategoryIcon
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.CircleIconButton
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.HeroRing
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
fun JobDetailScreen(
    jobId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: JobDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    var confirmComplete by remember { mutableStateOf(false) }

    LaunchedEffect(jobId) { viewModel.load(jobId) }
    LaunchedEffect(state.isDone) { if (state.isDone) onBack() }

    val booking = state.booking
    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.job), onBack = onBack)
            when {
                booking == null && state.isLoading -> LoadingPattern(Modifier.padding(top = 8.dp))
                booking == null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load(jobId) }) }
                else -> JobDetailContent(
                    job = booking,
                    distanceKm = booking.distanceFrom(state.profile),
                    onCall = { phone -> openDialer(context, phone) },
                    onOpenMaps = { openMaps(context, booking) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (booking != null && (booking.status == "SCHEDULED" || booking.status == "IN_PROGRESS")) {
            BottomActionPanel(Modifier.align(Alignment.BottomCenter)) {
                state.actionError?.let {
                    Text(it, style = AppType.Label, color = AppColors.Ember[0], textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                if (booking.status == "SCHEDULED") {
                    PillButton(stringResource(R.string.start_job), { viewModel.startJob(jobId) }, Modifier.fillMaxWidth(), loading = state.isActing)
                } else {
                    PillButton(stringResource(R.string.mark_complete), { confirmComplete = true }, Modifier.fillMaxWidth(), loading = state.isActing)
                }
            }
        }
    }

    if (confirmComplete && booking != null) {
        ConfirmSheet(
            title = stringResource(R.string.complete_confirm_title),
            body = stringResource(R.string.complete_confirm_body, firstName(booking.customer.name)),
            confirmText = stringResource(R.string.mark_complete),
            onConfirm = { confirmComplete = false; viewModel.completeJob(jobId) },
            onDismiss = { confirmComplete = false },
        )
    }
}

private fun openDialer(context: Context, phone: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
    } catch (_: ActivityNotFoundException) {
        // No dialer on this device (e.g. a tablet): nothing to open
    }
}

private fun openMaps(context: Context, job: TechnicianBooking) {
    val lat = job.repairRequest.latitude ?: return
    val lng = job.repairRequest.longitude ?: return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng")))
    } catch (_: ActivityNotFoundException) {
        // No maps app installed
    }
}

/** T5 Job detail: status ring + time, customer with call, the request with a maps shortcut. */
@Composable
private fun JobDetailContent(
    job: TechnicianBooking,
    distanceKm: Double?,
    onCall: (String) -> Unit,
    onOpenMaps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = bookingStatusOf(job.status)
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
                    Text(Formatters.time(job.scheduledAt), style = AppType.ScoreXL, color = AppColors.HeroInk)
                    Text(Formatters.date(job.scheduledAt), style = AppType.Title, color = AppColors.InkPrimary)
                    Text(
                        when (job.status) {
                            "IN_PROGRESS" -> stringResource(R.string.line_job_in_progress)
                            "COMPLETED" -> stringResource(R.string.line_job_completed)
                            else -> stringResource(R.string.line_job_scheduled, firstName(job.customer.name))
                        },
                        style = AppType.BodyMuted,
                    )
                }
            }
        }
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarSphere(job.customer.name, size = 48.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(job.customer.name, style = AppType.RowTitle.copy(fontSize = 17.sp), color = AppColors.InkPrimary)
                    job.customer.phone?.let { Text(it, style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary) }
                }
                job.customer.phone?.let { phone ->
                    CircleIconButton(Icons.Outlined.Call, stringResource(R.string.cd_call), { onCall(phone) })
                }
            }
            Spacer(Modifier.height(12.dp))
            // Chat arrives in Phase 5
            PillButton(stringResource(R.string.chat), {}, kind = ButtonKind.Secondary, size = ButtonSize.Small, enabled = false)
        }
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryIcon(job.repairRequest.category.name, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(job.repairRequest.category.name, style = AppType.RowTitle, color = AppColors.InkPrimary)
                    Text(stringResource(R.string.total_amount, Formatters.rupiah(job.totalPrice)), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "“${job.repairRequest.description}”",
                style = AppType.Quote.copy(textAlign = TextAlign.Start, fontSize = 17.sp, lineHeight = 22.sp),
                color = AppColors.InkPrimary,
            )
            if (job.repairRequest.latitude != null && job.repairRequest.longitude != null) {
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.clip(AppShapes.Pill).background(AppColors.PrimarySoft).clickable(onClick = onOpenMaps)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.LocationOn, null, tint = AppColors.Primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        listOfNotNull(stringResource(R.string.open_in_maps), distanceKm?.let { Formatters.distance(it) }).joinToString(" · "),
                        style = AppType.Body,
                        color = AppColors.Primary,
                    )
                }
            }
        }
        Spacer(Modifier.height(140.dp))
    }
}

@Preview(widthDp = 360, heightDp = 900)
@Composable
private fun JobDetailPreview() {
    Column(Modifier.canvasBackground()) {
        JobDetailContent(PreviewData.techBooking("IN_PROGRESS"), 2.1, {}, {})
    }
}
