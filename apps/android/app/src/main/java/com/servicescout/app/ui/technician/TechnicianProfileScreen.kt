package com.servicescout.app.ui.technician

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.servicescout.app.R
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.data.model.TechnicianProfile
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ButtonSize
import com.servicescout.app.ui.components.CategorySphere
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.InputField
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.PreviewData
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import kotlin.math.roundToLong

@Composable
fun TechnicianProfileScreen(
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit,
) {
    val viewModel: TechnicianProfileViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val toastState = rememberToastState()
    val savedText = stringResource(R.string.profile_saved)
    var confirmLogout by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val locationSavedText = stringResource(R.string.work_location_saved)
    val locationFailedText = stringResource(R.string.work_location_failed)
    val locationDeniedText = stringResource(R.string.work_location_denied)
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            viewModel.setLocating(true)
            fetchCurrentLocation(
                context,
                onResult = { lat, lng -> viewModel.saveWorkLocation(lat, lng) },
                onFailure = { viewModel.locationFailed() },
            )
        } else {
            toastState.show(locationDeniedText)
        }
    }

    LaunchedEffect(state.saveSuccess) { if (state.saveSuccess) toastState.show(savedText, ToastTone.Primary) }
    LaunchedEffect(state.locationSaved) {
        val saved = state.locationSaved ?: return@LaunchedEffect
        if (saved) toastState.show(locationSavedText, ToastTone.Primary) else toastState.show(locationFailedText)
        viewModel.consumeLocationResult()
    }

    TechnicianTabShell(TechnicianRoutes.PROFILE, onNavigate, toastState) {
        val profile = state.profile
        when {
            profile == null && state.isLoading -> Column(Modifier.fillMaxSize().statusBarsPadding()) {
                ProfileTopBar(saveEnabled = false, saving = false, onSave = {})
                LoadingPattern()
            }
            profile == null -> Column(Modifier.fillMaxSize().statusBarsPadding()) {
                ProfileTopBar(saveEnabled = false, saving = false, onSave = {})
                CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
            }
            else -> ProfileForm(
                profile = profile,
                categories = state.allCategories,
                saving = state.isSaving,
                saveError = state.saveError,
                locating = state.isLocating,
                onSave = { bio, areas, price, ids -> viewModel.save(bio, areas, price, ids) },
                onSetLocation = { locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
                onLogout = { confirmLogout = true },
            )
        }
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

@Composable
private fun ProfileTopBar(saveEnabled: Boolean, saving: Boolean, onSave: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(horizontal = AppSpacing.ScreenMargin).height(60.dp), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.profile_title), style = AppType.Title.copy(fontSize = 20.sp), color = AppColors.InkPrimary)
        PillButton(
            stringResource(R.string.save),
            onSave,
            Modifier.align(Alignment.CenterEnd),
            kind = ButtonKind.Text,
            size = ButtonSize.Small,
            enabled = saveEnabled,
            loading = saving,
        )
    }
}

