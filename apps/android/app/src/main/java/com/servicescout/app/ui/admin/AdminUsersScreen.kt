package com.servicescout.app.ui.admin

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
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.ui.util.relativeAgo
import com.servicescout.app.data.remote.AdminUser
import com.servicescout.app.data.remote.AdminUserBooking
import com.servicescout.app.data.remote.AdminUserDetail
import com.servicescout.app.data.repository.FakeAdminRepository
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.BottomActionPanel
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.DisplayStatus
import com.servicescout.app.ui.components.EmptyState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FilterPill
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.InputField
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.SearchField
import com.servicescout.app.ui.components.SegmentedControl
import com.servicescout.app.ui.components.Sphere
import com.servicescout.app.ui.components.StatusChip
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.ToneChip
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.bookingStatusOf
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.customer.firstName
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters
import kotlinx.coroutines.runBlocking
import java.util.Date

/** AD7 Users: Customers / Technicians, search, each row opens the user's detail. */
@Composable
fun AdminUsersScreen(onBack: () -> Unit, onOpenUser: (String) -> Unit) {
    val viewModel: AdminUsersViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    // Also runs when coming back from a detail, so a suspend or lift shows up in the list
    LaunchedEffect(Unit) { viewModel.load() }

    Column(Modifier.fillMaxSize().canvasBackground()) {
        TopBar(stringResource(R.string.users), onBack = onBack)
        when {
            state.users.isEmpty() && state.isLoading -> LoadingPattern(Modifier.padding(top = 8.dp))
            state.users.isEmpty() && state.loadFailed -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
            else -> UsersContent(state, onOpenUser, Modifier.weight(1f))
        }
    }
}

