package com.servicescout.app.ui.components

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.servicescout.app.R
import com.servicescout.app.data.model.JobPhoto
import com.servicescout.app.data.remote.mediaUrl
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppType

/** True when the technician left anything in the finish-job report. */
fun hasJobReport(work: List<String>, note: String?, photos: List<JobPhoto>): Boolean =
    work.isNotEmpty() || !note.isNullOrBlank() || photos.isNotEmpty()

/**
 * Finish-job report (C9 Completed "What Budi did", T5 Completed "Your report"):
 * checked work items, the technician's note, then before/after photos.
 */
@Composable
fun JobReportCard(
    title: String,
    work: List<String>,
    note: String?,
    photos: List<JobPhoto>,
    modifier: Modifier = Modifier,
    contentPadding: Dp? = null,
) {
    FloatingCard(modifier.fillMaxWidth(), title = title, horizontalAlignment = Alignment.Start, contentPadding = contentPadding) {
        work.forEach { item ->
            Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, tint = AppColors.Primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(item, style = AppType.Body, color = AppColors.InkPrimary)
            }
        }
        if (!note.isNullOrBlank()) {
            if (work.isNotEmpty()) Spacer(Modifier.height(8.dp))
            Text("“$note”", style = AppType.BodyMuted)
        }
        if (photos.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                photos.forEach { photo -> ReportPhoto(photo) }
            }
        }
    }
}

@Composable
private fun ReportPhoto(photo: JobPhoto) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(104.dp).clip(AppShapes.Inner).background(AppColors.SurfaceSunken)) {
            AsyncImage(model = mediaUrl(photo.url), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        val label = when (photo.label) {
            "BEFORE" -> stringResource(R.string.photo_before)
            "AFTER" -> stringResource(R.string.photo_after)
            else -> null
        }
        if (label != null) {
            Spacer(Modifier.height(4.dp))
            Text(label, style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
        }
    }
}
