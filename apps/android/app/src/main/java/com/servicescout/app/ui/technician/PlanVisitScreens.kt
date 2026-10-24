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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.customer.firstName
import androidx.compose.material.icons.automirrored.outlined.Chat
import com.servicescout.app.data.model.OpenPlan
import com.servicescout.app.data.model.PlanVisitRow
import com.servicescout.app.data.model.PlanVisitsOverview
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.BottomActionPanel
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.CircleIconButton
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.EmptyState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.HeroRing
import com.servicescout.app.ui.components.InputField
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.customer.PlanVisitChip
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters

// T4 JOBS / PLANS TAB ------------------------------------------------------------------

/** T10 Jobs / Plan visits: own plan visits, and plans waiting for a top-rated technician. */
@Composable
fun PlanVisitsTab(onVisitSelected: (String) -> Unit, modifier: Modifier = Modifier) {
    val viewModel: PlanVisitsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val toastState = rememberToastState()
    val takenText = stringResource(R.string.plan_taken)
    val failedText = stringResource(R.string.plan_take_failed)
    LaunchedEffect(Unit) { viewModel.load() }

    Box(modifier.fillMaxWidth()) {
        val overview = state.overview
        when {
            overview == null && state.isLoading -> LoadingPattern()
            overview == null -> CenteredState(Modifier.fillMaxSize()) { ErrorState(onRetry = { viewModel.load() }) }
            else -> PlanVisitsContent(
                overview,
                taking = state.taking,
                onTake = { id -> viewModel.take(id) { ok -> if (ok) toastState.show(takenText, ToastTone.Primary) else toastState.show(failedText) } },
                onVisitSelected = onVisitSelected,
            )
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = AppSpacing.NavSafeSpace))
    }
}

@Composable
private fun PlanVisitsContent(
    overview: PlanVisitsOverview,
    taking: String?,
    onTake: (String) -> Unit,
    onVisitSelected: (String) -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap)) {
        Banner(
            if (overview.eligible) Icons.Outlined.EventRepeat else Icons.Outlined.StarOutline,
            if (overview.eligible) stringResource(R.string.plan_visits_info)
            else stringResource(R.string.plan_not_eligible, Formatters.rating(overview.minRating)),
        )
        if (overview.open.isNotEmpty()) {
            Text(stringResource(R.string.plan_open_title), style = AppType.Label, color = AppColors.InkSecondary, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
            overview.open.forEach { OpenPlanCard(it, taking = taking == it.subscriptionId, enabled = taking == null, onTake = { onTake(it.subscriptionId) }) }
        }
        if (overview.visits.isEmpty()) {
            FloatingCard(Modifier.fillMaxWidth()) {
                EmptyState(Icons.Outlined.EventRepeat, stringResource(R.string.no_plan_visits_title), stringResource(R.string.no_plan_visits_body))
            }
        } else {
            overview.visits.forEach { PlanVisitCard(it, onClick = { onVisitSelected(it.id) }) }
        }
        Spacer(Modifier.height(AppSpacing.NavListEnd))
    }
}

@Composable
private fun Banner(icon: ImageVector, text: String) {
    Row(
        Modifier.fillMaxWidth().clip(AppShapes.Inner).background(AppColors.PrimarySoft).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = AppColors.Primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = AppType.Micro.copy(fontSize = 13.sp), color = AppColors.Primary)
    }
}

@Composable
private fun PlanPill(text: String) {
    Row(
        Modifier.clip(AppShapes.Pill).background(AppColors.AccentSoft).padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.EventRepeat, null, tint = AppColors.AccentInk, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = AppType.Label, color = AppColors.AccentInk)
    }
}

@Composable
private fun unitsText(count: Int) =
    pluralStringResource(R.plurals.plan_units_count, count, count)

@Composable
private fun MetaLine(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = AppColors.InkSecondary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = AppType.Label, color = AppColors.InkPrimary)
    }
}

@Composable
private fun PlanVisitCard(visit: PlanVisitRow, onClick: () -> Unit) {
    FloatingCard(Modifier.fillMaxWidth(), onClick = onClick, horizontalAlignment = Alignment.Start, contentPadding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarSphere(visit.customerName, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(visit.customerName, style = AppType.RowTitle.copy(fontSize = 15.sp), color = AppColors.InkPrimary)
                Text(stringResource(R.string.plan_visit_of, visit.planName, visit.number, visit.visitsTotal), style = AppType.Micro, color = AppColors.InkSecondary)
            }
            if (visit.status == "IN_PROGRESS") PlanVisitChip(visit.status) else PlanPill(stringResource(R.string.plan_badge))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetaLine(Icons.Outlined.Schedule, Formatters.dateTime(visit.scheduledAt))
            MetaLine(Icons.Outlined.AcUnit, unitsText(visit.units))
        }
    }
}

