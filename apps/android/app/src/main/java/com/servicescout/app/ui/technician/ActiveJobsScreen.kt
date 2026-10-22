package com.servicescout.app.ui.technician

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.model.TechnicianBooking
import com.servicescout.app.data.model.TechnicianProfile
import com.servicescout.app.ui.components.CategoryIcon
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.EmptyState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.MetaChip
import com.servicescout.app.ui.components.MetaType
import com.servicescout.app.ui.components.PreviewData
import com.servicescout.app.ui.components.SegmentedControl
import com.servicescout.app.ui.components.StatusChip
import com.servicescout.app.ui.components.bookingStatusOf
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters

@Composable
fun ActiveJobsScreen(
    onNavigate: (String) -> Unit,
    onJobSelected: (String) -> Unit,
    onPlanVisitSelected: (String) -> Unit = {},
) {
    val viewModel: ActiveJobsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) { viewModel.load() }

    TechnicianTabShell(TechnicianRoutes.JOBS, onNavigate) {
        JobsContent(
            scheduled = state.scheduled,
            inProgress = state.inProgress,
            profile = state.profile,
            loading = state.isLoading,
            error = state.error,
            onRetry = { viewModel.load() },
            onJobSelected = onJobSelected,
            plansTab = { modifier -> PlanVisitsTab(onPlanVisitSelected, modifier) },
        )
    }
}

/** T4 Jobs: Scheduled / In progress, one card per job, and Plans (T10 maintenance-plan visits). */
@Composable
private fun JobsContent(
    scheduled: List<TechnicianBooking>,
    inProgress: List<TechnicianBooking>,
    profile: TechnicianProfile?,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onJobSelected: (String) -> Unit,
    /** Slot so previews can leave out the Hilt-backed Plans tab. */
    plansTab: @Composable (Modifier) -> Unit = {},
) {
    var tab by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = AppSpacing.ScreenMargin)) {
        Text(
            stringResource(R.string.jobs_title),
            style = AppType.Title.copy(fontSize = 20.sp),
            color = AppColors.InkPrimary,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 16.dp),
        )
        SegmentedControl(
            listOf(stringResource(R.string.tab_scheduled), stringResource(R.string.tab_in_progress), stringResource(R.string.tab_plans)),
            selected = tab,
            onSelect = { tab = it },
            fillWidth = true,
        )
        Spacer(Modifier.height(16.dp))
        val jobs = if (tab == 0) scheduled else inProgress
        when {
            tab == 2 -> plansTab(Modifier.weight(1f))
            loading -> LoadingPattern()
            error != null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = onRetry) }
            jobs.isEmpty() -> CenteredState(Modifier.weight(1f).padding(bottom = AppSpacing.NavSafeSpace)) {
                if (tab == 0) {
                    EmptyState(Icons.Outlined.EventAvailable, stringResource(R.string.no_scheduled_title), stringResource(R.string.no_scheduled_body))
                } else {
                    EmptyState(Icons.Outlined.Handyman, stringResource(R.string.no_in_progress_title), stringResource(R.string.no_in_progress_body))
                }
            }
            else -> Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
            ) {
                jobs.sortedBy { Formatters.parseIso(it.scheduledAt)?.time ?: Long.MAX_VALUE }.forEach { job ->
                    JobCard(job, job.distanceFrom(profile), onClick = { onJobSelected(job.id) })
                }
                Spacer(Modifier.height(AppSpacing.NavListEnd))
            }
        }
    }
}

@Composable
private fun JobCard(job: TechnicianBooking, distanceKm: Double?, onClick: () -> Unit) {
    FloatingCard(Modifier.fillMaxWidth(), onClick = onClick, horizontalAlignment = Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryIcon(job.repairRequest.category.name, size = 40.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(job.customer.name, style = AppType.RowTitle.copy(fontSize = 17.sp), color = AppColors.InkPrimary)
                val day = if (Formatters.isToday(job.scheduledAt)) stringResource(R.string.today) else Formatters.date(job.scheduledAt)
                Text(
                    "${job.repairRequest.category.name} · $day · ${Formatters.time(job.scheduledAt)}",
                    style = AppType.Micro.copy(fontSize = 12.sp),
                    color = AppColors.InkSecondary,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            distanceKm?.let { MetaChip(MetaType.Distance, Formatters.distance(it)) }
            MetaChip(MetaType.Price, Formatters.rupiah(job.totalPrice))
            StatusChip(bookingStatusOf(job.status))
        }
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun JobsPreview() {
    TechnicianShell(TechnicianRoutes.JOBS, {}, isAvailable = true, isUpdating = false, onSetAvailable = {}) {
        JobsContent(
            scheduled = listOf(PreviewData.techBooking("SCHEDULED"), PreviewData.techBooking("SCHEDULED", id = "tb-2")),
            inProgress = emptyList(),
            profile = PreviewData.techProfile,
            loading = false, error = null, onRetry = {}, onJobSelected = {},
        )
    }
}
