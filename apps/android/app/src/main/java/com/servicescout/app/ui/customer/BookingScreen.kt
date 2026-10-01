package com.servicescout.app.ui.customer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.model.TechnicianMatch
import com.servicescout.app.ui.components.FloatingCard
import com.servicescout.app.ui.components.PrimaryCta
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.theme.AppSpacing

/**
 * Full-screen version of the C6 booking summary. The main flow now books from the C5 sheet;
 * this route is kept so the existing navigation contract still works.
 */
@Composable
fun BookingScreen(
    match: TechnicianMatch,
    requestId: String,
    onBack: () -> Unit,
    onConfirmed: () -> Unit,
) {
    val context = LocalContext.current
    val viewModel: BookingViewModel = hiltViewModel()
    val bookingState by viewModel.bookingState.collectAsState()
    val repairRequest by viewModel.repairRequest.collectAsState()
    var at by remember { mutableStateOf(defaultBookingTime()) }
    // Prevent double-tap; re-enable only if the API returns an error
    var submitted by remember { mutableStateOf(false) }

    LaunchedEffect(requestId) { viewModel.loadRepairRequest(requestId) }
    LaunchedEffect(bookingState) {
        when (bookingState) {
            is BookingState.Success -> onConfirmed()
            is BookingState.Error -> submitted = false
            else -> {}
        }
    }

    Box(Modifier.fillMaxSize().canvasBackground()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.book_title, firstName(match.name)), onBack = onBack)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
            ) {
                Spacer(Modifier.height(8.dp))
                FloatingCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                    BookingSummary(
                        match = match,
                        categoryName = repairRequest?.category?.name,
                        at = at,
                        onPickDate = { showBookingDatePicker(context, at) { at = it } },
                        onPickTime = { showBookingTimePicker(context, at) { at = it } },
                        error = (bookingState as? BookingState.Error)?.message,
                    )
                }
                Spacer(Modifier.height(140.dp))
            }
        }
        PrimaryCta(
            stringResource(R.string.send_request),
            onClick = {
                submitted = true
                viewModel.createBooking(requestId, match.id, at.toApiIso())
            },
            modifier = Modifier.align(Alignment.BottomCenter),
            enabled = !submitted,
            loading = bookingState is BookingState.Loading,
        )
    }
}
