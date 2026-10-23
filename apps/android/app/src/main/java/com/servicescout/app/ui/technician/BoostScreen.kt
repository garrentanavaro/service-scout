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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.rounded.Bolt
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.servicescout.app.R
import com.servicescout.app.data.model.ActivePromotion
import com.servicescout.app.data.model.PromotionOverview
import com.servicescout.app.data.model.PromotionPlan
import com.servicescout.app.ui.components.BottomActionPanel
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.InfoCard
import com.servicescout.app.ui.components.InfoTone
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.PromotedPill
import com.servicescout.app.ui.components.SelectableOption
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastTone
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

/** T9 Boost your profile: plans, Pay for promotion (Midtrans), Promotion active. */
@Composable
fun BoostScreen(onBack: () -> Unit) {
    val viewModel: BoostViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val toastState = rememberToastState()
    var paying by remember { mutableStateOf<PromotionPlan?>(null) }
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
                    onPick = { paying = it },
                    onOpenPending = { overview.pending?.redirectUrl?.let { openPaymentPage(context, it) } },
                    onCheck = { viewModel.refresh() },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 140.dp))
    }

    paying?.let { plan ->
        PaymentSheet(
            amount = plan.price,
            paying = state.isStarting,
            failed = state.startFailed,
            onContinue = {
                viewModel.start(plan.plan) { url ->
                    paying = null
                    openPaymentPage(context, url)
                }
            },
            onDismiss = { if (!state.isStarting) paying = null },
            title = stringResource(R.string.boost_sheet_title),
            body = stringResource(R.string.boost_sheet_body),
        )
    }
}

@Composable
private fun BoostContent(
    overview: PromotionOverview,
    onPick: (PromotionPlan) -> Unit,
    onOpenPending: () -> Unit,
    onCheck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selected by remember { mutableStateOf(overview.plans.lastOrNull()?.plan) }
    val plan = overview.plans.firstOrNull { it.plan == selected } ?: overview.plans.firstOrNull()
    Box(modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
        ) {
            Spacer(Modifier.height(4.dp))
            val active = overview.active
            if (active != null) ActiveBoostCard(active) else BoostHeroCard()
            if (!overview.canBuy) {
                InfoCard(InfoTone.Butter, Icons.Outlined.Verified, stringResource(R.string.boost_need_verified))
            }
            if (overview.pending != null) {
                WaitingPaymentCard(overview.sandbox, onOpenPage = onOpenPending, onCheck = onCheck)
            }
            FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    overview.plans.forEach { p ->
                        val name = stringResource(if (p.plan == "WEEK") R.string.boost_plan_WEEK else R.string.boost_plan_MONTH)
                        SelectableOption(
                            title = if (p.plan == "MONTH") "$name · ${stringResource(R.string.boost_best_value)}" else name,
                            hint = "${pluralStringResource(R.plurals.boost_plan_days, p.days, p.days)} · ${Formatters.rupiah(p.price)}",
                            selected = p.plan == plan?.plan,
                            onClick = { selected = p.plan },
                            icon = Icons.Rounded.Bolt,
                        )
                    }
                }
            }
            Spacer(Modifier.height(140.dp))
        }
        if (plan != null && overview.canBuy) {
            BottomActionPanel(Modifier.align(Alignment.BottomCenter)) {
                val price = Formatters.rupiah(plan.price)
                PillButton(
                    stringResource(if (overview.active != null) R.string.boost_extend else R.string.boost_buy, price),
                    { onPick(plan) },
                    Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun BoostHeroCard() {
    FloatingCard(Modifier.fillMaxWidth(), hero = true) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(AppColors.AccentSoft), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Bolt, null, tint = AppColors.AccentInk, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.boost_hero_title), style = AppType.SerifName, color = AppColors.InkPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.boost_hero_body), style = AppType.BodyMuted, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ActiveBoostCard(active: ActivePromotion) {
    FloatingCard(Modifier.fillMaxWidth(), hero = true, color = AppColors.AccentSoft) {
        PromotedPill()
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.boost_active_title), style = AppType.SerifName, color = AppColors.InkPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.boost_active_body, Formatters.fullDate(active.endsAt)),
            style = AppType.BodyMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun BoostPreview() {
    Column(Modifier.canvasBackground()) {
        BoostContent(
            PromotionOverview(listOf(PromotionPlan("WEEK", 7, 49000.0), PromotionPlan("MONTH", 30, 149000.0)), canBuy = true),
            onPick = {}, onOpenPending = {}, onCheck = {},
        )
    }
}
