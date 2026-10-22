package com.servicescout.app.ui.technician

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.servicescout.app.R
import com.servicescout.app.data.model.TechnicianBooking
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.BottomActionPanel
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.CategoryIcon
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.CircleIconButton
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FilterPill
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.HeroRing
import com.servicescout.app.ui.components.InputField
import com.servicescout.app.ui.components.JobReportCard
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.PreviewData
import com.servicescout.app.ui.components.StatusChip
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.bookingStatusOf
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.hasJobReport
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.customer.firstName
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters
import com.servicescout.app.ui.util.fetchCurrentLocation
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** How often the technician's phone sends its location while on the way. */
private const val LOCATION_SHARE_INTERVAL_MS = 15_000L

@Composable
fun JobDetailScreen(
    jobId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: JobDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val toastState = rememberToastState()
    var finishing by remember { mutableStateOf(false) }
    val booking = state.booking
    val customerFirst = booking?.let { firstName(it.customer.name) }.orEmpty()
    val locationOffText = stringResource(R.string.location_off_toast, customerFirst)

    LaunchedEffect(jobId) { viewModel.load(jobId) }

    // "I'm on the way": ask for location once; without it the job still goes on, just without the live map
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            fetchCurrentLocation(
                context,
                onResult = { lat, lng -> viewModel.onTheWay(jobId, lat, lng) },
                onFailure = { viewModel.onTheWay(jobId, null, null) },
                highAccuracy = true,
            )
        } else {
            toastState.show(locationOffText)
            viewModel.onTheWay(jobId, null, null)
        }
    }

    // Keep the customer's map moving while this screen is open and the technician is on the way
    LaunchedEffect(booking?.status) {
        if (booking?.status != "ON_THE_WAY" || !context.hasLocationPermission()) return@LaunchedEffect
        while (isActive) {
            fetchCurrentLocation(context, onResult = { lat, lng -> viewModel.shareLocation(jobId, lat, lng) }, onFailure = {}, highAccuracy = true)
            delay(LOCATION_SHARE_INTERVAL_MS)
        }
    }

    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.job), onBack = onBack)
            when {
                booking == null && state.isLoading -> LoadingPattern(Modifier.padding(top = 8.dp))
                booking == null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load(jobId) }) }
                else -> JobDetailContent(
                    job = booking,
                    distanceKm = booking.distanceFrom(state.profile),
                    onCall = { phone -> openDialer(context, phone) },
                    onOpenMaps = { openMaps(context, booking) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (booking != null) {
            BottomActionPanel(Modifier.align(Alignment.BottomCenter)) {
                state.actionError?.let {
                    Text(it, style = AppType.Label, color = AppColors.Ember[0], textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                when (booking.status) {
                    "SCHEDULED" -> {
                        PillButton(
                            stringResource(R.string.action_on_the_way),
                            // Returns right away when location is already allowed
                            { locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
                            Modifier.fillMaxWidth(),
                            loading = state.isActing,
                        )
                        // Already at the customer's place: skip straight to the job
                        PillButton(stringResource(R.string.start_job), { viewModel.startJob(jobId) }, Modifier.fillMaxWidth(),
                            kind = ButtonKind.Text, size = ButtonSize.Small, enabled = !state.isActing)
                    }
                    "ON_THE_WAY" -> PillButton(stringResource(R.string.action_arrived), { viewModel.startJob(jobId) }, Modifier.fillMaxWidth(), loading = state.isActing)
                    "IN_PROGRESS" -> PillButton(stringResource(R.string.mark_complete), { finishing = true }, Modifier.fillMaxWidth(), loading = state.isActing)
                    "COMPLETED" -> PillButton(stringResource(R.string.back_to_jobs), onBack, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
                }
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 140.dp))
    }

    if (finishing && booking != null) {
        FinishJobSheet(
            customerFirstName = customerFirst,
            categoryName = booking.repairRequest.category.name,
            submitting = state.isActing,
            onSubmit = { work, note, photos, onFailed ->
                viewModel.completeJob(context, jobId, work, note, photos) { ok -> if (ok) finishing = false else onFailed() }
            },
            onDismiss = { finishing = false },
        )
    }
}

private fun Context.hasLocationPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

private fun openDialer(context: Context, phone: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
    } catch (_: ActivityNotFoundException) {
        // No dialer on this device (e.g. a tablet): nothing to open
    }
}

private fun openMaps(context: Context, job: TechnicianBooking) {
    val lat = job.repairRequest.latitude ?: return
    val lng = job.repairRequest.longitude ?: return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng")))
    } catch (_: ActivityNotFoundException) {
        // No maps app installed
    }
}

/** Time of the first history entry of [type] (e.g. STARTED, COMPLETED), if the booking has one. */
private fun TechnicianBooking.eventAt(type: String): String? = events.firstOrNull { it.type == type }?.createdAt

/** T5 Job detail: status ring + time, customer with call, the request with a maps shortcut, then the report once done. */
@Composable
private fun JobDetailContent(
    job: TechnicianBooking,
    distanceKm: Double?,
    onCall: (String) -> Unit,
    onOpenMaps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = bookingStatusOf(job.status)
    val customerFirst = firstName(job.customer.name)
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
    ) {
        Spacer(Modifier.height(4.dp))
        FloatingCard(Modifier.fillMaxWidth(), hero = true) {
            StatusChip(status)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeroRing(status.ringProgress, stringResource(R.string.ring_step, status.step ?: 0), diameter = 104.dp)
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    if (job.status == "COMPLETED") {
                        Text(stringResource(R.string.step_done), style = AppType.ScoreXL, color = AppColors.HeroInk)
                        Text(Formatters.dateTime(job.eventAt("COMPLETED") ?: job.updatedAt), style = AppType.Title, color = AppColors.InkPrimary)
                    } else {
                        Text(Formatters.time(job.scheduledAt), style = AppType.ScoreXL, color = AppColors.HeroInk)
                        Text(Formatters.date(job.scheduledAt), style = AppType.Title, color = AppColors.InkPrimary)
                    }
                    Text(
                        when (job.status) {
                            "ON_THE_WAY" ->
                                if (job.techLocationAt != null) stringResource(R.string.line_job_on_the_way, customerFirst)
                                else stringResource(R.string.line_job_on_the_way_hidden, customerFirst)
                            "IN_PROGRESS" -> job.eventAt("STARTED")?.let { stringResource(R.string.started_at, Formatters.time(it)) }
                                ?: stringResource(R.string.line_job_in_progress)
                            "COMPLETED" -> stringResource(R.string.earnings_added, Formatters.rupiah(job.totalPrice))
                            else -> stringResource(R.string.line_job_scheduled, customerFirst)
                        },
                        style = AppType.BodyMuted,
                    )
                }
            }
        }
        if (job.status == "COMPLETED" && hasJobReport(job.completionWork, job.completionNote, job.photos)) {
            JobReportCard(stringResource(R.string.your_report), job.completionWork, job.completionNote, job.photos)
        }
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarSphere(job.customer.name, size = 48.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(job.customer.name, style = AppType.RowTitle.copy(fontSize = 17.sp), color = AppColors.InkPrimary)
                    job.customer.phone?.let { Text(it, style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary) }
                }
                job.customer.phone?.let { phone ->
                    CircleIconButton(Icons.Outlined.Call, stringResource(R.string.cd_call), { onCall(phone) })
                }
            }
            Spacer(Modifier.height(12.dp))
            // Chat arrives in Phase 5
            PillButton(stringResource(R.string.chat), {}, kind = ButtonKind.Secondary, size = ButtonSize.Small, enabled = false)
        }
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryIcon(job.repairRequest.category.name, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(job.repairRequest.category.name, style = AppType.RowTitle, color = AppColors.InkPrimary)
                    Text(stringResource(R.string.total_amount, Formatters.rupiah(job.totalPrice)), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "“${job.repairRequest.description}”",
                style = AppType.Quote.copy(textAlign = TextAlign.Start, fontSize = 17.sp, lineHeight = 22.sp),
                color = AppColors.InkPrimary,
            )
            if (job.repairRequest.latitude != null && job.repairRequest.longitude != null) {
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.clip(AppShapes.Pill).background(AppColors.PrimarySoft).clickable(onClick = onOpenMaps)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.LocationOn, null, tint = AppColors.Primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        listOfNotNull(stringResource(R.string.open_in_maps), distanceKm?.let { Formatters.distance(it) }).joinToString(" · "),
                        style = AppType.Body,
                        color = AppColors.Primary,
                    )
                }
            }
        }
        Spacer(Modifier.height(170.dp))
    }
}

