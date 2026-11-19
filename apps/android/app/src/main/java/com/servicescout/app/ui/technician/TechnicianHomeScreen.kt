package com.servicescout.app.ui.technician

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.ui.notifications.NotificationBell
import com.servicescout.app.data.model.TechnicianBooking
import com.servicescout.app.data.model.TechnicianProfile
import com.servicescout.app.ui.components.BrandLogo
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.CircleIconButton
import com.servicescout.app.ui.components.CounterPill
import com.servicescout.app.ui.components.DisplayStatus
import com.servicescout.app.ui.components.EmptyState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.HeroRing
import com.servicescout.app.ui.components.InfoCard
import com.servicescout.app.ui.components.InfoTone
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.NeutralSphere
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.PreviewData
import com.servicescout.app.ui.components.StackedCards
import com.servicescout.app.ui.components.StatusChip
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.notifications.AskForNotifications
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters

@Composable
fun TechnicianHomeScreen(
    onRequestSelected: (String) -> Unit,
    onJobSelected: (String) -> Unit,
    onViewAllRequests: () -> Unit,
    onNavigateTab: (String) -> Unit,
    onOpenNotifications: () -> Unit = {},
) {
    val context = LocalContext.current
    val viewModel: TechnicianHomeViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val toastState = rememberToastState()
    val prompts = rememberRequestPrompts()

    LaunchedEffect(Unit) { viewModel.load() }
    // New job requests arrive here
    AskForNotifications()
    AvailabilityToastEffect(state.profile?.isAvailable, state.isTogglingAvailability, toastState)
    LaunchedEffect(state.actionError) {
        state.actionError?.let {
            toastState.show(it)
            viewModel.clearActionError()
        }
    }

    TechnicianShell(
        activeRoute = TechnicianRoutes.HOME,
        onNavigateTab = onNavigateTab,
        isAvailable = state.profile?.isAvailable,
        isUpdating = state.isTogglingAvailability,
        onSetAvailable = set@{ available ->
            val current = state.profile?.isAvailable ?: return@set
            if (current != available) viewModel.toggleAvailability(current)
        },
        toastState = toastState,
    ) {
        val profile = state.profile
        when {
            profile == null && state.isLoading -> Column(Modifier.fillMaxSize()) {
                HomeHeader(0, onViewAllRequests, onOpenNotifications)
                LoadingPattern()
            }
            profile == null -> Column(Modifier.fillMaxSize()) {
                HomeHeader(0, onViewAllRequests, onOpenNotifications)
                CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
            }
            else -> TechnicianHomeContent(
                profile = profile,
                bookings = state.bookings,
                acting = state.isActing,
                onRequestSelected = onRequestSelected,
                onJobSelected = onJobSelected,
                onViewAllRequests = onViewAllRequests,
                onOpenNotifications = onOpenNotifications,
                onAccept = { prompts.accept(it) },
                onPropose = { prompts.propose(context, it) },
                onDecline = { prompts.decline(it) },
                onSetLocation = { onNavigateTab(TechnicianRoutes.PROFILE) },
            )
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

/** T1 Home: Today ring + Next job, stats, new requests (answerable inline), requests waiting on the customer. */
@Composable
private fun TechnicianHomeContent(
    profile: TechnicianProfile,
    bookings: List<TechnicianBooking>,
    acting: Boolean,
    onRequestSelected: (String) -> Unit,
    onJobSelected: (String) -> Unit,
    onViewAllRequests: () -> Unit,
    onOpenNotifications: () -> Unit = {},
    onAccept: (TechnicianBooking) -> Unit,
    onPropose: (TechnicianBooking) -> Unit,
    onDecline: (TechnicianBooking) -> Unit,
    onSetLocation: () -> Unit = {},
) {
    val online = profile.isAvailable
    val pending = bookings.filter { it.status == "PENDING_ACCEPTANCE" }
    val waiting = bookings.filter { it.status == "RESCHEDULE_PROPOSED" }
    val active = bookings.filter { it.status in setOf("SCHEDULED", "ON_THE_WAY", "IN_PROGRESS") || it.awaitingCheckClose }
    val today = bookings.filter { Formatters.isToday(it.scheduledAt) && it.status in setOf("SCHEDULED", "ON_THE_WAY", "IN_PROGRESS", "COMPLETED") }
    val doneToday = today.count { it.status == "COMPLETED" }
    val nextJob = active.sortedWith(
        compareBy<TechnicianBooking> { if (it.status == "IN_PROGRESS" || it.status == "ON_THE_WAY" || it.awaitingCheckClose) 0 else 1 }
            .thenBy { Formatters.parseIso(it.scheduledAt)?.time ?: Long.MAX_VALUE }
    ).firstOrNull()
    var showBanner by remember { mutableStateOf(true) }
    var expanded by remember { mutableStateOf<Int?>(0) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        HomeHeader(pending.size, onViewAllRequests, onOpenNotifications)
        Column(Modifier.padding(horizontal = AppSpacing.ScreenMargin), verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap)) {
            if (showBanner && profile.verificationStatus != "APPROVED") {
                if (profile.verificationStatus == "REJECTED") {
                    InfoCard(InfoTone.Ember, Icons.Rounded.Warning, stringResource(R.string.rejected_title),
                        body = stringResource(R.string.rejected_body), onDismiss = { showBanner = false })
                } else {
                    InfoCard(InfoTone.Butter, Icons.Rounded.HourglassTop, stringResource(R.string.under_review_title),
                        body = stringResource(R.string.under_review_body), onDismiss = { showBanner = false })
                }
            }
            // Matching needs a location, so without one the technician never gets requests
            if (profile.latitude == null || profile.longitude == null) {
                InfoCard(
                    InfoTone.Butter, Icons.Outlined.LocationOn, stringResource(R.string.tech_no_location_title),
                    body = stringResource(R.string.tech_no_location_body),
                    action = { PillButton(stringResource(R.string.set_location), onSetLocation, kind = ButtonKind.Text, size = ButtonSize.Small) },
                )
            }
            if (!online) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                    Icon(Icons.Outlined.CloudOff, null, tint = AppColors.InkSecondary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.offline_line), style = AppType.Body, color = AppColors.InkSecondary)
                }
            }

            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(AppSpacing.CardGap)) {
                FloatingCard(Modifier.weight(1f).fillMaxHeight(), title = stringResource(R.string.today), onTitleClick = {}) {
                    HeroRing(
                        progress = if (today.isEmpty()) 0f else doneToday / today.size.toFloat(),
                        centerText = if (today.isEmpty()) "0" else "$doneToday/${today.size}",
                        diameter = 96.dp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (today.isEmpty()) stringResource(R.string.no_jobs_today) else pluralStringResource(R.plurals.jobs_done_of, today.size, doneToday, today.size),
                        style = AppType.Micro.copy(fontSize = 12.sp),
                        color = AppColors.InkSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
                FloatingCard(
                    Modifier.weight(1f).fillMaxHeight(),
                    title = stringResource(R.string.next_job),
                    onTitleClick = nextJob?.let { { onJobSelected(it.id) } },
                    onClick = nextJob?.let { { onJobSelected(it.id) } },
                ) {
                    if (nextJob == null) {
                        Box(
                            Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(AppColors.SurfaceSunken),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Outlined.CalendarMonth, null, tint = AppColors.InkSecondary) }
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.no_jobs_lined_up), style = AppType.RowTitle.copy(fontSize = 15.sp), color = AppColors.InkPrimary, textAlign = TextAlign.Center)
                    } else {
                        Text(Formatters.time(nextJob.scheduledAt), style = AppType.ScoreXL.copy(fontSize = 34.sp, lineHeight = 38.sp), color = AppColors.HeroInk)
                        // The next job may be on another day (or overdue), so always say which day
                        Text(
                            if (Formatters.isToday(nextJob.scheduledAt)) stringResource(R.string.today) else Formatters.date(nextJob.scheduledAt),
                            style = AppType.Label,
                            color = AppColors.InkSecondary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(nextJob.customer.name, style = AppType.RowTitle.copy(fontSize = 15.sp), color = AppColors.InkPrimary, maxLines = 1)
                        Text(
                            listOfNotNull(nextJob.repairRequest.category.name, nextJob.distanceFrom(profile)?.let { Formatters.distance(it) }).joinToString(" · "),
                            style = AppType.Micro.copy(fontSize = 12.sp),
                            color = AppColors.InkSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            if (!online) {
                EmptyState(
                    Icons.Outlined.Bedtime,
                    stringResource(R.string.offline_title),
                    stringResource(R.string.offline_body),
                    modifier = Modifier.padding(top = 24.dp),
                    iconTint = AppColors.InkSecondary,
                    iconBackground = AppColors.SurfaceSunken,
                )
            } else {
                FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.your_stats)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        NeutralSphere(Formatters.rating(profile.rating), label = stringResource(R.string.stat_rating), size = 64.dp)
                        NeutralSphere(profile.totalReviews.toString(), label = stringResource(R.string.stat_reviews), size = 64.dp)
                        NeutralSphere(active.size.toString(), label = stringResource(R.string.stat_active_jobs), size = 64.dp)
                    }
                }
                SectionTitle(stringResource(R.string.new_requests), onClick = onViewAllRequests)
                if (pending.isEmpty()) {
                    FloatingCard(Modifier.fillMaxWidth()) {
                        EmptyState(Icons.Outlined.Inbox, stringResource(R.string.no_new_requests_title), stringResource(R.string.no_new_requests_body))
                    }
                } else {
                    val shown = pending.take(3)
                    StackedCards(
                        shown,
                        expandedIndex = expanded,
                        onCardClick = { i -> if (expanded == i) onRequestSelected(shown[i].id) else expanded = i },
                    ) { booking, isOpen ->
                        IncomingRequestCard(
                            booking = booking,
                            distanceKm = booking.distanceFrom(profile),
                            expanded = isOpen,
                            onAccept = { onAccept(booking) },
                            onPropose = { onPropose(booking) },
                            onDecline = { onDecline(booking) },
                            enabled = !acting,
                        )
                    }
                }
            }

            if (waiting.isNotEmpty()) {
                SectionTitle(stringResource(R.string.waiting_for_customer))
                StackedCards(waiting, expandedIndex = null, onCardClick = { onRequestSelected(waiting[it].id) }) { booking, _ ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${booking.customer.name} · ${booking.repairRequest.category.name}", style = AppType.RowTitle, color = AppColors.InkPrimary, maxLines = 1)
                            Text(
                                stringResource(R.string.you_suggested, Formatters.dateTime(booking.proposedAt)),
                                style = AppType.Micro.copy(fontSize = 12.sp),
                                color = AppColors.InkSecondary,
                            )
                        }
                        StatusChip(DisplayStatus.NewTimeProposed)
                    }
                }
            }
            Spacer(Modifier.height(AppSpacing.NavListEnd))
        }
    }
}

