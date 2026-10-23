package com.servicescout.app.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.remote.UserDto
import com.servicescout.app.ui.auth.AuthViewModel
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.settings.AppearanceRow
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.SkeletonBlock
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType

@Composable
fun AdminMoreScreen(
    onNavigateTab: (String) -> Unit,
    onReviewNext: (String) -> Unit,
    onOpenCategories: () -> Unit,
    onLogout: () -> Unit,
    onOpenUsers: () -> Unit = {},
    onOpenPricing: () -> Unit = {},
    onOpenPlans: () -> Unit = {},
) {
    val viewModel: AdminViewModel = hiltViewModel()
    val authViewModel: AuthViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    var user by remember { mutableStateOf<UserDto?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { authViewModel.getMe(onSuccess = { user = it }, onError = {}) }

    AdminShell(
        AdminRoutes.MORE, onNavigateTab, state.pending.size,
        onReviewNext = { state.pending.firstOrNull()?.let { onReviewNext(it.id) } },
    ) {
        MoreContent(user, onOpenCategories, onOpenUsers, onOpenPricing, onOpenPlans, onLogout = { confirmLogout = true }, appearanceRow = { AppearanceRow() })
    }

    if (confirmLogout) {
        ConfirmSheet(
            title = stringResource(R.string.log_out_confirm_title),
            body = stringResource(R.string.log_out_confirm_body),
            confirmText = stringResource(R.string.log_out),
            confirmKind = ButtonKind.Secondary,
            onConfirm = { confirmLogout = false; onLogout() },
            onDismiss = { confirmLogout = false },
        )
    }
}

/** AD8 More: account, Categories, Pricing rules, Subscription plans, Users, Appearance, Log out. */
@Composable
private fun MoreContent(
    user: UserDto?,
    onOpenCategories: () -> Unit,
    onOpenUsers: () -> Unit,
    onOpenPricing: () -> Unit,
    onOpenPlans: () -> Unit,
    onLogout: () -> Unit,
    /** Slot so previews can leave out the Hilt-backed row. */
    appearanceRow: @Composable () -> Unit = {},
) {
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = AppSpacing.ScreenMargin)) {
        AdminTitle(stringResource(R.string.nav_more))
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarSphere(user?.name ?: "", size = 48.dp, photoUrl = user?.avatarUrl)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    if (user == null) {
                        SkeletonBlock(widthFraction = 0.6f, height = 16.dp)
                    } else {
                        Text(user.name, style = AppType.RowTitle.copy(fontSize = 18.sp), color = AppColors.InkPrimary)
                        Text(user.email, style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
                    }
                }
                Text(
                    stringResource(R.string.admin),
                    style = AppType.Label,
                    color = AppColors.InkPrimary,
                    modifier = Modifier.clip(AppShapes.Pill).background(AppColors.SurfaceSunken).padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        Spacer(Modifier.padding(top = AppSpacing.CardGap))
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            MenuRow(Icons.Outlined.Category, stringResource(R.string.categories), "›", onClick = onOpenCategories)
            HorizontalDivider(color = AppColors.Hairline)
            MenuRow(Icons.Outlined.Sell, stringResource(R.string.pricing_rules), "›", onClick = onOpenPricing)
            HorizontalDivider(color = AppColors.Hairline)
            MenuRow(Icons.Outlined.EventRepeat, stringResource(R.string.subscription_plans), "›", onClick = onOpenPlans)
            HorizontalDivider(color = AppColors.Hairline)
            MenuRow(Icons.Outlined.Group, stringResource(R.string.users), "›", onClick = onOpenUsers)
            HorizontalDivider(color = AppColors.Hairline)
            appearanceRow()
            HorizontalDivider(color = AppColors.Hairline)
            MenuRow(Icons.AutoMirrored.Outlined.Logout, stringResource(R.string.log_out), null, tint = AppColors.Ember[0], onClick = onLogout)
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, trailing: String?, tint: Color = AppColors.InkPrimary, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = AppSpacing.RowVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, style = AppType.Body.copy(fontSize = 16.sp), color = tint, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = AppType.Label, color = AppColors.InkTertiary)
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun MorePreview() {
    AdminShell(AdminRoutes.MORE, {}, 4, {}) {
        MoreContent(UserDto("a1", "ops@servicescout.id", "Admin Ops", "ADMIN"), {}, {}, {}, {}, {})
    }
}
