package com.servicescout.app.ui.technician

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
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.servicescout.app.R
import com.servicescout.app.data.model.BadgeOffer
import com.servicescout.app.data.model.PromotionOverview
import com.servicescout.app.data.model.PromotionPlan
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.InfoCard
import com.servicescout.app.ui.components.InfoTone
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.SegmentedControl
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.ToneChip
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.customer.PaymentSheet
import com.servicescout.app.ui.customer.WaitingPaymentCard
import com.servicescout.app.ui.customer.openPaymentPage
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters
import kotlinx.coroutines.delay

/** What the technician is about to pay for: one of the Promoted plans, or the Verified badge. */
private data class Purchase(val plan: String, val price: Double, val badge: Boolean)

/** T9 Boost your profile: the Verified badge (a year) and Promoted profile (by the week), paid on Midtrans. */
@Composable
fun BoostScreen(onBack: () -> Unit) {
    val viewModel: BoostViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val toastState = rememberToastState()
    var paying by remember { mutableStateOf<Purchase?>(null) }
    val overview = state.overview

    // Back from the Midtrans page (or the app was reopened): ask how the payment went
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    // While a page is open, check every few seconds so the screen flips to "active" by itself
    LaunchedEffect(overview?.pending?.id) {
        if (overview?.pending == null) return@LaunchedEffect
        while (true) {
            delay(5_000)
            viewModel.refresh()
        }
    }
    val activatedText = state.activatedUntil?.let { stringResource(R.string.boost_paid_toast, Formatters.fullDate(it)) }
    LaunchedEffect(activatedText) {
        if (activatedText != null) {
            toastState.show(activatedText, ToastTone.Primary)
            viewModel.consumeActivated()
        }
    }

    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.boost_title), onBack = onBack)
            when {
                overview == null && state.isLoading -> LoadingPattern(Modifier.padding(top = 8.dp))
                overview == null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
                else -> BoostContent(
                    overview,
                    onBuyPromotion = { paying = Purchase(it.plan, it.price, badge = false) },
                    onBuyBadge = { paying = Purchase("BADGE", it.price, badge = true) },
                    onOpenPending = { overview.pending?.redirectUrl?.let { openPaymentPage(context, it) } },
                    onCheck = { viewModel.refresh() },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp))
    }

    paying?.let { purchase ->
        PaymentSheet(
            amount = purchase.price,
            paying = state.isStarting,
            failed = state.startFailed,
            onContinue = {
                viewModel.start(purchase.plan) { url ->
                    paying = null
                    openPaymentPage(context, url)
                }
            },
            onDismiss = { if (!state.isStarting) paying = null },
            title = stringResource(if (purchase.badge) R.string.badge_sheet_title else R.string.boost_sheet_title),
            body = stringResource(R.string.boost_sheet_body),
        )
    }
}

@Composable
private fun BoostContent(
    overview: PromotionOverview,
    onBuyPromotion: (PromotionPlan) -> Unit,
    onBuyBadge: (BadgeOffer) -> Unit,
    onOpenPending: () -> Unit,
    onCheck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
    ) {
        Spacer(Modifier.height(4.dp))
        Column(Modifier.padding(horizontal = 4.dp)) {
            Text(stringResource(R.string.boost_headline), style = AppType.SerifName.copy(fontSize = 24.sp), color = AppColors.InkPrimary)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(if (overview.sandbox) R.string.boost_intro_demo else R.string.boost_intro),
                style = AppType.BodyMuted,
            )
        }
        if (!overview.canBuy) {
            InfoCard(InfoTone.Butter, Icons.Outlined.Verified, stringResource(R.string.boost_need_verified))
        }
        if (overview.pending != null) {
            WaitingPaymentCard(overview.sandbox, onOpenPage = onOpenPending, onCheck = onCheck)
        }
        overview.badge?.let { BadgeCard(it, onBuy = { onBuyBadge(it) }, canPay = overview.pending == null) }
        PromotedCard(overview, onBuy = onBuyPromotion)
        Spacer(Modifier.height(32.dp))
    }
}

