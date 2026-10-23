package com.servicescout.app.ui.location

import android.Manifest
import com.servicescout.app.ui.components.FilterPill
import com.servicescout.app.data.repository.AddressRepository
import com.servicescout.app.data.remote.SavedAddress
import com.servicescout.app.data.remote.SaveAddressRequest
import androidx.compose.material3.Switch
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.foundation.horizontalScroll
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.R
import com.servicescout.app.data.remote.GeoApi
import com.servicescout.app.data.remote.Place
import com.servicescout.app.data.repository.CustomerRepository
import com.servicescout.app.data.repository.RemoteConfig
import com.servicescout.app.ui.components.CircleIconButton
import com.servicescout.app.ui.components.CircleSurface
import com.servicescout.app.ui.components.InputField
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.theme.floatingShadow
import com.servicescout.app.ui.util.Formatters
import com.servicescout.app.ui.util.fetchCurrentLocation
import com.servicescout.app.ui.util.haversineKm
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.events.DelayedMapListener
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import javax.inject.Inject

/**
 * What the picker hands back: the pin, its address (if found) and the details for the technician.
 * [label] names a saved address (SavedAddress mode, or a request the customer chose to save).
 */
data class PickedLocation(
    val latitude: Double,
    val longitude: Double,
    val address: String?,
    val shortName: String?,
    val note: String?,
    val label: String? = null,
)

/** One picker, three jobs: where a repair happens (C2), a saved address (C11), a technician's work location (T7). */
enum class PickerMode { Request, SavedAddress, WorkLocation }

/** A saved address as the picker's Place: its text was built as "name, area", so it splits back the same way. */
private fun SavedAddress.asPlace(): Place {
    val parts = address.split(", ", limit = 2)
    return Place(name = parts[0], area = parts.getOrElse(1) { "" }, latitude = latitude, longitude = longitude)
}

data class PickerState(
    /** The address under the pin; null while unknown. */
    val place: Place? = null,
    val resolving: Boolean = false,
    val results: List<Place> = emptyList(),
    val searching: Boolean = false,
    val searchFailed: Boolean = false,
    val searched: Boolean = false,
)

@HiltViewModel
class LocationPickerViewModel @Inject constructor(
    private val geo: GeoApi,
    private val customers: CustomerRepository,
    private val addresses: AddressRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(PickerState())
    val state: StateFlow<PickerState> = _state
    private val _saved = MutableStateFlow<List<SavedAddress>>(emptyList())
    /** The customer's saved addresses, shown as chips while picking a repair location. */
    val saved: StateFlow<List<SavedAddress>> = _saved

    /** Loads the saved addresses (Request mode only) and returns the default one, if any. */
    suspend fun loadSaved(): SavedAddress? {
        _saved.value = runCatching { addresses.list() }.getOrDefault(emptyList())
        return _saved.value.firstOrNull { it.isDefault }
    }

    /** Saves the picked repair location as a new address; the request goes ahead even if this fails. */
    fun saveAddress(picked: PickedLocation) {
        val label = picked.label ?: return
        viewModelScope.launch {
            runCatching {
                addresses.create(SaveAddressRequest(label, picked.address ?: picked.shortName.orEmpty(), picked.note, picked.latitude, picked.longitude))
            }
        }
    }
    private var reverseJob: Job? = null
    private var searchJob: Job? = null

    /** The pin settled at [lat], [lng]: look up its address (the newest move wins). */
    fun reverse(lat: Double, lng: Double) {
        reverseJob?.cancel()
        reverseJob = viewModelScope.launch {
            _state.value = _state.value.copy(resolving = true)
            val place = runCatching { geo.reverse(lat, lng) }.getOrNull()
            _state.value = _state.value.copy(resolving = false, place = place?.takeIf { it.name.isNotBlank() } ?: Place(latitude = lat, longitude = lng))
        }
    }

    /**
     * Where to start without the phone's location: the customer's latest request (most people book
     * from the same home), else the service area from the server's config.
     */
    suspend fun startPoint(mode: PickerMode): GeoPoint {
        if (mode != PickerMode.Request) return defaultPoint()
        val latest = runCatching { customers.getMyRepairRequests() }.getOrDefault(emptyList()).maxByOrNull { it.createdAt }
        return latest?.let { GeoPoint(it.latitude, it.longitude) } ?: defaultPoint()
    }

    /** A search result was chosen: its address is already known. */
    fun choose(place: Place) {
        reverseJob?.cancel()
        _state.value = _state.value.copy(place = place, resolving = false)
    }

    /** Searches once typing pauses; fewer than 3 letters clears the list. */
    fun search(query: String, near: GeoPoint) {
        searchJob?.cancel()
        if (query.trim().length < 3) {
            _state.value = _state.value.copy(results = emptyList(), searching = false, searchFailed = false, searched = false)
            return
        }
        searchJob = viewModelScope.launch {
            delay(600)
            _state.value = _state.value.copy(searching = true, searchFailed = false)
            _state.value = try {
                _state.value.copy(results = geo.search(query.trim(), near.latitude, near.longitude), searching = false, searched = true)
            } catch (_: Exception) {
                _state.value.copy(searching = false, searchFailed = true, searched = true)
            }
        }
    }
}

