package com.servicescout.app.ui.customer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.servicescout.app.data.model.SavedTechnician
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.CircleIconButton
import com.servicescout.app.ui.components.EmptyState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.CertifiedPill
import com.servicescout.app.ui.components.FavoriteHeart
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.MetaChip
import com.servicescout.app.ui.components.MetaType
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.Skeleton
import com.servicescout.app.ui.components.SkeletonKind
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters

/**
 * C16 Saved technicians (Profile → Saved technicians). Tapping a card opens their profile;
 * Book starts a new request, where saved technicians come back first.
 */
@Composable
fun SavedTechniciansScreen(
    onBack: () -> Unit,
    onOpenTechnician: (SavedTechnician) -> Unit,
    onBook: () -> Unit,
) {
    val viewModel: SavedTechniciansViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val toast = rememberToastState()
    val removedMessage = stringResource(R.string.favorite_removed_toast)

    // Reload when coming back from a profile, where the heart may have changed
    LaunchedEffect(Unit) { viewModel.load() }

    SavedTechniciansContent(
        state = state,
        onBack = onBack,
        onRetry = viewModel::load,
        onOpen = onOpenTechnician,
        onBook = onBook,
        onRemove = { viewModel.remove(it); toast.show(removedMessage) },
        toastHost = { ToastHost(toast, it) },
    )
}

@Composable
private fun SavedTechniciansContent(
    state: SavedTechniciansState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpen: (SavedTechnician) -> Unit,
    onBook: () -> Unit,
    onRemove: (SavedTechnician) -> Unit,
    toastHost: @Composable (Modifier) -> Unit = {},
) {
    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.padding(start = AppSpacing.ScreenMargin, top = 12.dp)) {
                CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), onBack)
            }
            when (state) {
                SavedTechniciansState.Loading -> Column(
                    Modifier.padding(AppSpacing.ScreenMargin),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
                ) {
                    Header()
                    Skeleton(SkeletonKind.Card)
                    Skeleton(SkeletonKind.Card)
                }
                SavedTechniciansState.Error -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = onRetry) }
                is SavedTechniciansState.Success -> if (state.technicians.isEmpty()) {
                    CenteredState(Modifier.weight(1f)) {
                        EmptyState(
                            Icons.Rounded.FavoriteBorder,
                            stringResource(R.string.saved_empty_title),
                            stringResource(R.string.saved_empty_body),
                            iconTint = AppColors.Heat,
                            iconBackground = AppColors.Ember[3],
                        )
                    }
                } else {
                    Column(
                        Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = AppSpacing.ScreenMargin)
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
                    ) {
                        Spacer(Modifier.height(8.dp))
                        Header()
                        Spacer(Modifier.height(4.dp))
                        state.technicians.forEach { tech ->
                            SavedTechnicianCard(tech, onOpen = { onOpen(tech) }, onBook = onBook, onRemove = { onRemove(tech) })
                        }
                        Text(
                            stringResource(R.string.saved_hint),
                            style = AppType.BodyMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
        toastHost(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))
    }
}

@Composable
private fun Header() {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.saved_title), style = AppType.Title.copy(fontSize = 24.sp, lineHeight = 30.sp), color = AppColors.InkPrimary)
        Text(
            stringResource(R.string.saved_subtitle),
            style = AppType.SerifHeadline.copy(fontSize = 19.sp),
            color = AppColors.InkSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SavedTechnicianCard(tech: SavedTechnician, onOpen: () -> Unit, onBook: () -> Unit, onRemove: () -> Unit) {
    FloatingCard(Modifier.fillMaxWidth(), onClick = onOpen, horizontalAlignment = Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarSphere(tech.name, size = 48.dp, photoUrl = tech.avatarUrl)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                if (tech.isCertified) {
                    CertifiedPill()
                    Spacer(Modifier.height(4.dp))
                }
                Text(tech.name, style = AppType.RowTitle, color = AppColors.InkPrimary)
                Text(savedSubtitle(tech), style = AppType.BodyMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            PillButton(stringResource(R.string.action_book), onBook, kind = ButtonKind.Secondary, size = ButtonSize.Small)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                MetaChip(MetaType.Rating, "${Formatters.rating(tech.rating)} (${tech.totalReviews})")
                MetaChip(MetaType.Price, Formatters.rupiahCompact(tech.basePrice))
            }
            FavoriteHeart(saved = true, onToggle = onRemove, modifier = Modifier.offset(x = 8.dp))
        }
    }
}

/** "AC · Washing machine · booked 2× with you". */
@Composable
private fun savedSubtitle(tech: SavedTechnician): String {
    val parts = mutableListOf<String>()
    if (tech.serviceCategories.isNotEmpty()) parts += tech.serviceCategories.take(2).joinToString(" · ")
    when {
        tech.completedWithYou == 1 -> parts += stringResource(R.string.saved_booked_one)
        tech.completedWithYou > 1 -> parts += stringResource(R.string.saved_booked_many, tech.completedWithYou)
    }
    return parts.joinToString(" · ").ifEmpty { tech.bio.orEmpty() }
}

private val previewSaved = listOf(
    SavedTechnician("t1", "u1", "Budi Santoso", null, 4.8, 25, 150_000.0, true, listOf("AC", "Washing Machine"), 2, "2026-10-20T10:00:00Z"),
    SavedTechnician("t2", "u2", "Andi Pratama", null, 4.6, 18, 140_000.0, true, listOf("AC", "Refrigerator"), 1, "2026-10-18T10:00:00Z"),
)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun SavedTechniciansPreview() {
    SavedTechniciansContent(SavedTechniciansState.Success(previewSaved), {}, {}, {}, {}, {})
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun SavedTechniciansEmptyPreview() {
    SavedTechniciansContent(SavedTechniciansState.Success(emptyList()), {}, {}, {}, {}, {})
}
