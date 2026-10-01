package com.servicescout.app.ui.admin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.repository.AdminTechnician
import com.servicescout.app.data.repository.FakeAdminRepository
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.EmptyState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.SearchField
import com.servicescout.app.ui.components.SegmentedControl
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import kotlinx.coroutines.runBlocking

private val statusTabs = listOf("PENDING", "APPROVED", "REJECTED")

@Composable
fun AdminTechniciansScreen(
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
        AdminRoutes.TECHNICIANS, onNavigateTab, state.pending.size,
        onReviewNext = { state.pending.firstOrNull()?.let { onReviewNext(it.id) } },
        toastState = toastState,
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = AppSpacing.ScreenMargin)) {
            AdminTitle(stringResource(R.string.technicians))
            when {
                state.technicians.isEmpty() && state.isLoading -> LoadingPattern()
                state.technicians.isEmpty() && state.error != null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
                else -> TechniciansContent(
                    technicians = state.technicians,
                    onOpen = onOpenTechnician,
                    onApprove = { t -> viewModel.setVerification(t.id, "APPROVED") { ok -> if (ok) toastState.show(verifiedText.format(t.name), ToastTone.Primary) else toastState.show(failedText) } },
                    onReject = { t -> viewModel.setVerification(t.id, "REJECTED") { ok -> if (ok) toastState.show(rejectedText.format(t.name)) else toastState.show(failedText) } },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** AD2 Technicians: Pending / Approved / Rejected, search, quick approve / reject on pending rows. */
@Composable
private fun TechniciansContent(
    technicians: List<AdminTechnician>,
    onOpen: (String) -> Unit,
    onApprove: (AdminTechnician) -> Unit,
    onReject: (AdminTechnician) -> Unit,
    modifier: Modifier = Modifier,
) {
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()
    val shown = technicians
        .filter { it.verificationStatus == statusTabs[tab] }
        .filter { q.isEmpty() || it.name.lowercase().contains(q) || it.email.lowercase().contains(q) || it.phone.replace(" ", "").contains(q.replace(" ", "")) }

    Column(modifier) {
        SegmentedControl(
            listOf(stringResource(R.string.status_pending), stringResource(R.string.status_approved), stringResource(R.string.status_rejected)),
            selected = tab,
            onSelect = { tab = it },
            fillWidth = true,
        )
        Spacer(Modifier.height(12.dp))
        SearchField(query, { query = it }, placeholder = stringResource(R.string.search_technicians), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(16.dp))
        if (shown.isEmpty()) {
            CenteredState(Modifier.weight(1f).padding(bottom = AppSpacing.NavSafeSpace)) {
                if (tab == 0 && q.isEmpty()) {
                    EmptyState(Icons.Outlined.Badge, stringResource(R.string.no_pending_title), stringResource(R.string.no_pending_body))
                } else {
                    EmptyState(Icons.Outlined.SearchOff, stringResource(R.string.no_technicians_title), stringResource(R.string.no_technicians_body))
                }
            }
            return
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                shown.forEachIndexed { index, t ->
                    if (index > 0) HorizontalDivider(color = AppColors.Hairline)
                    val isPending = t.verificationStatus == "PENDING"
                    AdminTechnicianRow(
                        t,
                        onOpen = { onOpen(t.id) },
                        onApprove = if (isPending) ({ onApprove(t) }) else null,
                        onReject = if (isPending) ({ onReject(t) }) else null,
                    )
                }
            }
            Spacer(Modifier.height(AppSpacing.NavListEnd))
        }
    }
}

@Preview(widthDp = 360, heightDp = 900)
@Composable
private fun TechniciansPreview() {
    val techs = runBlocking { FakeAdminRepository().technicians() }
    AdminShell(AdminRoutes.TECHNICIANS, {}, 4, {}) {
        Column(Modifier.fillMaxSize().padding(horizontal = AppSpacing.ScreenMargin)) {
            AdminTitle("Technicians")
            TechniciansContent(techs, {}, {}, {}, Modifier.weight(1f))
        }
    }
}
