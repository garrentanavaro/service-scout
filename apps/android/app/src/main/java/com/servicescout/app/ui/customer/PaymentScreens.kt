package com.servicescout.app.ui.customer

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.model.Booking
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.ui.components.BottomActionPanel
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.SelectableOption
import com.servicescout.app.ui.components.ToneChip
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters

/** How the customer paid, as the server reports it from Midtrans's payment_type. */
enum class PayMethod(@StringRes val label: Int, @StringRes val hint: Int, val icon: ImageVector) {
    QRIS(R.string.method_qris, R.string.method_qris_hint, Icons.Outlined.QrCode2),
    EWALLET(R.string.method_ewallet, R.string.method_ewallet_hint, Icons.Outlined.AccountBalanceWallet),
    TRANSFER(R.string.method_transfer, R.string.method_transfer_hint, Icons.Outlined.AccountBalance),
    CARD(R.string.method_card, R.string.method_card_hint, Icons.Outlined.CreditCard),
}

/** Label for a paid method; Midtrans methods we don't list (or older payments) show as "Midtrans". */
@StringRes
fun payMethodLabel(method: String?): Int = PayMethod.entries.firstOrNull { it.name == method }?.label ?: R.string.method_midtrans

/** Opens the Midtrans payment page in a Custom Tab over the app (falls back to any browser). */
fun openPaymentPage(context: Context, url: String) {
    val uri = Uri.parse(url)
    try {
        CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, uri)
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            // No browser at all: nothing to open
        }
    }
}

/**
 * C14 Pay: the total, then Midtrans's secure page where the customer picks QRIS, an e-wallet,
 * a bank virtual account or a card. Nothing is charged in the app itself.
 */
@Composable
fun PaymentSheet(
    amount: Double,
    paying: Boolean,
    failed: Boolean,
    onContinue: () -> Unit,
    onDismiss: () -> Unit,
    /** T9 reuses the sheet to pay for a boost. */
    title: String = stringResource(R.string.pay_title),
    body: String = stringResource(R.string.pay_body),
) {
    ConfirmSheet(
        title = title,
        body = body,
        confirmText = stringResource(R.string.pay_continue, Formatters.rupiah(amount)),
        onConfirm = onContinue,
        onDismiss = onDismiss,
        loading = paying,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PayMethod.entries.forEach { m ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(AppColors.SurfaceSunken), contentAlignment = Alignment.Center) {
                        Icon(m.icon, contentDescription = null, tint = AppColors.InkPrimary, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(stringResource(m.label), style = AppType.RowTitle, color = AppColors.InkPrimary)
                        Text(stringResource(m.hint), style = AppType.BodyMuted)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = AppColors.InkSecondary, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.pay_secured), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
        }
        if (failed) {
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.pay_failed), style = AppType.Label, color = AppColors.Ember[0])
        }
    }
}

/** While the Midtrans page is open (or was left open): reopen it, or check the status now. */
@Composable
fun WaitingPaymentCard(sandbox: Boolean, onOpenPage: () -> Unit, onCheck: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(AppShapes.CardXL)
            .background(AppColors.Primary.copy(alpha = 0.10f))
            .padding(AppSpacing.HeroPadding),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.pay_waiting_title), style = AppType.RowTitle.copy(fontSize = 17.sp), color = AppColors.InkPrimary, modifier = Modifier.weight(1f))
            if (sandbox) ToneChip(stringResource(R.string.pay_test_mode), AppColors.Butter)
        }
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.pay_waiting_body), style = AppType.BodyMuted)
        Spacer(Modifier.height(14.dp))
        PillButton(stringResource(R.string.pay_open_page), onOpenPage, Modifier.fillMaxWidth(), size = ButtonSize.Small)
        PillButton(stringResource(R.string.pay_check_status), onCheck, Modifier.fillMaxWidth(), kind = ButtonKind.Text, size = ButtonSize.Small)
    }
}

/**
 * C14 Success (and Success · check fee): the amount, method and who was paid, marked as a demo payment.
 * A stopped job offers to book the repair again.
 */
@Composable
fun PaymentSuccessScreen(
    requestId: String,
    onBackToBooking: () -> Unit,
    onBookAgain: (ServiceCategory) -> Unit,
) {
    val viewModel: RepairRequestDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    LaunchedEffect(requestId) { viewModel.load(requestId) }

    val request = state.request
    val booking = request?.latestBooking
    Box(Modifier.fillMaxSize().canvasBackground()) {
        when {
            booking == null && state.isLoading -> LoadingPattern(Modifier.statusBarsPadding().padding(top = 16.dp))
            booking?.payment == null -> CenteredState { ErrorState(onRetry = { viewModel.load(requestId) }) }
            else -> PaymentSuccessContent(booking, request.technicianName, onBackToBooking, onBookAgain = { onBookAgain(request.category) })
        }
    }
}

@Composable
private fun PaymentSuccessContent(booking: Booking, technicianName: String?, onBackToBooking: () -> Unit, onBookAgain: () -> Unit) {
    val payment = booking.payment ?: return
    val checkFee = booking.status == "STOPPED"
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = AppSpacing.ScreenMargin),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(56.dp))
            Box(Modifier.size(96.dp).clip(CircleShape).background(AppColors.Mint[1]), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = AppColors.White, modifier = Modifier.size(48.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.paid_title), style = AppType.SerifHeadline, color = AppColors.InkPrimary, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(Formatters.rupiah(payment.amount), style = AppType.ScoreXL, color = AppColors.HeroInk)
            Spacer(Modifier.height(10.dp))
            ToneChip(stringResource(if (payment.provider == "DEMO") R.string.demo_payment else R.string.paid_via_midtrans), if (payment.provider == "DEMO") AppColors.Butter else AppColors.Mint[1])
            Spacer(Modifier.height(14.dp))
            Text(
                if (checkFee) stringResource(R.string.paid_check_body)
                else stringResource(R.string.paid_body, firstName(technicianName)),
                style = AppType.BodyMuted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            FloatingCard(Modifier.fillMaxWidth(), contentPadding = AppSpacing.CardPaddingRoomy, horizontalAlignment = Alignment.Start) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    technicianName?.let { PriceRow(stringResource(R.string.paid_to), it) }
                    PriceRow(stringResource(R.string.paid_method), stringResource(payMethodLabel(payment.method)))
                    payment.paidAt?.let { PriceRow(stringResource(R.string.paid_on), Formatters.dateTime(it)) }
                    if (payment.orderId.isNotBlank()) PriceRow(stringResource(R.string.paid_order), payment.orderId)
                    HorizontalDivider(color = AppColors.Hairline)
                    PriceRow(stringResource(if (checkFee) R.string.check_fee_total else R.string.price_total), Formatters.rupiah(payment.amount), bold = true)
                }
            }
            Spacer(Modifier.height(160.dp))
        }
        BottomActionPanel(Modifier.align(Alignment.BottomCenter)) {
            if (checkFee) {
                PillButton(stringResource(R.string.book_again), onBookAgain, Modifier.fillMaxWidth())
                PillButton(stringResource(R.string.back_to_booking), onBackToBooking, Modifier.fillMaxWidth(), kind = ButtonKind.Text, size = ButtonSize.Small)
            } else {
                PillButton(stringResource(R.string.back_to_booking), onBackToBooking, Modifier.fillMaxWidth())
            }
        }
    }
}
