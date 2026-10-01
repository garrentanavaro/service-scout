package com.servicescout.app.ui.technician

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.model.TechnicianBooking
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.EmptyState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.PreviewData
import com.servicescout.app.ui.components.StackedCards
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.theme.AppSpacing

@Composable
fun RequestListScreen(
    onBack: () -> Unit,
    onRequestSelected: (String) -> Unit
) {
    val viewModel: RequestListViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) { viewModel.load() }

    Column(Modifier.fillMaxSize().canvasBackground()) {
        TopBar(stringResource(R.string.new_requests), onBack = onBack)
        when {
            state.isLoading && state.bookings.isEmpty() -> LoadingPattern(Modifier.padding(top = 8.dp))
            state.error != null -> CenteredState(Modifier.weight(1f)) { ErrorState(onRetry = { viewModel.load() }) }
            else -> RequestListContent(state.bookings, onRequestSelected, Modifier.weight(1f))
        }
    }
}

/** T3: every request still awaiting an answer, newest first; tap to answer on T2. */
@Composable
private fun RequestListContent(bookings: List<TechnicianBooking>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    if (bookings.isEmpty()) {
        CenteredState(modifier) {
            EmptyState(Icons.Outlined.Inbox, stringResource(R.string.no_new_requests_title), stringResource(R.string.no_new_requests_body))
        }
        return
    }
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin).navigationBarsPadding()) {
        Spacer(Modifier.height(8.dp))
        StackedCards(bookings, expandedIndex = null, onCardClick = { onOpen(bookings[it].id) }) { booking, _ ->
            IncomingRequestCard(booking, distanceKm = null, expanded = false, onAccept = {}, onPropose = {}, onDecline = {})
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Preview(widthDp = 360, heightDp = 700)
@Composable
private fun RequestListPreview() {
    Column(Modifier.canvasBackground()) {
        RequestListContent(listOf(PreviewData.techBooking("PENDING_ACCEPTANCE"), PreviewData.techBooking("PENDING_ACCEPTANCE", id = "tb-2")), {})
    }
}