@Composable
private fun UsersContent(state: AdminUsersState, onOpenUser: (String) -> Unit, modifier: Modifier = Modifier) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    val q = query.trim().lowercase()
    val shown = (if (tab == 0) state.customers else state.technicians).filter {
        q.isEmpty() || it.name.lowercase().contains(q) || it.email.lowercase().contains(q) ||
            it.phone.replace(" ", "").replace("-", "").contains(q.replace(" ", "").replace("-", ""))
    }

    Column(modifier.padding(horizontal = AppSpacing.ScreenMargin)) {
        Spacer(Modifier.height(4.dp))
        SegmentedControl(
            listOf(
                stringResource(R.string.customers_count, state.customers.size),
                stringResource(R.string.technicians_count, state.technicians.size),
            ),
            selected = tab,
            onSelect = { tab = it },
            fillWidth = true,
        )
        Spacer(Modifier.height(12.dp))
        SearchField(query, { query = it }, placeholder = stringResource(R.string.search_users), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(16.dp))
        if (shown.isEmpty()) {
            CenteredState(Modifier.weight(1f)) {
                EmptyState(Icons.Outlined.SearchOff, stringResource(R.string.no_users_title), stringResource(R.string.no_users_body))
            }
            return
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                shown.forEachIndexed { index, u ->
                    if (index > 0) HorizontalDivider(color = AppColors.Hairline)
                    UserRow(u, onClick = { onOpenUser(u.id) })
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun UserRow(user: AdminUser, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = AppSpacing.RowVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarSphere(user.name, size = 40.dp, photoUrl = user.avatarUrl)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(user.name, style = AppType.RowTitle.copy(fontSize = 17.sp), color = AppColors.InkPrimary, maxLines = 1)
            Text(
                userMeta(user),
                style = AppType.Micro.copy(fontSize = 12.sp),
                color = AppColors.InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        when {
            user.isSuspended -> ToneChip(stringResource(R.string.suspended), AppColors.Ember[0])
            user.isTechnician -> VerificationChip(user.verificationStatus)
            else -> Text(bookingsLabel(user.bookingCount), style = AppType.Label, color = AppColors.InkSecondary)
        }
    }
}

/** Customer: "email · joined Sep 2026". Approved technician: "★ 4.6 · 54 jobs · Jakarta Selatan". Others: "Joined 2 days ago · area". */
@Composable
private fun userMeta(user: AdminUser): String =
    if (!user.isTechnician) {
        stringResource(R.string.user_meta_customer, user.email, Formatters.monthYear(user.joinedAt))
    } else {
        listOfNotNull(
            if (user.verificationStatus == "APPROVED" && (user.totalReviews ?: 0) > 0) pluralStringResource(R.plurals.user_meta_jobs, user.bookingCount, Formatters.rating(user.rating ?: 0.0), user.bookingCount)
            else if (user.verificationStatus == "APPROVED") pluralStringResource(R.plurals.user_meta_new, user.bookingCount, user.bookingCount)
            else stringResource(R.string.joined_ago, relativeAgo(user.joinedAt)),
            user.serviceArea,
        ).joinToString(" · ")
    }

@Composable
private fun bookingsLabel(count: Int): String =
    pluralStringResource(R.plurals.bookings_count, count, count)

@Composable
private fun VerificationChip(status: String?) {
    when (status) {
        "APPROVED" -> ToneChip(stringResource(R.string.verified), AppColors.Primary)
        "REJECTED" -> ToneChip(stringResource(R.string.status_rejected), AppColors.Ember[0])
        else -> ToneChip(stringResource(R.string.status_pending), AppColors.Accent)
    }
}

/** AD7 Customer / technician detail: status, stats, recent bookings, then Send password reset email and Suspend or Lift suspension. */
@Composable
fun AdminUserDetailScreen(userId: String, onBack: () -> Unit) {
    val viewModel: AdminUserDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val toastState = rememberToastState()
    val suspendedText = stringResource(R.string.toast_suspended, "%s")
    val liftedText = stringResource(R.string.toast_lifted, "%s")
    val failedText = stringResource(R.string.toast_action_failed)
    var suspending by remember { mutableStateOf(false) }
    var sendingReset by remember { mutableStateOf(false) }
    val resetSentText = stringResource(R.string.toast_reset_sent, "%s")
    val resetLoggedText = stringResource(R.string.toast_reset_logged)

    LaunchedEffect(userId) { viewModel.load(userId) }

    val user = state.user
    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(
                stringResource(if (user?.isTechnician == true) R.string.technician else R.string.customer),
                onBack = onBack,
            )
            when {
                user == null && state.isLoading -> LoadingPattern(Modifier.padding(top = 8.dp))
                user == null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load(userId) }) }
                else -> UserDetailContent(user, Modifier.weight(1f))
            }
        }
        if (user != null) {
            BottomActionPanel(Modifier.align(Alignment.BottomCenter)) {
                PillButton(
                    stringResource(R.string.send_reset_email),
                    { sendingReset = true },
                    Modifier.fillMaxWidth(),
                    kind = ButtonKind.Secondary,
                    enabled = !state.isActing,
                )
                if (user.isSuspended) {
                    PillButton(
                        stringResource(R.string.lift_suspension),
                        {
                            viewModel.lift(user.id) { ok ->
                                toastState.show(if (ok) liftedText.format(user.name) else failedText, if (ok) ToastTone.Primary else ToastTone.Neutral)
                            }
                        },
                        Modifier.fillMaxWidth(),
                        kind = ButtonKind.Secondary,
                        loading = state.isActing,
                    )
                } else {
                    PillButton(
                        stringResource(R.string.suspend_account),
                        { suspending = true },
                        Modifier.fillMaxWidth(),
                        kind = ButtonKind.DangerText,
                        enabled = !state.isActing,
                    )
                }
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 110.dp))
    }

    if (sendingReset && user != null) {
        ConfirmSheet(
            title = stringResource(R.string.send_reset_title),
            body = stringResource(R.string.send_reset_body, user.name),
            confirmText = stringResource(R.string.send_reset_confirm),
            loading = state.isActing,
            onConfirm = {
                viewModel.sendPasswordReset(user.id) { sent, error ->
                    sendingReset = false
                    when {
                        sent == null -> toastState.show(error ?: failedText)
                        sent.byEmail -> toastState.show(resetSentText.format(sent.sentTo), ToastTone.Primary)
                        else -> toastState.show(resetLoggedText)
                    }
                }
            },
            onDismiss = { sendingReset = false },
        )
    }

    if (suspending && user != null) {
        SuspendSheet(
            user = user,
            loading = state.isActing,
            onSuspend = { reason, minutes, indefinite ->
                viewModel.suspend(user.id, reason, minutes, indefinite) { ok ->
                    suspending = false
                    toastState.show(if (ok) suspendedText.format(user.name) else failedText, if (ok) ToastTone.Primary else ToastTone.Neutral)
                }
            },
            onDismiss = { suspending = false },
        )
    }
}

