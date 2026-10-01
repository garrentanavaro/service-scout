package com.servicescout.app.ui.customer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.ui.components.StatusChip
import com.servicescout.app.ui.components.bookingStatusOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingHistoryScreen(
    onBack: () -> Unit,
    onBookingSelected: (String) -> Unit
) {
    val viewModel: BookingViewModel = hiltViewModel()
    val state by viewModel.historyState.collectAsState()

    LaunchedEffect(Unit) { viewModel.loadBookingHistory() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Booking History") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                state.bookings.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No bookings yet.") }
                else -> LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
                    items(state.bookings) { booking ->
                        Card(Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { onBookingSelected(booking.repairRequestId) }) {
                            Column {
                                ListItem(
                                    headlineContent = { Text(booking.repairRequest?.category?.name ?: "Booking") },
                                    supportingContent = {
                                        Text("Technician: ${booking.technician?.user?.name ?: "-"}\nDate: ${booking.scheduledAt.take(16).replace("T", " ")}")
                                    },
                                    trailingContent = {
                                        Column(horizontalAlignment = Alignment.End) {
                                            StatusChip(bookingStatusOf(booking.status))
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                "Rp ${booking.totalPrice.toLong()}",
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                )
                                if (booking.status == "RESCHEDULE_PROPOSED") {
                                    HorizontalDivider()
                                    Column(Modifier.padding(16.dp)) {
                                        Text("Technician proposed a new time:", style = MaterialTheme.typography.bodySmall)
                                        Text(booking.proposedAt?.take(16)?.replace("T", " ") ?: "-", fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = { viewModel.acceptProposal(booking.id) }, modifier = Modifier.weight(1f)) {
                                                Text("Accept")
                                            }
                                            OutlinedButton(onClick = { viewModel.rejectProposal(booking.id) }, modifier = Modifier.weight(1f)) {
                                                Text("Reject")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
