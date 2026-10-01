package com.servicescout.app.ui.technician

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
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
fun JobDetailScreen(
    jobId: String,
    onBack: () -> Unit
) {
    val viewModel: JobDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()

    LaunchedEffect(jobId) { viewModel.load(jobId) }
    LaunchedEffect(state.isDone) { if (state.isDone) onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Job Details") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } }
            )
        }
    ) { padding ->
        when {
            state.isLoading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
            state.error != null -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { Text(state.error ?: "") }
            else -> state.booking?.let { booking ->
                Column(
                    Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Status", style = MaterialTheme.typography.titleMedium)
                        StatusChip(bookingStatusOf(booking.status))
                    }

                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Customer", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(booking.customer.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text("📞 ${booking.customer.phone ?: booking.customer.email}", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Service Request", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(booking.repairRequest.category.name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            Text(booking.repairRequest.description)
                            HorizontalDivider()
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocationOn, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "%.4f, %.4f".format(booking.repairRequest.latitude, booking.repairRequest.longitude),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                Text("Scheduled", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(booking.scheduledAt.take(16).replace("T", " "), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (state.actionError != null) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                            Text(state.actionError ?: "", Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }

                    if (state.isActing) {
                        Box(Modifier.fillMaxWidth(), Alignment.Center) { CircularProgressIndicator() }
                    } else {
                        if (booking.status == "SCHEDULED") {
                            Button(onClick = { viewModel.startJob(jobId) }, Modifier.fillMaxWidth()) { Text("▶ Start Job") }
                        } else if (booking.status == "IN_PROGRESS") {
                            Button(onClick = { viewModel.completeJob(jobId) }, Modifier.fillMaxWidth()) { Text("✓ Mark Complete") }
                        }
                        // Placeholder for Chat (Phase 5)
                        OutlinedButton(onClick = { /* TODO Phase 5 */ }, Modifier.fillMaxWidth()) { Text("💬 Chat with Customer") }
                    }
                }
            }
        }
    }
}