@Composable
private fun UserDetailContent(user: AdminUserDetail, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
    ) {
        Spacer(Modifier.height(4.dp))
        FloatingCard(Modifier.fillMaxWidth()) {
            AvatarSphere(user.name, size = 72.dp, photoUrl = user.avatarUrl)
            Spacer(Modifier.height(10.dp))
            Text(user.name, style = AppType.SerifName, color = AppColors.InkPrimary)
            Spacer(Modifier.height(4.dp))
            Text("${user.email} · ${user.phone}", style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
            Spacer(Modifier.height(10.dp))
            when {
                !user.isSuspended -> ToneChip(stringResource(R.string.user_active_since, Formatters.fullDate(user.joinedAt)), AppColors.Primary)
                user.suspendedIndefinitely -> ToneChip(stringResource(R.string.suspended_no_end), AppColors.Ember[0])
                else -> ToneChip(stringResource(R.string.suspended_until, Formatters.dateTime(user.suspendedUntil)), AppColors.Ember[0])
            }
            if (user.isSuspended && !user.suspensionReason.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.suspension_reason, user.suspensionReason), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
            }
        }
        FloatingCard(Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (user.isTechnician) {
                    Sphere(user.bookingCount.toString(), AppColors.Mint[1], label = stringResource(R.string.stat_jobs))
                    Sphere(Formatters.rating(user.rating ?: 0.0), AppColors.Accent, unit = "★", label = stringResource(R.string.stat_rating))
                    Sphere((user.totalReviews ?: 0).toString(), AppColors.Ice[1], label = stringResource(R.string.stat_reviews))
                } else {
                    Sphere(user.bookingCount.toString(), AppColors.Mint[1], label = stringResource(R.string.stat_bookings))
                    Sphere(Formatters.compactNumber(user.totalSpent ?: 0.0), AppColors.Accent, unit = stringResource(R.string.unit_rupiah), label = stringResource(R.string.stat_spent))
                    Sphere((user.reviewsGiven ?: 0).toString(), AppColors.Ice[1], label = stringResource(R.string.stat_reviews))
                }
            }
        }
        FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.recent_bookings), horizontalAlignment = Alignment.Start) {
            if (user.recentBookings.isEmpty()) {
                Text(stringResource(R.string.no_bookings_yet), style = AppType.BodyMuted)
            }
            user.recentBookings.forEachIndexed { index, b ->
                if (index > 0) HorizontalDivider(color = AppColors.Hairline)
                RecentBookingRow(b)
            }
        }
        Spacer(Modifier.height(140.dp))
    }
}

@Composable
private fun RecentBookingRow(booking: AdminUserBooking) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.booking_line, booking.categoryName, booking.counterpartName),
                style = AppType.RowTitle.copy(fontSize = 15.sp),
                color = AppColors.InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${Formatters.date(booking.scheduledAt)} · ${Formatters.rupiah(booking.totalPrice)}",
                style = AppType.Micro.copy(fontSize = 12.sp),
                color = AppColors.InkSecondary,
            )
        }
        Spacer(Modifier.width(8.dp))
        StatusChip(
            if (booking.status == "CANCELLED" && booking.cancelledBy == "TECHNICIAN") DisplayStatus.DeclinedByTechnician
            else bookingStatusOf(booking.status)
        )
    }
}

private enum class SuspendLength(val minutes: Int?) {
    OneMinute(1), OneHour(60), OneDay(24 * 60), SevenDays(7 * 24 * 60), ThirtyDays(30 * 24 * 60), Custom(null), Indefinite(null)
}

/** Minutes per unit for the Custom length: Minutes, Hours, Days. */
private val CustomUnitMinutes = listOf(1, 60, 24 * 60)

/** Longest custom suspension the API accepts (5 years). */
private const val MAX_SUSPEND_MINUTES = 5 * 365 * 24 * 60