/**
 * C2 Pick repair location: an OpenStreetMap map with a fixed pin in the middle. The user drags the
 * map (or searches) and confirms; the address under the pin comes from Nominatim through our API.
 * [mode] picks the sheet: a repair location (saved-address chips, note, "save to my addresses"),
 * a saved address (name and note) or a technician's work location (no note).
 */
@Composable
fun LocationPicker(
    initial: PickedLocation?,
    onDismiss: () -> Unit,
    onConfirm: (PickedLocation) -> Unit,
    mode: PickerMode = PickerMode.Request,
) {
    val viewModel: LocationPickerViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val saved by viewModel.saved.collectAsState()
    val context = LocalContext.current
    var searchMode by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }
    var label by remember { mutableStateOf(initial?.label.orEmpty()) }
    // Request mode: also keep this place as a saved address
    var saveIt by remember { mutableStateOf(false) }
    // The saved address the pin is on (its chip shows selected; no need to save it again)
    var onSaved by remember { mutableStateOf<SavedAddress?>(null) }
    var center by remember { mutableStateOf(initial?.let { GeoPoint(it.latitude, it.longitude) } ?: defaultPoint()) }
    // Set when the map should jump (my location, a search result); the map then reports where it settled
    var moveTo by remember { mutableStateOf<GeoPoint?>(null) }
    var locating by remember { mutableStateOf(false) }
    var hasLocation by remember { mutableStateOf(context.hasFineLocation()) }
    val scope = rememberCoroutineScope()

    // Jumps the map, or just looks up the address when the map is already there
    val goTo = { point: GeoPoint -> if (point == center) { viewModel.reverse(point.latitude, point.longitude) } else { moveTo = point } }
    val useSaved = { address: SavedAddress ->
        onSaved = address
        note = address.note.orEmpty()
        val point = GeoPoint(address.latitude, address.longitude)
        if (point != center) moveTo = point
        viewModel.choose(address.asPlace())
    }
    // Without a GPS fix: the latest request, else the service area
    val goToStartPoint = { scope.launch { goTo(viewModel.startPoint(mode)) } }
    val goToMyLocation = { fallBack: Boolean ->
        locating = true
        fetchCurrentLocation(
            context,
            onResult = { lat, lng -> locating = false; moveTo = GeoPoint(lat, lng); searchMode = false },
            onFailure = { locating = false; if (fallBack) goToStartPoint() },
        )
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasLocation = granted
        if (granted) goToMyLocation(false)
    }
    val requestMyLocation = {
        if (context.hasFineLocation()) goToMyLocation(false) else permission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    // First open without a previous pin: the default saved address (repair requests), then the phone's
    // location when allowed, else the start point
    LaunchedEffect(Unit) {
        val home = if (mode == PickerMode.Request) viewModel.loadSaved() else null
        when {
            initial != null -> viewModel.reverse(center.latitude, center.longitude)
            home != null -> useSaved(home)
            hasLocation -> goToMyLocation(true)
            else -> goToStartPoint()
        }
    }
    BackHandler { if (searchMode) searchMode = false else onDismiss() }

    Box(Modifier.fillMaxSize().background(AppColors.Canvas)) {
        PickerMap(
            start = center,
            moveTo = moveTo,
            onMoved = { moveTo = null },
            onSettled = { point ->
                center = point
                // Landed on a search result or saved address: keep its name instead of looking the spot up again
                // (within 10 m: the map rounds the center a little when it moves there)
                val known = state.place?.let { haversineKm(it.latitude, it.longitude, point.latitude, point.longitude) < 0.01 } == true
                if (!known) {
                    onSaved = null
                    viewModel.reverse(point.latitude, point.longitude)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        // Fixed pin: its tip marks the map's center
        Icon(
            Icons.Rounded.LocationOn,
            contentDescription = null,
            tint = AppColors.Primary,
            modifier = Modifier.align(Alignment.Center).offset(y = (-22).dp).size(44.dp),
        )
        Box(Modifier.align(Alignment.Center).size(10.dp).clip(CircleShape).background(AppColors.Primary.copy(alpha = 0.35f)))
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = AppSpacing.ScreenMargin, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), onDismiss, surface = CircleSurface.Raised)
            Spacer(Modifier.width(10.dp))
            Row(
                Modifier.weight(1f).height(48.dp).floatingShadow(AppShapes.Pill).clip(AppShapes.Pill).background(AppColors.Surface)
                    .clickable { searchMode = true }.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, null, tint = AppColors.InkSecondary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.pick_search_hint), style = AppType.Body, color = AppColors.InkTertiary)
            }
        }
        if (!searchMode) {
            Column(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(top = 72.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Saved addresses: one tap puts the pin there
                if (mode == PickerMode.Request && saved.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        saved.forEach { address -> FilterPill(address.label, selected = onSaved?.id == address.id, onClick = { useSaved(address) }) }
                    }
                }
                // Location is off: say why the map isn't where they are, and offer to turn it on
                if (!hasLocation) {
                    Row(
                        Modifier.padding(horizontal = AppSpacing.ScreenMargin)
                            .clip(AppShapes.Pill).background(AppColors.Surface.copy(alpha = 0.92f)).clickable { requestMyLocation() }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.MyLocation, null, tint = AppColors.Primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.pick_location_off), style = AppType.Label, color = AppColors.InkPrimary)
                    }
                }
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = AppSpacing.ScreenMargin, vertical = 12.dp), verticalAlignment = Alignment.Bottom) {
                Text(stringResource(R.string.pick_map_attribution), style = AppType.Micro.copy(fontSize = 10.sp), color = AppColors.InkSecondary,
                    modifier = Modifier.clip(AppShapes.Pill).background(AppColors.Surface.copy(alpha = 0.8f)).padding(horizontal = 6.dp, vertical = 2.dp))
                Spacer(Modifier.weight(1f))
                CircleIconButton(Icons.Outlined.MyLocation, stringResource(R.string.cd_my_location), { requestMyLocation() }, surface = CircleSurface.Raised, enabled = !locating)
            }
            AddressSheet(
                mode = mode,
                place = state.place,
                resolving = state.resolving,
                note = note,
                onNote = { note = it.take(200) },
                label = label,
                onLabel = { label = it.take(30) },
                // A place that is already saved needs no "save" option
                canSave = mode == PickerMode.Request && onSaved == null,
                saveIt = saveIt,
                onSaveIt = { saveIt = it; if (it && label.isBlank()) label = defaultLabel(saved) },
                onConfirm = {
                    val place = state.place
                    val picked = PickedLocation(
                        center.latitude, center.longitude,
                        place?.fullAddress?.takeIf { it.isNotBlank() },
                        place?.name?.takeIf { it.isNotBlank() },
                        note.trim().ifBlank { null },
                        label = label.trim().takeIf { it.isNotBlank() && (mode == PickerMode.SavedAddress || (saveIt && onSaved == null)) },
                    )
                    if (mode == PickerMode.Request) viewModel.saveAddress(picked)
                    onConfirm(picked)
                },
            )
        }
        if (searchMode) {
            SearchPanel(
                query = query,
                onQuery = { query = it; viewModel.search(it, center) },
                state = state,
                center = center,
                onBack = { searchMode = false },
                onUseCurrent = { requestMyLocation() },
                onPick = { place ->
                    viewModel.choose(place)
                    moveTo = GeoPoint(place.latitude, place.longitude)
                    searchMode = false
                },
            )
        }
    }
}

