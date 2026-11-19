package com.servicescout.app.ui.customer

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Paid
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.servicescout.app.R
import androidx.compose.foundation.layout.navigationBarsPadding
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.data.model.PlanVisit
import com.servicescout.app.data.model.CustomerSubscription
import com.servicescout.app.data.model.MaintenancePlan
import com.servicescout.app.data.model.PlanUnit
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.BottomActionPanel
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.CategoryIcon
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.EmptyState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FilterPill
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.HeroRing
import com.servicescout.app.ui.components.InputField
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToneChip
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters
import com.servicescout.app.ui.util.fetchCurrentLocation
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.roundToInt

/** "Rp 1.290.000 / year" pieces. */
@Composable
private fun perPeriod(period: String) = stringResource(if (period == "MONTH") R.string.plan_per_MONTH else R.string.plan_per_YEAR)

/** "4 visits a year · up to 3 units · AC and Water Heater". */
@Composable
fun planSummary(plan: MaintenancePlan): String = listOfNotNull(
    pluralStringResource(if (plan.period == "MONTH") R.plurals.plan_visits_MONTH else R.plurals.plan_visits_YEAR, plan.visits, plan.visits),
    pluralStringResource(R.plurals.plan_units, plan.maxUnits, plan.maxUnits),
    plan.categories.joinToString(" · ") { it.name }.takeIf { it.isNotBlank() },
).joinToString(" · ")

/** Keeps asking about a plan payment while one is open: on resume and every few seconds. */
@Composable
private fun WatchPlanPayment(viewModel: MaintenancePlanViewModel, waitingId: String?) {
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    LaunchedEffect(waitingId) {
        if (waitingId == null) return@LaunchedEffect
        while (true) {
            delay(5_000)
            viewModel.refresh()
        }
    }
}

// C15 MAINTENANCE PLANS / MY PLAN ----------------------------------------------------------

/** C15: My plan when one is active, otherwise the plans to choose from (with a payment still open on top). */
@Composable
fun MaintenancePlansScreen(onBack: () -> Unit, onCheckout: (String) -> Unit, onChat: (subscriptionId: String, technicianName: String) -> Unit = { _, _ -> }) {
    val viewModel: MaintenancePlanViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val toastState = rememberToastState()
    val sentText = stringResource(R.string.reschedule_sent)
    val movedText = stringResource(R.string.reschedule_moved)
    WatchPlanPayment(viewModel, state.waitingPayment?.id ?: state.waitingRenewal?.renewal?.pending?.id)
    var renewing by remember { mutableStateOf(false) }
    var browsePlans by remember { mutableStateOf(false) }
    val renewedText = stringResource(R.string.renew_paid)
    LaunchedEffect(state.justRenewed) {
        if (state.justRenewed) {
            toastState.show(renewedText, ToastTone.Primary)
            viewModel.consumeRenewed()
        }
    }

    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize()) {
            val myPlan = state.showMyPlan && !browsePlans
            TopBar(stringResource(if (myPlan) R.string.my_plan_title else R.string.plans_title), onBack = { if (browsePlans) browsePlans = false else onBack() })
            when {
                state.isLoading && state.plans.isEmpty() && state.mine == null -> LoadingPattern(Modifier.padding(top = 8.dp))
                state.error != null && state.plans.isEmpty() -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
                myPlan -> {
                    val sub = state.mine!!
                    MyPlanContent(
                        sub, state.categories, Modifier.weight(1f),
                        onRenew = { renewing = true },
                        onOpenRenewal = { sub.renewal?.pending?.redirectUrl?.let { openPaymentPage(context, it) } },
                        onCheckRenewal = { viewModel.refresh() },
                        onOtherPlans = { browsePlans = true },
                        onReschedule = { visit ->
                            val start = Calendar.getInstance().apply { time = Formatters.parseIso(visit.proposedAt ?: visit.scheduledAt) ?: time }
                            pickBookingDateTime(context, start) { picked ->
                                viewModel.reschedule(visit.id, picked.toApiIso()) { error ->
                                    when {
                                        error != null -> toastState.show(error)
                                        sub.technician != null -> toastState.show(sentText, ToastTone.Primary)
                                        else -> toastState.show(movedText, ToastTone.Primary)
                                    }
                                }
                            }
                        },
                        onChat = { sub.technician?.let { onChat(sub.id, it.name) } },
                    )
                }
                else -> PlansContent(
                    plans = state.plans,
                    waiting = state.waitingPayment,
                    onOpenPage = { state.waitingPayment?.redirectUrl?.let { openPaymentPage(context, it) } },
                    onCheck = { viewModel.refresh() },
                    onCheckout = onCheckout,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp))
    }

    val renewal = state.mine?.renewal
    if (renewing && renewal != null) {
        PaymentSheet(
            amount = renewal.price,
            paying = state.isStarting,
            failed = state.startFailed,
            onContinue = { viewModel.renew { url -> renewing = false; openPaymentPage(context, url) } },
            onDismiss = { if (!state.isStarting) renewing = false },
            title = stringResource(R.string.renew_sheet_title),
            body = stringResource(R.string.renew_sheet_body),
        )
    }
}

