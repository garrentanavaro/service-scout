package com.servicescout.app.ui.customer

import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.profile.ProfilePhotoEditor
import com.servicescout.app.data.repository.AddressRepository
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.outlined.Place
import androidx.lifecycle.compose.LifecycleResumeEffect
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.R
import com.servicescout.app.data.remote.UserDto
import com.servicescout.app.data.repository.AuthRepository
import com.servicescout.app.ui.auth.parseApiError
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.InputField
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PrimaryCta
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EditProfileState(
    val user: UserDto? = null,
    /** Labels of the saved addresses for the row's subtitle ("Home, Office"). */
    val addressLabels: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val loadFailed: Boolean = false,
    val isSaving: Boolean = false,
    val saveError: String? = null,
)

@HiltViewModel
class EditProfileViewModel @Inject constructor(
    private val repository: AuthRepository,
    private val addresses: AddressRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(EditProfileState())
    val state: StateFlow<EditProfileState> = _state

    fun load() {
        viewModelScope.launch {
            _state.value = EditProfileState(isLoading = true, addressLabels = _state.value.addressLabels)
            _state.value = try {
                _state.value.copy(user = repository.getMe().user, isLoading = false)
            } catch (e: Exception) {
                _state.value.copy(isLoading = false, loadFailed = true)
            }
        }
    }

    /** Refreshes the "Home, Office" subtitle, e.g. after coming back from Saved addresses. */
    fun loadAddresses() {
        viewModelScope.launch {
            runCatching { addresses.list() }.onSuccess { list -> _state.value = _state.value.copy(addressLabels = list.map { it.label }) }
        }
    }

    fun photoChanged(url: String?) {
        _state.value.user?.let { _state.value = _state.value.copy(user = it.copy(avatarUrl = url)) }
    }

    fun save(name: String, phone: String, onSaved: () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSaving = true, saveError = null)
            try {
                val user = repository.updateMe(name.trim(), phone.trim()).user
                _state.value = _state.value.copy(user = user, isSaving = false)
                onSaved()
            } catch (e: Exception) {
                _state.value = _state.value.copy(isSaving = false, saveError = parseApiError(e))
            }
        }
    }

    /** Calls back with null on success, or the API's message (e.g. "Current password is incorrect"). */
    fun changePassword(current: String, new: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            onResult(
                try {
                    repository.changePassword(current, new)
                    null
                } catch (e: Exception) {
                    parseApiError(e)
                }
            )
        }
    }
}

