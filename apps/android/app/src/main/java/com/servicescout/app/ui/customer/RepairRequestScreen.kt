package com.servicescout.app.ui.customer

import android.Manifest
import android.annotation.SuppressLint
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SwapHoriz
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.google.android.gms.location.LocationServices
import com.servicescout.app.R
import com.servicescout.app.ui.location.LocationPicker
import com.servicescout.app.ui.location.PickedLocation
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.ui.components.CategorySphere
import com.servicescout.app.ui.components.CircleIconButton
import com.servicescout.app.ui.components.CircleSurface
import com.servicescout.app.ui.components.DockState
import com.servicescout.app.ui.components.InputDock
import com.servicescout.app.ui.components.PreviewData
import com.servicescout.app.ui.components.ambientGlow
import com.servicescout.app.ui.components.categoryVisual
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.theme.cardShadow

private enum class LocationState { Idle, Locating, Pinned, Default, Denied }

private const val MIN_DESCRIPTION = 10

@SuppressLint("MissingPermission")
@Composable
fun RepairRequestScreen(
    category: ServiceCategory?,
    onBack: () -> Unit,
    onSuccess: (String) -> Unit
) {
    val context = LocalContext.current
    val viewModel: RepairRequestViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val uploadedPhotoUrl by viewModel.uploadedPhotoUrl.collectAsState()
    val isUploading by viewModel.isUploading.collectAsState()
    val categories by viewModel.categories.collectAsState()

    var selectedCategory by remember { mutableStateOf(category) }
    var description by remember { mutableStateOf("") }
    var latitude by remember { mutableStateOf<Double?>(null) }
    var longitude by remember { mutableStateOf<Double?>(null) }
    var locationState by remember { mutableStateOf(LocationState.Idle) }
    // Picked on the map (C2 Pick location); replaces the old "use GPS only" chip
    var picked by remember { mutableStateOf<PickedLocation?>(null) }
    var picking by remember { mutableStateOf(false) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var sawUploading by remember { mutableStateOf(false) }

    LaunchedEffect(isUploading) { if (isUploading) sawUploading = true }
    val photoFailed = selectedImageUri != null && sawUploading && !isUploading && uploadedPhotoUrl == null

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            sawUploading = false
            viewModel.uploadPhoto(context, uri)
        }
    }

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            locationState = LocationState.Locating
            val fused = LocationServices.getFusedLocationProviderClient(context)
            fused.lastLocation
                .addOnSuccessListener { loc ->
                    if (loc != null) {
                        latitude = loc.latitude
                        longitude = loc.longitude
                        locationState = LocationState.Pinned
                    } else {
                        // Emulators often have no last location: fall back to central Jakarta
                        latitude = -6.2088
                        longitude = 106.8456
                        locationState = LocationState.Default
                    }
                }
                .addOnFailureListener {
                    latitude = -6.2088
                    longitude = 106.8456
                    locationState = LocationState.Default
                }
        } else {
            locationState = LocationState.Denied
        }
    }

    LaunchedEffect(state) {
        if (state is RepairRequestState.Success) {
            onSuccess((state as RepairRequestState.Success).request.id)
        }
    }

    val isSubmitting = state is RepairRequestState.Loading
    val isSubmitted = state is RepairRequestState.Success
    val hasLocation = latitude != null && longitude != null
    val isValid = selectedCategory != null && description.trim().length >= MIN_DESCRIPTION && hasLocation

    val submitError = (state as? RepairRequestState.Error)?.message
    val helper: Pair<String?, Boolean> = when {
        submitError != null -> submitError to true
        selectedCategory == null -> stringResource(R.string.dock_hint_category) to false
        description.isNotEmpty() && description.trim().length < MIN_DESCRIPTION -> stringResource(R.string.dock_hint_short) to false
        locationState == LocationState.Denied -> stringResource(R.string.location_denied) to true
        description.isNotEmpty() && !hasLocation -> stringResource(R.string.dock_hint_location) to false
        photoFailed -> stringResource(R.string.photo_failed) to false
        else -> null to false
    }

    Box(Modifier.fillMaxSize()) {
    NewRequestContent(
        categories = categories.ifEmpty { listOfNotNull(category) },
        selectedCategory = selectedCategory,
        onSelectCategory = { selectedCategory = it },
        description = description,
        onDescriptionChange = { description = it },
        dockState = when {
            isSubmitting || isSubmitted -> DockState.Submitting
            isValid -> DockState.Ready
            description.isNotEmpty() -> DockState.Typing
            else -> DockState.Empty
        },
        photoModel = selectedImageUri,
        photoUploading = isUploading,
        onPhoto = { imagePicker.launch("image/*") },
        onRemovePhoto = {
            selectedImageUri = null
            viewModel.clearPhoto()
        },
        locationLabel = when (locationState) {
            LocationState.Pinned -> picked?.shortName ?: stringResource(R.string.dock_location_pinned)
            LocationState.Default -> stringResource(R.string.location_default)
            LocationState.Locating -> stringResource(R.string.location_locating)
            else -> null
        },
        locationLoading = locationState == LocationState.Locating,
        onLocation = { picking = true },
        helper = helper.first,
        helperIsError = helper.second,
        onSubmit = {
            val cat = selectedCategory
            if (isValid && cat != null) viewModel.submit(cat.id, description.trim(), latitude!!, longitude!!, picked?.address, picked?.note)
        },
        onClose = onBack,
    )
        if (picking) {
            LocationPicker(
                initial = picked,
                onDismiss = { picking = false },
                onConfirm = { place ->
                    picked = place
                    latitude = place.latitude
                    longitude = place.longitude
                    locationState = LocationState.Pinned
                    picking = false
                },
            )
        }
    }
}

