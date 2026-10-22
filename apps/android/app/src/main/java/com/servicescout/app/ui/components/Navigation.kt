package com.servicescout.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.rounded.PowerSettingsNew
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.servicescout.app.R
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.theme.floatingShadow

/**
 * Fixed top bar: back circle, centered title, optional trailing action, over a CanvasTop scrim
 * so scrolled content doesn't show through. [Figma 9:34]
 */
@Composable
fun TopBar(
    title: String?,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier
            .fillMaxWidth()
            .background(AppColors.CanvasTop)
            .statusBarsPadding()
            .height(60.dp)
            .padding(horizontal = AppSpacing.ScreenMargin),
        contentAlignment = Alignment.Center,
    ) {
        if (onBack != null) {
            CircleIconButton(
                Icons.AutoMirrored.Rounded.ArrowBack,
                stringResource(R.string.action_back),
                onBack,
                modifier = Modifier.align(Alignment.CenterStart),
            )
        }
        if (title != null) {
            Text(
                title,
                style = AppType.Title,
                color = AppColors.InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 52.dp),
            )
        }
        if (trailing != null) {
            Box(Modifier.align(Alignment.CenterEnd)) { trailing() }
        }
    }
}

data class NavTab(val route: String, val icon: ImageVector, @StringRes val label: Int)

enum class FabKind { Add, Online, Offline, Loading, Review }

/**
 * 64dp squircle FAB [Figma 9:58]:
 * customer "+", technician Online (Primary) / Offline (sunken) with a label, admin "Review next" with an Accent badge.
 */
@Composable
fun CenterFab(
    kind: FabKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    badge: Int? = null,
    contentDescription: String? = label,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(dampingRatio = 0.7f, stiffness = 400f), label = "fabScale")
    val raised = kind != FabKind.Offline && !(kind == FabKind.Review && (badge ?: 0) == 0)
    val container by animateColorAsState(
        when {
            !raised -> AppColors.SurfaceSunken
            pressed -> AppColors.PrimaryPressed
            else -> AppColors.Primary
        },
        tween(200),
        label = "fabColor",
    )
    val iconTint = if (raised) AppColors.OnPrimary else AppColors.InkTertiary

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Box(
                Modifier
                    .scale(scale)
                    .then(if (raised) Modifier.floatingShadow(AppShapes.Fab) else Modifier)
                    .size(64.dp)
                    .clip(AppShapes.Fab)
                    .background(container)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = kind != FabKind.Loading,
                        role = Role.Button,
                        onClick = onClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                when (kind) {
                    FabKind.Add -> Icon(Icons.Rounded.Add, contentDescription, tint = iconTint, modifier = Modifier.size(28.dp))
                    FabKind.Online, FabKind.Offline -> Icon(
                        Icons.Rounded.PowerSettingsNew, contentDescription, tint = iconTint, modifier = Modifier.size(26.dp),
                    )
                    FabKind.Loading -> CircularProgressIndicator(Modifier.size(24.dp), color = AppColors.OnPrimary, strokeWidth = 2.dp)
                    FabKind.Review -> Icon(Icons.Outlined.Badge, contentDescription, tint = iconTint, modifier = Modifier.size(28.dp))
                }
            }
            if (badge != null && badge > 0) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 6.dp, y = (-6).dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(AppColors.Accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (badge > 99) "99+" else badge.toString(),
                        style = AppType.Micro.copy(fontWeight = FontWeight.Bold),
                        color = AppColors.SphereInk, // dark on the Accent badge in both modes
                    )
                }
            }
        }
        if (label != null && kind != FabKind.Add && kind != FabKind.Review) {
            Spacer(Modifier.height(2.dp))
            Text(label, style = AppType.Micro, color = if (raised) AppColors.Primary else AppColors.InkSecondary)
        }
    }
}

/**
 * Custom bottom nav: 4 icons (2 left, 2 right), no labels, no bar or border; content fades out
 * under it. The FAB sits centered and overlaps the nav top by 16dp. [Figma 9:251]
 */
@Composable
fun BottomNav(
    tabs: List<NavTab>,
    activeRoute: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    fab: @Composable () -> Unit,
) {
    require(tabs.size == 4) { "BottomNav expects exactly 4 tabs" }
    Box(modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(0f to Color.Transparent, 0.35f to AppColors.Canvas, 1f to AppColors.Canvas))
                .navigationBarsPadding(),
        ) {
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                NavIcon(tabs[0], tabs[0].route == activeRoute, onSelect)
                NavIcon(tabs[1], tabs[1].route == activeRoute, onSelect)
                Spacer(Modifier.width(80.dp))
                NavIcon(tabs[2], tabs[2].route == activeRoute, onSelect)
                NavIcon(tabs[3], tabs[3].route == activeRoute, onSelect)
            }
        }
        Box(Modifier.align(Alignment.TopCenter)) { fab() }
    }
}

@Composable
private fun NavIcon(tab: NavTab, active: Boolean, onSelect: (String) -> Unit) {
    val tint by animateColorAsState(if (active) AppColors.Primary else AppColors.InkTertiary, tween(150), label = "navTint")
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Tab) { if (!active) onSelect(tab.route) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(tab.icon, contentDescription = stringResource(tab.label), tint = tint, modifier = Modifier.size(24.dp))
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF1F3F1, widthDp = 360)
@Composable
private fun NavigationPreview() {
    val tabs = listOf(
        NavTab("home", Icons.Rounded.Add, R.string.nav_home),
        NavTab("requests", Icons.Rounded.Add, R.string.nav_requests),
        NavTab("notifications", Icons.Rounded.Add, R.string.nav_notifications),
        NavTab("profile", Icons.Rounded.Add, R.string.nav_profile),
    )
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        TopBar("Booking detail", onBack = {})
        BottomNav(tabs, "home", {}) { CenterFab(FabKind.Add, {}, contentDescription = "New request") }
        BottomNav(tabs, "home", {}) { CenterFab(FabKind.Online, {}, label = "Online") }
        BottomNav(tabs, "home", {}) { CenterFab(FabKind.Offline, {}, label = "Offline") }
        BottomNav(tabs, "home", {}) { CenterFab(FabKind.Review, {}, badge = 4, contentDescription = "Review next") }
    }
}
