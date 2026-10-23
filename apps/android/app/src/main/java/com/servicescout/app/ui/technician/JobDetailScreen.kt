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
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.servicescout.app.R
import com.servicescout.app.ui.components.AddressBlock
import com.servicescout.app.data.model.ExtraCharge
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
import com.servicescout.app.ui.components.SelectableOption
import com.servicescout.app.ui.components.StatusChip
import com.servicescout.app.ui.components.ToneChip
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.bookingStatusOf
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.hasJobReport
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.customer.CHECK_FEE
import com.servicescout.app.ui.customer.PriceRow
import com.servicescout.app.ui.customer.SERVICE_FEE_RATE
import com.servicescout.app.ui.customer.firstName
import com.servicescout.app.ui.customer.payMethodLabel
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

/** Booking statuses where the chat button works (writing stops once the job is over). */
private val ChatStatuses = setOf("SCHEDULED", "ON_THE_WAY", "IN_PROGRESS", "STOPPED", "COMPLETED")

/** How often T5 checks for the customer's answer to an extra charge. */
private const val ANSWER_POLL_MS = 10_000L

@Composable
fun JobDetailScreen(
    jobId: String,
    onBack: () -> Unit,
    onOpenChat: (bookingId: String, otherName: String) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val viewModel: JobDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val toastState = rememberToastState()
    var finishing by remember { mutableStateOf(false) }
    var addingExtra by remember { mutableStateOf(false) }
    val booking = state.booking
    val customerFirst = booking?.let { firstName(it.customer.name) }.orEmpty()
    val locationOffText = stringResource(R.string.location_off_toast, customerFirst)
    val extraSentText = stringResource(R.string.extra_sent_toast, customerFirst)

    LaunchedEffect(jobId) { viewModel.load(jobId) }

    // While an extra charge waits for the customer, check for their answer
    val pendingChargeId = booking?.pendingExtraCharge?.id
    LaunchedEffect(pendingChargeId) {
        if (pendingChargeId == null) return@LaunchedEffect
        while (isActive) {
            delay(ANSWER_POLL_MS)
            viewModel.refresh(jobId)
        }
    }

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
                    onChat = { onOpenChat(booking.id, booking.customer.name) },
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
                    "IN_PROGRESS" -> {
                        val waiting = booking.pendingExtraCharge != null
                        if (waiting) {
                            Text(
                                stringResource(R.string.extra_waiting_note, customerFirst),
                                style = AppType.Label,
                                color = AppColors.InkSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        // Can't finish while the customer still has to answer an extra charge
                        PillButton(stringResource(R.string.mark_complete), { finishing = true }, Modifier.fillMaxWidth(), loading = state.isActing, enabled = !waiting)
                        PillButton(stringResource(R.string.add_extra_charge), { addingExtra = true }, Modifier.fillMaxWidth(),
                            kind = ButtonKind.Text, size = ButtonSize.Small, enabled = !waiting && !state.isActing)
                    }
                    "STOPPED" ->
                        if (booking.awaitingCheckClose) {
                            PillButton(stringResource(R.string.close_check_visit), { viewModel.closeCheckVisit(jobId) }, Modifier.fillMaxWidth(), loading = state.isActing)
                        } else {
                            PillButton(stringResource(R.string.back_to_jobs), onBack, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
                        }
                    "COMPLETED" -> PillButton(stringResource(R.string.back_to_jobs), onBack, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
                }
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 140.dp))
    }

    if (addingExtra && booking != null) {
        AddExtraChargeSheet(
            customerFirstName = customerFirst,
            categoryName = booking.repairRequest.category.name,
            submitting = state.isActing,
            onSubmit = { item, amount, required, note, onFailed ->
                viewModel.addExtraCharge(jobId, item, amount, required, note) { ok ->
                    if (ok) {
                        addingExtra = false
                        toastState.show(extraSentText, ToastTone.Primary)
                    } else {
                        onFailed()
                    }
                }
            },
            onDismiss = { addingExtra = false },
        )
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
    onChat: () -> Unit = {},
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
                            // The technician keeps the total without the 5% fee
                            "COMPLETED" -> stringResource(R.string.earnings_added, Formatters.rupiah(job.totalPrice / (1 + SERVICE_FEE_RATE)))
                            "STOPPED" ->
                                if (job.awaitingCheckClose) stringResource(R.string.line_job_waiting_close)
                                else stringResource(R.string.line_job_check_closed, Formatters.rupiah(CHECK_FEE))
                            else -> stringResource(R.string.line_job_scheduled, customerFirst)
                        },
                        style = AppType.BodyMuted,
                    )
                }
            }
        }
        // T5 Customer declined: the job ends as a check visit
        if (job.status == "STOPPED") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(AppShapes.CardXL)
                    .background(AppColors.Ember[0].copy(alpha = 0.12f))
                    .padding(AppSpacing.HeroPadding),
            ) {
                Text(
                    stringResource(R.string.customer_declined_title, customerFirst, job.stoppingCharge?.item.orEmpty()),
                    style = AppType.RowTitle.copy(fontSize = 17.sp),
                    color = AppColors.InkPrimary,
                )
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.customer_declined_body), style = AppType.BodyMuted)
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PriceRow(stringResource(R.string.check_fee), Formatters.rupiah(CHECK_FEE))
                    PriceRow(stringResource(R.string.you_earn), Formatters.rupiah(CHECK_FEE), bold = true)
                }
            }
        }
        // Extra charges sent during the job and the customer's answers
        if (job.extraCharges.isNotEmpty() && job.status != "STOPPED") {
            FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.extra_charges), horizontalAlignment = Alignment.Start) {
                job.extraCharges.forEachIndexed { index, charge ->
                    if (index > 0) Spacer(Modifier.height(12.dp))
                    ExtraChargeRow(charge)
                }
            }
        }
        if (job.status == "COMPLETED" && hasJobReport(job.completionWork, job.completionNote, job.photos)) {
            JobReportCard(stringResource(R.string.your_report), job.completionWork, job.completionNote, job.photos)
        }
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarSphere(job.customer.name, size = 48.dp, photoUrl = job.customer.avatarUrl)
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
            // Open from the confirmed visit on; read-only once the job is over
            PillButton(stringResource(R.string.chat), onChat, kind = ButtonKind.Secondary, size = ButtonSize.Small, enabled = job.status in ChatStatuses)
        }
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryIcon(job.repairRequest.category.name, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(job.repairRequest.category.name, style = AppType.RowTitle, color = AppColors.InkPrimary)
                    val paid = job.payment?.takeIf { it.status == "PAID" }?.let { stringResource(R.string.job_paid, stringResource(payMethodLabel(it.method))) }
                        ?: stringResource(R.string.job_unpaid).takeIf { job.status == "COMPLETED" || job.status == "STOPPED" }
                    Text(
                        listOfNotNull(stringResource(R.string.total_amount, Formatters.rupiah(job.totalPrice)), paid).joinToString(" · "),
                        style = AppType.Micro.copy(fontSize = 12.sp),
                        color = AppColors.InkSecondary,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "“${job.repairRequest.description}”",
                style = AppType.Quote.copy(textAlign = TextAlign.Start, fontSize = 17.sp, lineHeight = 22.sp),
                color = AppColors.InkPrimary,
            )
            if (!job.repairRequest.address.isNullOrBlank() || !job.repairRequest.addressNote.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                AddressBlock(job.repairRequest.address, job.repairRequest.addressNote)
            }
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

@Composable
private fun ExtraChargeRow(charge: ExtraCharge) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(charge.item, style = AppType.RowTitle, color = AppColors.InkPrimary)
            Text(
                listOf(
                    Formatters.rupiah(charge.amount),
                    stringResource(if (charge.required) R.string.extra_required else R.string.extra_optional),
                ).joinToString(" · "),
                style = AppType.Micro.copy(fontSize = 12.sp),
                color = AppColors.InkSecondary,
            )
        }
        Spacer(Modifier.width(10.dp))
        when (charge.status) {
            "APPROVED" -> ToneChip(stringResource(R.string.extra_approved), AppColors.Mint[1])
            "DECLINED" -> ToneChip(stringResource(R.string.extra_declined), AppColors.Ember[0])
            else -> ToneChip(stringResource(R.string.extra_waiting), AppColors.Accent)
        }
    }
}

