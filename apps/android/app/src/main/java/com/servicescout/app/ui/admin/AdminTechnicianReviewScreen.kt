package com.servicescout.app.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.repository.AdminTechnician
import com.servicescout.app.data.repository.FakeAdminRepository
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.servicescout.app.ui.components.CertifiedPill
import com.servicescout.app.ui.components.InputField
import com.servicescout.app.ui.components.ListRow
import com.servicescout.app.ui.components.PromotedPill
import com.servicescout.app.ui.technician.DOCUMENT_TYPES
import com.servicescout.app.ui.technician.DocumentStatusChip
import com.servicescout.app.ui.technician.DocumentThumbnail
import com.servicescout.app.ui.technician.documentName
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.BottomActionPanel
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.CategorySphere
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.InfoCard
import com.servicescout.app.ui.components.InfoTone
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.NeutralSphere
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.customer.firstName
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.rememberToastState
import kotlinx.coroutines.runBlocking

@Composable
fun AdminTechnicianReviewScreen(
    technicianId: String,
    onBack: () -> Unit,
    onDecided: (approved: Boolean, name: String) -> Unit,
) {
    val viewModel: AdminViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    var confirmReject by remember { mutableStateOf(false) }
    var previewId by remember { mutableStateOf<String?>(null) }
    var askingReupload by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    val acceptedText = stringResource(R.string.toast_doc_accepted)
    val reuploadText = stringResource(R.string.toast_doc_reupload)
    val technician = state.technician(technicianId)
    val toastState = rememberToastState()
    val failedText = stringResource(R.string.toast_action_failed)
    val decide: (approved: Boolean) -> Unit = { approved ->
        technician?.let { t ->
            viewModel.setVerification(t.id, if (approved) "APPROVED" else "REJECTED") { ok ->
                if (ok) onDecided(approved, t.name) else toastState.show(failedText)
            }
        }
    }

    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.technician_review), onBack = onBack)
            when {
                technician == null && state.isLoading -> LoadingPattern(Modifier.padding(top = 8.dp))
                technician == null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
                else -> ReviewContent(technician, Modifier.weight(1f), onOpenDocument = { previewId = it })
            }
        }
        if (technician != null) {
            BottomActionPanel(Modifier.align(Alignment.BottomCenter)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (technician.verificationStatus) {
                        "PENDING" -> {
                            PillButton(
                                stringResource(R.string.approve),
                                { decide(true) },
                                Modifier.weight(1.6f),
                                loading = state.isActing,
                            )
                            PillButton(stringResource(R.string.reject), { confirmReject = true }, Modifier.weight(1f), kind = ButtonKind.DangerText, enabled = !state.isActing)
                        }
                        "REJECTED" -> PillButton(
                            stringResource(R.string.approve_anyway),
                            { decide(true) },
                            Modifier.weight(1f),
                            loading = state.isActing,
                        )
                        else -> PillButton(stringResource(R.string.revoke), { confirmReject = true }, Modifier.weight(1f), kind = ButtonKind.DangerText, enabled = !state.isActing)
                    }
                }
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
    }

    val document = technician?.documents?.firstOrNull { it.id == previewId }
    if (document != null && !askingReupload) {
        // Document preview: the photo, then accept or ask for a new one
        ConfirmSheet(
            title = documentName(document.type),
            confirmText = stringResource(R.string.doc_accept),
            confirmEnabled = document.status != "ACCEPTED",
            loading = state.isActing,
            onConfirm = {
                viewModel.reviewDocument(document.id, "ACCEPTED", null) { ok ->
                    if (ok) { previewId = null; toastState.show(acceptedText, ToastTone.Primary) } else toastState.show(failedText)
                }
            },
            onDismiss = { previewId = null },
            dismissText = stringResource(R.string.doc_ask_reupload),
            dismissKind = ButtonKind.DangerText,
            onSecondary = { note = document.note.orEmpty(); askingReupload = true },
        ) {
            DocumentThumbnail(document.type, document.url, size = 0, modifier = Modifier.fillMaxWidth().height(220.dp))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                DocumentStatusChip(document.status)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.doc_uploaded_on, Formatters.fullDate(document.createdAt)), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
            }
            if (document.status == "REUPLOAD" && !document.note.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(document.note, style = AppType.BodyMuted)
            }
        }
    }
    if (document != null && askingReupload && technician != null) {
        ConfirmSheet(
            title = stringResource(R.string.doc_reupload_title),
            body = stringResource(R.string.doc_reupload_body, firstName(technician.name)),
            confirmText = stringResource(R.string.doc_send_note),
            confirmEnabled = note.isNotBlank(),
            loading = state.isActing,
            onConfirm = {
                viewModel.reviewDocument(document.id, "REUPLOAD", note.trim()) { ok ->
                    if (ok) { askingReupload = false; previewId = null; toastState.show(reuploadText) } else toastState.show(failedText)
                }
            },
            onDismiss = { askingReupload = false },
        ) {
            InputField(
                note,
                { note = it.take(200) },
                label = stringResource(R.string.doc_note_label),
                placeholder = stringResource(R.string.doc_reupload_placeholder),
                singleLine = false,
                minLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
    }

    if (confirmReject && technician != null) {
        ConfirmSheet(
            title = stringResource(R.string.reject_confirm_title, firstName(technician.name)),
            body = stringResource(R.string.reject_confirm_body),
            confirmText = stringResource(R.string.reject),
            confirmKind = ButtonKind.Secondary,
            loading = state.isActing,
            onConfirm = {
                confirmReject = false
                decide(false)
            },
            onDismiss = { confirmReject = false },
        )
    }
}

/** AD3 Technician review: identity + status, location warning, documents, services & areas, details, performance (approved). */
@Composable
private fun ReviewContent(technician: AdminTechnician, modifier: Modifier = Modifier, onOpenDocument: (String) -> Unit = {}) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
    ) {
        Spacer(Modifier.height(4.dp))
        FloatingCard(Modifier.fillMaxWidth()) {
            AvatarSphere(technician.name, size = 72.dp)
            Spacer(Modifier.height(10.dp))
            Text(technician.name, style = AppType.SerifName, color = AppColors.InkPrimary)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                VerificationPill(technician.verificationStatus)
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.joined_on, Formatters.parseIso(technician.joinedAt)?.let { Formatters.fullDate(it) } ?: "–"),
                    style = AppType.Micro.copy(fontSize = 12.sp),
                    color = AppColors.InkSecondary,
                )
            }
            if (technician.isCertified || technician.promotedUntil != null) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (technician.isCertified) CertifiedPill()
                    if (technician.promotedUntil != null) {
                        PromotedPill()
                        Text(stringResource(R.string.promoted_until, Formatters.fullDate(technician.promotedUntil)), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
                    }
                }
            }
        }
        if (!technician.hasWorkLocation) {
            InfoCard(
                InfoTone.Ember,
                Icons.Outlined.LocationOn,
                stringResource(R.string.no_location_title),
                body = stringResource(R.string.no_location_body, firstName(technician.name)),
            )
        }
        FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.documents_card_title), horizontalAlignment = Alignment.Start) {
            if (technician.documents.isEmpty()) {
                Text(stringResource(R.string.no_documents_yet), style = AppType.BodyMuted)
            }
            // Every type gets a row so a missing one stands out; only uploaded ones open the preview
            if (technician.documents.isNotEmpty()) DOCUMENT_TYPES.forEachIndexed { index, type ->
                val doc = technician.documents.firstOrNull { it.type == type }
                ListRow(
                    documentName(type),
                    subtitle = when {
                        doc == null -> stringResource(R.string.doc_status_missing)
                        doc.photos.size > 1 -> stringResource(R.string.doc_portfolio_photos, doc.photos.size)
                        else -> stringResource(R.string.doc_uploaded_on, Formatters.fullDate(doc.createdAt))
                    },
                    leading = { DocumentThumbnail(type, doc?.url, size = 48) },
                    trailing = { if (doc != null) DocumentStatusChip(doc.status) },
                    onClick = doc?.let { { onOpenDocument(it.id) } },
                    showDivider = index < DOCUMENT_TYPES.lastIndex,
                )
            }
        }
        FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.services), horizontalAlignment = Alignment.Start) {
            if (technician.services.isEmpty()) {
                Text(stringResource(R.string.no_services_yet), style = AppType.BodyMuted)
            } else {
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    technician.services.forEach { (category, price) -> CategorySphere(category.name, price = price, selected = true) }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.service_areas), style = AppType.Label, color = AppColors.InkSecondary)
            Spacer(Modifier.height(8.dp))
            if (technician.serviceAreas.isEmpty()) {
                Text(stringResource(R.string.no_areas_yet), style = AppType.BodyMuted)
            } else {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    technician.serviceAreas.forEach { area ->
                        Text(area, style = AppType.Body, color = AppColors.InkPrimary,
                            modifier = Modifier.clip(AppShapes.Pill).background(AppColors.SurfaceSunken).padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                }
            }
        }
        if (technician.verificationStatus == "APPROVED") {
            FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.performance)) {
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    NeutralSphere(Formatters.rating(technician.rating), label = stringResource(R.string.stat_rating), size = 64.dp)
                    NeutralSphere(technician.totalReviews.toString(), label = stringResource(R.string.stat_reviews), size = 64.dp)
                    NeutralSphere(technician.jobsDone.toString(), label = stringResource(R.string.jobs_done), size = 64.dp)
                }
            }
        }
        FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.details), horizontalAlignment = Alignment.Start) {
            DetailRow(stringResource(R.string.field_email), technician.email)
            HorizontalDivider(color = AppColors.Hairline)
            DetailRow(stringResource(R.string.field_phone), technician.phone)
            HorizontalDivider(color = AppColors.Hairline)
            DetailRow(stringResource(R.string.availability), stringResource(if (technician.isAvailable) R.string.fab_online else R.string.fab_offline))
            if (!technician.bio.isNullOrBlank()) {
                HorizontalDivider(color = AppColors.Hairline)
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.field_bio), style = AppType.Label, color = AppColors.InkSecondary)
                Text(technician.bio, style = AppType.Body, color = AppColors.InkPrimary)
            }
        }
        Spacer(Modifier.height(140.dp))
    }
}

@Composable
private fun DetailRow(label: String, value: String, muted: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = AppType.Body, color = AppColors.InkSecondary, modifier = Modifier.weight(1f))
        Text(value, style = AppType.Body, color = if (muted) AppColors.InkTertiary else AppColors.InkPrimary)
    }
}

@Composable
fun VerificationPill(status: String) {
    val (label, color: Color) = when (status) {
        "APPROVED" -> R.string.status_approved to AppColors.Primary
        "REJECTED" -> R.string.status_rejected to AppColors.Ember[0]
        else -> R.string.pending_review to AppColors.Butter
    }
    Row(
        Modifier.clip(AppShapes.Pill).background(color.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.padding(end = 6.dp).clip(AppShapes.Pill).background(color).width(6.dp).height(6.dp))
        Text(stringResource(label), style = AppType.Label, color = AppColors.InkPrimary)
    }
}

@Preview(widthDp = 360, heightDp = 1200)
@Composable
private fun ReviewPreview() {
    val t = runBlocking { FakeAdminRepository().technicians().first() }
    Column(Modifier.canvasBackground()) { ReviewContent(t) }
}
