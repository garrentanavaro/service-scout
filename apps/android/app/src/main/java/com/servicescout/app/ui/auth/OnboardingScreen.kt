package com.servicescout.app.ui.auth

import androidx.annotation.StringRes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.servicescout.app.R
import com.servicescout.app.data.model.TechnicianMatch
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.CategorySphere
import com.servicescout.app.ui.components.DisplayStatus
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.HeroRing
import com.servicescout.app.ui.components.MetaChip
import com.servicescout.app.ui.components.MetaType
import com.servicescout.app.ui.components.PageDots
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.PreviewData
import com.servicescout.app.ui.components.PrimaryCta
import com.servicescout.app.ui.components.StackedCards
import com.servicescout.app.ui.components.StatusChip
import com.servicescout.app.ui.components.ambientGlow
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters
import com.servicescout.app.ui.util.Motion
import kotlinx.coroutines.launch

private data class OnboardingPage(@StringRes val title: Int, @StringRes val body: Int, val illustration: @Composable () -> Unit)

private val pages = listOf(
    OnboardingPage(R.string.onb1_title, R.string.onb1_body) { DescribeIllustration() },
    OnboardingPage(R.string.onb2_title, R.string.onb2_body) { CompareIllustration() },
    OnboardingPage(R.string.onb3_title, R.string.onb3_body) { BookIllustration() },
)

@Composable
fun OnboardingScreen(
    viewModel: AuthViewModel,
    onFinishOnboarding: () -> Unit
) {
    OnboardingContent(onFinish = {
        viewModel.setOnboardingDone()
        onFinishOnboarding()
    })
}

/** A2 Onboarding: 3-page pager, Skip on pages 1–2, illustrations built from real components. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OnboardingContent(onFinish: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val isLast = pagerState.currentPage == pages.lastIndex

    Column(Modifier.fillMaxSize().ambientGlow()) {
        Box(
            Modifier.fillMaxWidth().statusBarsPadding().height(56.dp).padding(horizontal = AppSpacing.ScreenMargin),
            contentAlignment = Alignment.CenterEnd,
        ) {
            if (!isLast) {
                PillButton(stringResource(R.string.onb_skip), onFinish, kind = ButtonKind.Text, size = ButtonSize.Small)
            }
        }
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { index ->
            val page = pages[index]
            Column(
                Modifier.fillMaxSize().padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { page.illustration() }
                Text(
                    stringResource(page.title),
                    style = AppType.SerifDisplay,
                    color = AppColors.InkPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                Text(stringResource(page.body), style = AppType.BodyMuted, textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
            }
        }
        PageDots(count = pages.size, selected = pagerState.currentPage, modifier = Modifier.align(Alignment.CenterHorizontally))
        PrimaryCta(
            text = stringResource(if (isLast) R.string.onb_get_started else R.string.onb_next),
            onClick = {
                if (isLast) onFinish()
                else scope.launch {
                    pagerState.animateScrollToPage(pagerState.currentPage + 1, animationSpec = tween(350, easing = Motion.Standard))
                }
            },
        )
    }
}

@Composable
private fun DescribeIllustration() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CategorySphere(PreviewData.ac.name, selected = true)
            CategorySphere(PreviewData.washer.name)
            CategorySphere(PreviewData.fridge.name)
        }
        Spacer(Modifier.height(16.dp))
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            Text("“${stringResource(R.string.onb1_quote)}”", style = AppType.Title, color = AppColors.InkPrimary)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IllustrationChip(Icons.Outlined.PhotoCamera, R.string.onb_photo)
                Spacer(Modifier.width(8.dp))
                IllustrationChip(Icons.Outlined.LocationOn, R.string.onb_location)
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(AppColors.PrimarySoft),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, null, tint = AppColors.Primary, modifier = Modifier.size(18.dp)) }
            }
        }
    }
}

@Composable
private fun IllustrationChip(icon: ImageVector, @StringRes label: Int) {
    Row(
        Modifier.clip(AppShapes.Pill).background(AppColors.SurfaceSunken).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = AppColors.InkPrimary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(label), style = AppType.Label, color = AppColors.InkPrimary)
    }
}

@Composable
private fun CompareIllustration() {
    StackedCards(
        items = PreviewData.matches,
        expandedIndex = null,
        onCardClick = {},
        modifier = Modifier.fillMaxWidth(),
    ) { tech: TechnicianMatch, _ ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarSphere(tech.name, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(tech.name, style = AppType.RowTitle, color = AppColors.InkPrimary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Verified, null, tint = AppColors.Primary, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.verified_technician), style = AppType.Micro, color = AppColors.Primary)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetaChip(MetaType.Rating, "${Formatters.rating(tech.rating)} (${tech.totalReviews})")
            MetaChip(MetaType.Distance, Formatters.distance(tech.distanceKm))
            MetaChip(MetaType.Price, Formatters.rupiahCompact(tech.basePrice))
        }
    }
}

@Composable
private fun BookIllustration() {
    FloatingCard(Modifier.fillMaxWidth()) {
        StatusChip(DisplayStatus.Scheduled)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            HeroRing(DisplayStatus.Scheduled.ringProgress, "3/5", diameter = 104.dp)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(stringResource(R.string.onb3_time), style = AppType.ScoreXL, color = AppColors.HeroInk)
                Text(stringResource(R.string.onb3_date), style = AppType.Title, color = AppColors.InkPrimary)
                Text(stringResource(R.string.onb3_confirmed), style = AppType.Micro, color = AppColors.InkSecondary)
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun OnboardingPreview() {
    OnboardingContent(onFinish = {})
}
