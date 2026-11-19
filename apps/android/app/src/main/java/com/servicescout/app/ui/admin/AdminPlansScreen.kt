package com.servicescout.app.ui.admin

import com.servicescout.app.ui.customer.planMinRatingText
import com.servicescout.app.ui.util.userMessage
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.R
import com.servicescout.app.data.model.MaintenancePlan
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.data.remote.AdminPlansDto
import com.servicescout.app.data.remote.PlanRequest
import com.servicescout.app.data.repository.AdminRepository
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FilterPill
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.InputField
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.SegmentedControl
import com.servicescout.app.ui.components.Sphere
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.customer.planSummary
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject
import kotlin.math.roundToLong

data class AdminPlansState(
    val data: AdminPlansDto? = null,
    val categories: List<ServiceCategory> = emptyList(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class AdminPlansViewModel @Inject constructor(
    private val repository: AdminRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(AdminPlansState())
    val state: StateFlow<AdminPlansState> = _state

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            _state.value = try {
                AdminPlansState(data = repository.plans(), categories = repository.categories().map { it.category }, isLoading = false)
            } catch (e: Exception) {
                _state.value.copy(isLoading = false, error = userMessage(e))
            }
        }
    }

    /** [onDone] gets null when saved, or why it failed: "taken" for a duplicate name, "" otherwise. */
    fun save(id: String?, plan: PlanRequest, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSaving = true)
            val result = try {
                repository.savePlan(id, plan)
                _state.value = _state.value.copy(data = repository.plans())
                null
            } catch (e: HttpException) {
                if (e.code() == 409) "taken" else ""
            } catch (_: Exception) {
                ""
            }
            _state.value = _state.value.copy(isSaving = false)
            onDone(result)
        }
    }
}

/** Edit sheet fields. [id] null = a new plan. */
private data class PlanDraft(
    val id: String?,
    val name: String,
    val price: String,
    val period: String,
    val visits: String,
    val maxUnits: String,
    val categoryIds: Set<String>,
    val active: Boolean,
    val subscribers: Int = 0,
    val description: String? = null,
) {
    fun toRequest(): PlanRequest? {
        val p = price.toDoubleOrNull() ?: return null
        val v = visits.toIntOrNull() ?: return null
        val u = maxUnits.toIntOrNull() ?: return null
        if (name.trim().length < 2 || p < 1000 || v !in 1..52 || u !in 1..20 || categoryIds.isEmpty()) return null
        return PlanRequest(name.trim(), description, p, period, v, u, categoryIds.toList(), active)
    }
}

private fun MaintenancePlan.toDraft() = PlanDraft(
    id, name, price.roundToLong().toString(), period, visits.toString(), maxUnits.toString(), categoryIds.toSet(), active, subscribers, description,
)