@Composable
private fun OpenPlanCard(plan: OpenPlan, taking: Boolean, enabled: Boolean, onTake: () -> Unit) {
    FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start, contentPadding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarSphere(plan.customerName, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(plan.customerName, style = AppType.RowTitle.copy(fontSize = 15.sp), color = AppColors.InkPrimary)
                Text("${stringResource(R.string.plan_name, plan.planName)} · ${plan.address}", style = AppType.Micro, color = AppColors.InkSecondary, maxLines = 1)
            }
            PlanPill(stringResource(R.string.plan_badge))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            plan.nextVisitAt?.let { MetaLine(Icons.Outlined.Schedule, Formatters.dateTime(it)) }
            MetaLine(Icons.Outlined.AcUnit, unitsText(plan.units))
        }
        Spacer(Modifier.height(6.dp))
        Text(pluralStringResource(R.plurals.plan_open_meta, plan.visitsTotal, plan.visitsTotal, Formatters.rupiah(plan.payout)), style = AppType.BodyMuted)
        Spacer(Modifier.height(12.dp))
        PillButton(stringResource(R.string.plan_take), onTake, Modifier.fillMaxWidth(), size = ButtonSize.Small, loading = taking, enabled = enabled)
    }
}

// T10 PLAN VISIT DETAIL ----------------------------------------------------------------