/** C11 Edit profile: photo, name and phone (email is the login id, so it's read-only), password and saved addresses. */
@Composable
fun EditProfileScreen(onBack: () -> Unit, onSavedAddresses: () -> Unit = {}) {
    val viewModel: EditProfileViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val toastState = rememberToastState()
    val savedText = stringResource(R.string.profile_saved)
    val passwordChangedText = stringResource(R.string.password_changed)
    var changingPassword by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.load() }
    LifecycleResumeEffect(Unit) {
        viewModel.loadAddresses()
        onPauseOrDispose { }
    }
    val photoSavedText = stringResource(R.string.photo_saved)

    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.edit_profile), onBack = onBack)
            val user = state.user
            when {
                user == null && state.isLoading -> LoadingPattern(Modifier.padding(top = 8.dp))
                user == null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
                else -> EditProfileForm(
                    user = user,
                    saving = state.isSaving,
                    saveError = state.saveError,
                    onSave = { name, phone -> viewModel.save(name, phone) { toastState.show(savedText, ToastTone.Primary) } },
                    onChangePassword = { changingPassword = true },
                    addressLabels = state.addressLabels,
                    onSavedAddresses = onSavedAddresses,
                    onPhotoChanged = { viewModel.photoChanged(it); toastState.show(photoSavedText, ToastTone.Primary) },
                    onPhotoError = { toastState.show(it) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
    }

    if (changingPassword) {
        ChangePasswordSheet(
            onSubmit = { current, new, onFailed ->
                viewModel.changePassword(current, new) { error ->
                    if (error == null) {
                        changingPassword = false
                        toastState.show(passwordChangedText, ToastTone.Primary)
                    } else {
                        onFailed(error)
                    }
                }
            },
            onDismiss = { changingPassword = false },
        )
    }
}

@Composable
private fun EditProfileForm(
    user: UserDto,
    saving: Boolean,
    saveError: String?,
    onSave: (name: String, phone: String) -> Unit,
    onChangePassword: () -> Unit,
    modifier: Modifier = Modifier,
    addressLabels: List<String> = emptyList(),
    onSavedAddresses: () -> Unit = {},
    onPhotoChanged: (String?) -> Unit = {},
    onPhotoError: (String) -> Unit = {},
    /** Slot so previews can leave out the Hilt-backed photo editor. */
    photo: @Composable (name: String) -> Unit = { shown -> ProfilePhotoEditor(shown, user.avatarUrl, onPhotoChanged, onPhotoError) },
) {
    var name by rememberSaveable(user.id) { mutableStateOf(user.name) }
    var phone by rememberSaveable(user.id) { mutableStateOf(user.phone.orEmpty()) }
    // Same rules as registration and the API
    val nameError = if (name.isNotEmpty() && name.trim().length < 2) stringResource(R.string.error_name_short) else null
    val phoneError = if (phone.isNotEmpty() && phone.trim().length < 8) stringResource(R.string.error_phone_short) else null
    val changed = name.trim() != user.name || phone.trim() != user.phone.orEmpty()
    val valid = name.trim().length >= 2 && phone.trim().length >= 8

    Box(modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
        ) {
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { photo(name.ifBlank { user.name }) }
            FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                InputField(
                    name, { name = it },
                    label = stringResource(R.string.field_full_name),
                    error = nameError,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                Spacer(Modifier.height(14.dp))
                InputField(
                    phone, { phone = it },
                    label = stringResource(R.string.field_phone),
                    error = phoneError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                )
                Spacer(Modifier.height(14.dp))
                InputField(
                    user.email, {},
                    label = stringResource(R.string.field_email),
                    hint = stringResource(R.string.email_locked),
                    enabled = false,
                    trailing = { Icon(Icons.Outlined.Lock, null, tint = AppColors.InkTertiary, modifier = Modifier.size(18.dp)) },
                )
            }
            FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start, contentPadding = AppSpacing.CardPadding - AppSpacing.RowVertical) {
                SettingsRow(Icons.Outlined.Lock, stringResource(R.string.change_password), null, onChangePassword)
                SettingsRow(
                    Icons.Outlined.Place,
                    stringResource(R.string.saved_addresses),
                    addressLabels.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: stringResource(R.string.saved_addresses_none),
                    onSavedAddresses,
                )
            }
            if (saveError != null) {
                Text(saveError, style = AppType.Label, color = AppColors.Ember[0], modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(140.dp))
        }
        PrimaryCta(
            stringResource(R.string.save_changes),
            onClick = { onSave(name, phone) },
            modifier = Modifier.align(Alignment.BottomCenter),
            enabled = changed && valid,
            loading = saving,
        )
    }
}

/** A row of the second card: icon, title, optional subtitle, chevron (Figma C11 Edit profile). */
@Composable
private fun SettingsRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(AppShapes.Card).clickable(onClick = onClick).padding(horizontal = AppSpacing.RowVertical, vertical = AppSpacing.RowVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = AppColors.InkPrimary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = AppType.RowTitle, color = AppColors.InkPrimary)
            subtitle?.let { Text(it, style = AppType.BodyMuted, maxLines = 1) }
        }
        Text("›", style = AppType.Label, color = AppColors.InkTertiary)
    }
}

@Composable
private fun ChangePasswordSheet(
    onSubmit: (current: String, new: String, onFailed: (String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }
    val tooShort = new.isNotEmpty() && new.length < 6
    ConfirmSheet(
        title = stringResource(R.string.change_password),
        confirmText = stringResource(R.string.change_password),
        confirmEnabled = current.isNotEmpty() && new.length >= 6,
        loading = submitting,
        onConfirm = {
            error = null
            submitting = true
            onSubmit(current, new) { error = it; submitting = false }
        },
        onDismiss = onDismiss,
    ) {
        InputField(
            current, { current = it },
            label = stringResource(R.string.field_current_password),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        Spacer(Modifier.height(14.dp))
        InputField(
            new, { new = it },
            label = stringResource(R.string.field_new_password),
            hint = stringResource(R.string.password_hint),
            error = if (tooShort) stringResource(R.string.error_password_short) else null,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        if (error != null) {
            Spacer(Modifier.height(10.dp))
            Text(error!!, style = AppType.Label, color = AppColors.Ember[0])
        }
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun EditProfilePreview() {
    Column(Modifier.canvasBackground()) {
        EditProfileForm(
            UserDto("u1", "rina.wijaya@gmail.com", "Rina Wijaya", "CUSTOMER", phone = "081212345678"),
            saving = false, saveError = null, onSave = { _, _ -> }, onChangePassword = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}
