package com.servicescout.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HomeRepairService
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicescout.app.R
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType

/** Icon tile + title + one helpful line + next-step action. [Figma 11:216 / Patterns 11:1020] */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    iconTint: Color = AppColors.Primary,
    iconBackground: Color = AppColors.PrimarySoft,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(iconBackground),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = AppType.RowTitle, color = AppColors.InkPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(body, style = AppType.BodyMuted, textAlign = TextAlign.Center)
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(14.dp))
            PillButton(actionText, onAction, kind = ButtonKind.Secondary, size = ButtonSize.Small)
        }
    }
}

/** What happened + how to fix it + Try again. [Figma 11:224 / Patterns 11:1059] */
@Composable
fun ErrorState(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.error_generic_title),
    body: String = stringResource(R.string.error_generic_body),
) {
    EmptyState(
        icon = Icons.Rounded.WifiOff,
        title = title,
        body = body,
        modifier = modifier,
        actionText = stringResource(R.string.action_try_again),
        onAction = onRetry,
        iconTint = AppColors.Ember[0],
        iconBackground = AppColors.Ember[3],
    )
}

/** Full-area centered wrapper for empty/error states. */
@Composable
fun CenteredState(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun rememberPulseAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "skeletonAlpha",
    )
    return alpha
}

@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, height: Dp = 14.dp, widthFraction: Float = 1f) {
    Box(
        modifier
            .fillMaxWidth(widthFraction)
            .height(height)
            .clip(AppShapes.Pill)
            .background(AppColors.SurfaceSunken),
    )
}

enum class SkeletonKind { Card, Row, SphereRow }

/** Loading placeholder in the real layout's shape (no full-screen spinners). [Figma 11:255] */
@Composable
fun Skeleton(kind: SkeletonKind, modifier: Modifier = Modifier) {
    val alpha = rememberPulseAlpha()
    when (kind) {
        SkeletonKind.Card -> Column(
            modifier
                .alpha(alpha)
                .fillMaxWidth()
                .clip(AppShapes.Card)
                .background(AppColors.Surface)
                .padding(AppSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SkeletonBlock(widthFraction = 0.4f, height = 16.dp)
            SkeletonBlock(widthFraction = 0.9f)
            SkeletonBlock(widthFraction = 0.7f)
        }
        SkeletonKind.Row -> Row(
            modifier.alpha(alpha).fillMaxWidth().padding(vertical = AppSpacing.RowVertical),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(AppColors.SurfaceSunken))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBlock(widthFraction = 0.6f)
                SkeletonBlock(widthFraction = 0.35f, height = 10.dp)
            }
        }
        SkeletonKind.SphereRow -> Row(
            modifier.alpha(alpha).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.SphereGap),
        ) {
            repeat(4) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(64.dp).clip(CircleShape).background(AppColors.SurfaceSunken))
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.size(width = 44.dp, height = 10.dp).clip(AppShapes.Pill).background(AppColors.SurfaceSunken))
                }
            }
        }
    }
}

/** Loading pattern: a hero card, a sphere row and a list of cards. [Patterns 11:951] */
@Composable
fun LoadingPattern(modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = AppSpacing.ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
    ) {
        Skeleton(SkeletonKind.Card)
        Column(
            Modifier.fillMaxWidth().clip(AppShapes.Card).background(AppColors.Surface).padding(AppSpacing.CardPadding),
        ) { Skeleton(SkeletonKind.SphereRow) }
        Skeleton(SkeletonKind.Card)
        Skeleton(SkeletonKind.Card)
    }
}

/**
 * Bottom sheet over a 20% scrim for confirmations (go offline, suggest time, send booking request,
 * reject, log out). Extra content (date pills, price breakdown) goes in [content]. [Figma 11:206]
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmSheet(
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    body: String? = null,
    dismissText: String = stringResource(R.string.action_cancel),
    /** Secondary text action; defaults to dismissing the sheet. */
    onSecondary: (() -> Unit)? = null,
    /** DangerText when the secondary action is the destructive one (e.g. "Cancel booking"). */
    dismissKind: ButtonKind = ButtonKind.Text,
    confirmKind: ButtonKind = ButtonKind.Primary,
    confirmEnabled: Boolean = true,
    loading: Boolean = false,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = sheetState,
        shape = AppShapes.SheetTop,
        containerColor = AppColors.Surface,
        contentColor = AppColors.InkPrimary,
        tonalElevation = 0.dp,
        scrimColor = AppColors.InkPrimary.copy(alpha = 0.2f),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(AppShapes.Pill)
                    .background(AppColors.SurfaceTrack),
            )
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding() // sheets with text fields (review, category) stay above the keyboard
                .padding(start = AppSpacing.CardPadding, end = AppSpacing.CardPadding, bottom = 16.dp, top = 8.dp),
        ) {
            Text(
                title,
                style = AppType.Title.copy(fontSize = 20.sp, lineHeight = 26.sp),
                color = AppColors.InkPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (body != null) {
                Spacer(Modifier.height(6.dp))
                Text(body, style = AppType.BodyMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            if (content != null) {
                Spacer(Modifier.height(16.dp))
                content()
            }
            Spacer(Modifier.height(20.dp))
            PillButton(
                confirmText,
                onConfirm,
                Modifier.fillMaxWidth(),
                kind = confirmKind,
                enabled = confirmEnabled,
                loading = loading,
            )
            Spacer(Modifier.height(4.dp))
            PillButton(dismissText, onSecondary ?: onDismiss, Modifier.fillMaxWidth(), kind = dismissKind, enabled = !loading)
        }
    }
}


@Preview(showBackground = true, backgroundColor = 0xFFF1F3F1, widthDp = 360)
@Composable
private fun StatesPreview() {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        EmptyState(
            Icons.Rounded.HomeRepairService,
            "No requests yet",
            "Your repairs will show up here.",
            actionText = "Book a repair",
            onAction = {},
        )
        ErrorState(onRetry = {})
        LoadingPattern()
    }
}
