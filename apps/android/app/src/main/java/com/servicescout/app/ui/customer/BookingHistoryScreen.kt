package com.servicescout.app.ui.customer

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HomeRepairService
import androidx.compose.material.icons.automirrored.outlined.ListAlt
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.model.RepairRequest
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.DisplayStatus
import com.servicescout.app.ui.components.EmptyState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.PreviewData
import com.servicescout.app.ui.components.SegmentedControl
import com.servicescout.app.ui.components.StackedCards
import com.servicescout.app.ui.components.StatusChip
import com.servicescout.app.ui.components.isOpen
import com.servicescout.app.ui.components.requestStatusOf
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters

@Composable
fun BookingHistoryScreen(
    onBookingSelected: (String) -> Unit,
    onNavigateTab: (String) -> Unit,
    onNewRequest: () -> Unit,
) {
    // Requests (with their bookings) cover every state, including requests not booked yet
    val viewModel: CustomerHomeViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) { viewModel.load() }

    CustomerShell(CustomerRoutes.REQUESTS, onNavigateTab, onNewRequest) {
        RequestsContent(
            requests = state.myRequests,
            loading = state.isLoading && state.myRequests.isEmpty(),
            error = state.error.takeIf { state.myRequests.isEmpty() },
            onRetry = { viewModel.load() },
            onOpen = onBookingSelected,
            onAcceptProposal = { viewModel.acceptProposal(it) },
            onKeepTime = { viewModel.rejectProposal(it) },
            onNewRequest = onNewRequest,
        )
    }
}

private val pastStatuses = setOf(DisplayStatus.Completed, DisplayStatus.JobStopped, DisplayStatus.BookingCancelled, DisplayStatus.RequestCancelled)

/** C8 My requests: Active / Past, stacked cards; the open card can answer a new-time proposal. */
@Composable
private fun RequestsContent(
    requests: List<RepairRequest>,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onOpen: (String) -> Unit,
    onAcceptProposal: (String) -> Unit,
    onKeepTime: (String) -> Unit,
    onNewRequest: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    var expanded by remember { mutableStateOf<Int?>(0) }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = AppSpacing.ScreenMargin)) {
        Text(
            stringResource(R.string.requests_title),
            style = AppType.Title.copy(fontSize = 20.sp),
            color = AppColors.InkPrimary,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 16.dp),
        )
        SegmentedControl(
            listOf(stringResource(R.string.tab_active), stringResource(R.string.tab_past)),
            selected = tab,
            onSelect = { tab = it; expanded = 0 },
            fillWidth = true,
        )
        Spacer(Modifier.height(16.dp))
        when {
            loading -> LoadingPattern(Modifier.padding(horizontal = 0.dp))
            error != null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = onRetry) }
            else -> {
                // An open request (e.g. after cancelling its booking) can still be booked, so it stays Active
                val items = requests.filter { (requestStatusOf(it) in pastStatuses && !it.isOpen) == (tab == 1) }
                if (items.isEmpty()) {
                    CenteredState(Modifier.weight(1f)) {
                        if (tab == 0) {
                            EmptyState(
                                Icons.AutoMirrored.Outlined.ListAlt,
                                stringResource(R.string.requests_empty_title),
                                stringResource(R.string.requests_empty_body),
                                actionText = stringResource(R.string.book_a_repair),
                                onAction = onNewRequest,
                            )
                        } else {
                            EmptyState(
                                Icons.Outlined.HomeRepairService,
                                stringResource(R.string.requests_past_empty_title),
                                stringResource(R.string.requests_past_empty_body),
                            )
                        }
                    }
                } else {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        StackedCards(
                            items,
                            expandedIndex = expanded,
                            onCardClick = { index -> if (expanded == index) onOpen(items[index].id) else expanded = index },
                        ) { req, isOpen ->
                            RequestCard(req, isOpen, onAcceptProposal, onKeepTime)
                        }
                        Spacer(Modifier.height(AppSpacing.NavListEnd))
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestCard(
    req: RepairRequest,
    expanded: Boolean,
    onAcceptProposal: (String) -> Unit,
    onKeepTime: (String) -> Unit,
) {
    val status = requestStatusOf(req)
    val booking = req.latestBooking
    val techName = req.technicianName
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(requestTitle(req), style = AppType.RowTitle, color = AppColors.InkPrimary, maxLines = 2)
            if (!expanded) {
                val subtitle = if (booking != null && techName != null) {
                    "${Formatters.date(booking.scheduledAt)} · $techName"
                } else {
                    stringResource(R.string.requested_no_tech, Formatters.date(req.createdAt))
                }
                Text(subtitle, style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary, maxLines = 2)
            }
        }
        Spacer(Modifier.width(8.dp))
        StatusChip(status)
    }
    if (!expanded) return
    Spacer(Modifier.height(10.dp))
    Text(
        "“${req.description}”",
        style = AppType.BodyMuted,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
    if (booking != null && techName != null) {
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarSphere(techName, size = 40.dp, photoUrl = req.technicianPhoto)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(techName, style = AppType.RowTitle.copy(fontSize = 15.sp), color = AppColors.InkPrimary)
                Text(
                    stringResource(R.string.your_time, Formatters.dateTime(booking.scheduledAt)),
                    style = AppType.Micro.copy(fontSize = 12.sp),
                    color = AppColors.InkSecondary,
                )
            }
            Text(Formatters.rupiah(booking.totalPrice), style = AppType.RowTitle.copy(fontWeight = FontWeight.Bold), color = AppColors.InkPrimary)
        }
    }
    if (status == DisplayStatus.NewTimeProposed && booking?.proposedAt != null) {
        Spacer(Modifier.height(14.dp))
        Column(
            Modifier.fillMaxWidth().clip(AppShapes.Inner).background(AppColors.Heat.copy(alpha = 0.14f)).padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Schedule, null, tint = AppColors.InkSecondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.proposal_short, firstName(techName), Formatters.dateTime(booking.proposedAt)),
                    style = AppType.RowTitle.copy(fontSize = 15.sp),
                    color = AppColors.InkPrimary,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Secondary here: the FAB is this screen's Primary action
                PillButton(stringResource(R.string.proposal_accept), { onAcceptProposal(booking.id) }, kind = ButtonKind.Secondary, size = ButtonSize.Small)
                PillButton(stringResource(R.string.keep_my_time), { onKeepTime(booking.id) }, kind = ButtonKind.Text, size = ButtonSize.Small)
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun RequestsPreview() {
    val requests = listOf(
        PreviewData.request(bookingStatus = "RESCHEDULE_PROPOSED", proposedAt = "2026-10-03T03:00:00.000Z"),
        PreviewData.request(bookingStatus = "PENDING_ACCEPTANCE").copy(id = "r2", category = PreviewData.washer),
        PreviewData.request(requestStatus = "PENDING", bookingStatus = null).copy(id = "r3", category = PreviewData.fridge),
    )
    CustomerShell(CustomerRoutes.REQUESTS, {}, {}) {
        RequestsContent(requests, false, null, {}, {}, {}, {}, {})
    }
}