@Composable
private fun AddressSheet(
    mode: PickerMode,
    place: Place?,
    resolving: Boolean,
    note: String,
    onNote: (String) -> Unit,
    label: String,
    onLabel: (String) -> Unit,
    canSave: Boolean,
    saveIt: Boolean,
    onSaveIt: (Boolean) -> Unit,
    onConfirm: () -> Unit,
) {
    val needsLabel = mode == PickerMode.SavedAddress || (canSave && saveIt)
    Column(
        Modifier.fillMaxWidth().floatingShadow(AppShapes.SheetTop).clip(AppShapes.SheetTop).background(AppColors.Surface)
            .navigationBarsPadding().imePadding().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 16.dp),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(width = 32.dp, height = 4.dp).clip(AppShapes.Pill).background(AppColors.SurfaceTrack))
        Spacer(Modifier.height(14.dp))
        Text(stringResource(when (mode) { PickerMode.Request -> R.string.pick_title; PickerMode.SavedAddress -> R.string.pick_title_saved; PickerMode.WorkLocation -> R.string.pick_title_work }), style = AppType.Title.copy(fontSize = 18.sp), color = AppColors.InkPrimary)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.LocationOn, null, tint = AppColors.Primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                when {
                    resolving && place == null -> Text(stringResource(R.string.pick_finding_address), style = AppType.BodyMuted)
                    place == null || place.name.isBlank() -> Text(stringResource(R.string.pick_unknown_address), style = AppType.RowTitle, color = AppColors.InkPrimary)
                    else -> {
                        Text(place.name, style = AppType.RowTitle, color = if (resolving) AppColors.InkTertiary else AppColors.InkPrimary, maxLines = 1)
                        if (place.area.isNotBlank()) Text(place.area, style = AppType.BodyMuted, maxLines = 2)
                    }
                }
            }
        }
        if (mode == PickerMode.SavedAddress) {
            Spacer(Modifier.height(14.dp))
            InputField(label, onLabel, label = stringResource(R.string.address_label), placeholder = stringResource(R.string.address_label_hint),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next))
        }
        if (mode != PickerMode.WorkLocation) {
        Spacer(Modifier.height(14.dp))
        InputField(
            note, onNote,
            label = stringResource(R.string.pick_note_label),
            placeholder = stringResource(R.string.pick_note_hint),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        )
        }
        if (canSave) {
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().clickable { onSaveIt(!saveIt) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (saveIt) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder, null, tint = AppColors.Primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.pick_save_address), style = AppType.Body, color = AppColors.InkPrimary, modifier = Modifier.weight(1f))
                Switch(checked = saveIt, onCheckedChange = onSaveIt)
            }
            if (saveIt) {
                InputField(label, onLabel, label = stringResource(R.string.address_label), placeholder = stringResource(R.string.address_label_hint),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done))
            }
        }
        Spacer(Modifier.height(14.dp))
        PillButton(
            stringResource(when (mode) { PickerMode.Request -> R.string.pick_confirm; PickerMode.SavedAddress -> R.string.address_save; PickerMode.WorkLocation -> R.string.pick_confirm_work }),
            onConfirm,
            Modifier.fillMaxWidth(),
            enabled = !needsLabel || label.isNotBlank(),
        )
    }
}

