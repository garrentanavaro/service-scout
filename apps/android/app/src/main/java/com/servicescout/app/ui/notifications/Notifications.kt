package com.servicescout.app.ui.notifications

import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import com.servicescout.app.R
import com.servicescout.app.ui.util.relativeAgo
import com.servicescout.app.data.remote.AppNotification
import com.servicescout.app.data.remote.NotificationApi
import com.servicescout.app.data.repository.NOTIFICATIONS_SEEN_AT
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.CircleIconButton
import com.servicescout.app.ui.components.EmptyState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.customer.firstName
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.userMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Booking updates from GET /notifications, plus which ones are new (newer than the last visit, kept on the phone). */
@Singleton
class NotificationRepository @Inject constructor(
    private val api: NotificationApi,
    private val dataStore: DataStore<Preferences>,
) {
    suspend fun list(): List<AppNotification> = api.list()

    /** ISO time of the newest update the user has seen, or null. ISO strings in UTC sort like times. */
    suspend fun seenAt(): String? = dataStore.data.first()[NOTIFICATIONS_SEEN_AT]

    suspend fun markSeen(newest: String) {
        dataStore.edit { it[NOTIFICATIONS_SEEN_AT] = newest }
    }

    suspend fun hasUnseen(): Boolean {
        val newest = list().firstOrNull()?.createdAt ?: return false
        val seen = seenAt()
        return seen == null || newest > seen
    }
}

data class NotificationsState(
    val items: List<AppNotification> = emptyList(),
    /** Updates newer than this were not seen before this visit. */
    val seenBefore: String? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
)

@HiltViewModel
class NotificationsViewModel @Inject constructor(private val repository: NotificationRepository) : ViewModel() {
    private val _state = MutableStateFlow(NotificationsState())
    val state: StateFlow<NotificationsState> = _state

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = _state.value.items.isEmpty(), error = null)
            try {
                val items = repository.list()
                // Keep the "new" marks from when the screen opened, then remember everything as seen
                val seenBefore = if (_state.value.items.isEmpty()) repository.seenAt() else _state.value.seenBefore
                _state.value = NotificationsState(items, seenBefore, isLoading = false)
                items.firstOrNull()?.let { repository.markSeen(it.createdAt) }
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = userMessage(e))
            }
        }
    }
}

/** The bell's dot: true while there are updates the user hasn't opened yet. */
@HiltViewModel
class NotificationDotViewModel @Inject constructor(private val repository: NotificationRepository) : ViewModel() {
    private val _unseen = MutableStateFlow(false)
    val unseen: StateFlow<Boolean> = _unseen

    fun refresh() {
        viewModelScope.launch { _unseen.value = runCatching { repository.hasUnseen() }.getOrDefault(false) }
    }
}

/** Header bell with a dot for new updates; rechecks whenever the screen comes back. */
@Composable
fun NotificationBell(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: NotificationDotViewModel = hiltViewModel()
    val unseen by viewModel.unseen.collectAsState()
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    Box(modifier) {
        CircleIconButton(Icons.Outlined.Notifications, stringResource(R.string.cd_notifications), onClick)
        if (unseen) {
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = 6.dp).size(10.dp).clip(CircleShape)
                    .background(AppColors.Ember[0]).border(2.dp, AppColors.Surface, CircleShape),
            )
        }
    }
}

/** C10 / technician notifications: the list, refreshed on resume. [onOpen] gets the tapped update. */
@Composable
fun NotificationsList(forTechnician: Boolean, onOpen: (AppNotification) -> Unit, modifier: Modifier = Modifier) {
    val viewModel: NotificationsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    LifecycleResumeEffect(Unit) {
        viewModel.load()
        onPauseOrDispose { }
    }
    when {
        state.isLoading -> LoadingPattern(modifier)
        state.error != null && state.items.isEmpty() -> CenteredState(modifier) { ErrorState(onRetry = { viewModel.load() }) }
        state.items.isEmpty() -> CenteredState(modifier.padding(bottom = AppSpacing.NavSafeSpace)) {
            EmptyState(
                Icons.Outlined.Notifications,
                stringResource(R.string.notifications_empty_title),
                stringResource(if (forTechnician) R.string.notifications_empty_body_tech else R.string.notifications_empty_body),
                iconTint = AppColors.InkSecondary,
                iconBackground = AppColors.SurfaceSunken,
            )
        }
        else -> NotificationsContent(state.items, state.seenBefore, forTechnician, onOpen, modifier)
    }
}

@Composable
private fun NotificationsContent(
    items: List<AppNotification>,
    seenBefore: String?,
    forTechnician: Boolean,
    onOpen: (AppNotification) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin)) {
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start, contentPadding = 16.dp) {
            items.forEachIndexed { index, n ->
                if (index > 0) HorizontalDivider(color = AppColors.Hairline)
                val isNew = seenBefore == null || n.createdAt > seenBefore
                val (icon, tint) = iconFor(n.type)
                // Not ListRow: these lines are sentences, so they wrap instead of being cut after one line
                Row(Modifier.fillMaxWidth().clickable { onOpen(n) }.padding(vertical = AppSpacing.RowVertical), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(notificationText(LocalContext.current.resources, n, forTechnician), style = AppType.RowTitle.copy(fontWeight = if (isNew) FontWeight.SemiBold else FontWeight.Normal), color = AppColors.InkPrimary, maxLines = 3)
                        Text(relativeAgo(n.createdAt), style = AppType.BodyMuted)
                    }
                    if (isNew) {
                        Spacer(Modifier.width(10.dp))
                        Box(Modifier.size(8.dp).clip(CircleShape).background(AppColors.Primary))
                    }
                }
            }
        }
        Spacer(Modifier.height(AppSpacing.NavListEnd))
    }
}

