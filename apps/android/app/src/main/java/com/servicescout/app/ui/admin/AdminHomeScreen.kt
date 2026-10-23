package com.servicescout.app.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.ui.customer.commissionPercentText
import com.servicescout.app.data.repository.AdminPlatform
import com.servicescout.app.ui.customer.PriceRow
import com.servicescout.app.data.repository.FakeAdminRepository
import com.servicescout.app.ui.components.BrandLogo
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.CounterPill
import com.servicescout.app.ui.components.DisplayStatus
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.HeroRing
import com.servicescout.app.ui.components.InfoCard
import com.servicescout.app.ui.components.InfoTone
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.NeutralSphere
import com.servicescout.app.ui.components.Sphere
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.bookingStatusOf
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.theme.cardShadow
import com.servicescout.app.ui.util.Formatters
import kotlinx.coroutines.runBlocking

@Composable
fun AdminHomeScreen(
    onNavigateTab: (String) -> Unit,
    onOpenTechnician: (String) -> Unit,
    onReviewNext: (String) -> Unit,
) {
    val viewModel: AdminViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val toastState = rememberToastState()
    val verifiedText = stringResource(R.string.toast_verified, "%s")
    val rejectedText = stringResource(R.string.toast_rejected, "%s")
    val failedText = stringResource(R.string.toast_action_failed)
    LaunchedEffect(Unit) { viewModel.load() }

    AdminShell(
        activeRoute = AdminRoutes.HOME,
        onNavigateTab = onNavigateTab,
        pendingCount = state.pending.size,
        onReviewNext = { state.pending.firstOrNull()?.let { onReviewNext(it.id) } },
        toastState = toastState,
    ) {
        when {
            state.technicians.isEmpty() && state.isLoading -> Column(Modifier.fillMaxSize()) {
                AdminHeader(0)
                LoadingPattern()
            }
            state.technicians.isEmpty() && state.error != null -> Column(Modifier.fillMaxSize()) {
                AdminHeader(0)
                CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
            }
            else -> AdminDashboard(
                state = state,
                onNavigateTab = onNavigateTab,
                onOpenTechnician = onOpenTechnician,
                onApprove = { t ->
                    viewModel.setVerification(t.id, "APPROVED") { ok -> if (ok) toastState.show(verifiedText.format(t.name), ToastTone.Primary) else toastState.show(failedText) }
                },
                onReject = { t ->
                    viewModel.setVerification(t.id, "REJECTED") { ok -> if (ok) toastState.show(rejectedText.format(t.name)) else toastState.show(failedText) }
                },
            )
        }
    }
}