@Composable
private fun SearchPanel(
    query: String,
    onQuery: (String) -> Unit,
    state: PickerState,
    center: GeoPoint,
    onBack: () -> Unit,
    onUseCurrent: () -> Unit,
    onPick: (Place) -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(Modifier.fillMaxSize().background(AppColors.Canvas).statusBarsPadding().imePadding()) {
        // Bottom-aligned so the back button lines up with the field, not its label
        Row(Modifier.fillMaxWidth().padding(horizontal = AppSpacing.ScreenMargin, vertical = 12.dp), verticalAlignment = Alignment.Bottom) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), onBack, modifier = Modifier.padding(bottom = 6.dp))
            Spacer(Modifier.width(10.dp))
            InputField(
                query, onQuery,
                label = stringResource(R.string.pick_search_hint),
                placeholder = stringResource(R.string.pick_search_hint),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Search),
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.CardGap),
        ) {
            ResultsCard {
                ResultRow(Icons.Outlined.MyLocation, stringResource(R.string.pick_use_current), stringResource(R.string.pick_current_hint), null, onUseCurrent)
            }
            val message = when {
                query.trim().length in 1..2 -> stringResource(R.string.pick_min_chars)
                state.searchFailed -> stringResource(R.string.pick_search_failed)
                state.searched && !state.searching && state.results.isEmpty() -> stringResource(R.string.pick_no_results)
                else -> null
            }
            if (state.results.isNotEmpty() || state.searching) {
                Text(stringResource(R.string.pick_results), style = AppType.Label, color = AppColors.InkSecondary, modifier = Modifier.padding(start = 4.dp))
            }
            if (state.searching) {
                Text(stringResource(R.string.pick_finding_address), style = AppType.BodyMuted, modifier = Modifier.padding(start = 4.dp))
            } else if (state.results.isNotEmpty()) {
                ResultsCard {
                    state.results.forEachIndexed { index, place ->
                        if (index > 0) HorizontalDivider(color = AppColors.Hairline)
                        val km = haversineKm(center.latitude, center.longitude, place.latitude, place.longitude)
                        ResultRow(Icons.Outlined.LocationOn, place.name, place.area.ifBlank { null }, Formatters.distance(km)) { onPick(place) }
                    }
                }
            }
            message?.let { Text(it, style = AppType.BodyMuted, modifier = Modifier.padding(start = 4.dp)) }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ResultsCard(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(AppShapes.Card).background(AppColors.Surface).padding(horizontal = 16.dp, vertical = 4.dp),
    ) { content() }
}

