package com.servicescout.app.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Radii from CLAUDE_CODE_UI_HANDOFF.md §3.4. A child's radius is always smaller than its parent's. */
object AppShapes {
    val CardXL = RoundedCornerShape(32.dp)
    val SheetTop = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    val Card = RoundedCornerShape(28.dp)
    val Fab = RoundedCornerShape(24.dp)
    val Inner = RoundedCornerShape(20.dp)
    val Pill = CircleShape
}

/** Spacing (4dp grid) from CLAUDE_CODE_UI_HANDOFF.md §3.4. */
object AppSpacing {
    val ScreenMargin = 16.dp
    val CardGap = 12.dp
    val CardPadding = 20.dp
    val HeroPadding = 24.dp
    /** Roomier cards where a screen stacks several of them (C9 Booking detail). */
    val CardPaddingRoomy = 24.dp
    val RowVertical = 14.dp
    val SphereGap = 10.dp
    val NavSafeSpace = 96.dp
    val NavListEnd = 120.dp
}

val AppMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = AppShapes.Inner,
    medium = AppShapes.Inner,
    large = AppShapes.Card,
    extraLarge = AppShapes.CardXL,
)

/*
 * Soft shadows. Colored ambient/spot shadows only render on API 28+;
 * below that Android draws a neutral shadow of the same elevation, which is an acceptable fallback.
 */
fun Modifier.cardShadow(shape: Shape = AppShapes.Card) = shadow(
    elevation = 12.dp, shape = shape, clip = false,
    ambientColor = AppColors.ShadowCard, spotColor = AppColors.ShadowCard,
)

fun Modifier.floatingShadow(shape: Shape = AppShapes.Pill) = shadow(
    elevation = 10.dp, shape = shape, clip = false,
    ambientColor = AppColors.ShadowFloating, spotColor = AppColors.ShadowFloating,
)

fun Modifier.segmentShadow(shape: Shape = AppShapes.Pill) = shadow(
    elevation = 3.dp, shape = shape, clip = false,
    ambientColor = AppColors.ShadowSegment, spotColor = AppColors.ShadowSegment,
)