@Composable
private fun AdminHeader(pendingCount: Int) {
    Box(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = AppSpacing.ScreenMargin, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BrandLogo(size = 44.dp)
        CounterPill(
            Icons.Rounded.HourglassTop,
            pendingCount,
            contentDescription = stringResource(R.string.cd_pending_reviews),
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

/** AD1 Dashboard: today ring, scout note, technicians, needs review (quick approve / reject), bookings today, platform. */
@Composable
private fun AdminDashboard(
    state: AdminState,
    onNavigateTab: (String) -> Unit,
    onOpenTechnician: (String) -> Unit,
    onApprove: (com.servicescout.app.data.repository.AdminTechnician) -> Unit,
    onReject: (com.servicescout.app.data.repository.AdminTechnician) -> Unit,
) {
    val today = state.bookings.filter { Formatters.isToday(it.scheduledAt) && it.status != "CANCELLED" }
    val doneToday = today.count { it.status == "COMPLETED" }
    val pending = state.pending
    val statusCounts = listOf(
        DisplayStatus.AwaitingConfirmation to R.string.filter_awaiting,
        DisplayStatus.NewTimeProposed to R.string.filter_new_time,
        DisplayStatus.Scheduled to R.string.status_scheduled,
        DisplayStatus.OnTheWay to R.string.status_on_the_way,
        DisplayStatus.InProgress to R.string.status_in_progress,
        DisplayStatus.Completed to R.string.step_done,
    ).map { (status, label) -> Triple(status, label, today.count { bookingStatusOf(it.status) == status }) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AdminHeader(pending.size)
        Column(Modifier.padding(horizontal = AppSpacing.ScreenMargin), verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap)) {
            if (state.isSampleData) {
                InfoCard(InfoTone.Neutral, Icons.Outlined.Info, stringResource(R.string.sample_data_note))
            }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(AppSpacing.CardGap)) {
                FloatingCard(
                    Modifier.weight(1f).fillMaxHeight(),
                    title = stringResource(R.string.today),
                    onTitleClick = { onNavigateTab(AdminRoutes.BOOKINGS) },
                ) {
                    HeroRing(
                        progress = if (today.isEmpty()) 0f else doneToday / today.size.toFloat(),
                        centerText = if (today.isEmpty()) "0" else "$doneToday/${today.size}",
                        diameter = 96.dp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (today.isEmpty()) stringResource(R.string.no_bookings_today) else pluralStringResource(R.plurals.bookings_done_of, today.size, doneToday, today.size),
                        style = AppType.Micro.copy(fontSize = 12.sp),
                        color = AppColors.InkSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .cardShadow(AppShapes.Card)
                        .clip(AppShapes.Card)
                        .background(AppColors.AccentSoft)
                        .padding(AppSpacing.CardPadding),
                ) {
                    Row(Modifier.align(Alignment.CenterHorizontally)) {
                        Text(stringResource(R.string.scout_note), style = AppType.Title, color = AppColors.AccentInk)
                        Text(" ›", style = AppType.Title, color = AppColors.AccentInk)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        when (pending.size) {
                            0 -> stringResource(R.string.note_all_caught_up)
                            else -> pluralStringResource(R.plurals.note_pending, pending.size, pending.size)
                        },
                        style = AppType.SerifHeadline,
                        color = AppColors.AccentInk,
                    )
                }
            }
            FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.technicians), onTitleClick = { onNavigateTab(AdminRoutes.TECHNICIANS) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Sphere(pending.size.toString(), AppColors.Butter, label = stringResource(R.string.status_pending))
                    Sphere(state.technicians.count { it.verificationStatus == "APPROVED" }.toString(), AppColors.Mint[0], label = stringResource(R.string.status_approved))
                    Sphere(state.technicians.count { it.verificationStatus == "REJECTED" }.toString(), AppColors.Ember[0], label = stringResource(R.string.status_rejected))
                }
            }
            FloatingCard(
                Modifier.fillMaxWidth(),
                title = stringResource(R.string.needs_review),
                onTitleClick = { onNavigateTab(AdminRoutes.TECHNICIANS) },
                horizontalAlignment = Alignment.Start,
            ) {
                if (pending.isEmpty()) {
                    Text(stringResource(R.string.note_all_caught_up), style = AppType.BodyMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                } else {
                    pending.take(3).forEachIndexed { index, t ->
                        if (index > 0) HorizontalDivider(color = AppColors.Hairline)
                        AdminTechnicianRow(t, onOpen = { onOpenTechnician(t.id) }, onApprove = { onApprove(t) }, onReject = { onReject(t) }, compact = true)
                    }
                }
            }
            FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.bookings_today), onTitleClick = { onNavigateTab(AdminRoutes.BOOKINGS) }) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(AppSpacing.SphereGap)) {
                    statusCounts.forEach { (status, label, count) ->
                        Sphere(count.toString(), status.color, label = stringResource(label), size = 64.dp)
                    }
                }
            }
            state.platform?.let { platform -> RevenueCard(platform) }
            state.platform?.let { platform ->
                FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.platform)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        NeutralSphere(platform.customers.toString(), label = stringResource(R.string.customers), size = 64.dp)
                        NeutralSphere(platform.technicians.toString(), label = stringResource(R.string.technicians), size = 64.dp)
                        NeutralSphere(platform.categories.toString(), label = stringResource(R.string.categories), size = 64.dp)
                    }
                }
            }
            Spacer(Modifier.height(AppSpacing.NavListEnd))
        }
    }
}

/** What customers paid (GMV) and what ServiceScout keeps: fees on paid jobs, boosts, plan margins. */
@Composable
private fun RevenueCard(platform: AdminPlatform) {
    FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.revenue_title), horizontalAlignment = Alignment.Start) {
        Text(Formatters.rupiah(platform.revenue), style = AppType.SerifName.copy(fontSize = 28.sp), color = AppColors.HeroInk)
        Text(stringResource(R.string.revenue_caption), style = AppType.BodyMuted)
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PriceRow(stringResource(R.string.revenue_commission, commissionPercentText), Formatters.rupiah(platform.revenueCommission))
            PriceRow(stringResource(R.string.revenue_boosts), Formatters.rupiah(platform.revenueBoosts))
            PriceRow(stringResource(R.string.revenue_plans), Formatters.rupiah(platform.revenuePlans))
            HorizontalDivider(color = AppColors.Hairline)
            PriceRow(pluralStringResource(R.plurals.revenue_gmv, platform.paidJobs, platform.paidJobs), Formatters.rupiah(platform.gmv), bold = true)
        }
    }
}

@Preview(widthDp = 360, heightDp = 1300)
@Composable
private fun AdminDashboardPreview() {
    val repo = FakeAdminRepository()
    val state = runBlocking {
        AdminState(repo.technicians(), repo.bookings(), repo.categories(), repo.platform(), isSampleData = true)
    }
    AdminShell(AdminRoutes.HOME, {}, state.pending.size, {}) {
        AdminDashboard(state, {}, {}, {}, {})
    }
}
