package com.servicescout.app.ui.technician

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.model.EarningsSummary
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.EmptyState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.ListRow
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PreviewData
import com.servicescout.app.ui.components.RatingStars
import com.servicescout.app.ui.components.Sphere
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters

@Composable
fun EarningsScreen(
    onNavigate: (String) -> Unit
) {
    val viewModel: EarningsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) { viewModel.load() }

    TechnicianTabShell(TechnicianRoutes.EARNINGS, onNavigate) {
        val summary = state.summary
        when {
            summary == null && state.isLoading -> Column(Modifier.fillMaxSize().statusBarsPadding()) {
                EarningsTitle()
                LoadingPattern()
            }
            summary == null -> Column(Modifier.fillMaxSize().statusBarsPadding()) {
                EarningsTitle()
                CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
            }
            else -> EarningsContent(summary)
        }
    }
}

@Composable
private fun EarningsTitle() {
    Text(
        stringResource(R.string.earnings_title),
        style = AppType.Title.copy(fontSize = 20.sp),
        color = AppColors.InkPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
    )
}

/** T6 Earnings: serif line, Mint spheres (This month largest), completed jobs. Amounts are booking totals. */
@Composable
private fun EarningsContent(summary: EarningsSummary) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = AppSpacing.ScreenMargin),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EarningsTitle()
        Spacer(Modifier.height(4.dp))
        Text(
            when {
                summary.thisMonth > 0 -> stringResource(R.string.earnings_line, "Rp " + Formatters.compactNumber(summary.thisMonth))
                summary.completedCount > 0 -> stringResource(R.string.earnings_line_quiet)
                else -> stringResource(R.string.earnings_line_empty)
            },
            style = AppType.SerifHeadline.copy(fontSize = 24.sp, lineHeight = 30.sp),
            color = AppColors.InkPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Sphere(Formatters.compactNumber(summary.total), AppColors.Mint[1], unit = stringResource(R.string.unit_rupiah),
                label = stringResource(R.string.all_time), size = 64.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Sphere(Formatters.compactNumber(summary.thisMonth), AppColors.Mint[0], unit = stringResource(R.string.unit_rupiah), size = 100.dp)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.this_month), style = AppType.Title.copy(fontSize = 18.sp), color = AppColors.InkPrimary)
            }
            Sphere(summary.completedCount.toString(), AppColors.Mint[2], label = stringResource(R.string.jobs_done), size = 64.dp)
        }
        Spacer(Modifier.height(20.dp))
        if (summary.bookings.isEmpty()) {
            FloatingCard(Modifier.fillMaxWidth()) {
                EmptyState(Icons.Outlined.Payments, stringResource(R.string.earnings_empty_title), stringResource(R.string.earnings_empty_body))
            }
        } else {
            FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.completed), horizontalAlignment = Alignment.Start) {
                summary.bookings.forEachIndexed { index, entry ->
                    if (index > 0) HorizontalDivider(color = AppColors.Hairline)
                    ListRow(
                        title = entry.customerName,
                        subtitle = listOfNotNull(entry.categoryName, stringResource(R.string.check_visit).takeIf { entry.checkVisit }, Formatters.date(entry.completedAt)).joinToString(" · "),
                        meta = entry.rating?.let { stars -> { RatingStars(stars, size = 14.dp) } },
                        trailing = {
                            Text(
                                "+" + Formatters.rupiah(entry.earned),
                                style = AppType.RowTitle.copy(fontWeight = FontWeight.Bold),
                                color = AppColors.Primary,
                            )
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(AppSpacing.NavListEnd))
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun EarningsPreview() {
    TechnicianShell(TechnicianRoutes.EARNINGS, {}, isAvailable = true, isUpdating = false, onSetAvailable = {}) {
        EarningsContent(PreviewData.earnings)
    }
}
