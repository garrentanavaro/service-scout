package com.servicescout.app.ui.customer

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingHistoryScreen(onBack: () -> Unit) {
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
                        Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                            ListItem(
                                headlineContent = { Text(booking.repairRequest?.category?.name ?: "Booking") },
                                supportingContent = {
                                    Text("Technician: ${booking.technician?.user?.name ?: "-"}")
                                },
                                trailingContent = {
                                    Column(horizontalAlignment = Alignment.End) {
                                        AssistChip(onClick = {}, label = { Text(booking.status, style = MaterialTheme.typography.labelSmall) })
                                        Text("Rp ${booking.totalPrice.toLong()}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
