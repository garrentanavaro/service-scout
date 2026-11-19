package com.servicescout.app.ui.customer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.servicescout.app.ui.notifications.NotificationsList
import com.servicescout.app.data.remote.UserDto
import com.servicescout.app.ui.auth.AuthViewModel
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.EmptyState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.SkeletonBlock
import com.servicescout.app.ui.settings.AppearanceRow
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.notifications.notificationRoute
import com.servicescout.app.ui.theme.AppType

/** C10 Notifications: updates on bookings and plan visits, newest first. */
@Composable
fun CustomerNotificationsScreen(
    onNavigateTab: (String) -> Unit,
    onNewRequest: () -> Unit,
    onOpenRoute: (String) -> Unit = {},
) {
    CustomerShell(CustomerRoutes.NOTIFICATIONS, onNavigateTab, onNewRequest) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            TabTitle(stringResource(R.string.notifications_title))
            // Updates from the technician (and admin); tap opens the request, or My plan for a plan visit
            NotificationsList(forTechnician = false, onOpen = { n -> onOpenRoute(notificationRoute(n, forTechnician = false)) }, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun CustomerProfileScreen(
    onNavigateTab: (String) -> Unit,
    onNewRequest: () -> Unit,
    onLogout: () -> Unit,
    onEditProfile: () -> Unit = {},
    onSavedTechnicians: () -> Unit = {},
    onMaintenancePlan: () -> Unit = {},
    onHelp: () -> Unit = {},
) {
    val authViewModel: AuthViewModel = hiltViewModel()
    var user by remember { mutableStateOf<UserDto?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { authViewModel.getMe(onSuccess = { user = it }, onError = {}) }

    CustomerShell(CustomerRoutes.PROFILE, onNavigateTab, onNewRequest) {
        ProfileContent(
            user = user,
            onEditProfile = onEditProfile,
            onMyRequests = { onNavigateTab(CustomerRoutes.REQUESTS) },
            onSavedTechnicians = onSavedTechnicians,
            onMaintenancePlan = onMaintenancePlan,
            onHelp = onHelp,
            appearanceRow = { AppearanceRow() },
            onLogout = { confirmLogout = true },
        )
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

/** C11 Profile: account card, Edit profile, My requests, Saved technicians, Maintenance plan, Appearance, Help, Log out. */
@Composable
private fun ProfileContent(
    user: UserDto?,
    onEditProfile: () -> Unit,
    onMyRequests: () -> Unit,
    onLogout: () -> Unit,
    onSavedTechnicians: () -> Unit = {},
    onMaintenancePlan: () -> Unit = {},
    onHelp: () -> Unit = {},
    /** Slot so previews can leave out the Hilt-backed row. */
    appearanceRow: @Composable () -> Unit = {},
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = AppSpacing.ScreenMargin),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TabTitle(stringResource(R.string.profile_title))
        FloatingCard(Modifier.fillMaxWidth()) {
            if (user == null) {
                Box(Modifier.size(72.dp).clip(CircleShape).background(AppColors.SurfaceSunken))
                Spacer(Modifier.height(12.dp))
                SkeletonBlock(widthFraction = 0.5f, height = 20.dp)
            } else {
                AvatarSphere(user.name, size = 72.dp, photoUrl = user.avatarUrl)
                Spacer(Modifier.height(10.dp))
                Text(user.name, style = AppType.SerifName, color = AppColors.InkPrimary)
                Spacer(Modifier.height(4.dp))
                Text(user.email, style = AppType.BodyMuted)
            }
        }
        Spacer(Modifier.height(AppSpacing.CardGap))
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            MenuRow(Icons.Outlined.Edit, stringResource(R.string.edit_profile), trailing = "›", onClick = onEditProfile)
            HorizontalDivider(color = AppColors.Hairline)
            MenuRow(Icons.AutoMirrored.Outlined.ListAlt, stringResource(R.string.home_my_requests), trailing = "›", onClick = onMyRequests)
            HorizontalDivider(color = AppColors.Hairline)
            MenuRow(Icons.Outlined.FavoriteBorder, stringResource(R.string.saved_title), trailing = "›", onClick = onSavedTechnicians)
            HorizontalDivider(color = AppColors.Hairline)
            MenuRow(Icons.Outlined.EventRepeat, stringResource(R.string.maintenance_plan), trailing = "›", onClick = onMaintenancePlan)
            HorizontalDivider(color = AppColors.Hairline)
            appearanceRow()
            HorizontalDivider(color = AppColors.Hairline)
            MenuRow(Icons.AutoMirrored.Outlined.HelpOutline, stringResource(R.string.help), trailing = "›", onClick = onHelp)
            HorizontalDivider(color = AppColors.Hairline)
            MenuRow(Icons.AutoMirrored.Outlined.Logout, stringResource(R.string.log_out), tint = AppColors.Ember[0], onClick = onLogout)
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.app_footer), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkTertiary)
        Spacer(Modifier.height(AppSpacing.NavListEnd))
    }
}

@Composable
private fun TabTitle(text: String) {
    Text(
        text,
        style = AppType.Title.copy(fontSize = 20.sp),
        color = AppColors.InkPrimary,
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    trailing: String? = null,
    tint: Color = AppColors.InkPrimary,
    onClick: (() -> Unit)? = null,
) {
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
private fun ProfilePreview() {
    CustomerShell(CustomerRoutes.PROFILE, {}, {}) {
        ProfileContent(UserDto("u1", "rina.wijaya@gmail.com", "Rina Wijaya", "CUSTOMER"), {}, {}, {})
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun NotificationsPreview() {
    CustomerNotificationsScreen({}, {})
}
