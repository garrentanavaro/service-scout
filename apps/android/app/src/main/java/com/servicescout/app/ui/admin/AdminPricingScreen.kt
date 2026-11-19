package com.servicescout.app.ui.admin

import com.servicescout.app.ui.util.userMessage
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.R
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.data.remote.PricingSettings
import com.servicescout.app.data.repository.AdminRepository
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.data.repository.RemoteConfig
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.InputField
import com.servicescout.app.ui.components.ListRow
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.min
import kotlin.math.roundToLong

data class PricingState(
    val settings: PricingSettings? = null,
    /** For the worked example under the rules. */
    val example: ServiceCategory? = null,
    /** Standard price per category, edited right here. */
    val categories: List<ServiceCategory> = emptyList(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class AdminPricingViewModel @Inject constructor(
    private val repository: AdminRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(PricingState())
    val state: StateFlow<PricingState> = _state

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            _state.value = try {
                val categories = runCatching { repository.categories() }.getOrDefault(emptyList()).map { it.category }
                PricingState(settings = repository.pricing(), example = categories.firstOrNull { it.name == "AC" } ?: categories.firstOrNull(), categories = categories, isLoading = false)
            } catch (e: Exception) {
                _state.value.copy(isLoading = false, error = userMessage(e))
            }
        }
    }

    /** Saves a category's standard price (same as editing it in Categories). */
    fun savePrice(category: ServiceCategory, price: Double, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSaving = true)
            val ok = try {
                val saved = repository.saveCategory(category.id, category.name, category.description, price).category
                val categories = _state.value.categories.map { if (it.id == saved.id) saved else it }
                _state.value = _state.value.copy(categories = categories, example = categories.firstOrNull { it.id == _state.value.example?.id } ?: _state.value.example)
                true
            } catch (_: Exception) {
                false
            }
            _state.value = _state.value.copy(isSaving = false)
            onDone(ok)
        }
    }

    fun save(settings: PricingSettings, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSaving = true)
            val ok = try {
                _state.value = _state.value.copy(settings = repository.savePricing(settings))
                true
            } catch (_: Exception) {
                false
            }
            _state.value = _state.value.copy(isSaving = false)
            onDone(ok)
        }
    }
}

/** Which rule the edit sheet is for. */
private enum class PricingRule { Certified, TopRated, New, Cap }

/** Text fields of the edit sheet; [second] / [third] are the rule's thresholds where it has them. */
private data class RuleDraft(val rule: PricingRule, val percent: String, val second: String = "", val third: String = "")

