package com.servicescout.app.ui.technician

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBox
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.HomeRepairService
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.servicescout.app.R
import com.servicescout.app.data.model.TechnicianDocument
import com.servicescout.app.data.remote.mediaUrl
import com.servicescout.app.ui.components.BottomActionPanel
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.ToneChip
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType

/** T8 "Portfolio (3 of 6)": same limit as the API. */
const val MAX_PORTFOLIO_PHOTOS = 6

/** What an admin needs before approving (same list as the API). The rest earn more but are optional. */
val REQUIRED_DOCUMENTS = listOf("ID_CARD", "SELFIE", "TOOLS")
val OPTIONAL_DOCUMENTS = listOf("CERTIFICATE", "PORTFOLIO")

/** Uploaded and not sent back by an admin. */
private fun TechnicianDocument?.counts() = this != null && status != "REUPLOAD"

/** T8 Verification: progress, the required documents, the optional ones that earn more, then Submit for review. */
@Composable
fun VerificationDocumentsScreen(onBack: () -> Unit) {
    val viewModel: VerificationDocumentsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val toastState = rememberToastState()
    val uploadedText = stringResource(R.string.doc_uploaded_toast)
    val failedText = stringResource(R.string.doc_upload_failed)
    val submittedText = stringResource(R.string.docs_submitted_toast)
    val submitFailedText = stringResource(R.string.toast_action_failed)
    var pickingFor by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val type = pickingFor
        pickingFor = null
        if (uri != null && type != null) {
            viewModel.upload(context, type, uri) { ok ->
                if (ok) toastState.show(uploadedText, ToastTone.Primary) else toastState.show(failedText)
            }
        }
    }

    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.documents_title_short), onBack = onBack)
            when {
                state.isLoading && state.documents.isEmpty() -> LoadingPattern(Modifier.padding(top = 8.dp))
                state.error != null && state.documents.isEmpty() -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
                else -> DocumentsContent(
                    state = state,
                    onUpload = { type ->
                        pickingFor = type
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onRemovePhoto = { url -> viewModel.removePhoto(url) { ok -> if (!ok) toastState.show(submitFailedText) } },
                    onSubmit = {
                        viewModel.submit { ok -> if (ok) toastState.show(submittedText, ToastTone.Primary) else toastState.show(submitFailedText) }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
    }
}

@Composable
private fun DocumentsContent(
    state: DocumentsState,
    onUpload: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    onRemovePhoto: (String) -> Unit = {},
) {
    val documents = state.documents
    val done = REQUIRED_DOCUMENTS.count { type -> documents.firstOrNull { it.type == type }.counts() }
    val approved = state.verificationStatus == "APPROVED"
    // Approved technicians don't submit again: a new photo goes straight back to review
    val showSubmit = !approved && state.verificationStatus != null
    Box(modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
        ) {
            Spacer(Modifier.height(4.dp))
            ProgressCard(done, REQUIRED_DOCUMENTS.size, approved)
            FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.docs_required), horizontalAlignment = Alignment.Start) {
                REQUIRED_DOCUMENTS.forEach { type ->
                    DocumentRow(type, documents.firstOrNull { it.type == type }, state.uploading == type, enabled = state.uploading == null) { onUpload(type) }
                }
            }
            FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.docs_optional), horizontalAlignment = Alignment.Start) {
                OPTIONAL_DOCUMENTS.forEach { type ->
                    DocumentRow(type, documents.firstOrNull { it.type == type }, state.uploading == type, enabled = state.uploading == null, onRemovePhoto = onRemovePhoto) { onUpload(type) }
                }
            }
            Spacer(Modifier.height(if (showSubmit) 120.dp else 32.dp))
        }
        if (showSubmit) {
            BottomActionPanel(Modifier.align(Alignment.BottomCenter)) {
                val submitted = state.submittedAt != null
                PillButton(
                    stringResource(if (submitted) R.string.docs_submitted else R.string.docs_submit),
                    onSubmit,
                    Modifier.fillMaxWidth(),
                    enabled = done == REQUIRED_DOCUMENTS.size && !submitted,
                    loading = state.isSubmitting,
                )
            }
        }
    }
}

/** "2 of 3 required steps done" with a bar, and what happens next. */
@Composable
private fun ProgressCard(done: Int, total: Int, approved: Boolean) {
    FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
        Text(stringResource(R.string.docs_progress, done, total), style = AppType.RowTitle.copy(fontSize = 17.sp), color = AppColors.InkPrimary)
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(AppShapes.Pill).background(AppColors.SurfaceTrack)) {
            Box(Modifier.fillMaxWidth(done.toFloat() / total.coerceAtLeast(1)).fillMaxHeight().clip(AppShapes.Pill).background(AppColors.Primary))
        }
        Spacer(Modifier.height(10.dp))
        Text(stringResource(if (approved) R.string.docs_progress_body_approved else R.string.docs_progress_body), style = AppType.BodyMuted)
    }
}