/** Largest number of report photos (one Before, one After). */
private val PhotoSlots = listOf("BEFORE", "AFTER")

/** T5 Finish job: what was done (chips), an optional note and before/after photos, then Mark complete. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FinishJobSheet(
    customerFirstName: String,
    categoryName: String,
    submitting: Boolean,
    onSubmit: (work: List<String>, note: String, photos: List<PickedPhoto>, onFailed: () -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    val workOptions = buildList {
        add(stringResource(R.string.work_cleaned))
        // Freon only makes sense for cooling appliances
        if (categoryName.equals("AC", true) || categoryName.contains("Refrigerator", true)) add(stringResource(R.string.work_freon))
        add(stringResource(R.string.work_replaced_part))
        add(stringResource(R.string.work_fixed_leak))
        add(stringResource(R.string.work_tested))
    }
    val selected = remember { mutableStateListOf<String>() }
    var note by remember { mutableStateOf("") }
    val photos = remember { mutableStateMapOf<String, Uri>() }
    var pickingFor by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val slot = pickingFor
        if (uri != null && slot != null) photos[slot] = uri
        pickingFor = null
    }

    ConfirmSheet(
        title = stringResource(R.string.finish_title),
        body = stringResource(R.string.finish_body, customerFirstName),
        confirmText = stringResource(R.string.mark_complete),
        dismissText = stringResource(R.string.not_yet),
        loading = submitting,
        onConfirm = {
            failed = false
            val picked = PhotoSlots.mapNotNull { slot -> photos[slot]?.let { PickedPhoto(it, slot) } }
            // Keep the order the chips are shown in
            onSubmit(workOptions.filter { it in selected }, note, picked) { failed = true }
        },
        onDismiss = onDismiss,
    ) {
        Text(stringResource(R.string.what_did_you_do), style = AppType.Label, color = AppColors.InkSecondary)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            workOptions.forEach { item ->
                FilterPill(item, item in selected, { if (item in selected) selected.remove(item) else selected.add(item) }, outlined = true)
            }
        }
        Spacer(Modifier.height(14.dp))
        InputField(
            note,
            { note = it.take(NOTE_MAX_CHARS) },
            label = stringResource(R.string.notes_label),
            placeholder = stringResource(R.string.notes_placeholder),
            singleLine = false,
            minLines = 2,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.photos), style = AppType.Label, color = AppColors.InkSecondary)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PhotoSlots.forEach { slot ->
                val label = stringResource(if (slot == "BEFORE") R.string.photo_before else R.string.photo_after)
                PhotoSlot(
                    label = label,
                    uri = photos[slot],
                    contentDescription = stringResource(R.string.cd_add_photo, label),
                    onClick = {
                        pickingFor = slot
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                )
            }
        }
        if (failed) {
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.finish_failed), style = AppType.Label, color = AppColors.Ember[0])
        }
    }
}

private const val NOTE_MAX_CHARS = 500

@Composable
private fun PhotoSlot(label: String, uri: Uri?, contentDescription: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(88.dp).clip(AppShapes.Inner).background(AppColors.SurfaceSunken).clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            if (uri != null) {
                AsyncImage(model = uri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Icons.Outlined.AddAPhoto, contentDescription, tint = AppColors.InkSecondary)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
    }
}

@Preview(widthDp = 360, heightDp = 900)
@Composable
private fun JobDetailPreview() {
    Column(Modifier.canvasBackground()) {
        JobDetailContent(PreviewData.techBooking("IN_PROGRESS"), 2.1, {}, {})
    }
}
