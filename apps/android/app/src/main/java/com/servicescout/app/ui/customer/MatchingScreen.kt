package com.servicescout.app.ui.customer

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.model.TechnicianMatch
import com.servicescout.app.data.repository.RemoteConfig
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.CircleIconButton
import com.servicescout.app.ui.components.EmptyState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FavoriteHeart
import com.servicescout.app.ui.components.FilterPill
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.HeroRing
import com.servicescout.app.ui.components.MetaChip
import com.servicescout.app.ui.components.MetaType
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.PreviewData
import com.servicescout.app.ui.components.ProcessingScreen
import com.servicescout.app.ui.components.TechnicianBadges
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.notifications.rememberNotificationPermission
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters
import kotlinx.coroutines.delay

/** C3 stays up at least this long so the "we're handling it" moment is readable. */
private const val PROCESSING_MIN_MS = 1_500L

@Composable
fun MatchingScreen(
    requestId: String,
    onBack: () -> Unit,
    onTechnicianSelected: (TechnicianMatch) -> Unit,
    /** Opened from a "technician is free" alert: that technician may be outside the normal radius. */
    startWidened: Boolean = false,
) {
    val viewModel: MatchingViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val request by viewModel.request.collectAsState()
    var minElapsed by remember { mutableStateOf(false) }

    val notifyMe by viewModel.notifyMe.collectAsState()
    val askToNotify = rememberNotificationPermission { granted ->
        if (granted) viewModel.watchRequest(requestId) else viewModel.notificationsBlocked()
    }

    LaunchedEffect(requestId) { viewModel.loadMatches(requestId, widen = startWidened) }
    LaunchedEffect(Unit) {
        delay(PROCESSING_MIN_MS)
        minElapsed = true
    }

    val processing = state is MatchingState.Loading || !minElapsed
    Crossfade(targetState = processing, animationSpec = tween(400), label = "matching") { isProcessing ->
        if (isProcessing) {
            ProcessingScreen(stringResource(R.string.matching_status), request?.description)
        } else {
            when (val s = state) {
                is MatchingState.Success -> MatchesContent(
                    s.matches, onBack, onTechnicianSelected,
                    onRetry = { viewModel.loadMatches(requestId, widen = s.widened) },
                    widened = s.widened,
                    onWiden = { viewModel.loadMatches(requestId, widen = true) },
                    onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                    categoryName = request?.category?.name,
                    notifyMe = notifyMe.takeIf { viewModel.canNotify },
                    onNotifyMe = askToNotify,
                )
                is MatchingState.Error -> MatchesFrame(onBack) {
                    CenteredState(Modifier.weight(1f)) {
                        ErrorState(onRetry = { viewModel.loadMatches(requestId, widen = startWidened) }, title = stringResource(R.string.matches_error_title))
                    }
                }
                MatchingState.Loading -> Unit
            }
        }
    }
}

@Composable
private fun MatchesFrame(
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().canvasBackground().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = AppSpacing.ScreenMargin, end = AppSpacing.ScreenMargin, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), onBack)
            Spacer(Modifier.weight(1f))
            trailing?.invoke()
        }
        content()
    }
}

