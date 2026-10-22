package com.servicescout.app.ui.customer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.HomeRepairService
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.model.RepairRequest
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.CategorySphere
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.CircleIconButton
import com.servicescout.app.ui.components.CounterPill
import com.servicescout.app.ui.components.DisplayStatus
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.HeroRing
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PreviewData
import com.servicescout.app.ui.components.StackedCards
import com.servicescout.app.ui.components.StatusChip
import com.servicescout.app.ui.components.BrandLogo
import com.servicescout.app.ui.components.requestStatusOf
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.theme.cardShadow
import com.servicescout.app.ui.util.Formatters

@Composable
fun CustomerHomeScreen(
    onCategorySelected: (ServiceCategory) -> Unit,
    onRequestSelected: (String) -> Unit,
    onNavigateTab: (String) -> Unit,
    onNewRequest: () -> Unit,
) {
    val viewModel: CustomerHomeViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()

    // Refresh when the screen is displayed again (e.g. after booking)
    LaunchedEffect(Unit) { viewModel.load() }

    CustomerShell(CustomerRoutes.HOME, onNavigateTab, onNewRequest) {
        val hasData = state.categories.isNotEmpty() || state.myRequests.isNotEmpty()
        when {
            !hasData && state.isLoading -> Column(Modifier.fillMaxSize()) {
                HomeHeader(activeCount = 0, onNavigateTab = onNavigateTab)
                LoadingPattern()
            }
            !hasData && state.error != null -> Column(Modifier.fillMaxSize()) {
                HomeHeader(activeCount = 0, onNavigateTab = onNavigateTab)
                CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
            }
            else -> HomeContent(
                categories = state.categories,
                requests = state.myRequests,
                onCategorySelected = onCategorySelected,
                onRequestSelected = onRequestSelected,
                onNavigateTab = onNavigateTab,
            )
        }
    }
}

/** C1 Home: header, Services spheres, Active job ring + Scout tip, My requests stack. */
@Composable
private fun HomeContent(
    categories: List<ServiceCategory>,
    requests: List<RepairRequest>,
    onCategorySelected: (ServiceCategory) -> Unit,
    onRequestSelected: (String) -> Unit,
    onNavigateTab: (String) -> Unit,
) {
    val hero = pickHeroRequest(requests)
    val activeCount = requests.count { requestStatusOf(it).isActive }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        HomeHeader(activeCount, onNavigateTab)
        Column(Modifier.padding(horizontal = AppSpacing.ScreenMargin), verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap)) {
            // Services first: picking a category is the quickest way to start a request.
            if (categories.isNotEmpty()) {
                FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.home_services)) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                        categories.forEach { cat ->
                            CategorySphere(cat.name, price = cat.basePrice, onClick = { onCategorySelected(cat) })
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(AppSpacing.CardGap)) {
                ActiveJobCard(hero, Modifier.weight(1f).fillMaxHeight(), onOpen = { hero?.let { onRequestSelected(it.first.id) } })
                ScoutTipCard(hero, Modifier.weight(1f).fillMaxHeight(), onOpen = { hero?.let { onRequestSelected(it.first.id) } })
            }
            if (requests.isEmpty()) {
                FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.home_my_requests)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(AppColors.SurfaceSunken),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Outlined.HomeRepairService, null, tint = AppColors.InkSecondary) }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(stringResource(R.string.home_no_requests_title), style = AppType.RowTitle, color = AppColors.InkPrimary)
                            Text(stringResource(R.string.home_no_requests_body), style = AppType.BodyMuted)
                        }
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp).clickable { onNavigateTab(CustomerRoutes.REQUESTS) },
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(stringResource(R.string.home_my_requests), style = AppType.Title, color = AppColors.InkPrimary)
                    Text(" ›", style = AppType.Title, color = AppColors.InkTertiary)
                }
                val recent = requests.take(5)
                StackedCards(recent, expandedIndex = null, onCardClick = { onRequestSelected(recent[it].id) }) { req, _ ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(requestTitle(req), style = AppType.RowTitle, color = AppColors.InkPrimary, modifier = Modifier.weight(1f), maxLines = 1)
                        Spacer(Modifier.width(8.dp))
                        StatusChip(requestStatusOf(req))
                    }
                }
            }
            Spacer(Modifier.height(AppSpacing.NavListEnd))
        }
    }
}

