package com.servicescout.app.ui.technician

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Work
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.R
import com.servicescout.app.data.model.TechnicianProfile
import com.servicescout.app.data.repository.TechnicianRepository
import com.servicescout.app.ui.components.BottomNav
import com.servicescout.app.ui.components.CenterFab
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.components.FabKind
import com.servicescout.app.ui.components.NavTab
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastState
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.rememberToastState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Existing technician tab routes. */
object TechnicianRoutes {
    const val HOME = "tech_home"
    const val JOBS = "tech_jobs"
    const val EARNINGS = "tech_earnings"
    const val PROFILE = "tech_profile"
}

val technicianTabs = listOf(
    NavTab(TechnicianRoutes.HOME, Icons.Outlined.Home, R.string.nav_home),
    NavTab(TechnicianRoutes.JOBS, Icons.Outlined.Work, R.string.nav_jobs),
    NavTab(TechnicianRoutes.EARNINGS, Icons.Outlined.Payments, R.string.nav_earnings),
    NavTab(TechnicianRoutes.PROFILE, Icons.Outlined.Person, R.string.nav_profile),
)

data class AvailabilityState(
    val isAvailable: Boolean? = null,
    val isUpdating: Boolean = false,
    val failed: Boolean = false,
)

/** Online/offline for tabs other than Home (Home keeps using TechnicianHomeViewModel). */
@HiltViewModel
class TechnicianAvailabilityViewModel @Inject constructor(
    private val repository: TechnicianRepository
) : ViewModel() {
    private val _state = MutableStateFlow(AvailabilityState())
    val state: StateFlow<AvailabilityState> = _state

    init {
        viewModelScope.launch {
            try {
                _state.value = AvailabilityState(isAvailable = repository.getProfile().isAvailable)
            } catch (_: Exception) {
                // FAB stays in its neutral state until a toggle succeeds
            }
        }
    }

    fun setAvailable(available: Boolean, onDone: (TechnicianProfile?) -> Unit = {}) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isUpdating = true, failed = false)
            try {
                val profile = repository.updateAvailability(available)
                _state.value = AvailabilityState(isAvailable = profile.isAvailable)
                onDone(profile)
            } catch (_: Exception) {
                _state.value = _state.value.copy(isUpdating = false, failed = true)
                onDone(null)
            }
        }
    }
}

/**
 * Canvas + fixed bottom nav with the Online/Offline FAB. Going offline asks first;
 * going online happens immediately and confirms with a toast (handoff §7.1 / T1).
 */
@Composable
fun TechnicianShell(
    activeRoute: String,
    onNavigateTab: (String) -> Unit,
    isAvailable: Boolean?,
    isUpdating: Boolean,
    onSetAvailable: (Boolean) -> Unit,
    toastState: ToastState = rememberToastState(),
    content: @Composable BoxScope.() -> Unit,
) {
    var confirmOffline by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().canvasBackground()) {
        content()
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
        BottomNav(
            tabs = technicianTabs,
            activeRoute = activeRoute,
            onSelect = onNavigateTab,
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            val online = isAvailable == true
            CenterFab(
                kind = when {
                    isUpdating -> FabKind.Loading
                    online -> FabKind.Online
                    else -> FabKind.Offline
                },
                onClick = { if (online) confirmOffline = true else onSetAvailable(true) },
                label = stringResource(if (online) R.string.fab_online else R.string.fab_offline),
            )
        }
    }

    if (confirmOffline) {
        ConfirmSheet(
            title = stringResource(R.string.go_offline_title),
            body = stringResource(R.string.go_offline_body),
            confirmText = stringResource(R.string.go_offline),
            dismissText = stringResource(R.string.stay_online),
            onConfirm = { confirmOffline = false; onSetAvailable(false) },
            onDismiss = { confirmOffline = false },
        )
    }
}

/** Shell for Jobs / Earnings / Profile: wires the FAB to its own availability ViewModel. */
@Composable
fun TechnicianTabShell(
    activeRoute: String,
    onNavigateTab: (String) -> Unit,
    toastState: ToastState = rememberToastState(),
    content: @Composable BoxScope.() -> Unit,
) {
    val viewModel: TechnicianAvailabilityViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val onlineText = stringResource(R.string.toast_online)
    val offlineText = stringResource(R.string.toast_offline)
    val failedText = stringResource(R.string.toast_update_failed)

    TechnicianShell(
        activeRoute = activeRoute,
        onNavigateTab = onNavigateTab,
        isAvailable = state.isAvailable,
        isUpdating = state.isUpdating,
        onSetAvailable = { available ->
            viewModel.setAvailable(available) { profile ->
                when {
                    profile == null -> toastState.show(failedText)
                    profile.isAvailable -> toastState.show(onlineText, ToastTone.Primary)
                    else -> toastState.show(offlineText)
                }
            }
        },
        toastState = toastState,
        content = content,
    )
}

/** Shows a toast when Home's availability toggle finishes. */
@Composable
fun AvailabilityToastEffect(isAvailable: Boolean?, isUpdating: Boolean, toastState: ToastState) {
    var wasUpdating by remember { mutableStateOf(false) }
    val onlineText = stringResource(R.string.toast_online)
    val offlineText = stringResource(R.string.toast_offline)
    LaunchedEffect(isUpdating) {
        if (wasUpdating && !isUpdating && isAvailable != null) {
            if (isAvailable) toastState.show(onlineText, ToastTone.Primary) else toastState.show(offlineText)
        }
        wasUpdating = isUpdating
    }
}
