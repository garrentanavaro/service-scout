package com.servicescout.app.ui.customer

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.PersonSearch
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.model.TechnicianMatch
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
    onTechnicianSelected: (TechnicianMatch) -> Unit
) {
    val viewModel: MatchingViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val request by viewModel.request.collectAsState()
    var minElapsed by remember { mutableStateOf(false) }

    LaunchedEffect(requestId) { viewModel.loadMatches(requestId) }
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
                    onRetry = { viewModel.loadMatches(requestId) },
                    onToggleFavorite = { viewModel.toggleFavorite(it.id) },
                    categoryName = request?.category?.name,
                )
                is MatchingState.Error -> MatchesFrame(onBack) {
                    CenteredState(Modifier.weight(1f)) {
                        ErrorState(onRetry = { viewModel.loadMatches(requestId) }, title = stringResource(R.string.matches_error_title))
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
            CenteredState(Modifier.weight(1f)) {
                EmptyState(
                    Icons.Outlined.PersonSearch,
                    stringResource(R.string.matches_empty_title),
                    categoryName?.let { stringResource(R.string.matches_empty_body_category, it) } ?: stringResource(R.string.matches_empty_body),
                    actionText = stringResource(R.string.action_try_again),
                    onAction = onRetry,
                )
            }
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
                        !filters.isDefault && shown.size == 1 -> stringResource(R.string.technicians_match_one)
                        !filters.isDefault -> stringResource(R.string.technicians_match_many, shown.size)
                        matches.size == 1 -> stringResource(R.string.matches_title_one)
                        else -> stringResource(R.string.matches_title_many, matches.size)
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
                    TechnicianBadges(tech.isFavorite, tech.isCertified, tech.isPromoted)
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
            AvatarSphere(tech.name, size = 48.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                if (tech.isCertified || tech.isPromoted) {
                    TechnicianBadges(saved = false, tech.isCertified, tech.isPromoted)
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