/** T7 Profile: account (verification, log out), bio / price / areas / work location, services offered. Save stays disabled until something changes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileForm(
    profile: TechnicianProfile,
    categories: List<ServiceCategory>,
    saving: Boolean,
    saveError: String?,
    locating: Boolean,
    onSave: (String?, List<String>, Double?, List<String>) -> Unit,
    onSetLocation: () -> Unit,
    onLogout: () -> Unit,
) {
    val initialPrice = profile.basePrice.roundToLong().toString()
    val initialCategories = profile.services.orEmpty().map { it.categoryId }.toSet()
    var bio by remember(profile.id) { mutableStateOf(profile.bio.orEmpty()) }
    var price by remember(profile.id) { mutableStateOf(initialPrice) }
    val areas = remember(profile.id) { mutableStateListOf<String>().apply { addAll(profile.serviceAreas) } }
    val selected = remember(profile.id) { mutableStateListOf<String>().apply { addAll(initialCategories) } }
    var addingArea by remember { mutableStateOf(false) }
    var newArea by remember { mutableStateOf("") }

    // Re-baseline after a successful save returns the updated profile
    val dirty = bio != profile.bio.orEmpty() ||
        price != initialPrice ||
        areas.toList() != profile.serviceAreas ||
        selected.toSet() != initialCategories

    fun commitArea() {
        val area = newArea.trim()
        if (area.isNotEmpty() && area !in areas) areas.add(area)
        newArea = ""
        addingArea = false
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        ProfileTopBar(
            saveEnabled = dirty && !saving,
            saving = saving,
            onSave = { onSave(bio, areas.toList(), price.toDoubleOrNull() ?: 0.0, selected.toList()) },
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
        ) {
            FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AvatarSphere(profile.user.name, size = 64.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(profile.user.name, style = AppType.SerifName.copy(fontSize = 22.sp), color = AppColors.InkPrimary)
                        Text(profile.user.email, style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary, maxLines = 1)
                        Spacer(Modifier.height(6.dp))
                        VerificationChip(profile.verificationStatus)
                    }
                    PillButton(stringResource(R.string.log_out), onLogout, kind = ButtonKind.DangerText, size = ButtonSize.Small)
                }
            }
            FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                InputField(bio, { bio = it }, label = stringResource(R.string.field_bio), singleLine = false, minLines = 3)
                Spacer(Modifier.height(16.dp))
                InputField(
                    price,
                    { input -> price = input.filter { it.isDigit() }.take(9) },
                    label = stringResource(R.string.field_base_price),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.service_areas), style = AppType.Label, color = AppColors.InkSecondary)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    areas.forEach { area ->
                        Row(
                            Modifier.clip(AppShapes.Pill).background(AppColors.SurfaceSunken).padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(area, style = AppType.Body, color = AppColors.InkPrimary)
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Rounded.Close,
                                stringResource(R.string.cd_remove_area, area),
                                tint = AppColors.InkSecondary,
                                modifier = Modifier.size(18.dp).clip(AppShapes.Pill).clickable { areas.remove(area) },
                            )
                        }
                    }
                    if (!addingArea) {
                        Row(
                            Modifier.clip(AppShapes.Pill).border(1.dp, AppColors.SurfaceTrack, AppShapes.Pill)
                                .clickable { addingArea = true }.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Add, null, tint = AppColors.Primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.add), style = AppType.Body, color = AppColors.Primary)
                        }
                    }
                }
                if (addingArea) {
                    Spacer(Modifier.height(8.dp))
                    InputField(
                        newArea,
                        { newArea = it },
                        label = stringResource(R.string.service_areas),
                        placeholder = stringResource(R.string.add_area_placeholder),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { commitArea() }),
                        trailing = { PillButton(stringResource(R.string.add), { commitArea() }, kind = ButtonKind.Text, size = ButtonSize.Small) },
                    )
                }
                Spacer(Modifier.height(16.dp))
                // Work location: saved on its own from the current GPS fix (separate from the Save button)
                val hasLocation = profile.latitude != null && profile.longitude != null
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.LocationOn, null, tint = AppColors.InkSecondary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${stringResource(R.string.work_location)} · ${stringResource(if (hasLocation) R.string.pinned else R.string.not_set)}",
                            style = AppType.Body,
                            color = AppColors.InkPrimary,
                        )
                        Text(stringResource(R.string.work_location_hint), style = AppType.Micro.copy(fontSize = 12.sp), color = AppColors.InkSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    PillButton(
                        stringResource(if (hasLocation) R.string.update_location else R.string.use_my_location),
                        onSetLocation,
                        kind = ButtonKind.Text,
                        size = ButtonSize.Small,
                        loading = locating,
                    )
                }
            }
            FloatingCard(Modifier.fillMaxWidth(), title = stringResource(R.string.services_offered)) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    categories.forEach { cat ->
                        CategorySphere(
                            cat.name,
                            selected = cat.id in selected,
                            onClick = { if (cat.id in selected) selected.remove(cat.id) else selected.add(cat.id) },
                        )
                    }
                }
            }
            if (saveError != null) {
                Text(saveError, style = AppType.Label, color = AppColors.Ember[0], textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(AppSpacing.NavListEnd))
        }
    }
}

@Composable
private fun VerificationChip(status: String) {
    val (icon: ImageVector, label: Int, color: Color) = when (status) {
        "APPROVED" -> Triple(Icons.Outlined.Verified, R.string.verified, AppColors.Primary)
        "REJECTED" -> Triple(Icons.Rounded.Warning, R.string.rejected, AppColors.Ember[0])
        else -> Triple(Icons.Rounded.HourglassTop, R.string.pending_review, AppColors.AccentInk)
    }
    val background = when (status) {
        "APPROVED" -> AppColors.PrimarySoft
        "REJECTED" -> AppColors.Ember[3]
        else -> AppColors.Butter.copy(alpha = 0.3f)
    }
    Row(
        Modifier.clip(AppShapes.Pill).background(background).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(stringResource(label), style = AppType.Label, color = color)
    }
}

@Preview(widthDp = 360, heightDp = 1000)
@Composable
private fun TechnicianProfilePreview() {
    TechnicianShell(TechnicianRoutes.PROFILE, {}, isAvailable = true, isUpdating = false, onSetAvailable = {}) {
        ProfileForm(
            PreviewData.techProfile, PreviewData.categories, saving = false, saveError = null, locating = false,
            onSave = { _, _, _, _ -> }, onSetLocation = {}, onLogout = {},
        )
    }
}

/**
 * Asks for a fresh fix (up to 10 s), then falls back to the last known one. No fake fallback here:
 * a wrong work location would match the technician with the wrong customers.
 */
@SuppressLint("MissingPermission") // only called after ACCESS_FINE_LOCATION is granted
private fun fetchCurrentLocation(context: Context, onResult: (Double, Double) -> Unit, onFailure: () -> Unit) {
    val client = LocationServices.getFusedLocationProviderClient(context)
    val cancel = CancellationTokenSource()
    val handler = Handler(Looper.getMainLooper())
    val timeout = Runnable { cancel.cancel() }
    handler.postDelayed(timeout, LOCATION_TIMEOUT_MS)

    fun useLastKnown() {
        client.lastLocation
            .addOnSuccessListener { last -> if (last != null) onResult(last.latitude, last.longitude) else onFailure() }
            .addOnFailureListener { onFailure() }
    }

    client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cancel.token)
        .addOnCompleteListener { task ->
            handler.removeCallbacks(timeout)
            val fix = if (task.isSuccessful) task.result else null
            if (fix != null) onResult(fix.latitude, fix.longitude) else useLastKnown()
        }
}

private const val LOCATION_TIMEOUT_MS = 10_000L
