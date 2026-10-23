package com.servicescout.app.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicescout.app.R
import com.servicescout.app.ui.util.relativeAgo
import com.servicescout.app.data.repository.AdminTechnician
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.BottomNav
import com.servicescout.app.ui.components.CenterFab
import com.servicescout.app.ui.components.FabKind
import com.servicescout.app.ui.components.MetaChip
import com.servicescout.app.ui.components.MetaType
import com.servicescout.app.ui.components.NavTab
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastState
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters

/** Admin routes; only admin_home existed before the redesign. */
object AdminRoutes {
    const val HOME = "admin_home"
    const val TECHNICIANS = "admin_technicians"
    const val TECHNICIAN = "admin_technician" // + "/{id}"
    const val BOOKINGS = "admin_bookings"
    const val BOOKING = "admin_booking" // + "/{id}"
    const val CATEGORIES = "admin_categories"
    const val PRICING = "admin_pricing"
    const val PLANS = "admin_plans"
    const val USERS = "admin_users"
    const val USER = "admin_user" // + "/{id}"
    const val MORE = "admin_more"
}

val adminTabs = listOf(
    NavTab(AdminRoutes.HOME, Icons.Outlined.Dashboard, R.string.nav_dashboard),
    NavTab(AdminRoutes.TECHNICIANS, Icons.Outlined.Badge, R.string.nav_technicians),
    NavTab(AdminRoutes.BOOKINGS, Icons.AutoMirrored.Outlined.ReceiptLong, R.string.nav_bookings),
    NavTab(AdminRoutes.MORE, Icons.Outlined.MoreHoriz, R.string.nav_more),
)

/** Canvas + bottom nav with the "Review next" FAB (badge = technicians waiting). */
@Composable
fun AdminShell(
    activeRoute: String,
    onNavigateTab: (String) -> Unit,
    pendingCount: Int,
    onReviewNext: () -> Unit,
    toastState: ToastState = rememberToastState(),
    content: @Composable BoxScope.() -> Unit,
) {
    val caughtUp = stringResource(R.string.toast_all_caught_up)
    Box(Modifier.fillMaxSize().canvasBackground()) {
        content()
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
        BottomNav(adminTabs, activeRoute, onNavigateTab, Modifier.align(Alignment.BottomCenter)) {
            CenterFab(
                FabKind.Review,
                onClick = { if (pendingCount > 0) onReviewNext() else toastState.show(caughtUp) },
                badge = pendingCount,
                contentDescription = stringResource(R.string.fab_review_next),
            )
        }
    }
}

/** Screen title used on admin tabs. */
@Composable
fun AdminTitle(text: String) {
    Text(
        text,
        style = AppType.Title.copy(fontSize = 20.sp),
        color = AppColors.InkPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
    )
}

/** Verification queue row (AD1 "Needs review", AD2 list) with quick approve / reject for pending technicians. */
@Composable
fun AdminTechnicianRow(
    technician: AdminTechnician,
    onOpen: () -> Unit,
    onApprove: (() -> Unit)?,
    onReject: (() -> Unit)?,
    compact: Boolean = false,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(vertical = AppSpacing.RowVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarSphere(technician.name, size = 40.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(technician.name, style = AppType.RowTitle.copy(fontSize = 17.sp), color = AppColors.InkPrimary, maxLines = 1)
            if (compact) {
                Text(
                    listOf(
                        technician.services.joinToString(", ") { it.first.name },
                        technician.serviceAreas.firstOrNull().orEmpty(),
                        relativeAgo(technician.joinedAt),
                    ).filter { it.isNotBlank() }.joinToString(" · "),
                    style = AppType.Micro.copy(fontSize = 12.sp),
                    color = AppColors.InkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Spacer(Modifier.height(4.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    technician.services.forEach { (category, _) ->
                        Text(
                            category.name,
                            style = AppType.Label,
                            color = AppColors.InkPrimary,
                            modifier = Modifier.clip(AppShapes.Pill).background(AppColors.SurfaceSunken).padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                if (technician.verificationStatus == "APPROVED") {
                    MetaChip(MetaType.Rating, "${Formatters.rating(technician.rating)} (${technician.totalReviews})")
                } else {
                    MetaChip(MetaType.Price, Formatters.rupiahCompact(technician.basePrice))
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    listOfNotNull(
                        technician.serviceAreas.firstOrNull(),
                        stringResource(R.string.joined_ago, relativeAgo(technician.joinedAt)),
                    ).joinToString(" · "),
                    style = AppType.Micro.copy(fontSize = 12.sp),
                    color = AppColors.InkSecondary,
                )
            }
        }
        if (onApprove != null && onReject != null) {
            Spacer(Modifier.width(8.dp))
            QuickAction(Icons.Rounded.Check, stringResource(R.string.cd_approve, technician.name), AppColors.PrimarySoft, AppColors.Primary, onApprove)
            Spacer(Modifier.width(10.dp))
            QuickAction(Icons.Rounded.Close, stringResource(R.string.cd_reject, technician.name), AppColors.SurfaceSunken, AppColors.InkPrimary, onReject)
        }
    }
}

@Composable
private fun QuickAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    background: androidx.compose.ui.graphics.Color,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(background).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = tint, modifier = Modifier.size(20.dp)) }
}