/** C15 "Renew": shown in the last 30 days of a plan and for 30 days after it ended. */
@Composable
private fun RenewCard(sub: CustomerSubscription, onRenew: () -> Unit, onOpenPage: () -> Unit, onCheck: () -> Unit, onOtherPlans: () -> Unit) {
    val renewal = sub.renewal ?: return
    if (renewal.pending != null) {
        WaitingPaymentCard(sub.sandbox, onOpenPage = onOpenPage, onCheck = onCheck)
        return
    }
    if (!renewal.canRenew) return
    val expired = sub.status == "EXPIRED"
    val period = stringResource(if (sub.plan.period == "MONTH") R.string.renew_period_MONTH else R.string.renew_period_YEAR)
    FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.renew_title), color = AppColors.AccentSoft, horizontalAlignment = Alignment.Start) {
        Text(
            if (expired) stringResource(R.string.renew_body_expired, Formatters.fullDate(sub.endsAt), period, renewal.visits)
            else stringResource(R.string.renew_body_active, period, renewal.visits, Formatters.fullDate(sub.endsAt)),
            style = AppType.Body,
            color = AppColors.InkPrimary,
        )
        Spacer(Modifier.height(14.dp))
        PillButton(stringResource(R.string.renew_buy, Formatters.rupiah(renewal.price)), onRenew, Modifier.fillMaxWidth())
        if (expired) {
            Spacer(Modifier.height(4.dp))
            PillButton(stringResource(R.string.renew_other_plans), onOtherPlans, Modifier.fillMaxWidth(), kind = ButtonKind.Text)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlansContent(
    plans: List<MaintenancePlan>,
    waiting: CustomerSubscription?,
    onOpenPage: () -> Unit,
    onCheck: () -> Unit,
    onCheckout: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The middle plan is the one most homes pick (Family in the examples)
    var selected by remember(plans) { mutableStateOf(plans.getOrNull(plans.size / 2)?.id) }
    val plan = plans.firstOrNull { it.id == selected }
    Box(modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
        ) {
            Spacer(Modifier.height(4.dp))
            if (waiting != null) WaitingPaymentCard(waiting.sandbox, onOpenPage = onOpenPage, onCheck = onCheck)
            Text(stringResource(R.string.plans_headline), style = AppType.SerifName.copy(fontSize = 24.sp), color = AppColors.InkPrimary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Perk(Icons.Outlined.StarOutline, stringResource(R.string.plans_perk_top_rated, planMinRatingText))
                Perk(Icons.Outlined.EventRepeat, stringResource(R.string.plans_perk_priority))
                Perk(Icons.Outlined.Paid, stringResource(R.string.plans_perk_upfront))
            }
            if (plans.isEmpty()) {
                FloatingCard(Modifier.fillMaxWidth()) { Text(stringResource(R.string.plans_empty), style = AppType.BodyMuted, textAlign = TextAlign.Center) }
            }
            plans.forEach { p -> PlanCard(p, selected = p.id == selected, onClick = { selected = p.id }) }
            Spacer(Modifier.height(140.dp))
        }
        if (plan != null) {
            BottomActionPanel(Modifier.align(Alignment.BottomCenter)) {
                PillButton(stringResource(R.string.plan_choose, plan.name, Formatters.rupiah(plan.price)), { onCheckout(plan.id) }, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Perk(icon: ImageVector, label: String) {
    Row(
        Modifier.clip(AppShapes.Pill).background(AppColors.SurfaceSunken).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = AppColors.InkSecondary, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = AppType.Label, color = AppColors.InkPrimary)
    }
}

/**
 * The units a plan covers when it's used in full: its services in turn up to the unit limit, e.g. AC,
 * Water Heater, AC 2. Checkout starts from this list.
 */
internal fun fullPlanUnits(plan: MaintenancePlan): List<PlanUnit> {
    if (plan.categories.isEmpty()) return emptyList()
    // The priciest service first, so a spare unit goes to the one people book most (AC, as in the Figma example)
    val categories = plan.categories.sortedByDescending { it.basePrice }
    val seen = mutableMapOf<String, Int>()
    return List(plan.maxUnits) { i ->
        val c = categories[i % categories.size]
        val n = (seen[c.id] ?: 0) + 1
        seen[c.id] = n
        PlanUnit(if (n == 1) c.name else "${c.name} $n", c.id)
    }
}

/** What booking each visit for [units] would cost at standard prices. */
internal fun regularPrice(plan: MaintenancePlan, units: List<PlanUnit>): Double =
    units.sumOf { u -> plan.categories.firstOrNull { it.id == u.categoryId }?.basePrice ?: 0.0 } * plan.visits

/** C15 "Save 10%": a yearly plan used in full against booking each visit; null when it saves little. */
internal fun planSavingPercent(plan: MaintenancePlan): Int? {
    if (plan.period != "YEAR") return null
    val regular = regularPrice(plan, fullPlanUnits(plan))
    if (regular <= plan.price) return null
    return ((regular - plan.price) / regular * 100).roundToInt().takeIf { it >= 5 }
}

@Composable
private fun PlanCard(plan: MaintenancePlan, selected: Boolean, onClick: () -> Unit) {
    FloatingCard(
        Modifier.fillMaxWidth().then(if (selected) Modifier.border(2.dp, AppColors.Primary, AppShapes.Card) else Modifier),
        onClick = onClick,
        horizontalAlignment = Alignment.Start,
        contentPadding = 18.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(plan.name, style = AppType.RowTitle.copy(fontSize = 17.sp), color = AppColors.InkPrimary, modifier = Modifier.weight(1f))
            if (plan.popular) {
                Text(
                    stringResource(R.string.plan_most_popular),
                    style = AppType.Micro.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    modifier = Modifier.clip(AppShapes.Pill).background(AppColors.Ember[0]).padding(horizontal = 10.dp, vertical = 3.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Icon(
                if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                null,
                tint = if (selected) AppColors.Primary else AppColors.InkTertiary,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(Formatters.rupiah(plan.price), style = AppType.Title.copy(fontSize = 22.sp), color = AppColors.InkPrimary)
            Spacer(Modifier.width(4.dp))
            Text(perPeriod(plan.period), style = AppType.Micro, color = AppColors.InkSecondary, modifier = Modifier.padding(bottom = 3.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(planSummary(plan), style = AppType.BodyMuted)
        planSavingPercent(plan)?.let {
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.plan_save, it), style = AppType.Micro.copy(fontSize = 13.sp), color = AppColors.Primary)
        }
    }
}

/** C15 My plan / Active: visits used, next visit with the technician, every visit, covered units, what was paid. */
@Composable
private fun MyPlanContent(
    sub: CustomerSubscription,
    categories: List<ServiceCategory>,
    modifier: Modifier = Modifier,
    onReschedule: (PlanVisit) -> Unit = {},
    onChat: () -> Unit = {},
    onRenew: () -> Unit = {},
    onOpenRenewal: () -> Unit = {},
    onCheckRenewal: () -> Unit = {},
    onOtherPlans: () -> Unit = {},
) {
    val used = sub.visits.count { it.status == "COMPLETED" }
    val expired = sub.status == "EXPIRED"
    val next = sub.visits.firstOrNull { it.status != "COMPLETED" }
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
    ) {
        Spacer(Modifier.height(4.dp))
        RenewCard(sub, onRenew, onOpenRenewal, onCheckRenewal, onOtherPlans)
        FloatingCard(Modifier.fillMaxWidth(), hero = true) {
            if (expired) ToneChip(stringResource(R.string.plan_status_expired), AppColors.InkTertiary)
            else ToneChip(stringResource(R.string.plan_status_active), AppColors.Primary)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeroRing(used.toFloat() / sub.visitsTotal.coerceAtLeast(1), "$used/${sub.visitsTotal}", diameter = 116.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(stringResource(R.string.plan_name, sub.plan.name), style = AppType.Title.copy(fontSize = 20.sp), color = AppColors.HeroInk)
                    Text(pluralStringResource(R.plurals.plan_visits_used, sub.visitsTotal, used, sub.visitsTotal), style = AppType.Title.copy(fontSize = 16.sp), color = AppColors.InkPrimary)
                    sub.endsAt?.let { Text(stringResource(if (expired) R.string.plan_ended_on else R.string.plan_active_until, Formatters.fullDate(it)), style = AppType.BodyMuted) }
                }
            }
        }
        FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.next_visit), horizontalAlignment = Alignment.Start) {
            if (next == null) {
                Text(stringResource(if (expired) R.string.plan_ended_no_visits else R.string.plan_all_done), style = AppType.BodyMuted)
            } else {
                TechnicianLine(sub, Formatters.dateTime(next.scheduledAt))
                // A new time waiting for the technician's answer
                next.proposedAt?.let { asked ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.reschedule_waiting, Formatters.dateTime(asked), firstName(sub.technician?.name)),
                        style = AppType.Label,
                        color = AppColors.AccentInk,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (next.status == "SCHEDULED") {
                        PillButton(stringResource(R.string.reschedule), { onReschedule(next) }, kind = ButtonKind.Secondary, size = ButtonSize.Small)
                    }
                    if (sub.technician != null) {
                        PillButton(stringResource(R.string.chat), onChat, kind = ButtonKind.Secondary, size = ButtonSize.Small)
                    }
                }
            }
        }
        FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.plan_visits), horizontalAlignment = Alignment.Start) {
            sub.visits.forEachIndexed { index, v ->
                if (index > 0) HorizontalDivider(color = AppColors.Hairline)
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.plan_visit_number, v.number), style = AppType.RowTitle.copy(fontSize = 15.sp), color = AppColors.InkPrimary)
                        Text(Formatters.dateTime(v.completedAt ?: v.scheduledAt), style = AppType.Micro, color = AppColors.InkSecondary)
                    }
                    PlanVisitChip(v.status)
                }
            }
        }
        FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.covered_units), horizontalAlignment = Alignment.Start) {
            sub.units.forEachIndexed { index, u ->
                if (index > 0) HorizontalDivider(color = AppColors.Hairline)
                UnitRow(u, categories.firstOrNull { it.id == u.categoryId }?.name)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            Icon(Icons.AutoMirrored.Outlined.ReceiptLong, null, tint = AppColors.InkSecondary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                stringResource(R.string.plan_paid_line, Formatters.rupiah(sub.price), Formatters.fullDate(sub.paidAt ?: sub.startsAt)),
                style = AppType.Micro,
                color = AppColors.InkSecondary,
            )
        }
        Spacer(Modifier.height(32.dp))
    }
}