/** Icon, name and hint; Upload when missing (or sent back), its status when uploaded. Tap to replace. */
@Composable
private fun DocumentRow(type: String, document: TechnicianDocument?, uploading: Boolean, enabled: Boolean, onRemovePhoto: (String) -> Unit = {}, onUpload: () -> Unit) {
    val photos = document?.photos?.ifEmpty { listOf(document.url) } ?: emptyList()
    val isPortfolio = type == "PORTFOLIO"
    val needsUpload = document == null || document.status == "REUPLOAD"
    Column(Modifier.fillMaxWidth().clickable(enabled = enabled && !needsUpload, onClick = onUpload).padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(if (document.counts()) AppColors.Mint[3] else AppColors.SurfaceSunken), contentAlignment = Alignment.Center) {
                Icon(documentIcon(type), null, tint = if (document.counts()) AppColors.MintInk else AppColors.InkSecondary, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(documentName(type), style = AppType.RowTitle, color = AppColors.InkPrimary)
                Text(
                    if (isPortfolio && document != null) stringResource(R.string.doc_PORTFOLIO_count, photos.size, MAX_PORTFOLIO_PHOTOS) else documentHint(type),
                    style = AppType.Micro, color = AppColors.InkSecondary, maxLines = 2,
                )
            }
            Spacer(Modifier.width(8.dp))
            if (needsUpload) {
                PillButton(
                    stringResource(if (document == null) R.string.doc_upload else R.string.doc_status_REUPLOAD),
                    onUpload,
                    kind = if (document == null) ButtonKind.Secondary else ButtonKind.Primary,
                    size = ButtonSize.Small,
                    loading = uploading,
                    enabled = enabled,
                )
            } else {
                DocumentStatusChip(document?.status)
            }
        }
        if (isPortfolio && document != null) {
            Spacer(Modifier.height(10.dp))
            PortfolioStrip(photos, canAdd = photos.size < MAX_PORTFOLIO_PHOTOS && enabled, uploading = uploading, onAdd = onUpload, onRemove = onRemovePhoto)
        }
        if (document?.status == "REUPLOAD" && !document.note.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.doc_admin_note, document.note),
                style = AppType.Body,
                color = AppColors.InkPrimary,
                modifier = Modifier.fillMaxWidth().clip(AppShapes.Inner).background(AppColors.Ember[0].copy(alpha = 0.12f)).padding(12.dp),
            )
        }
    }
}

/** The portfolio photos with a remove button each, and an add tile while there's room. */
@Composable
private fun PortfolioStrip(photos: List<String>, canAdd: Boolean, uploading: Boolean, onAdd: () -> Unit, onRemove: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        photos.forEach { url ->
            Box(Modifier.size(64.dp)) {
                DocumentThumbnail("PORTFOLIO", url, size = 64)
                Box(
                    Modifier.align(Alignment.TopEnd).padding(3.dp).size(22.dp).clip(CircleShape).background(AppColors.Scrim)
                        .clickable { onRemove(url) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.cd_remove_photo), tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
        }
        if (canAdd || uploading) {
            Box(
                Modifier.size(64.dp).clip(AppShapes.Inner).background(AppColors.SurfaceSunken).clickable(enabled = canAdd, onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Add, stringResource(R.string.cd_add_portfolio_photo), tint = AppColors.Primary, modifier = Modifier.size(24.dp))
            }
        }
    }
}

/**
 * The uploaded photo, or the document's icon when nothing is uploaded yet. Shared with AD3.
 * [size] 0 lets [modifier] set the size and shows the whole photo (the AD3 preview).
 */
@Composable
fun DocumentThumbnail(type: String, url: String?, size: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.then(if (size > 0) Modifier.size(size.dp) else Modifier).clip(AppShapes.Inner).background(AppColors.SurfaceSunken),
        contentAlignment = Alignment.Center,
    ) {
        Icon(documentIcon(type), null, tint = AppColors.InkTertiary, modifier = Modifier.size(if (size > 0) (size / 2.6f).dp else 48.dp))
        val src = mediaUrl(url)
        if (src != null) {
            AsyncImage(
                model = src,
                contentDescription = documentName(type),
                contentScale = if (size > 0) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Not uploaded / In review / Accepted / Upload again. Shared with AD3. */
@Composable
fun DocumentStatusChip(status: String?) {
    val (label, color: Color) = when (status) {
        "ACCEPTED" -> R.string.doc_status_ACCEPTED to AppColors.Primary
        "REUPLOAD" -> R.string.doc_status_REUPLOAD to AppColors.Ember[0]
        "PENDING" -> R.string.doc_status_PENDING to AppColors.Butter
        else -> R.string.doc_status_missing to AppColors.InkTertiary
    }
    ToneChip(stringResource(label), color)
}

@Composable
fun documentName(type: String): String = stringResource(
    when (type) {
        "ID_CARD" -> R.string.doc_ID_CARD
        "CERTIFICATE" -> R.string.doc_CERTIFICATE
        "TOOLS" -> R.string.doc_TOOLS
        "PORTFOLIO" -> R.string.doc_PORTFOLIO
        else -> R.string.doc_SELFIE
    },
)

@Composable
private fun documentHint(type: String): String = stringResource(
    when (type) {
        "ID_CARD" -> R.string.doc_ID_CARD_hint
        "CERTIFICATE" -> R.string.doc_CERTIFICATE_hint
        "TOOLS" -> R.string.doc_TOOLS_hint
        "PORTFOLIO" -> R.string.doc_PORTFOLIO_hint
        else -> R.string.doc_SELFIE_hint
    },
)

private fun documentIcon(type: String) = when (type) {
    "ID_CARD" -> Icons.Outlined.Badge
    "CERTIFICATE" -> Icons.Outlined.WorkspacePremium
    "TOOLS" -> Icons.Outlined.HomeRepairService
    "PORTFOLIO" -> Icons.Outlined.Collections
    else -> Icons.Outlined.AccountBox
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun DocumentsPreview() {
    Column(Modifier.canvasBackground()) {
        DocumentsContent(
            DocumentsState(
                documents = listOf(
                    TechnicianDocument("d1", "ID_CARD", "", "PENDING", createdAt = ""),
                    TechnicianDocument("d2", "SELFIE", "", "ACCEPTED", createdAt = ""),
                    TechnicianDocument("d3", "CERTIFICATE", "", "REUPLOAD", note = "The photo is blurry", createdAt = ""),
                ),
                isLoading = false,
                verificationStatus = "PENDING",
            ),
            onUpload = {},
            onSubmit = {},
        )
    }
}
