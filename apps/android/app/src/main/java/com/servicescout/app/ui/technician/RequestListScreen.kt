package com.servicescout.app.ui.technician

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
fun RequestListScreen(
    onBack: () -> Unit,
    onRequestSelected: (String) -> Unit
) {
    val viewModel: RequestListViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pending Requests") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                state.error != null -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(state.error ?: "", color = MaterialTheme.colorScheme.error)
                        Button(onClick = { viewModel.load() }) { Text("Retry") }
                    }
                }
                state.bookings.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text("No pending requests.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
                    items(state.bookings) { booking ->
                        Card(Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { onRequestSelected(booking.id) }) {
                            Column(Modifier.padding(16.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(booking.customer.name, fontWeight = FontWeight.Bold)
                                    StatusChip(bookingStatusOf(booking.status))
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(booking.repairRequest.category.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                Text(booking.repairRequest.description.take(80), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("📅 ${booking.scheduledAt.take(16).replace("T", " ")}", style = MaterialTheme.typography.labelSmall)
                                    Text("Rp ${booking.totalPrice.toLong()}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