/** Verified badge: a year of the check next to the name. Needs an approved profile and an accepted certificate. */
@Composable
private fun BadgeCard(badge: BadgeOffer, onBuy: () -> Unit, canPay: Boolean) {
    val active = badge.endsAt != null
    FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
        OfferHeader(Icons.Outlined.Verified, AppColors.Primary, stringResource(R.string.badge_offer_title), badge.price, stringResource(R.string.per_year_short)) {
            if (active) ToneChip(stringResource(R.string.status_active), AppColors.Primary)
        }
        Spacer(Modifier.height(12.dp))
        Perk(stringResource(R.string.badge_perk_check))
        Perk(stringResource(R.string.badge_perk_needs))
        Perk(stringResource(R.string.badge_perk_trust))
        Spacer(Modifier.height(8.dp))
        when {
            active -> Text(stringResource(R.string.badge_active_until, Formatters.fullDate(badge.endsAt)), style = AppType.Micro, color = AppColors.InkSecondary)
            badge.canBuy -> PillButton(stringResource(R.string.badge_buy, Formatters.rupiah(badge.price)), onBuy, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary, enabled = canPay)
            else -> Text(stringResource(R.string.badge_need_certificate), style = AppType.Micro, color = AppColors.InkSecondary)
        }
    }
}

/** Promoted profile: Rp 25.000 a week, bought for 1 week, 2 weeks or a month. */
@Composable
private fun PromotedCard(overview: PromotionOverview, onBuy: (PromotionPlan) -> Unit) {
    val plans = overview.plans
    var selected by remember(plans) { mutableIntStateOf(0) }
    val plan = plans.getOrNull(selected)
    val weekly = plans.firstOrNull { it.plan == "WEEK" }?.price ?: plan?.price ?: 0.0
    val active = overview.active
    FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
        OfferHeader(Icons.AutoMirrored.Rounded.TrendingUp, AppColors.Ember[0], stringResource(R.string.promoted_offer_title), weekly, stringResource(R.string.per_week_short)) {
            if (active != null) ToneChip(stringResource(R.string.status_active), AppColors.Primary)
        }
        Spacer(Modifier.height(12.dp))
        Perk(stringResource(R.string.promoted_perk_first))
        Perk(stringResource(R.string.promoted_perk_label))
        Perk(stringResource(R.string.promoted_perk_stop))
        if (active != null) {
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.boost_active_body, Formatters.fullDate(active.endsAt)), style = AppType.Micro, color = AppColors.InkSecondary)
        }
        if (plans.isNotEmpty() && overview.canBuy) {
            Spacer(Modifier.height(14.dp))
            SegmentedControl(plans.map { promotionPlanName(it.plan) }, selected, { selected = it }, fillWidth = true, segmentPadding = 8.dp)
            Spacer(Modifier.height(12.dp))
            plan?.let {
                PillButton(
                    stringResource(R.string.promoted_buy, promotionPlanName(it.plan).lowercase(), Formatters.rupiah(it.price)),
                    { onBuy(it) },
                    Modifier.fillMaxWidth(),
                    enabled = overview.pending == null,
                )
            }
        }
    }
}

@Composable
private fun OfferHeader(icon: ImageVector, tint: Color, title: String, price: Double, period: String, trailing: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = tint, modifier = Modifier.padding(top = 2.dp).size(26.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = AppType.RowTitle.copy(fontSize = 17.sp), color = AppColors.InkPrimary)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(Formatters.rupiah(price), style = AppType.Title.copy(fontSize = 22.sp), color = AppColors.InkPrimary)
                Spacer(Modifier.width(4.dp))
                Text(period, style = AppType.Micro, color = AppColors.InkSecondary, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
        trailing()
    }
}

@Composable
private fun Perk(text: String) {
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Icon(Icons.Rounded.Check, null, tint = AppColors.Primary, modifier = Modifier.padding(top = 2.dp).size(16.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = AppType.Body, color = AppColors.InkPrimary)
    }
}

@Composable
private fun promotionPlanName(plan: String): String = stringResource(
    when (plan) {
        "WEEK" -> R.string.boost_plan_WEEK
        "TWO_WEEKS" -> R.string.boost_plan_TWO_WEEKS
        else -> R.string.boost_plan_MONTH
    },
)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun BoostPreview() {
    Column(Modifier.canvasBackground()) {
        BoostContent(
            PromotionOverview(
                listOf(PromotionPlan("WEEK", 7, 25000.0), PromotionPlan("TWO_WEEKS", 14, 50000.0), PromotionPlan("MONTH", 30, 100000.0)),
                canBuy = true,
                badge = BadgeOffer(49000.0, endsAt = "2027-10-03T00:00:00.000Z", canBuy = true),
            ),
            onBuyPromotion = {}, onBuyBadge = {}, onOpenPending = {}, onCheck = {},
        )
    }
}