/** Scheduled / In progress / Done, shared with T10. */
@Composable
fun PlanVisitChip(status: String) {
    when (status) {
        "COMPLETED" -> ToneChip(stringResource(R.string.plan_visit_COMPLETED), AppColors.Primary)
        "IN_PROGRESS" -> ToneChip(stringResource(R.string.plan_visit_IN_PROGRESS), AppColors.Heat)
        else -> ToneChip(stringResource(R.string.plan_visit_SCHEDULED), AppColors.Butter)
    }
}

@Composable
private fun TechnicianLine(sub: CustomerSubscription, whenText: String) {
    val tech = sub.technician
    Row(verticalAlignment = Alignment.CenterVertically) {
        AvatarSphere(tech?.name ?: "?", size = 48.dp, photoUrl = tech?.avatarUrl)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(whenText, style = AppType.RowTitle, color = AppColors.InkPrimary)
            Text(
                if (tech != null) stringResource(R.string.plan_technician_line, tech.name, Formatters.rating(tech.rating))
                else stringResource(R.string.plan_finding_technician, planMinRatingText),
                style = AppType.BodyMuted,
            )
        }
    }
}

@Composable
private fun UnitRow(unit: PlanUnit, categoryName: String?, trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        CategoryIcon(categoryName ?: unit.name, size = 36.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(unit.name, style = AppType.RowTitle.copy(fontSize = 15.sp), color = AppColors.InkPrimary)
            // "Bedroom AC / AC"; a unit simply named after its service needs no second line
            if (categoryName != null && !categoryName.equals(unit.name, ignoreCase = true)) {
                Text(categoryName, style = AppType.Micro, color = AppColors.InkSecondary)
            }
        }
        trailing?.invoke()
    }
}