/** Longest part / work name the API accepts. */
private const val EXTRA_ITEM_MAX = 80
private const val EXTRA_NOTE_MAX = 200

/**
 * T5 Add extra charge: what it's for, the cost, why, and whether the job can finish without it.
 * The customer approves first; declining a required charge stops the job at the check fee.
 */
@Composable
private fun AddExtraChargeSheet(
    customerFirstName: String,
    categoryName: String,
    submitting: Boolean,
    onSubmit: (item: String, amount: Long, required: Boolean, note: String, onFailed: () -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    var item by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var required by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    val amountValue = amount.toLongOrNull() ?: 0L
    ConfirmSheet(
        title = stringResource(R.string.add_extra_title),
        body = stringResource(R.string.add_extra_body),
        confirmText = stringResource(R.string.send_for_approval, customerFirstName),
        confirmEnabled = item.trim().length >= 2 && amountValue >= 1_000,
        loading = submitting,
        onConfirm = { failed = false; onSubmit(item, amountValue, required, note) { failed = true } },
        onDismiss = onDismiss,
    ) {
        InputField(
            item,
            { item = it.take(EXTRA_ITEM_MAX) },
            label = stringResource(R.string.extra_item_label),
            placeholder = stringResource(R.string.extra_item_placeholder),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        Spacer(Modifier.height(12.dp))
        InputField(
            amount,
            { input -> amount = input.filter { it.isDigit() }.take(8) },
            label = stringResource(R.string.extra_amount_label),
            placeholder = "85000",
            hint = amountValue.takeIf { it > 0 }?.let { Formatters.rupiah(it.toDouble()) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Spacer(Modifier.height(12.dp))
        InputField(
            note,
            { note = it.take(EXTRA_NOTE_MAX) },
            label = stringResource(R.string.extra_note_label),
            placeholder = stringResource(R.string.extra_note_placeholder),
            singleLine = false,
            minLines = 2,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.extra_needed_label), style = AppType.Label, color = AppColors.InkSecondary)
        Spacer(Modifier.height(8.dp))
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectableOption(stringResource(R.string.extra_required), stringResource(R.string.extra_required_hint, categoryName), required, { required = true })
            SelectableOption(stringResource(R.string.extra_optional_title), stringResource(R.string.extra_optional_hint), !required, { required = false })
        }
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.extra_approval_note, customerFirstName, Formatters.rupiah(CHECK_FEE)), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
        if (failed) {
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.extra_add_failed), style = AppType.Label, color = AppColors.Ember[0])
        }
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
