package com.servicescout.app.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.model.Booking
import com.servicescout.app.data.repository.FakeAdminRepository
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.DisplayStatus
import com.servicescout.app.ui.components.EmptyState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FilterPill
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.SegmentedControl
import com.servicescout.app.ui.components.StackedCards
import com.servicescout.app.ui.components.StatusChip
import com.servicescout.app.ui.components.bookingStatusOf
import com.servicescout.app.ui.customer.firstName
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters
import kotlinx.coroutines.runBlocking
import java.util.Calendar

/** A booking needs attention: still unanswered after 24h, or scheduled in the past and not started. */
fun Booking.isStuck(now: Long = System.currentTimeMillis()): Boolean {
    val created = Formatters.parseIso(createdAt)?.time ?: return false
    val scheduled = Formatters.parseIso(scheduledAt)?.time ?: return false
    return (status == "PENDING_ACCEPTANCE" && now - created > 24 * 60 * 60 * 1000L) ||
        (status == "SCHEDULED" && scheduled < now)
}

private fun Booking.inRange(range: Int): Boolean {
    if (range == 2) return true
    val at = Formatters.parseIso(scheduledAt) ?: return false
    if (range == 0) return Formatters.isToday(scheduledAt)
    val start = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_WEEK, firstDayOfWeek); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
    }
    val end = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 7) }
    return at.time in start.timeInMillis until end.timeInMillis
}

@Composable
fun AdminBookingsScreen(
    onNavigateTab: (String) -> Unit,
    onOpenBooking: (String) -> Unit,
    onReviewNext: (String) -> Unit,
) {
    val viewModel: AdminViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) { viewModel.load() }

    AdminShell(
        AdminRoutes.BOOKINGS, onNavigateTab, state.pending.size,
        onReviewNext = { state.pending.firstOrNull()?.let { onReviewNext(it.id) } },
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            AdminTitle(stringResource(R.string.nav_bookings))
            when {
                state.bookings.isEmpty() && state.isLoading -> LoadingPattern()
                state.bookings.isEmpty() && state.error != null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
                else -> BookingsContent(state.bookings, onOpenBooking, Modifier.weight(1f))
            }
        }
    }
}

/** AD4 Bookings: date range, status filter chips (scroll), stacked cards with a "Stuck" flag. */
@Composable
private fun BookingsContent(bookings: List<Booking>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    var range by remember { mutableIntStateOf(0) }
    var filter by remember { mutableStateOf<DisplayStatus?>(null) }
    val inRange = bookings.filter { it.inRange(range) }
    val filters = listOf(
        DisplayStatus.AwaitingConfirmation to R.string.filter_awaiting,
        DisplayStatus.NewTimeProposed to R.string.filter_new_time,
        DisplayStatus.Scheduled to R.string.status_scheduled,
        DisplayStatus.OnTheWay to R.string.status_on_the_way,
        DisplayStatus.InProgress to R.string.status_in_progress,
        DisplayStatus.Completed to R.string.status_completed,
        DisplayStatus.BookingCancelled to R.string.status_booking_cancelled,
    )
    val shown = inRange
        .filter { filter == null || bookingStatusOf(it.status) == filter }
        .sortedWith(compareByDescending<Booking> { it.isStuck() }.thenBy { Formatters.parseIso(it.scheduledAt)?.time ?: Long.MAX_VALUE })

    Column(modifier) {
        SegmentedControl(
            listOf(stringResource(R.string.range_today), stringResource(R.string.range_week), stringResource(R.string.range_all)),
            selected = range,
            onSelect = { range = it },
            fillWidth = true,
            modifier = Modifier.padding(horizontal = AppSpacing.ScreenMargin),
        )
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterPill(stringResource(R.string.filter_all), selected = filter == null, onClick = { filter = null }, count = inRange.size)
            filters.forEach { (status, label) ->
                FilterPill(
                    stringResource(label),
                    selected = filter == status,
                    onClick = { filter = status },
                    count = inRange.count { bookingStatusOf(it.status) == status },
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        if (shown.isEmpty()) {
            CenteredState(Modifier.weight(1f).padding(bottom = AppSpacing.NavSafeSpace)) {
                EmptyState(Icons.AutoMirrored.Outlined.ReceiptLong, stringResource(R.string.no_bookings_here), stringResource(R.string.no_bookings_body))
            }
            return
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin)) {
            StackedCards(shown, expandedIndex = null, onCardClick = { onOpen(shown[it].id) }) { booking, _ ->
                BookingRow(booking)
            }
            Spacer(Modifier.height(AppSpacing.NavListEnd))
        }
    }
}

@Composable
private fun BookingRow(booking: Booking) {
    val day = if (Formatters.isToday(booking.scheduledAt)) stringResource(R.string.today) else Formatters.date(booking.scheduledAt)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "${booking.repairRequest?.category?.name.orEmpty()} · $day · ${Formatters.time(booking.scheduledAt)}",
            style = AppType.RowTitle,
            color = AppColors.InkPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 2,
        )
        if (booking.isStuck()) {
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.stuck),
                style = AppType.Label,
                color = AppColors.InkPrimary,
                modifier = Modifier.clip(AppShapes.Pill).background(AppColors.Ember[0].copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "${firstName(booking.customer?.name)} → ${firstName(booking.technician?.user?.name)} · ${Formatters.rupiah(booking.totalPrice)}",
            style = AppType.Micro.copy(fontSize = 12.sp),
            color = AppColors.InkSecondary,
            modifier = Modifier.weight(1f),
        )
        StatusChip(bookingStatusOf(booking.status))
    }
}

@Preview(widthDp = 360, heightDp = 900)
@Composable
private fun BookingsPreview() {
    val bookings = runBlocking { FakeAdminRepository().bookings() }
    AdminShell(AdminRoutes.BOOKINGS, {}, 4, {}) {
        Column(Modifier.fillMaxSize()) {
            AdminTitle("Bookings")
            BookingsContent(bookings, {}, Modifier.weight(1f))
        }
    }
}