@Composable
private fun SectionTitle(text: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(text, style = AppType.Title.copy(fontSize = 18.sp), color = AppColors.InkPrimary)
        if (onClick != null) Text(" ›", style = AppType.Title.copy(fontSize = 18.sp), color = AppColors.InkTertiary)
    }
}

@Composable
private fun HomeHeader(pendingCount: Int, onViewAllRequests: () -> Unit, onOpenNotifications: () -> Unit = {}) {
    Box(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = AppSpacing.ScreenMargin, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        NotificationBell(onOpenNotifications, Modifier.align(Alignment.CenterStart))
        BrandLogo(size = 44.dp)
        CounterPill(
            Icons.Outlined.Inbox,
            pendingCount,
            contentDescription = stringResource(R.string.cd_new_requests),
            modifier = Modifier.align(Alignment.CenterEnd),
            onClick = onViewAllRequests,
        )
    }
}

@Preview(widthDp = 360, heightDp = 1000)
@Composable
private fun TechnicianHomeOnlinePreview() {
    TechnicianShell(TechnicianRoutes.HOME, {}, isAvailable = true, isUpdating = false, onSetAvailable = {}) {
        TechnicianHomeContent(
            profile = PreviewData.techProfile,
            bookings = listOf(
                PreviewData.techBooking("PENDING_ACCEPTANCE"),
                PreviewData.techBooking("PENDING_ACCEPTANCE", id = "tb-2"),
                PreviewData.techBooking("SCHEDULED", id = "tb-3"),
            ),
            acting = false, onRequestSelected = {}, onJobSelected = {}, onViewAllRequests = {},
            onAccept = {}, onPropose = {}, onDecline = {},
        )
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun TechnicianHomeOfflinePreview() {
    TechnicianShell(TechnicianRoutes.HOME, {}, isAvailable = false, isUpdating = false, onSetAvailable = {}) {
        TechnicianHomeContent(
            profile = PreviewData.techProfile.copy(isAvailable = false, verificationStatus = "PENDING"),
            bookings = emptyList(),
            acting = false, onRequestSelected = {}, onJobSelected = {}, onViewAllRequests = {},
            onAccept = {}, onPropose = {}, onDecline = {},
        )
    }
}