/** AD9 Pricing rules: standard prices (in Categories) plus the adjustments every technician's price is built from. */
@Composable
fun AdminPricingScreen(onBack: () -> Unit, onOpenCategories: () -> Unit) {
    val viewModel: AdminPricingViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val toastState = rememberToastState()
    val savedText = stringResource(R.string.pricing_saved)
    val failedText = stringResource(R.string.toast_action_failed)
    var draft by remember { mutableStateOf<RuleDraft?>(null) }
    var priceDraft by remember { mutableStateOf<Pair<ServiceCategory, String>?>(null) }

    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.pricing_rules), onBack = onBack)
            val settings = state.settings
            when {
                settings == null && state.isLoading -> LoadingPattern(Modifier.padding(top = 8.dp))
                settings == null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
                else -> PricingContent(
                    settings, state.example, state.categories, onOpenCategories,
                    onEdit = { draft = draftFor(it, settings) },
                    onEditPrice = { c -> priceDraft = c to c.basePrice.toLong().toString() },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp))
    }

    priceDraft?.let { (category, text) ->
        val price = text.toDoubleOrNull()
        ConfirmSheet(
            title = stringResource(R.string.pricing_edit_standard, category.name),
            confirmText = stringResource(R.string.save),
            confirmEnabled = price != null && price >= 1_000,
            loading = state.isSaving,
            onConfirm = {
                price?.let {
                    viewModel.savePrice(category, it) { ok ->
                        if (ok) { priceDraft = null; toastState.show(savedText, ToastTone.Primary) } else toastState.show(failedText)
                    }
                }
            },
            onDismiss = { priceDraft = null },
        ) {
            InputField(
                text,
                { priceDraft = category to it.filter(Char::isDigit).take(9) },
                label = stringResource(R.string.unit_rupiah),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
    }

    val settings = state.settings
    draft?.let { d ->
        if (settings == null) return@let
        val updated = d.applyTo(settings)
        ConfirmSheet(
            title = ruleTitle(d.rule),
            confirmText = stringResource(R.string.save),
            confirmEnabled = updated != null,
            loading = state.isSaving,
            onConfirm = {
                updated?.let {
                    viewModel.save(it) { ok ->
                        if (ok) { draft = null; toastState.show(savedText, ToastTone.Primary) } else toastState.show(failedText)
                    }
                }
            },
            onDismiss = { draft = null },
        ) {
            val numberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number)
            InputField(
                d.percent,
                { draft = d.copy(percent = signedNumber(it, allowMinus = d.rule != PricingRule.Cap)) },
                label = stringResource(if (d.rule == PricingRule.Cap) R.string.field_max_total else R.string.field_percent),
                hint = if (d.rule == PricingRule.New) stringResource(R.string.field_percent_hint) else null,
                keyboardOptions = numberKeyboard,
            )
            when (d.rule) {
                PricingRule.TopRated -> {
                    Spacer(Modifier.height(14.dp))
                    InputField(d.second, { draft = d.copy(second = signedNumber(it, allowMinus = false)) }, label = stringResource(R.string.field_min_rating), keyboardOptions = numberKeyboard)
                    Spacer(Modifier.height(14.dp))
                    InputField(d.third, { draft = d.copy(third = it.filter(Char::isDigit).take(5)) }, label = stringResource(R.string.field_min_reviews), keyboardOptions = numberKeyboard)
                }
                PricingRule.New -> {
                    Spacer(Modifier.height(14.dp))
                    InputField(d.second, { draft = d.copy(second = it.filter(Char::isDigit).take(4)) }, label = stringResource(R.string.field_max_jobs), keyboardOptions = numberKeyboard)
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun PricingContent(
    settings: PricingSettings,
    example: ServiceCategory?,
    categories: List<ServiceCategory>,
    onOpenCategories: () -> Unit,
    onEdit: (PricingRule) -> Unit,
    onEditPrice: (ServiceCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
    ) {
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.pricing_rules_intro), style = AppType.BodyMuted, modifier = Modifier.padding(horizontal = 4.dp))
        FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.pricing_standard_per_category), horizontalAlignment = Alignment.Start) {
            categories.forEach { c ->
                ListRow(
                    c.name,
                    trailing = { Text(Formatters.rupiah(c.basePrice) + "  ›", style = AppType.RowTitle, color = AppColors.InkPrimary) },
                    onClick = { onEditPrice(c) },
                )
            }
            ListRow(
                stringResource(R.string.pricing_manage_categories),
                trailing = { Text("›", style = AppType.Title, color = AppColors.InkTertiary) },
                onClick = onOpenCategories,
            )
        }
        FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.pricing_adjustments), horizontalAlignment = Alignment.Start) {
            RuleRow(stringResource(R.string.rule_certified), stringResource(R.string.rule_certified_desc), settings.certifiedPct, { onEdit(PricingRule.Certified) }, divider = true)
            RuleRow(
                stringResource(R.string.rule_top_rated),
                pluralStringResource(R.plurals.rule_top_rated_desc, settings.topRatedMinReviews, Formatters.rating(settings.topRatedMinRating), settings.topRatedMinReviews),
                settings.topRatedPct, { onEdit(PricingRule.TopRated) }, divider = true,
            )
            RuleRow(stringResource(R.string.rule_new), pluralStringResource(R.plurals.rule_new_desc, settings.newTechMaxJobs, settings.newTechMaxJobs), settings.newTechPct, { onEdit(PricingRule.New) }, divider = true)
            RuleRow(stringResource(R.string.rule_cap), stringResource(R.string.rule_cap_desc), settings.maxTotalPct, { onEdit(PricingRule.Cap) })
        }
        // Read-only: these two rates are set on the server
        FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.pricing_platform), horizontalAlignment = Alignment.Start) {
            PlatformRow(stringResource(R.string.pricing_service_fee), stringResource(R.string.pricing_service_fee_desc), RemoteConfig.current.commissionRate, divider = true)
            PlatformRow(stringResource(R.string.pricing_check_fee), stringResource(R.string.pricing_check_fee_desc), RemoteConfig.current.checkCommissionRate, divider = true)
            ListRow(
                stringResource(R.string.pricing_verified_badge),
                subtitle = stringResource(R.string.pricing_verified_badge_desc),
                trailing = { Text(stringResource(R.string.pricing_per_year, Formatters.rupiah(RemoteConfig.current.verifiedBadgePrice)), style = AppType.RowTitle, color = AppColors.InkPrimary) },
            )
        }
        if (example != null) {
            // Same rounding as the server: to the nearest Rp 1.000
            val certified = (example.basePrice * (1 + min(settings.certifiedPct, settings.maxTotalPct) / 100) / 1000).roundToLong() * 1000.0
            Text(
                stringResource(R.string.pricing_example, example.name, Formatters.rupiah(example.basePrice), Formatters.rupiah(certified)),
                style = AppType.BodyMuted,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun PlatformRow(title: String, description: String, rate: Double, divider: Boolean = false) {
    ListRow(
        title,
        subtitle = description,
        trailing = { Text("${(rate * 100).roundToLong()}%", style = AppType.RowTitle, color = AppColors.InkPrimary) },
        showDivider = divider,
    )
}

@Composable
private fun RuleRow(title: String, description: String, percent: Double, onClick: () -> Unit, divider: Boolean = false) {
    ListRow(
        title,
        subtitle = description,
        trailing = {
            Text(Formatters.percent(percent), style = AppType.RowTitle, color = if (percent < 0) AppColors.Primary else AppColors.InkPrimary)
        },
        onClick = onClick,
        showDivider = divider,
    )
}

@Composable
private fun ruleTitle(rule: PricingRule): String = stringResource(
    when (rule) {
        PricingRule.Certified -> R.string.rule_certified
        PricingRule.TopRated -> R.string.rule_top_rated
        PricingRule.New -> R.string.rule_new
        PricingRule.Cap -> R.string.rule_cap
    },
)

private fun Double.plain(): String = if (this % 1.0 == 0.0) roundToLong().toString() else toString()

private fun draftFor(rule: PricingRule, s: PricingSettings) = when (rule) {
    PricingRule.Certified -> RuleDraft(rule, s.certifiedPct.plain())
    PricingRule.TopRated -> RuleDraft(rule, s.topRatedPct.plain(), s.topRatedMinRating.plain(), s.topRatedMinReviews.toString())
    PricingRule.New -> RuleDraft(rule, s.newTechPct.plain(), s.newTechMaxJobs.toString())
    PricingRule.Cap -> RuleDraft(rule, s.maxTotalPct.plain())
}

/** The settings with this draft applied, or null while a field is empty or out of range (same limits as the API). */
private fun RuleDraft.applyTo(s: PricingSettings): PricingSettings? {
    val pct = percent.toDoubleOrNull() ?: return null
    return when (rule) {
        PricingRule.Certified -> s.copy(certifiedPct = pct).takeIf { pct in -50.0..100.0 }
        PricingRule.TopRated -> {
            val rating = second.toDoubleOrNull() ?: return null
            val reviews = third.toIntOrNull() ?: return null
            s.copy(topRatedPct = pct, topRatedMinRating = rating, topRatedMinReviews = reviews).takeIf { pct in -50.0..100.0 && rating in 1.0..5.0 }
        }
        PricingRule.New -> {
            val jobs = second.toIntOrNull() ?: return null
            s.copy(newTechPct = pct, newTechMaxJobs = jobs).takeIf { pct in -50.0..100.0 }
        }
        PricingRule.Cap -> s.copy(maxTotalPct = pct).takeIf { pct in 0.0..200.0 }
    }
}

/** Digits, one decimal point and (where allowed) a leading minus. */
private fun signedNumber(input: String, allowMinus: Boolean): String {
    val minus = allowMinus && input.trimStart().startsWith("-")
    val body = input.filter { it.isDigit() || it == '.' }
    val number = body.substringBefore('.') + (if ('.' in body) "." + body.substringAfter('.').replace(".", "") else "")
    return (if (minus) "-" else "") + number.take(6)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun PricingPreview() {
    Column(Modifier.canvasBackground()) {
        val ac = ServiceCategory("ac", "AC", null, 130000.0)
        PricingContent(PricingSettings(), ac, listOf(ac, ServiceCategory("wh", "Water Heater", null, 100000.0)), {}, onEdit = {}, onEditPrice = {})
    }
}
