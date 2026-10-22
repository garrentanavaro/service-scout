package com.servicescout.app.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.R
import com.servicescout.app.data.repository.AppearanceMode
import com.servicescout.app.data.repository.AppearanceRepository
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppearanceViewModel @Inject constructor(
    private val repository: AppearanceRepository
) : ViewModel() {
    val mode: StateFlow<AppearanceMode> = repository.mode.stateIn(viewModelScope, SharingStarted.Eagerly, AppearanceMode.System)

    fun setMode(mode: AppearanceMode) {
        viewModelScope.launch { repository.setMode(mode) }
    }
}

@StringRes
fun appearanceLabel(mode: AppearanceMode): Int = when (mode) {
    AppearanceMode.Light -> R.string.appearance_light
    AppearanceMode.Dark -> R.string.appearance_dark
    AppearanceMode.System -> R.string.appearance_system
}

/**
 * "Appearance · System default ›" menu row that opens [AppearanceSheet]. Used on the customer Profile,
 * the technician Profile and admin More, so every role can switch Light / Dark.
 */
@Composable
fun AppearanceRow(modifier: Modifier = Modifier) {
    val viewModel: AppearanceViewModel = hiltViewModel()
    val mode by viewModel.mode.collectAsState()
    // Mode before the sheet opened, so Cancel can put it back; null while the sheet is closed
    var before by remember { mutableStateOf<AppearanceMode?>(null) }

    Row(
        modifier
            .fillMaxWidth()
            .clickable { before = mode }
            .padding(vertical = AppSpacing.RowVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Contrast, null, tint = AppColors.InkPrimary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(stringResource(R.string.appearance_title), style = AppType.Body.copy(fontSize = 16.sp), color = AppColors.InkPrimary, modifier = Modifier.weight(1f))
        Text(stringResource(appearanceLabel(mode)) + "  ›", style = AppType.Label, color = AppColors.InkTertiary)
    }

    before?.let { previous ->
        AppearanceSheet(
            current = mode,
            onPick = viewModel::setMode,
            onDone = { before = null },
            onCancel = { viewModel.setMode(previous); before = null },
        )
    }
}

/**
 * C11 Appearance sheet: Light, Dark or System default. A choice applies right away so the app
 * recolors behind the sheet; Done keeps it, Cancel goes back to what was set before.
 */
@Composable
fun AppearanceSheet(
    current: AppearanceMode,
    onPick: (AppearanceMode) -> Unit,
    onDone: () -> Unit,
    onCancel: () -> Unit,
) {
    ConfirmSheet(
        title = stringResource(R.string.appearance_title),
        body = stringResource(R.string.appearance_body),
        confirmText = stringResource(R.string.action_done),
        onConfirm = onDone,
        onDismiss = onCancel,
    ) {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppearanceOption(Icons.Outlined.LightMode, R.string.appearance_light, R.string.appearance_light_hint, current == AppearanceMode.Light) { onPick(AppearanceMode.Light) }
            AppearanceOption(Icons.Outlined.DarkMode, R.string.appearance_dark, R.string.appearance_dark_hint, current == AppearanceMode.Dark) { onPick(AppearanceMode.Dark) }
            AppearanceOption(Icons.Outlined.BrightnessAuto, R.string.appearance_system, R.string.appearance_system_hint, current == AppearanceMode.System) { onPick(AppearanceMode.System) }
        }
    }
}

@Composable
private fun AppearanceOption(icon: ImageVector, @StringRes label: Int, @StringRes hint: Int, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(AppShapes.Inner)
            .background(if (selected) AppColors.PrimarySoft else AppColors.SurfaceSunken)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) AppColors.Primary else AppColors.InkPrimary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(label), style = AppType.RowTitle, color = AppColors.InkPrimary)
            Text(stringResource(hint), style = AppType.BodyMuted)
        }
        Icon(
            if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) AppColors.Primary else AppColors.InkTertiary,
            modifier = Modifier.size(22.dp),
        )
    }
}