// C15 PLAN CHECKOUT --------------------------------------------------------------------

/** C15 Plan checkout: units, first visit, address, the price against booking each visit, then Midtrans. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanCheckoutScreen(planId: String, onBack: () -> Unit, onSubscribed: () -> Unit) {
    val viewModel: MaintenancePlanViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val toastState = rememberToastState()
    val plan = state.plans.firstOrNull { it.id == planId }
    WatchPlanPayment(viewModel, state.waitingPayment?.id ?: state.waitingRenewal?.renewal?.pending?.id)
    var renewing by remember { mutableStateOf(false) }
    var browsePlans by remember { mutableStateOf(false) }
    val renewedText = stringResource(R.string.renew_paid)
    LaunchedEffect(state.justRenewed) {
        if (state.justRenewed) {
            toastState.show(renewedText, ToastTone.Primary)
            viewModel.consumeRenewed()
        }
    }
    // Midtrans confirmed while we were waiting: show the confirmation
    LaunchedEffect(state.isActive) { if (state.isActive) onSubscribed() }

    val units = remember(plan?.id) {
        mutableStateListOf<PlanUnit>().apply { plan?.let { addAll(fullPlanUnits(it)) } }
    }
    var firstVisit by remember { mutableStateOf(defaultBookingTime().apply { add(Calendar.DAY_OF_YEAR, 1) }) }
    var address by remember { mutableStateOf("") }
    var coords by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var locating by remember { mutableStateOf(false) }
    var addingUnit by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf(false) }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            locating = true
            fetchCurrentLocation(context, onResult = { lat, lng -> coords = lat to lng; locating = false }, onFailure = { locating = false })
        }
    }

    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.checkout_title), onBack = onBack)
            when {
                plan == null && state.isLoading -> LoadingPattern(Modifier.padding(top = 8.dp))
                plan == null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
                else -> Box(Modifier.weight(1f)) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
                    ) {
                        Spacer(Modifier.height(4.dp))
                        state.waitingPayment?.let { w ->
                            WaitingPaymentCard(w.sandbox, onOpenPage = { w.redirectUrl?.let { openPaymentPage(context, it) } }, onCheck = { viewModel.refresh() })
                        }
                        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.plan_name, plan.name), style = AppType.RowTitle.copy(fontSize = 17.sp), color = AppColors.InkPrimary, modifier = Modifier.weight(1f))
                                PillButton(stringResource(R.string.change), onBack, kind = ButtonKind.Text, size = ButtonSize.Small)
                            }
                            Text(planSummary(plan), style = AppType.BodyMuted)
                        }
                        FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.checkout_units, units.size, plan.maxUnits), horizontalAlignment = Alignment.Start) {
                            units.forEachIndexed { index, u ->
                                if (index > 0) HorizontalDivider(color = AppColors.Hairline)
                                UnitRow(u, plan.categories.firstOrNull { it.id == u.categoryId }?.name) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        stringResource(R.string.cd_remove_unit, u.name),
                                        tint = AppColors.InkSecondary,
                                        modifier = Modifier.size(28.dp).clip(CircleShape).clickable { units.removeAt(index) }.padding(4.dp),
                                    )
                                }
                            }
                            if (units.size < plan.maxUnits) {
                                Row(
                                    Modifier.fillMaxWidth().clip(AppShapes.Inner).clickable { addingUnit = true }.padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Add, null, tint = AppColors.Primary, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(stringResource(R.string.checkout_add_unit), style = AppType.Body, color = AppColors.Primary)
                                }
                            }
                        }
                        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                            DetailLine(
                                Icons.Outlined.Event,
                                stringResource(R.string.checkout_first_visit, Formatters.dateTime(firstVisit.time)),
                                if (plan.period == "MONTH") stringResource(R.string.checkout_monthly)
                                else (12 / plan.visits.coerceAtLeast(1)).coerceAtLeast(1).let { pluralStringResource(R.plurals.checkout_then_every, it, it) },
                                onClick = { pickBookingDateTime(context, firstVisit) { firstVisit = it } },
                            )
                            HorizontalDivider(color = AppColors.Hairline)
                            Spacer(Modifier.height(12.dp))
                            InputField(
                                address,
                                { address = it.take(200) },
                                label = stringResource(R.string.checkout_address),
                                placeholder = stringResource(R.string.checkout_address_hint),
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.LocationOn, null, tint = if (coords != null) AppColors.Primary else AppColors.InkSecondary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    stringResource(if (coords != null) R.string.checkout_location_pinned else R.string.checkout_location_hint),
                                    style = AppType.Micro,
                                    color = AppColors.InkSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                if (coords == null) {
                                    PillButton(
                                        stringResource(R.string.use_my_location),
                                        { locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
                                        kind = ButtonKind.Text,
                                        size = ButtonSize.Small,
                                        loading = locating,
                                    )
                                }
                            }
                        }
                        PriceCard(plan, units)
                        if (state.startFailed) {
                            Text(stringResource(R.string.checkout_failed), style = AppType.Label, color = AppColors.Ember[0], textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        }
                        Spacer(Modifier.height(140.dp))
                    }
                    BottomActionPanel(Modifier.align(Alignment.BottomCenter)) {
                        PillButton(
                            stringResource(R.string.checkout_pay, Formatters.rupiah(plan.price)),
                            { paying = true },
                            Modifier.fillMaxWidth(),
                            enabled = units.isNotEmpty() && address.trim().length >= 5,
                        )
                    }
                }
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 140.dp))
    }

    if (addingUnit && plan != null) {
        var name by remember { mutableStateOf("") }
        var categoryId by remember { mutableStateOf(plan.categories.firstOrNull()?.id) }
        ConfirmSheet(
            title = stringResource(R.string.checkout_unit_sheet),
            confirmText = stringResource(R.string.add),
            confirmEnabled = name.trim().length >= 2 && categoryId != null,
            onConfirm = { units.add(PlanUnit(name.trim(), categoryId!!)); addingUnit = false },
            onDismiss = { addingUnit = false },
        ) {
            InputField(
                name, { name = it.take(40) },
                label = stringResource(R.string.checkout_unit_name),
                placeholder = stringResource(R.string.checkout_unit_name_hint),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.checkout_unit_service), style = AppType.Label, color = AppColors.InkSecondary)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                plan.categories.forEach { c -> FilterPill(c.name, selected = c.id == categoryId, onClick = { categoryId = c.id }, outlined = true) }
            }
        }
    }

    if (paying && plan != null) {
        PaymentSheet(
            amount = plan.price,
            paying = state.isStarting,
            failed = state.startFailed,
            onContinue = {
                viewModel.subscribe(plan.id, units.toList(), address.trim(), coords?.first, coords?.second, firstVisit.toApiIso()) { url ->
                    paying = false
                    openPaymentPage(context, url)
                }
            },
            onDismiss = { if (!state.isStarting) paying = false },
            title = stringResource(R.string.plan_sheet_title),
            body = stringResource(R.string.plan_sheet_body),
        )
    }
}

@Composable
private fun DetailLine(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = AppColors.InkSecondary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = AppType.RowTitle.copy(fontSize = 15.sp), color = AppColors.InkPrimary)
            Text(subtitle, style = AppType.Micro, color = AppColors.InkSecondary)
        }
        Text("›", style = AppType.Title, color = AppColors.InkTertiary)
    }
}

/** What booking each visit would cost (standard prices), the plan discount, and what is paid today. */
@Composable
private fun PriceCard(plan: MaintenancePlan, units: List<PlanUnit>) {
    val regular = regularPrice(plan, units)
    val discount = if (regular > plan.price) ((regular - plan.price) / regular * 100).roundToInt() else 0
    FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (discount > 0) {
                PriceRow(
                    stringResource(R.string.checkout_regular, pluralStringResource(R.plurals.checkout_regular_visits, plan.visits, plan.visits), pluralStringResource(R.plurals.checkout_regular_units, units.size, units.size)),
                    Formatters.rupiah(regular),
                )
                PriceRow(stringResource(R.string.checkout_discount, discount), "− " + Formatters.rupiah(regular - plan.price), valueColor = AppColors.Primary)
                HorizontalDivider(color = AppColors.Hairline)
            }
            PriceRow(stringResource(R.string.checkout_pay_today), Formatters.rupiah(plan.price), bold = true)
        }
    }
}

