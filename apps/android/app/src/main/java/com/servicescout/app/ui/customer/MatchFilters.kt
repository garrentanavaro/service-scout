package com.servicescout.app.ui.customer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.servicescout.app.R
import com.servicescout.app.data.model.TechnicianMatch
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.FilterPill
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters

enum class MatchSort { Recommended, Closest, LowestPrice, TopRated }

enum class PriceBand(val min: Double, val max: Double) {
    Any(0.0, Double.MAX_VALUE),
    Under150(0.0, 150_000.0),
    From150To250(150_000.0, 250_000.0),
}

/**
 * C4 Filter & sort. The API already returns at most 3 technicians (best-rated first, then closest),
 * so filtering and sorting happen on the phone.
 */
data class MatchFilters(
    val sort: MatchSort = MatchSort.Recommended,
    val maxKm: Int? = null,
    val price: PriceBand = PriceBand.Any,
    val minRating: Double? = null,
) {
    val isDefault: Boolean get() = this == MatchFilters()

    fun apply(matches: List<TechnicianMatch>): List<TechnicianMatch> {
        val kept = matches.filter { m ->
            (maxKm == null || m.distanceKm <= maxKm) &&
                m.basePrice >= price.min && m.basePrice < price.max &&
                (minRating == null || m.rating >= minRating)
        }
        return when (sort) {
            MatchSort.Recommended -> kept // keeps the API's order
            MatchSort.Closest -> kept.sortedBy { it.distanceKm }
            MatchSort.LowestPrice -> kept.sortedBy { it.basePrice }
            MatchSort.TopRated -> kept.sortedWith(compareByDescending<TechnicianMatch> { it.rating }.thenByDescending { it.totalReviews })
        }
    }
}

private val DistanceOptions = listOf(3, 5, 10)
private val RatingOptions = listOf(4.5, 4.0)

@Composable
fun sortLabel(sort: MatchSort): String = stringResource(
    when (sort) {
        MatchSort.Recommended -> R.string.sort_recommended
        MatchSort.Closest -> R.string.sort_closest
        MatchSort.LowestPrice -> R.string.sort_lowest_price
        MatchSort.TopRated -> R.string.sort_top_rated
    }
)

@Composable
fun priceLabel(band: PriceBand): String = stringResource(
    when (band) {
        PriceBand.Any -> R.string.filter_any
        PriceBand.Under150 -> R.string.price_under_150
        PriceBand.From150To250 -> R.string.price_150_250
    }
)

/** "Closest first · within 5 km · 4.5 ★ & up", shown under the title once filters are on. */
@Composable
fun filterSummary(f: MatchFilters): String = listOfNotNull(
    stringResource(
        when (f.sort) {
            MatchSort.Recommended -> R.string.summary_recommended
            MatchSort.Closest -> R.string.summary_closest
            MatchSort.LowestPrice -> R.string.summary_lowest_price
            MatchSort.TopRated -> R.string.summary_top_rated
        }
    ),
    f.maxKm?.let { stringResource(R.string.summary_within_km, it) },
    f.price.takeIf { it != PriceBand.Any }?.let { priceLabel(it) },
    f.minRating?.let { stringResource(R.string.rating_and_up, Formatters.rating(it)) },
).joinToString(" · ")

/** Short chips for the active filters ("Closest", "≤ 5 km", "4.5 ★+"). */
@Composable
fun filterChips(f: MatchFilters): List<String> = listOfNotNull(
    f.sort.takeIf { it != MatchSort.Recommended }?.let { sortLabel(it) },
    f.maxKm?.let { stringResource(R.string.chip_within_km, it) },
    f.price.takeIf { it != PriceBand.Any }?.let { priceLabel(it) },
    f.minRating?.let { stringResource(R.string.chip_rating, Formatters.rating(it)) },
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatchFilterSheet(
    matches: List<TechnicianMatch>,
    initial: MatchFilters,
    onApply: (MatchFilters) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }
    val count = draft.apply(matches).size
    ConfirmSheet(
        title = stringResource(R.string.filter_and_sort),
        confirmText = if (count == 1) stringResource(R.string.show_technicians_one) else stringResource(R.string.show_technicians_many, count),
        onConfirm = { onApply(draft) },
        onDismiss = onDismiss,
        dismissText = stringResource(R.string.reset_filters),
        onSecondary = { draft = MatchFilters() },
    ) {
        FilterSection(stringResource(R.string.sort_by)) {
            MatchSort.entries.forEach { s ->
                FilterPill(sortLabel(s), draft.sort == s, { draft = draft.copy(sort = s) }, outlined = true)
            }
        }
        FilterSection(stringResource(R.string.filter_distance)) {
            DistanceOptions.forEach { km ->
                FilterPill(stringResource(R.string.distance_up_to, km), draft.maxKm == km, { draft = draft.copy(maxKm = km) }, outlined = true)
            }
            FilterPill(stringResource(R.string.filter_any), draft.maxKm == null, { draft = draft.copy(maxKm = null) }, outlined = true)
        }
        FilterSection(stringResource(R.string.filter_price)) {
            listOf(PriceBand.Under150, PriceBand.From150To250, PriceBand.Any).forEach { band ->
                FilterPill(priceLabel(band), draft.price == band, { draft = draft.copy(price = band) }, outlined = true)
            }
        }
        FilterSection(stringResource(R.string.filter_rating), last = true) {
            RatingOptions.forEach { r ->
                FilterPill(stringResource(R.string.rating_and_up, Formatters.rating(r)), draft.minRating == r, { draft = draft.copy(minRating = r) }, outlined = true)
            }
            FilterPill(stringResource(R.string.filter_any), draft.minRating == null, { draft = draft.copy(minRating = null) }, outlined = true)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSection(label: String, last: Boolean = false, pills: @Composable () -> Unit) {
    Text(label, style = AppType.Label, color = AppColors.InkSecondary)
    Spacer(Modifier.height(8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { pills() }
    if (!last) Spacer(Modifier.height(16.dp))
}