/**
 * C4 Matches: up to 3, best-rated first. The first is a hero card with a rating ring and the Primary "Book".
 * Filter & sort narrows or reorders them on the phone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MatchesContent(
    matches: List<TechnicianMatch>,
    onBack: () -> Unit,
    onSelect: (TechnicianMatch) -> Unit,
    onRetry: () -> Unit,
    onToggleFavorite: (TechnicianMatch) -> Unit = {},
    categoryName: String? = null,
    initialFilters: MatchFilters = MatchFilters(),
    widened: Boolean = false,
    onWiden: () -> Unit = {},
    notifyMe: NotifyMeState? = null,
    onNotifyMe: () -> Unit = {},
) {
    var filters by remember { mutableStateOf(initialFilters) }
    var showFilters by remember { mutableStateOf(false) }
    val shown = filters.apply(matches)

    MatchesFrame(
        onBack,
        trailing = if (matches.isEmpty()) null else {
            {
                PillButton(
                    stringResource(if (filters.isDefault) R.string.filter_and_sort else R.string.filters),
                    { showFilters = true },
                    kind = ButtonKind.Secondary,
                    size = ButtonSize.Small,
                )
            }
        },
    ) {
        if (matches.isEmpty()) {
            NoTechniciansNearby(categoryName, widened, onWiden, onRetry, notifyMe, onNotifyMe, Modifier.weight(1f))
            return@MatchesFrame
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.ScreenMargin)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
        ) {
            Spacer(Modifier.height(8.dp))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    when {
                        !filters.isDefault -> pluralStringResource(R.plurals.technicians_match, shown.size, shown.size)
                        else -> pluralStringResource(R.plurals.matches_title, matches.size, matches.size)
                    },
                    style = AppType.Title.copy(fontSize = 24.sp, lineHeight = 30.sp),
                    color = AppColors.InkPrimary,
                )
                if (filters.isDefault) {
                    // The API lists saved technicians first; say so when one is in the list
                    val subtitle = if (matches.any { it.isFavorite }) R.string.matches_subtitle_saved else R.string.matches_subtitle
                    Text(stringResource(subtitle), style = AppType.SerifHeadline.copy(fontSize = 19.sp), color = AppColors.InkSecondary)
                } else {
                    Text(filterSummary(filters), style = AppType.BodyMuted, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        filterChips(filters).forEach { FilterPill(it, selected = true, onClick = { showFilters = true }) }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            if (shown.isEmpty()) {
                EmptyState(
                    Icons.Outlined.PersonSearch,
                    stringResource(R.string.filtered_empty_title),
                    stringResource(R.string.filtered_empty_body),
                    actionText = stringResource(R.string.reset_filters),
                    onAction = { filters = MatchFilters() },
                )
            } else {
                HeroMatchCard(shown.first(), onClick = { onSelect(shown.first()) }, onToggleFavorite = { onToggleFavorite(shown.first()) })
                shown.drop(1).forEach { tech -> MatchCard(tech, onClick = { onSelect(tech) }, onToggleFavorite = { onToggleFavorite(tech) }) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showFilters) {
        MatchFilterSheet(
            matches = matches,
            initial = filters,
            onApply = { filters = it; showFilters = false },
            onDismiss = { showFilters = false },
        )
    }
}

/**
 * C4 No technicians found. First the normal radius: tips and "Widen to 25 km". After widening,
 * nothing more to try here, so only "Try again".
 */
@Composable
private fun NoTechniciansNearby(
    categoryName: String?,
    widened: Boolean,
    onWiden: () -> Unit,
    onRetry: () -> Unit,
    /** Null when this build can't send push. */
    notifyMe: NotifyMeState?,
    onNotifyMe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val wideKm = RemoteConfig.current.widenRadiusKm
    val service = categoryName ?: stringResource(R.string.matches_empty_this_service)
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin).navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(32.dp))
        Box(Modifier.size(88.dp).clip(CircleShape).background(AppColors.SurfaceSunken), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.PersonSearch, null, tint = AppColors.InkSecondary, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(
            if (widened) stringResource(R.string.matches_empty_widened_title, wideKm) else stringResource(R.string.matches_empty_title),
            style = AppType.SerifHeadline.copy(fontSize = 26.sp, lineHeight = 32.sp),
            color = AppColors.InkPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            if (widened) stringResource(R.string.matches_empty_widened_body, service, wideKm) else stringResource(R.string.matches_empty_body_category, service),
            style = AppType.BodyMuted.copy(fontSize = 15.sp, lineHeight = 22.sp),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        if (!widened) {
            FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.matches_empty_tips_title), horizontalAlignment = Alignment.Start) {
                TipRow(Icons.Outlined.OpenWith, stringResource(R.string.matches_tip_widen), stringResource(R.string.matches_tip_widen_body, wideKm))
                TipRow(Icons.Outlined.Schedule, stringResource(R.string.matches_tip_later), stringResource(R.string.matches_tip_later_body))
                if (notifyMe != null) {
                    TipRow(Icons.Outlined.NotificationsActive, stringResource(R.string.matches_tip_notify), stringResource(R.string.matches_tip_notify_body))
                }
            }
            Spacer(Modifier.height(16.dp))
            PillButton(stringResource(R.string.matches_widen, wideKm), onWiden, Modifier.fillMaxWidth())
        } else {
            PillButton(stringResource(R.string.action_try_again), onRetry, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
        }
        if (notifyMe != null) {
            Spacer(Modifier.height(8.dp))
            NotifyMeAction(notifyMe, onNotifyMe)
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** "Notify me when one is free", then what became of it. */
@Composable
private fun NotifyMeAction(state: NotifyMeState, onClick: () -> Unit) {
    if (state == NotifyMeState.On) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CheckCircle, null, tint = AppColors.Primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.matches_notify_on), style = AppType.RowTitle, color = AppColors.Primary)
        }
        return
    }
    PillButton(stringResource(R.string.matches_notify_me), onClick, Modifier.fillMaxWidth(), kind = ButtonKind.Text, enabled = state != NotifyMeState.Sending)
    val problem = when (state) {
        NotifyMeState.Failed -> R.string.matches_notify_failed
        NotifyMeState.Blocked -> R.string.matches_notify_blocked
        else -> null
    }
    problem?.let { Text(stringResource(it), style = AppType.BodyMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
}

@Composable
private fun TipRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = AppColors.Primary, modifier = Modifier.padding(top = 2.dp).size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = AppType.RowTitle, color = AppColors.InkPrimary)
            Text(body, style = AppType.BodyMuted)
        }
    }
}

