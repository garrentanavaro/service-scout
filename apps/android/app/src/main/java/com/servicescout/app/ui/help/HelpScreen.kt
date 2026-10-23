package com.servicescout.app.ui.help

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicescout.app.R
import com.servicescout.app.data.remote.SupportContacts
import com.servicescout.app.data.repository.RemoteConfig
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastState
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.customer.CHECK_FEE
import com.servicescout.app.ui.customer.checkCommissionPercentText
import com.servicescout.app.ui.customer.commissionPercentText
import com.servicescout.app.ui.customer.planMinRatingText
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters

/** Help: answers to the common questions for this role, then the support contacts set on the server. */
@Composable
fun HelpScreen(forTechnician: Boolean, onBack: () -> Unit) {
    val toastState = rememberToastState()
    HelpContent(forTechnician, RemoteConfig.current.support, toastState, onBack)
}

@Composable
private fun HelpContent(forTechnician: Boolean, support: SupportContacts, toastState: ToastState, onBack: () -> Unit) {
    val context = LocalContext.current
    val noAppText = stringResource(R.string.help_no_app)
    val emailSubject = stringResource(R.string.help_email_subject)
    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            TopBar(stringResource(R.string.help), onBack = onBack)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
            ) {
                FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.help_faq_title), horizontalAlignment = Alignment.Start) {
                    val faqs = if (forTechnician) technicianFaqs() else customerFaqs()
                    faqs.forEachIndexed { index, (question, answer) ->
                        if (index > 0) HorizontalDivider(color = AppColors.Hairline)
                        FaqRow(question, answer)
                    }
                }
                if (support.whatsapp != null || support.email != null) {
                    FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.help_contact_title), horizontalAlignment = Alignment.Start) {
                        Text(stringResource(R.string.help_contact_body), style = AppType.BodyMuted)
                        Spacer(Modifier.height(4.dp))
                        support.whatsapp?.let { number ->
                            ContactRow(Icons.AutoMirrored.Outlined.Chat, stringResource(R.string.help_whatsapp), "+$number") {
                                context.open(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$number"))) { toastState.show(noAppText) }
                            }
                        }
                        if (support.whatsapp != null && support.email != null) HorizontalDivider(color = AppColors.Hairline)
                        support.email?.let { email ->
                            ContactRow(Icons.Outlined.Email, stringResource(R.string.help_email), email) {
                                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")).putExtra(Intent.EXTRA_SUBJECT, emailSubject)
                                context.open(intent) { toastState.show(noAppText) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(AppSpacing.NavListEnd))
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp))
    }
}

/** Customer questions; the numbers come from the server's config. */
@Composable
private fun customerFaqs() = listOf(
    stringResource(R.string.faq_c_book_q) to stringResource(R.string.faq_c_book_a),
    stringResource(R.string.faq_c_fee_q) to stringResource(R.string.faq_c_fee_a),
    stringResource(R.string.faq_c_extra_q) to stringResource(R.string.faq_c_extra_a, Formatters.rupiah(CHECK_FEE)),
    stringResource(R.string.faq_c_pay_q) to stringResource(R.string.faq_c_pay_a),
    stringResource(R.string.faq_c_cancel_q) to stringResource(R.string.faq_c_cancel_a),
    stringResource(R.string.faq_c_plan_q) to stringResource(R.string.faq_c_plan_a, planMinRatingText),
)

@Composable
private fun technicianFaqs() = listOf(
    stringResource(R.string.faq_t_verify_q) to stringResource(R.string.faq_t_verify_a),
    stringResource(R.string.faq_t_price_q) to stringResource(R.string.faq_t_price_a),
    stringResource(R.string.faq_t_earn_q) to stringResource(R.string.faq_t_earn_a, commissionPercentText, Formatters.rupiah(CHECK_FEE), checkCommissionPercentText),
    stringResource(R.string.faq_t_boost_q) to stringResource(R.string.faq_t_boost_a),
    stringResource(R.string.faq_t_plan_q) to stringResource(R.string.faq_t_plan_a, planMinRatingText),
    stringResource(R.string.faq_t_online_q) to stringResource(R.string.faq_t_online_a),
)

/** A question that opens to show its answer. */
@Composable
private fun FaqRow(question: String, answer: String) {
    var open by rememberSaveable(question) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = stringResource(if (open) R.string.cd_collapse else R.string.cd_expand)) { open = !open }
            .padding(vertical = AppSpacing.RowVertical),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(question, style = AppType.RowTitle, color = AppColors.InkPrimary, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = AppColors.InkTertiary, modifier = Modifier.size(22.dp))
        }
        AnimatedVisibility(open) {
            Text(answer, style = AppType.BodyMuted, modifier = Modifier.padding(top = 8.dp, end = 34.dp))
        }
    }
}

@Composable
private fun ContactRow(icon: ImageVector, label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = AppSpacing.RowVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = AppColors.Primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = AppType.Body.copy(fontSize = 16.sp), color = AppColors.InkPrimary)
            Text(value, style = AppType.BodyMuted, maxLines = 1)
        }
        Text("›", style = AppType.Label, color = AppColors.InkTertiary)
    }
}

/** The "Help" row on the technician profile, styled like the other profile rows. */
@Composable
fun HelpMenuRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = AppSpacing.RowVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Outlined.HelpOutline, null, tint = AppColors.InkPrimary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(stringResource(R.string.help), style = AppType.Body.copy(fontSize = 16.sp), color = AppColors.InkPrimary, modifier = Modifier.weight(1f))
        Text("›", style = AppType.Label, color = AppColors.InkTertiary)
    }
}

private fun Context.open(intent: Intent, onNoApp: () -> Unit) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onNoApp()
    }
}

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun HelpPreview() {
    HelpContent(false, SupportContacts(whatsapp = "6281234567890", email = "help@servicescout.id"), rememberToastState(), onBack = {})
}