/** T10 Plan visit / Detail: when, what it pays, the customer, a checklist per unit, the last visit's note. */
@Composable
fun PlanVisitDetailScreen(visitId: String, onBack: () -> Unit, onChat: (subscriptionId: String, customerName: String) -> Unit = { _, _ -> }) {
    val viewModel: PlanVisitDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val toastState = rememberToastState()
    val failedText = stringResource(R.string.toast_action_failed)
    val earlierText = stringResource(R.string.visit_earlier_first)
    var finishing by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    LaunchedEffect(visitId) { viewModel.load(visitId) }
    val visit = state.visit
    val doneText = visit?.let { stringResource(R.string.visit_done, Formatters.rupiah(it.payout)) }
    // Ticked on the phone only: a guide while working, not saved
    val checked = remember(visitId) { mutableStateListOf<Int>() }

    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.plan_visit_title), onBack = onBack)
            when {
                visit == null && state.isLoading -> LoadingPattern(Modifier.padding(top = 8.dp))
                visit == null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load(visitId) }) }
                else -> Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
                ) {
                    Spacer(Modifier.height(4.dp))
                    FloatingCard(Modifier.fillMaxWidth(), hero = true) {
                        PlanPill(stringResource(R.string.plan_visit_of, visit.planName, visit.number, visit.visitsTotal))
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            HeroRing(visit.number.toFloat() / visit.visitsTotal.coerceAtLeast(1), "${visit.number}/${visit.visitsTotal}", diameter = 104.dp)
                            Spacer(Modifier.width(16.dp))
                            Column {
                                Text(Formatters.time(visit.scheduledAt), style = AppType.ScoreXL.copy(fontSize = 40.sp), color = AppColors.HeroInk)
                                Text(Formatters.date(visit.scheduledAt), style = AppType.Title.copy(fontSize = 16.sp), color = AppColors.InkPrimary)
                                Text(stringResource(R.string.plan_you_earn, Formatters.rupiah(visit.payout)), style = AppType.BodyMuted)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        PlanVisitChip(visit.status)
                    }
                    FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AvatarSphere(visit.customer.name, size = 48.dp, photoUrl = visit.customer.avatarUrl)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(visit.customer.name, style = AppType.RowTitle, color = AppColors.InkPrimary)
                                Text(
                                    listOfNotNull(visit.address, visit.distanceKm?.let { Formatters.distance(it) }).joinToString(" · "),
                                    style = AppType.Micro,
                                    color = AppColors.InkSecondary,
                                )
                            }
                            if (visit.subscriptionId.isNotEmpty()) {
                                CircleIconButton(Icons.AutoMirrored.Outlined.Chat, stringResource(R.string.cd_chat_with, visit.customer.name), { onChat(visit.subscriptionId, visit.customer.name) })
                                Spacer(Modifier.width(8.dp))
                            }
                            visit.customer.phone?.let { phone ->
                                CircleIconButton(Icons.Outlined.Call, stringResource(R.string.cd_call_customer, visit.customer.name), { openDialer(context, phone) })
                            }
                        }
                    }
                    // The customer asked for a new time: accept or decline
                    visit.proposedAt?.let { asked ->
                        FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.reschedule_asked_title), horizontalAlignment = Alignment.Start) {
                            Text(stringResource(R.string.reschedule_asked_body, firstName(visit.customer.name), Formatters.dateTime(asked)), style = AppType.Body, color = AppColors.InkPrimary)
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PillButton(stringResource(R.string.action_accept), { viewModel.answerReschedule(visit.id, true) { ok -> if (!ok) toastState.show(failedText) } }, kind = ButtonKind.Primary, size = ButtonSize.Small, enabled = !state.isActing)
                                PillButton(stringResource(R.string.action_decline), { viewModel.answerReschedule(visit.id, false) { ok -> if (!ok) toastState.show(failedText) } }, kind = ButtonKind.Secondary, size = ButtonSize.Small, enabled = !state.isActing)
                            }
                        }
                    }
                    FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.checklist), horizontalAlignment = Alignment.Start) {
                        visit.unitList.forEachIndexed { index, unit ->
                            if (index > 0) HorizontalDivider(color = AppColors.Hairline)
                            val done = visit.status == "COMPLETED" || index in checked
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable(enabled = visit.status == "IN_PROGRESS") { if (index in checked) checked.remove(index) else checked.add(index) }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    if (done) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                    null,
                                    tint = if (done) AppColors.Primary else AppColors.InkTertiary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(unit.name, style = AppType.RowTitle.copy(fontSize = 15.sp), color = AppColors.InkPrimary)
                                    Text(stringResource(R.string.plan_check_unit, unit.categoryName.ifBlank { unit.name }), style = AppType.Micro, color = AppColors.InkSecondary)
                                }
                            }
                        }
                        visit.lastVisit?.let { last ->
                            if (!last.note.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    stringResource(R.string.plan_last_visit, Formatters.fullDate(last.completedAt), last.note),
                                    style = AppType.Micro.copy(fontSize = 13.sp),
                                    color = AppColors.InkSecondary,
                                )
                            }
                        }
                        if (visit.status == "COMPLETED" && !visit.note.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(visit.note, style = AppType.BodyMuted)
                        }
                    }
                    Spacer(Modifier.height(140.dp))
                }
            }
        }
        if (visit != null) {
            BottomActionPanel(Modifier.align(Alignment.BottomCenter)) {
                when (visit.status) {
                    "SCHEDULED" -> PillButton(
                        stringResource(R.string.start_visit),
                        { viewModel.start(visit.id) { ok -> if (!ok) toastState.show(if (visit.number > 1) earlierText else failedText) } },
                        Modifier.fillMaxWidth(),
                        loading = state.isActing,
                    )
                    "IN_PROGRESS" -> PillButton(stringResource(R.string.finish_visit), { finishing = true }, Modifier.fillMaxWidth())
                    else -> Text(
                        stringResource(R.string.visit_finished_on, Formatters.dateTime(visit.completedAt ?: visit.scheduledAt)),
                        style = AppType.BodyMuted,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    )
                }
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
    }

    if (finishing && visit != null) {
        ConfirmSheet(
            title = stringResource(R.string.finish_visit_title),
            body = stringResource(R.string.finish_visit_body),
            confirmText = stringResource(R.string.finish_visit),
            loading = state.isActing,
            onConfirm = {
                viewModel.complete(visit.id, note.trim().ifBlank { null }) { ok ->
                    if (ok) { finishing = false; doneText?.let { toastState.show(it, ToastTone.Primary) } } else toastState.show(failedText)
                }
            },
            onDismiss = { finishing = false },
        ) {
            InputField(
                note, { note = it.take(300) },
                label = stringResource(R.string.finish_visit_note),
                placeholder = stringResource(R.string.finish_visit_note_hint),
                singleLine = false,
                minLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
    }
}

private fun openDialer(context: Context, phone: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
    } catch (_: ActivityNotFoundException) {
        // No dialer on this device: nothing to open
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun PlanVisitsPreview() {
    Column(Modifier.canvasBackground().padding(16.dp)) {
        PlanVisitsContent(
            PlanVisitsOverview(
                eligible = true,
                visits = listOf(PlanVisitRow("v1", 2, 4, "2027-01-11T02:00:00.000Z", "SCHEDULED", 307000.0, "Family", "Rina Wijaya", 3)),
                open = listOf(OpenPlan("s1", "Dewi Lestari", "Home", "Jl. Kemang Raya 5", 1, 4, "2027-01-15T06:00:00.000Z", 129000.0)),
            ),
            taking = null, onTake = {}, onVisitSelected = {},
        )
    }
}