/**
 * C2 New request: full-height sheet over the ambient glow. Category row (required, no auto-detect)
 * shows while the keyboard is closed; the assist state explains what to write; the dock collects
 * description, photo (optional) and location (required).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewRequestContent(
    categories: List<ServiceCategory>,
    selectedCategory: ServiceCategory?,
    onSelectCategory: (ServiceCategory) -> Unit,
    description: String,
    onDescriptionChange: (String) -> Unit,
    dockState: DockState,
    photoModel: Any?,
    photoUploading: Boolean,
    onPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    locationLabel: String?,
    locationLoading: Boolean,
    onLocation: () -> Unit,
    helper: String?,
    helperIsError: Boolean,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val imeVisible = WindowInsets.isImeVisible
    val showCategoryRow = !imeVisible || selectedCategory == null

    Column(Modifier.fillMaxSize().ambientGlow().imePadding()) {
        Box(
            Modifier.fillMaxWidth().statusBarsPadding().height(64.dp).padding(horizontal = AppSpacing.ScreenMargin),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.new_request_title), style = AppType.Title, color = AppColors.InkPrimary)
            CircleIconButton(
                Icons.Rounded.Close,
                stringResource(R.string.action_close),
                onClose,
                modifier = Modifier.align(Alignment.CenterEnd),
                surface = CircleSurface.Raised,
            )
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            AnimatedVisibility(showCategoryRow, enter = fadeIn(), exit = fadeOut()) {
                Column {
                    Text(
                        stringResource(R.string.choose_category),
                        style = AppType.Body,
                        color = AppColors.InkSecondary,
                        modifier = Modifier.padding(horizontal = AppSpacing.ScreenMargin, vertical = 8.dp),
                    )
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
                        categories.forEach { cat ->
                            CategorySphere(
                                cat.name,
                                price = cat.basePrice,
                                selected = cat.id == selectedCategory?.id,
                                onClick = { onSelectCategory(cat) },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(if (showCategoryRow) 16.dp else 48.dp))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(48.dp).cardShadow(RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(AppColors.Surface),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Handyman, null, tint = AppColors.InkSecondary) }
                Spacer(Modifier.height(14.dp))
                Text(stringResource(R.string.assist_title), style = AppType.RowTitle, color = AppColors.InkPrimary, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.assist_body), style = AppType.BodyMuted, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(24.dp))
        }
        if (selectedCategory != null) {
            CategoryChip(
                selectedCategory,
                onClick = { focusManager.clearFocus() },
                modifier = Modifier.padding(start = AppSpacing.ScreenMargin, bottom = 12.dp),
            )
        }
        InputDock(
            value = description,
            onValueChange = onDescriptionChange,
            state = dockState,
            onPhoto = onPhoto,
            onLocation = onLocation,
            onSubmit = onSubmit,
            photoModel = photoModel,
            photoUploading = photoUploading,
            onRemovePhoto = onRemovePhoto,
            locationLabel = locationLabel,
            locationLoading = locationLoading,
            helper = helper,
            helperIsError = helperIsError,
        )
    }
}

/** "❄ AC ⇄" pill above the dock; tapping closes the keyboard so the category row shows again. */
@Composable
private fun CategoryChip(category: ServiceCategory, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val visual = categoryVisual(category.name)
    Row(
        modifier
            .cardShadow(AppShapes.Pill)
            .clip(AppShapes.Pill)
            .background(AppColors.Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(visual.icon, null, tint = AppColors.InkSecondary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(category.name, style = AppType.RowTitle, color = AppColors.InkPrimary)
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Rounded.SwapHoriz, stringResource(R.string.cd_change_category), tint = AppColors.InkSecondary, modifier = Modifier.size(18.dp))
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun NewRequestReadyPreview() {
    NewRequestContent(
        categories = PreviewData.categories, selectedCategory = PreviewData.ac, onSelectCategory = {},
        description = PreviewData.requestText, onDescriptionChange = {}, dockState = DockState.Ready,
        photoModel = null, photoUploading = false, onPhoto = {}, onRemovePhoto = {},
        locationLabel = "Location pinned", locationLoading = false, onLocation = {},
        helper = null, helperIsError = false, onSubmit = {}, onClose = {},
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun NewRequestEmptyPreview() {
    NewRequestContent(
        categories = PreviewData.categories, selectedCategory = null, onSelectCategory = {},
        description = "", onDescriptionChange = {}, dockState = DockState.Empty,
        photoModel = null, photoUploading = false, onPhoto = {}, onRemovePhoto = {},
        locationLabel = null, locationLoading = false, onLocation = {},
        helper = "Choose a category to continue.", helperIsError = false, onSubmit = {}, onClose = {},
    )
}
