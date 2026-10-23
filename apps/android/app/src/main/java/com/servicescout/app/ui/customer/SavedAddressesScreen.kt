package com.servicescout.app.ui.customer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Work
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.R
import com.servicescout.app.data.remote.SaveAddressRequest
import com.servicescout.app.data.remote.SavedAddress
import com.servicescout.app.data.remote.UpdateAddressRequest
import com.servicescout.app.data.repository.AddressRepository
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.EmptyState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PrimaryCta
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.ToneChip
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.location.LocationPicker
import com.servicescout.app.ui.location.PickedLocation
import com.servicescout.app.ui.location.PickerMode
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.userMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SavedAddressesState(
    val addresses: List<SavedAddress> = emptyList(),
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
)

@HiltViewModel
class SavedAddressesViewModel @Inject constructor(private val repository: AddressRepository) : ViewModel() {
    private val _state = MutableStateFlow(SavedAddressesState())
    val state: StateFlow<SavedAddressesState> = _state

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = _state.value.addresses.isEmpty(), loadFailed = false)
            _state.value = try {
                SavedAddressesState(repository.list(), isLoading = false)
            } catch (_: Exception) {
                _state.value.copy(isLoading = false, loadFailed = true)
            }
        }
    }

    /** Adds a new address, or moves / renames [editing]. [onError] gets the message for the toast. */
    fun save(editing: SavedAddress?, picked: PickedLocation, onSaved: () -> Unit, onError: (String) -> Unit) = act(onError, onSaved) {
        val label = picked.label.orEmpty()
        val address = picked.address ?: picked.shortName.orEmpty()
        if (editing == null) repository.create(SaveAddressRequest(label, address, picked.note, picked.latitude, picked.longitude))
        else repository.update(editing.id, UpdateAddressRequest(label, address, picked.note, picked.latitude, picked.longitude))
    }

    fun makeDefault(address: SavedAddress, onError: (String) -> Unit) = act(onError) { repository.makeDefault(address.id) }

    fun delete(address: SavedAddress, onError: (String) -> Unit) = act(onError) { repository.delete(address.id) }

    private fun act(onError: (String) -> Unit, onSuccess: () -> Unit = {}, call: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                call()
                _state.value = _state.value.copy(addresses = repository.list())
                onSuccess()
            } catch (e: Exception) {
                onError(userMessage(e))
            }
        }
    }
}

