package com.servicescout.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.servicescout.app.R
import com.servicescout.app.data.model.PriceAdjustment
import com.servicescout.app.ui.customer.PriceRow
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters

/** Small pill next to a technician's name, same size as [SavedPill]. */
@Composable
private fun BadgePill(icon: ImageVector, label: String, color: Color, background: Color, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(AppShapes.Pill)
            .background(background)
            .padding(start = 6.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(3.dp))
        Text(label, style = AppType.Micro.copy(fontWeight = FontWeight.SemiBold), color = color)
    }
}

/** The technician has an accepted certificate (AD3). */
@Composable
fun CertifiedPill(modifier: Modifier = Modifier) =
    BadgePill(Icons.Outlined.WorkspacePremium, stringResource(R.string.badge_certified), AppColors.MintInk, AppColors.Mint[3], modifier)

/** The technician has a paid boost running (T9). */
@Composable
fun PromotedPill(modifier: Modifier = Modifier) =
    BadgePill(Icons.Rounded.Bolt, stringResource(R.string.badge_promoted), AppColors.AccentInk, AppColors.AccentSoft, modifier)

/** The technician bought the Verified badge (T9). */
@Composable
fun VerifiedPill(modifier: Modifier = Modifier) =
    BadgePill(Icons.Outlined.Verified, stringResource(R.string.badge_verified), AppColors.Primary, AppColors.Ice[3], modifier)

/** Saved, Verified, Certified and Promoted in one row; draws nothing when none apply. */
@Composable
fun TechnicianBadges(saved: Boolean, certified: Boolean, promoted: Boolean, modifier: Modifier = Modifier, verified: Boolean = false) {
    if (!saved && !certified && !promoted && !verified) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (saved) SavedPill()
        if (verified) VerifiedPill()
        if (certified) CertifiedPill()
        if (promoted) PromotedPill()
    }
}

/** Name of a pricing rule key from the API (CERTIFIED, TOP_RATED, NEW). */
@Composable
fun adjustmentLabel(key: String): String = stringResource(
    when (key) {
        "CERTIFIED" -> R.string.adj_CERTIFIED
        "TOP_RATED" -> R.string.adj_TOP_RATED
        else -> R.string.adj_NEW
    },
)

/**
 * Standard price, each adjustment, then the technician's price (C5). When the adjustments add up to
 * more than the cap, a note says so.
 */
@Composable
fun PriceBuildUp(
    standardLabel: String,
    standardPrice: Double,
    adjustments: List<PriceAdjustment>,
    totalPercent: Double,
    finalPrice: Double,
    finalLabel: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PriceRow(standardLabel, Formatters.rupiah(standardPrice))
        adjustments.forEach { adj ->
            PriceRow(
                adjustmentLabel(adj.key),
                Formatters.percent(adj.percent),
                valueColor = if (adj.percent < 0) AppColors.Primary else AppColors.InkPrimary,
            )
        }
        if (adjustments.sumOf { it.percent } > totalPercent) {
            Text(stringResource(R.string.adj_capped, Formatters.percent(totalPercent)), style = AppType.Micro, color = AppColors.InkSecondary)
        }
        HorizontalDivider(color = AppColors.Hairline)
        PriceRow(finalLabel, Formatters.rupiah(finalPrice), bold = true)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF1F3F1)
@Composable
private fun BadgesPreview() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TechnicianBadges(saved = true, certified = true, promoted = true)
        PriceBuildUp("Standard AC price", 150000.0, listOf(PriceAdjustment("CERTIFIED", 15.0)), 15.0, 173000.0, "Technician’s price")
    }
}