@Composable
private fun HomeHeader(activeCount: Int, onNavigateTab: (String) -> Unit) {
    Box(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = AppSpacing.ScreenMargin, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircleIconButton(
            Icons.Outlined.Notifications,
            stringResource(R.string.cd_notifications),
            { onNavigateTab(CustomerRoutes.NOTIFICATIONS) },
            modifier = Modifier.align(Alignment.CenterStart),
        )
        BrandLogo(size = 44.dp)
        CounterPill(
            Icons.Outlined.Build,
            activeCount,
            contentDescription = stringResource(R.string.cd_active_bookings),
            modifier = Modifier.align(Alignment.CenterEnd),
            onClick = { onNavigateTab(CustomerRoutes.REQUESTS) },
        )
    }
}

@Composable
private fun ActiveJobCard(hero: Pair<RepairRequest, DisplayStatus>?, modifier: Modifier, onOpen: () -> Unit) {
    FloatingCard(
        modifier,
        title = stringResource(R.string.home_active_job),
        onTitleClick = if (hero != null) onOpen else null,
        onClick = if (hero != null) onOpen else null,
    ) {
        val status = hero?.second
        HeroRing(
            progress = status?.ringProgress ?: 0f,
            centerText = stringResource(R.string.ring_step, status?.step ?: 0),
            diameter = 96.dp,
        )
        Spacer(Modifier.height(10.dp))
        if (hero == null) {
            Text(stringResource(R.string.home_nothing_broken), style = AppType.RowTitle, color = AppColors.InkPrimary, textAlign = TextAlign.Center)
        } else {
            val scheduledAt = hero.first.latestBooking?.scheduledAt
            Text(Formatters.time(scheduledAt), style = AppType.ScoreXL.copy(fontSize = 34.sp, lineHeight = 38.sp), color = AppColors.HeroInk)
            Text(
                "${Formatters.date(scheduledAt)} · ${stringResource(hero.second.label)}",
                style = AppType.Micro,
                color = AppColors.InkSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ScoutTipCard(hero: Pair<RepairRequest, DisplayStatus>?, modifier: Modifier, onOpen: () -> Unit) {
    val techName = hero?.first?.technicianName
    val first = firstName(techName)
    val tip = when (hero?.second) {
        DisplayStatus.NewTimeProposed -> stringResource(R.string.tip_proposal, first)
        DisplayStatus.Scheduled -> {
            val at = hero.first.latestBooking?.scheduledAt
            stringResource(R.string.tip_scheduled, hero.first.category.name, Formatters.weekday(at), Formatters.time(at))
        }
        DisplayStatus.OnTheWay -> stringResource(R.string.tip_on_the_way, first)
        DisplayStatus.InProgress -> stringResource(R.string.tip_in_progress, first)
        DisplayStatus.AwaitingConfirmation -> stringResource(R.string.tip_awaiting, first)
        else -> stringResource(R.string.tip_default)
    }
    Column(
        modifier
            .cardShadow(AppShapes.Card)
            .clip(AppShapes.Card)
            .background(AppColors.AccentSoft)
            .then(if (hero != null) Modifier.clickable(onClick = onOpen) else Modifier)
            .padding(AppSpacing.CardPadding),
    ) {
        Row(Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.home_scout_tip), style = AppType.Title, color = AppColors.AccentInk)
            Text(" ›", style = AppType.Title, color = AppColors.AccentInk)
        }
        Spacer(Modifier.height(12.dp))
        Text(tip, style = AppType.SerifHeadline, color = AppColors.AccentInk)
        if (techName != null && hero.second != DisplayStatus.AwaitingConfirmation) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarSphere(techName, size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    techName,
                    style = AppType.Label,
                    color = AppColors.AccentInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun HomeActivePreview() {
    CustomerShell(CustomerRoutes.HOME, {}, {}) {
        HomeContent(PreviewData.categories, PreviewData.requests, {}, {}, {})
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun HomeFirstTimePreview() {
    CustomerShell(CustomerRoutes.HOME, {}, {}) {
        HomeContent(PreviewData.categories, emptyList(), {}, {}, {})
    }
}
