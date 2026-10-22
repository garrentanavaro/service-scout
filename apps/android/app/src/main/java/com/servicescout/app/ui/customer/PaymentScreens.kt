package com.servicescout.app.ui.customer

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Payments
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
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters

/** Demo payment methods; names match the backend's PaymentMethod enum. */
enum class PayMethod(@StringRes val label: Int, @StringRes val hint: Int, val icon: ImageVector) {
    QRIS(R.string.method_qris, R.string.method_qris_hint, Icons.Outlined.QrCode2),
    EWALLET(R.string.method_ewallet, R.string.method_ewallet_hint, Icons.Outlined.AccountBalanceWallet),
    TRANSFER(R.string.method_transfer, R.string.method_transfer_hint, Icons.Outlined.AccountBalance),
    CASH(R.string.method_cash, R.string.method_cash_hint, Icons.Outlined.Payments),
}

@StringRes
fun payMethodLabel(method: String): Int = PayMethod.entries.firstOrNull { it.name == method }?.label ?: R.string.method_qris

/** C14 Choose method: four demo methods, then "Pay Rp …". No real money moves. */
@Composable
fun PaymentMethodSheet(
    amount: Double,
    paying: Boolean,
    failed: Boolean,
    onPay: (PayMethod) -> Unit,
    onDismiss: () -> Unit,
) {
    var method by remember { mutableStateOf(PayMethod.QRIS) }
    ConfirmSheet(
        title = stringResource(R.string.pay_title),
        body = stringResource(R.string.pay_body),
        confirmText = stringResource(R.string.pay_amount, Formatters.rupiah(amount)),
        onConfirm = { onPay(method) },
        onDismiss = onDismiss,
        loading = paying,
    ) {
        ToneChip(stringResource(R.string.demo_payment), AppColors.Butter, Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(14.dp))
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PayMethod.entries.forEach { m ->
                SelectableOption(stringResource(m.label), stringResource(m.hint), method == m, { method = m }, icon = m.icon)
            }
        }
        if (failed) {
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.pay_failed), style = AppType.Label, color = AppColors.Ember[0])
        }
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
            ToneChip(stringResource(R.string.demo_payment), AppColors.Butter)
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
                    PriceRow(stringResource(R.string.paid_on), Formatters.dateTime(payment.paidAt))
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