// C15 SUBSCRIBED -----------------------------------------------------------------------

/** C15 Plan checkout / Subscribed: confirmation, the first visit with its technician, and the receipt. */
@Composable
fun PlanSubscribedScreen(onGoToPlan: () -> Unit) {
    val viewModel: MaintenancePlanViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val sub = state.mine
    Box(Modifier.fillMaxSize().canvasBackground()) {
        when {
            sub == null && state.isLoading -> LoadingPattern(Modifier.statusBarsPadding().padding(top = 16.dp))
            sub == null -> CenteredState { ErrorState(onRetry = { viewModel.load() }) }
            else -> {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = AppSpacing.ScreenMargin),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
                ) {
                    Spacer(Modifier.height(44.dp))
                    Box(Modifier.size(96.dp).clip(CircleShape).background(AppColors.PrimarySoft), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.EventRepeat, null, tint = AppColors.Primary, modifier = Modifier.size(48.dp))
                    }
                    Text(stringResource(R.string.subscribed_title), style = AppType.SerifName, color = AppColors.InkPrimary, textAlign = TextAlign.Center)
                    Text(
                        stringResource(R.string.subscribed_body, sub.plan.name, Formatters.fullDate(sub.endsAt)),
                        style = AppType.Body,
                        color = AppColors.InkSecondary,
                        textAlign = TextAlign.Center,
                    )
                    val first = sub.visits.firstOrNull()
                    FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.first_visit), horizontalAlignment = Alignment.Start) {
                        TechnicianLine(sub, Formatters.dateTime(first?.scheduledAt ?: sub.firstVisitAt))
                    }
                    FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.receipt), horizontalAlignment = Alignment.Start) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            PriceRow(stringResource(R.string.receipt_paid), Formatters.rupiah(sub.price))
                            PriceRow(stringResource(R.string.paid_method), stringResource(payMethodLabel(sub.method)))
                            if (sub.orderId.isNotBlank()) PriceRow(stringResource(R.string.paid_order), sub.orderId)
                        }
                    }
                    Spacer(Modifier.height(140.dp))
                }
                BottomActionPanel(Modifier.align(Alignment.BottomCenter)) {
                    PillButton(stringResource(R.string.go_to_my_plan), onGoToPlan, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun PlansPreview() {
    val ac = ServiceCategory("ac", "AC", null, 150000.0)
    val heater = ServiceCategory("wh", "Water Heater", null, 100000.0)
    Column(Modifier.canvasBackground()) {
        PlansContent(
            listOf(
                MaintenancePlan("h", "Home", null, 540000.0, "YEAR", 4, 1, listOf("ac"), categories = listOf(ac)),
                MaintenancePlan("f", "Family", null, 1290000.0, "YEAR", 4, 3, listOf("ac", "wh"), categories = listOf(ac, heater)),
            ),
            waiting = null, onOpenPage = {}, onCheck = {}, onCheckout = {},
        )
    }
}