/** AD10 Subscription plans: totals, every plan with its subscribers and sign-up switch, and the add / edit sheet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPlansScreen(onBack: () -> Unit) {
    val viewModel: AdminPlansViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val toastState = rememberToastState()
    val savedText = stringResource(R.string.plan_saved)
    val failedText = stringResource(R.string.toast_action_failed)
    var draft by remember { mutableStateOf<PlanDraft?>(null) }
    var nameTaken by remember { mutableStateOf(false) }
    val save: (PlanDraft, Boolean) -> Unit = { d, closeSheet ->
        d.toRequest()?.let { req ->
            viewModel.save(d.id, req) { error ->
                when (error) {
                    null -> { if (closeSheet) draft = null; toastState.show(savedText, ToastTone.Primary) }
                    "taken" -> nameTaken = true
                    else -> toastState.show(failedText)
                }
            }
        }
    }

    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.subscription_plans), onBack = onBack)
            val data = state.data
            when {
                data == null && state.isLoading -> LoadingPattern(Modifier.padding(top = 8.dp))
                data == null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
                else -> PlansContent(
                    data,
                    onAdd = { nameTaken = false; draft = PlanDraft(null, "", "", "YEAR", "4", "1", emptySet(), true) },
                    onEdit = { nameTaken = false; draft = it.toDraft() },
                    onToggle = { plan, on -> save(plan.toDraft().copy(active = on), false) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp))
    }

    draft?.let { d ->
        val valid = d.toRequest() != null
        ConfirmSheet(
            title = if (d.id == null) stringResource(R.string.new_plan) else stringResource(R.string.edit_plan, d.name),
            body = if (d.id == null) stringResource(R.string.plan_rule, planMinRatingText) else null,
            confirmText = stringResource(if (d.id == null) R.string.create_plan else R.string.save_plan),
            confirmEnabled = valid && !nameTaken,
            loading = state.isSaving,
            onConfirm = { save(d, true) },
            onDismiss = { draft = null },
            // Editing: pause or resume sign-ups from here too
            dismissText = if (d.id == null) stringResource(R.string.action_cancel) else stringResource(if (d.active) R.string.pause_signups else R.string.resume_signups),
            dismissKind = if (d.id != null && d.active) ButtonKind.DangerText else ButtonKind.Text,
            onSecondary = if (d.id == null) null else ({ save(d.copy(active = !d.active), true) }),
        ) {
            val number = KeyboardOptions(keyboardType = KeyboardType.Number)
            InputField(
                d.name, { draft = d.copy(name = it.take(40)); nameTaken = false },
                label = stringResource(R.string.field_name),
                error = if (nameTaken) stringResource(R.string.plan_name_taken) else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )
            Spacer(Modifier.height(12.dp))
            InputField(d.price, { draft = d.copy(price = it.filter(Char::isDigit).take(9)) }, label = stringResource(R.string.field_price), keyboardOptions = number)
            Spacer(Modifier.height(10.dp))
            SegmentedControl(
                listOf(stringResource(R.string.period_year), stringResource(R.string.period_month)),
                selected = if (d.period == "MONTH") 1 else 0,
                onSelect = { draft = d.copy(period = if (it == 1) "MONTH" else "YEAR") },
                fillWidth = true,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InputField(d.visits, { draft = d.copy(visits = it.filter(Char::isDigit).take(2)) }, label = stringResource(R.string.field_visits), keyboardOptions = number, modifier = Modifier.weight(1f))
                InputField(d.maxUnits, { draft = d.copy(maxUnits = it.filter(Char::isDigit).take(2)) }, label = stringResource(R.string.field_max_units), keyboardOptions = number, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.plan_covers), style = AppType.Label, color = AppColors.InkSecondary)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.categories.forEach { c ->
                    FilterPill(c.name, selected = c.id in d.categoryIds, outlined = true, onClick = {
                        draft = d.copy(categoryIds = if (c.id in d.categoryIds) d.categoryIds - c.id else d.categoryIds + c.id)
                    })
                }
            }
            if (d.id != null) {
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.plan_edit_note), style = AppType.Micro, color = AppColors.InkSecondary)
            }
        }
    }
}

@Composable
private fun PlansContent(
    data: AdminPlansDto,
    onAdd: () -> Unit,
    onEdit: (MaintenancePlan) -> Unit,
    onToggle: (MaintenancePlan, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
    ) {
        Spacer(Modifier.height(4.dp))
        FloatingCard(Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Sphere(data.activeSubscribers.toString(), AppColors.Mint[0], label = stringResource(R.string.stat_subscribers), size = 72.dp)
                // Millions read as "18,9 jt"; smaller totals stay in rupiah
                val inMillions = data.revenue >= 1_000_000
                Sphere(
                    if (inMillions) String.format(java.util.Locale("id", "ID"), "%.1f", data.revenue / 1_000_000) else Formatters.compactNumber(data.revenue),
                    AppColors.Butter,
                    unit = stringResource(if (inMillions) R.string.unit_million else R.string.unit_rupiah),
                    label = stringResource(R.string.stat_revenue),
                    size = 72.dp,
                )
                // Renewal % once a plan came up for renewal; until then, how many plans there are
                val rate = data.renewalRate
                if (rate != null) {
                    Sphere((rate * 100).roundToLong().toString(), AppColors.Ice[1], unit = stringResource(R.string.unit_percent), label = stringResource(R.string.stat_renewal), size = 72.dp)
                } else {
                    Sphere(data.plans.size.toString(), AppColors.Ice[1], label = stringResource(R.string.stat_plans), size = 72.dp)
                }
            }
        }
        PillButton(stringResource(R.string.add_plan), onAdd, kind = ButtonKind.Secondary, size = ButtonSize.Small)
        data.plans.forEach { plan ->
            FloatingCard(Modifier.fillMaxWidth(), onClick = { onEdit(plan) }, horizontalAlignment = Alignment.Start, contentPadding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(plan.name, style = AppType.RowTitle.copy(fontSize = 16.sp), color = AppColors.InkPrimary, modifier = Modifier.weight(1f))
                    Switch(
                        checked = plan.active,
                        onCheckedChange = { onToggle(plan, it) },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = AppColors.Primary,
                            checkedThumbColor = AppColors.Surface,
                            uncheckedTrackColor = AppColors.SurfaceTrack,
                            uncheckedThumbColor = AppColors.Surface,
                            uncheckedBorderColor = AppColors.SurfaceTrack,
                        ),
                    )
                }
                Text(
                    "${Formatters.rupiah(plan.price)} ${stringResource(if (plan.period == "MONTH") R.string.plan_per_MONTH else R.string.plan_per_YEAR)}",
                    style = AppType.Title.copy(fontSize = 18.sp),
                    color = AppColors.InkPrimary,
                )
                Text(planSummary(plan), style = AppType.BodyMuted)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Group, null, tint = AppColors.InkSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        pluralStringResource(R.plurals.plan_subscribers, plan.subscribers, plan.subscribers),
                        style = AppType.Label,
                        color = AppColors.InkPrimary,
                    )
                    if (!plan.active) {
                        Text(" · " + stringResource(R.string.plan_paused), style = AppType.Label, color = AppColors.Ember[0])
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().clip(AppShapes.Inner).background(AppColors.PrimarySoft).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.StarOutline, null, tint = AppColors.Primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.plan_rule, planMinRatingText), style = AppType.Micro, color = AppColors.Primary)
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun AdminPlansPreview() {
    val ac = ServiceCategory("ac", "AC", null, 150000.0)
    Column(Modifier.canvasBackground()) {
        PlansContent(
            AdminPlansDto(listOf(MaintenancePlan("h", "Home", null, 540000.0, "YEAR", 4, 1, listOf("ac"), categories = listOf(ac), subscribers = 18)), 18, 9_720_000.0),
            onAdd = {}, onEdit = {}, onToggle = { _, _ -> },
        )
    }
}