@Composable
private fun ResultRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String?, meta: String?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(AppColors.PrimarySoft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = AppColors.Primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = AppType.RowTitle.copy(fontSize = 15.sp), color = AppColors.InkPrimary, maxLines = 1)
            if (subtitle != null) Text(subtitle, style = AppType.BodyMuted, maxLines = 2)
        }
        if (meta != null) {
            Spacer(Modifier.width(8.dp))
            Text(meta, style = AppType.Label, color = AppColors.InkSecondary)
        }
    }
}

/**
 * Draggable OpenStreetMap view. Reports the center once the map stops moving; [moveTo] makes it
 * animate to a point (then [onMoved] clears it).
 */
@Composable
private fun PickerMap(start: GeoPoint, moveTo: GeoPoint?, onMoved: () -> Unit, onSettled: (GeoPoint) -> Unit, modifier: Modifier = Modifier) {
    if (LocalInspectionMode.current) {
        Box(modifier.background(AppColors.SurfaceSunken))
        return
    }
    val context = LocalContext.current
    val map = remember {
        Configuration.getInstance().load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        Configuration.getInstance().userAgentValue = context.packageName
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 5.0
            controller.setZoom(17.0)
            controller.setCenter(start)
        }
    }
    DisposableEffect(map) {
        // Fires once the map has been still for a moment, so dragging doesn't flood the address lookup
        val listener = DelayedMapListener(object : MapListener {
            override fun onScroll(event: ScrollEvent?): Boolean { onSettled(map.mapCenter as GeoPoint); return false }
            override fun onZoom(event: ZoomEvent?): Boolean = false
        }, 500)
        map.addMapListener(listener)
        onDispose {
            map.removeMapListener(listener)
            map.onDetach()
        }
    }
    LaunchedEffect(moveTo) {
        moveTo?.let {
            map.controller.animateTo(it, 17.0, 600L)
            onMoved()
        }
    }
    AndroidView(factory = { map }, modifier = modifier)
}

/** "Home" for the first saved address, "Office" for the second, then empty for the customer to name. */
private fun defaultLabel(saved: List<SavedAddress>): String = when {
    saved.none { it.label.equals("Home", ignoreCase = true) } -> "Home"
    saved.none { it.label.equals("Office", ignoreCase = true) } -> "Office"
    else -> ""
}

/** The service area from the server's config (the app's own copy until it loads). */
private fun defaultPoint() = RemoteConfig.current.defaultLocation.let { GeoPoint(it.latitude, it.longitude) }

private fun Context.hasFineLocation() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
