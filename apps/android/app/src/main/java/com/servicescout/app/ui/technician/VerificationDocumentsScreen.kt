package com.servicescout.app.ui.technician

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBox
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.Info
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
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.servicescout.app.R
import com.servicescout.app.data.model.TechnicianDocument
import com.servicescout.app.data.remote.mediaUrl
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.InfoCard
import com.servicescout.app.ui.components.InfoTone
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

/** T8 Verification documents: ID card, certificate and selfie, each with its review status. */
@Composable
fun VerificationDocumentsScreen(onBack: () -> Unit) {
    val viewModel: VerificationDocumentsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val toastState = rememberToastState()
    val uploadedText = stringResource(R.string.doc_uploaded_toast)
    val failedText = stringResource(R.string.doc_upload_failed)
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
            TopBar(stringResource(R.string.documents_title), onBack = onBack)
            when {
                state.isLoading && state.documents.isEmpty() -> LoadingPattern(Modifier.padding(top = 8.dp))
                state.error != null && state.documents.isEmpty() -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
                else -> DocumentsContent(
                    documents = state.documents,
                    uploading = state.uploading,
                    onUpload = { type ->
                        pickingFor = type
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp))
    }
}

@Composable
private fun DocumentsContent(
    documents: List<TechnicianDocument>,
    uploading: String?,
    onUpload: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
    ) {
        Spacer(Modifier.height(4.dp))
        InfoCard(InfoTone.Neutral, Icons.Rounded.Info, stringResource(R.string.documents_title), body = stringResource(R.string.documents_intro))
        DOCUMENT_TYPES.forEach { type ->
            DocumentCard(type, documents.firstOrNull { it.type == type }, uploading == type, enabled = uploading == null, onUpload = { onUpload(type) })
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun DocumentCard(type: String, document: TechnicianDocument?, uploading: Boolean, enabled: Boolean, onUpload: () -> Unit) {
    FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DocumentThumbnail(type, document?.url, size = 64)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(documentName(type), style = AppType.RowTitle, color = AppColors.InkPrimary)
                Text(documentHint(type), style = AppType.BodyMuted, maxLines = 2)
                Spacer(Modifier.height(6.dp))
                DocumentStatusChip(document?.status)
            }
            Spacer(Modifier.width(8.dp))
            PillButton(
                stringResource(if (document == null) R.string.doc_upload else R.string.doc_replace),
                onUpload,
                kind = if (document == null || document.status == "REUPLOAD") ButtonKind.Primary else ButtonKind.Secondary,
                size = ButtonSize.Small,
                loading = uploading,
                enabled = enabled,
            )
        }
        if (document?.status == "REUPLOAD" && !document.note.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.doc_admin_note, document.note),
                style = AppType.Body,
                color = AppColors.InkPrimary,
                modifier = Modifier.fillMaxWidth().clip(AppShapes.Inner).background(AppColors.Ember[0].copy(alpha = 0.12f)).padding(12.dp),
            )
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
        else -> R.string.doc_SELFIE
    },
)

@Composable
private fun documentHint(type: String): String = stringResource(
    when (type) {
        "ID_CARD" -> R.string.doc_ID_CARD_hint
        "CERTIFICATE" -> R.string.doc_CERTIFICATE_hint
        else -> R.string.doc_SELFIE_hint
    },
)

private fun documentIcon(type: String) = when (type) {
    "ID_CARD" -> Icons.Outlined.Badge
    "CERTIFICATE" -> Icons.Outlined.WorkspacePremium
    else -> Icons.Outlined.AccountBox
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun DocumentsPreview() {
    Column(Modifier.canvasBackground()) {
        DocumentsContent(
            listOf(
                TechnicianDocument("d1", "ID_CARD", "", "REUPLOAD", note = "The photo is blurry", createdAt = ""),
                TechnicianDocument("d2", "CERTIFICATE", "", "ACCEPTED", createdAt = ""),
            ),
            uploading = null,
            onUpload = {},
        )
    }
}