/** C11 Saved addresses: Home, Office and others, picked on the map; the default starts the map on a new request. */
@Composable
fun SavedAddressesScreen(onBack: () -> Unit) {
    val viewModel: SavedAddressesViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val toastState = rememberToastState()
    val showError = { message: String -> toastState.show(message) }
    val savedText = stringResource(R.string.address_saved)
    // The address open in the picker (null: none, or a new one while [adding])
    var editing by remember { mutableStateOf<SavedAddress?>(null) }
    var adding by remember { mutableStateOf(false) }
    var actionsFor by remember { mutableStateOf<SavedAddress?>(null) }
    var deleting by remember { mutableStateOf<SavedAddress?>(null) }

    LaunchedEffect(Unit) { viewModel.load() }

    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            TopBar(stringResource(R.string.saved_addresses), onBack = onBack)
            when {
                state.isLoading -> LoadingPattern(Modifier.padding(top = 8.dp))
                state.loadFailed && state.addresses.isEmpty() -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
                state.addresses.isEmpty() -> CenteredState(Modifier.weight(1f).padding(bottom = 120.dp)) {
                    EmptyState(Icons.Outlined.Place, stringResource(R.string.addresses_empty_title), stringResource(R.string.addresses_empty_body))
                }
                else -> AddressList(
                    state.addresses,
                    onOpen = { actionsFor = it },
                    onMakeDefault = { viewModel.makeDefault(it, showError) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (!state.isLoading && !(state.loadFailed && state.addresses.isEmpty())) {
            PrimaryCta(stringResource(R.string.address_add), onClick = { adding = true }, modifier = Modifier.align(Alignment.BottomCenter))
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
    }

    actionsFor?.let { address ->
        ConfirmSheet(
            title = address.label,
            body = address.address,
            confirmText = stringResource(R.string.address_edit),
            onConfirm = { actionsFor = null; editing = address },
            onDismiss = { actionsFor = null },
            dismissText = stringResource(R.string.address_delete),
            onSecondary = { actionsFor = null; deleting = address },
            dismissKind = ButtonKind.DangerText,
        )
    }
    deleting?.let { address ->
        ConfirmSheet(
            title = stringResource(R.string.address_delete_title, address.label),
            body = if (address.isDefault) stringResource(R.string.address_delete_default_body) else null,
            confirmText = stringResource(R.string.address_delete),
            onConfirm = { deleting = null; viewModel.delete(address, showError) },
            onDismiss = { deleting = null },
        )
    }
    if (adding || editing != null) {
        val current = editing
        LocationPicker(
            initial = current?.let { PickedLocation(it.latitude, it.longitude, it.address, null, it.note, label = it.label) },
            onDismiss = { adding = false; editing = null },
            onConfirm = { picked ->
                adding = false
                editing = null
                viewModel.save(current, picked, onSaved = { toastState.show(savedText, ToastTone.Primary) }, onError = showError)
            },
            mode = PickerMode.SavedAddress,
        )
    }
}

@Composable
private fun AddressList(addresses: List<SavedAddress>, onOpen: (SavedAddress) -> Unit, onMakeDefault: (SavedAddress) -> Unit, modifier: Modifier = Modifier) {
    Column(Modifier.then(modifier).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin)) {
        Spacer(Modifier.height(4.dp))
        FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            addresses.forEachIndexed { index, address ->
                if (index > 0) HorizontalDivider(color = AppColors.Hairline)
                AddressRow(address, onClick = { onOpen(address) }, onMakeDefault = { onMakeDefault(address) })
            }
        }
        Text(stringResource(R.string.addresses_hint), style = AppType.BodyMuted, modifier = Modifier.padding(top = 12.dp, start = 4.dp, end = 4.dp))
        Spacer(Modifier.height(140.dp))
    }
}

@Composable
private fun AddressRow(address: SavedAddress, onClick: () -> Unit, onMakeDefault: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = AppSpacing.RowVertical), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(AppColors.PrimarySoft), contentAlignment = Alignment.Center) {
            Icon(iconFor(address.label), null, tint = AppColors.Primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(address.label, style = AppType.RowTitle, color = AppColors.InkPrimary, modifier = Modifier.weight(1f, fill = false))
                if (address.isDefault) {
                    Spacer(Modifier.width(8.dp))
                    ToneChip(stringResource(R.string.address_default), AppColors.Primary)
                }
            }
            Text(address.address, style = AppType.BodyMuted, maxLines = 2)
            address.note?.let { Text(it, style = AppType.BodyMuted.copy(color = AppColors.InkTertiary), maxLines = 1) }
            if (!address.isDefault) {
                Text(
                    stringResource(R.string.address_make_default),
                    style = AppType.Label,
                    color = AppColors.Primary,
                    modifier = Modifier.padding(top = 6.dp).clip(CircleShape).clickable(onClick = onMakeDefault).padding(vertical = 2.dp),
                )
            }
        }
        Text("›", style = AppType.Label, color = AppColors.InkTertiary, modifier = Modifier.padding(start = 8.dp, top = 10.dp))
    }
}

private fun iconFor(label: String): ImageVector = when (label.trim().lowercase()) {
    "home", "rumah" -> Icons.Outlined.Home
    "office", "work", "kantor" -> Icons.Outlined.Work
    else -> Icons.Outlined.Place
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun SavedAddressesPreview() {
    Box(Modifier.fillMaxSize().canvasBackground()) {
        AddressList(
            listOf(
                SavedAddress("a1", "Home", "Jalan Senopati No. 42, Kebayoran Baru", "Apartment 12B, ask security at the lobby", -6.2297, 106.8076, isDefault = true),
                SavedAddress("a2", "Office", "Jalan Sudirman Kav. 52, Senayan", null, -6.225, 106.8),
            ),
            onOpen = {},
            onMakeDefault = {},
        )
    }
}