private fun iconFor(type: String): Pair<ImageVector, Color> = when (type) {
    "ACCEPTED", "PROPOSAL_ACCEPTED", "EXTRA_APPROVED" -> Icons.Outlined.CheckCircle to AppColors.Primary
    "BOOKED" -> Icons.Outlined.Inbox to AppColors.Primary
    "TIME_PROPOSED", "PROPOSAL_REJECTED" -> Icons.Outlined.Schedule to AppColors.AccentInk
    "ON_THE_WAY" -> Icons.Outlined.DirectionsCar to AppColors.Primary
    "STARTED" -> Icons.Outlined.Build to AppColors.Primary
    "EXTRA_REQUESTED" -> Icons.Outlined.AddCircleOutline to AppColors.AccentInk
    "COMPLETED", "CHECK_CLOSED" -> Icons.Outlined.TaskAlt to AppColors.Primary
    "PAID" -> Icons.Outlined.Payments to AppColors.Primary
    "PLAN_RESCHEDULE_REQUESTED" -> Icons.Outlined.Schedule to AppColors.AccentInk
    "PLAN_RESCHEDULE_ACCEPTED", "PLAN_COMPLETED" -> Icons.Outlined.TaskAlt to AppColors.Primary
    "PLAN_RESCHEDULE_DECLINED" -> Icons.Outlined.Cancel to AppColors.Ember[0]
    "PLAN_STARTED" -> Icons.Outlined.Build to AppColors.Primary
    "DECLINED", "CANCELLED", "EXTRA_DECLINED" -> Icons.Outlined.Cancel to AppColors.Ember[0]
    else -> Icons.Outlined.EventRepeat to AppColors.InkSecondary
}

/** One line per update, from the reader's side: the technician's actions for a customer, the customer's for a technician. Also the text of a push. */
fun notificationText(res: Resources, n: AppNotification, forTechnician: Boolean): String {
    val who = firstName(n.name)
    val what = n.categoryName
    // Plan visits: "visit 2 of 4" of the Family plan
    if (n.type.startsWith("PLAN_")) {
        val visit = n.visitNumber ?: 0
        val total = n.visitsTotal ?: 0
        return when (n.type) {
            "PLAN_RESCHEDULE_REQUESTED" -> res.getString(R.string.notif_plan_reschedule_requested, who, visit, total, what)
            "PLAN_RESCHEDULE_ACCEPTED" -> res.getString(R.string.notif_plan_reschedule_accepted, who, visit, total)
            "PLAN_RESCHEDULE_DECLINED" -> res.getString(R.string.notif_plan_reschedule_declined, who, visit, total)
            "PLAN_STARTED" -> res.getString(R.string.notif_plan_started, who, visit, total)
            "PLAN_COMPLETED" -> res.getString(R.string.notif_plan_completed, visit, total, what)
            else -> res.getString(R.string.notif_plan_generic, what)
        }
    }
    if (forTechnician) {
        return when (n.type) {
            "BOOKED" -> res.getString(R.string.notif_t_booked, who, what)
            "CANCELLED" -> if (n.actorRole == "ADMIN") res.getString(R.string.notif_t_cancelled_admin, what) else res.getString(R.string.notif_t_cancelled, who, what)
            "PROPOSAL_ACCEPTED" -> res.getString(R.string.notif_t_proposal_accepted, who)
            "PROPOSAL_REJECTED" -> res.getString(R.string.notif_t_proposal_rejected, who)
            "EXTRA_APPROVED" -> res.getString(R.string.notif_t_extra_approved, who)
            "EXTRA_DECLINED" -> res.getString(R.string.notif_t_extra_declined, who)
            "PAID" -> res.getString(R.string.notif_t_paid, who, what)
            else -> res.getString(R.string.notif_generic, what)
        }
    }
    return when (n.type) {
        "ACCEPTED" -> res.getString(R.string.notif_c_accepted, who, what)
        "DECLINED" -> res.getString(R.string.notif_c_declined, who, what)
        "TIME_PROPOSED" -> res.getString(R.string.notif_c_time_proposed, who, what)
        "ON_THE_WAY" -> res.getString(R.string.notif_c_on_the_way, who)
        "STARTED" -> res.getString(R.string.notif_c_started, who, what)
        "EXTRA_REQUESTED" -> res.getString(R.string.notif_c_extra_requested, who)
        "COMPLETED" -> res.getString(R.string.notif_c_completed, what)
        "CHECK_CLOSED" -> res.getString(R.string.notif_c_check_closed, who)
        "CANCELLED" -> res.getString(R.string.notif_c_cancelled_admin, what)
        else -> res.getString(R.string.notif_generic, what)
    }
}

@Preview(widthDp = 360, heightDp = 600)
@Composable
private fun NotificationsPreview() {
    Column(Modifier.fillMaxSize().background(AppColors.Canvas), verticalArrangement = Arrangement.Top) {
        NotificationsContent(
            listOf(
                AppNotification("1", "EXTRA_REQUESTED", "TECHNICIAN", "2026-10-23T03:00:00.000Z", "b1", "r1", "Washing Machine", "Budi Santoso"),
                AppNotification("2", "ACCEPTED", "TECHNICIAN", "2026-10-22T03:00:00.000Z", "b2", "r2", "AC", "Budi Santoso"),
            ),
            seenBefore = "2026-10-22T12:00:00.000Z",
            forTechnician = false,
            onOpen = {},
        )
    }
}