/** Rating, distance and price, with the save heart at the end of the row. */
@Composable
private fun MetaRow(tech: TechnicianMatch, onToggleFavorite: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            MetaChip(MetaType.Rating, "${Formatters.rating(tech.rating)} (${tech.totalReviews})")
            MetaChip(MetaType.Distance, Formatters.distance(tech.distanceKm))
            MetaChip(MetaType.Price, Formatters.rupiahCompact(tech.basePrice))
        }
        FavoriteHeart(tech.isFavorite, onToggleFavorite, Modifier.offset(x = 8.dp))
    }
}

private fun TechnicianMatch.subtitle(): String = bio?.takeIf { it.isNotBlank() } ?: serviceCategories.joinToString(" · ")

@Composable
private fun HeroMatchCard(tech: TechnicianMatch, onClick: () -> Unit, onToggleFavorite: () -> Unit) {
    FloatingCard(Modifier.fillMaxWidth(), onClick = onClick, horizontalAlignment = Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HeroRing((tech.rating / 5.0).toFloat(), Formatters.rating(tech.rating), diameter = 84.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                if (tech.isFavorite || tech.isCertified || tech.isPromoted) {
                    TechnicianBadges(tech.isFavorite, tech.isCertified, tech.isPromoted, verified = tech.isVerified)
                    Spacer(Modifier.height(4.dp))
                }
                Text(tech.name, style = AppType.RowTitle, color = AppColors.InkPrimary)
                Text(tech.subtitle(), style = AppType.BodyMuted, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(12.dp))
        MetaRow(tech, onToggleFavorite)
        Spacer(Modifier.height(14.dp))
        PillButton(stringResource(R.string.action_book), onClick, Modifier.fillMaxWidth(), size = ButtonSize.Small)
    }
}

@Composable
private fun MatchCard(tech: TechnicianMatch, onClick: () -> Unit, onToggleFavorite: () -> Unit) {
    FloatingCard(Modifier.fillMaxWidth(), onClick = onClick, horizontalAlignment = Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarSphere(tech.name, size = 48.dp, photoUrl = tech.avatarUrl)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                if (tech.isCertified || tech.isPromoted) {
                    TechnicianBadges(saved = false, tech.isCertified, tech.isPromoted, verified = tech.isVerified)
                    Spacer(Modifier.height(4.dp))
                }
                Text(tech.name, style = AppType.RowTitle, color = AppColors.InkPrimary)
                Text(tech.subtitle(), style = AppType.BodyMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            PillButton(stringResource(R.string.action_book), onClick, kind = ButtonKind.Secondary, size = ButtonSize.Small)
        }
        Spacer(Modifier.height(12.dp))
        MetaRow(tech, onToggleFavorite)
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun MatchesPreview() {
    MatchesContent(PreviewData.matches, {}, {}, {})
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun MatchesFilteredPreview() {
    MatchesContent(PreviewData.matches, {}, {}, {}, initialFilters = MatchFilters(sort = MatchSort.Closest, maxKm = 5, minRating = 4.5))
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun MatchesEmptyPreview() {
    MatchesContent(emptyList(), {}, {}, {}, categoryName = "AC")
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ProcessingPreview() {
    ProcessingScreen("Finding technicians near you…", PreviewData.requestText)
}
