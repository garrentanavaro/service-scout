package com.servicescout.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.theme.cardShadow
import com.servicescout.app.ui.theme.floatingShadow

enum class ButtonKind { Primary, Secondary, Text, DangerText }
enum class ButtonSize(val height: Dp) { Large(56.dp), Small(36.dp) }

/**
 * Pill button [Figma 7:56]. Max one Primary per screen; the FAB counts as one.
 */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    size: ButtonSize = ButtonSize.Large,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, tween(120), label = "btnScale")
    val active = enabled && !loading

    val container = when {
        kind == ButtonKind.Primary && !enabled -> AppColors.SurfaceTrack
        kind == ButtonKind.Primary && pressed -> AppColors.PrimaryPressed
        kind == ButtonKind.Primary -> AppColors.Primary
        kind == ButtonKind.Secondary && !enabled -> AppColors.SurfaceSunken.copy(alpha = 0.6f)
        kind == ButtonKind.Secondary -> if (pressed) AppColors.SurfaceTrack else AppColors.SurfaceSunken
        else -> Color.Transparent
    }
    val content = when {
        !enabled -> AppColors.InkTertiary
        kind == ButtonKind.Primary -> AppColors.OnPrimary
        kind == ButtonKind.Secondary -> AppColors.InkPrimary
        kind == ButtonKind.Text -> AppColors.Primary
        else -> AppColors.Ember[0]
    }
    val textStyle = if (size == ButtonSize.Large) AppType.Title else AppType.Label.copy(fontWeight = FontWeight.SemiBold)
    val shadow = kind == ButtonKind.Primary && size == ButtonSize.Large && enabled

    Box(
        modifier
            .scale(scale)
            .then(if (shadow) Modifier.floatingShadow(AppShapes.Pill) else Modifier)
            .height(size.height)
            .clip(AppShapes.Pill)
            .background(container)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = active,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = if (size == ButtonSize.Large) 24.dp else 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(if (size == ButtonSize.Large) 22.dp else 16.dp),
                color = content,
                strokeWidth = 2.dp,
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (leadingIcon != null) {
                    Icon(leadingIcon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(text, style = textStyle, color = content, maxLines = 1)
            }
        }
    }
}

enum class CircleSurface { Sunken, Raised }

/** 40dp circle with a 20dp icon: close, back, bell, call. [Figma 7:61] */
@Composable
fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    surface: CircleSurface = CircleSurface.Sunken,
    enabled: Boolean = true,
    tint: Color = AppColors.InkPrimary,
    size: Dp = 40.dp,
) {
    Box(
        modifier
            .then(if (surface == CircleSurface.Raised) Modifier.cardShadow(CircleShape) else Modifier)
            .size(size)
            .clip(CircleShape)
            .background(if (surface == CircleSurface.Raised) AppColors.Surface else AppColors.SurfaceSunken)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else AppColors.InkTertiary,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Fixed bottom panel with a vertical fade from transparent to Canvas, so scrolling content
 * dissolves under it. Hosts a PrimaryCta or a group of action buttons. [Figma 11:540]
 */
@Composable
fun BottomActionPanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, AppColors.Canvas, AppColors.Canvas)))
            .navigationBarsPadding()
            .padding(start = AppSpacing.ScreenMargin, end = AppSpacing.ScreenMargin, top = 32.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** Bottom-pinned 56dp primary button on the fade panel. */
@Composable
fun PrimaryCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    BottomActionPanel(modifier) {
        PillButton(text, onClick, Modifier.fillMaxWidth(), enabled = enabled, loading = loading)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF1F3F1, widthDp = 360)
@Composable
private fun ButtonsPreview() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PillButton("Choose a time", {}, Modifier.fillMaxWidth())
        PillButton("Send request", {}, Modifier.fillMaxWidth(), loading = true)
        PillButton("Choose a time", {}, Modifier.fillMaxWidth(), enabled = false)
        PillButton("Propose time", {}, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Book", {}, size = ButtonSize.Small)
            PillButton("Book", {}, kind = ButtonKind.Secondary, size = ButtonSize.Small, leadingIcon = Icons.Rounded.Add)
            PillButton("Decline", {}, kind = ButtonKind.DangerText, size = ButtonSize.Small)
            PillButton("Skip", {}, kind = ButtonKind.Text, size = ButtonSize.Small)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", {})
            CircleIconButton(Icons.Rounded.Close, "Close", {}, surface = CircleSurface.Raised)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF1F3F1, widthDp = 360)
@Composable
private fun PrimaryCtaPreview() {
    PrimaryCta("Choose a time", {})
}