/** AD7 Suspend account: optional reason, then a length from 1 minute to indefinite. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuspendSheet(
    user: AdminUserDetail,
    loading: Boolean,
    onSuspend: (reason: String?, minutes: Int?, indefinite: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val first = firstName(user.name)
    val reasons = listOf(
        stringResource(R.string.reason_no_shows),
        stringResource(R.string.reason_abusive),
        stringResource(R.string.reason_fake_bookings),
        stringResource(R.string.cancel_reason_other),
    )
    var reason by remember { mutableStateOf<String?>(null) }
    var length by remember { mutableStateOf(SuspendLength.SevenDays) }
    var customAmount by remember { mutableStateOf("3") }
    var customUnit by remember { mutableIntStateOf(1) } // Hours
    val minutes: Int? = when (length) {
        SuspendLength.Custom -> customAmount.toIntOrNull()?.takeIf { it > 0 }?.let { it.toLong() * CustomUnitMinutes[customUnit] }
            ?.takeIf { it <= MAX_SUSPEND_MINUTES }?.toInt()
        else -> length.minutes
    }
    val indefinite = length == SuspendLength.Indefinite

    ConfirmSheet(
        title = stringResource(R.string.suspend_title, first),
        body = stringResource(R.string.suspend_body, first),
        confirmText = stringResource(R.string.suspend_account),
        confirmEnabled = indefinite || minutes != null,
        loading = loading,
        onConfirm = { onSuspend(reason, minutes, indefinite) },
        onDismiss = onDismiss,
        dismissText = stringResource(R.string.keep_active),
    ) {
        Text(stringResource(R.string.suspend_reason_label), style = AppType.Label, color = AppColors.InkSecondary)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            reasons.forEach { r -> FilterPill(r, reason == r, { reason = if (reason == r) null else r }, outlined = true) }
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.how_long), style = AppType.Label, color = AppColors.InkSecondary)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SuspendLength.entries.forEach { l -> FilterPill(lengthLabel(l), length == l, { length = l }, outlined = true) }
        }
        if (length == SuspendLength.Custom) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InputField(
                    customAmount,
                    { v -> customAmount = v.filter { it.isDigit() }.take(6) },
                    label = stringResource(R.string.field_time),
                    modifier = Modifier.width(84.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                SegmentedControl(
                    listOf(stringResource(R.string.unit_minutes), stringResource(R.string.unit_hours), stringResource(R.string.unit_days)),
                    selected = customUnit,
                    onSelect = { customUnit = it },
                    modifier = Modifier.weight(1f).padding(bottom = 6.dp),
                    fillWidth = true,
                    segmentPadding = 6.dp,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        val note = when {
            indefinite -> stringResource(R.string.suspend_note_indefinite, first)
            minutes != null -> stringResource(R.string.suspend_note_until, Formatters.dateTime(Date(System.currentTimeMillis() + minutes * 60_000L)))
            else -> null
        }
        if (note != null) {
            SheetNote(if (user.isTechnician) note + " " + stringResource(R.string.suspend_note_offline, first) else note)
        }
    }
}

/** Small butter note inside a sheet (icon + one or two lines). */
@Composable
private fun SheetNote(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(AppShapes.Inner)
            .background(AppColors.Butter.copy(alpha = 0.18f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Info, null, tint = AppColors.AccentInk, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = AppType.Micro.copy(fontSize = 12.sp, lineHeight = 16.sp), color = AppColors.InkPrimary)
    }
}

@Composable
private fun lengthLabel(l: SuspendLength): String = stringResource(
    when (l) {
        SuspendLength.OneMinute -> R.string.duration_1_min
        SuspendLength.OneHour -> R.string.duration_1_hour
        SuspendLength.OneDay -> R.string.duration_1_day
        SuspendLength.SevenDays -> R.string.duration_7_days
        SuspendLength.ThirtyDays -> R.string.duration_30_days
        SuspendLength.Custom -> R.string.duration_custom
        SuspendLength.Indefinite -> R.string.duration_indefinite
    }
)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UsersPreview() {
    val users = runBlocking { FakeAdminRepository().users() }
    Column(Modifier.fillMaxSize().canvasBackground()) {
        TopBar("Users", onBack = {})
        UsersContent(AdminUsersState(users), {}, Modifier.weight(1f))
    }
}

@Preview(widthDp = 360, heightDp = 1000)
@Composable
private fun UserDetailPreview() {
    val user = runBlocking { FakeAdminRepository().let { it.user(it.users().first().id) } }
    Column(Modifier.canvasBackground()) { UserDetailContent(user, Modifier.fillMaxSize()) }
}
