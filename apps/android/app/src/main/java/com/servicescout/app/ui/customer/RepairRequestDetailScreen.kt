package com.servicescout.app.ui.customer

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
import coil.compose.AsyncImage
import com.servicescout.app.ui.components.StatusChip
import com.servicescout.app.ui.components.bookingStatusOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepairRequestDetailScreen(
    requestId: String,
    onBack: () -> Unit
) {
    val viewModel: RepairRequestDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()

    LaunchedEffect(requestId) { viewModel.load(requestId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Request Details") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } }
            )
        }
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (state.error != null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { Text("Error: ${state.error}") }
        } else {
            state.request?.let { req ->
                Column(Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Request Info
                    Text("Service Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Category", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(req.category?.name ?: "-", fontWeight = FontWeight.SemiBold)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Status", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                AssistChip(onClick = {}, label = { Text(req.status, style = MaterialTheme.typography.labelSmall) })
                            }
                            HorizontalDivider()
                            Text("Description", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(req.description, style = MaterialTheme.typography.bodyMedium)
                            if (req.photoUrl != null) {
                                Spacer(Modifier.height(8.dp))
                                AsyncImage(model = req.photoUrl, contentDescription = "Attached photo", modifier = Modifier.fillMaxWidth().height(160.dp))
                            }
                            HorizontalDivider()
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocationOn, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(4.dp))
                                Text("%.4f, %.4f".format(req.latitude, req.longitude), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    // Booking Info
                    Text("Booking Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val booking = req.bookings?.firstOrNull()
                    if (booking != null) {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Technician", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(booking.technician?.user?.name ?: "-", fontWeight = FontWeight.SemiBold)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Scheduled Time", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    // Normally we format this properly
                                    Text(booking.scheduledAt.take(16).replace("T", " "), fontWeight = FontWeight.SemiBold)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Status", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    StatusChip(bookingStatusOf(booking.status))
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Total Price", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Rp ${booking.totalPrice.toLong()}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                                
                                // Conditional UI based on Booking Status
                                Spacer(Modifier.height(8.dp))
                                when (booking.status) {
                                    "RESCHEDULE_PROPOSED" -> {
                                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                                            Column(Modifier.padding(12.dp)) {
                                                Text("Technician proposed a new time:", style = MaterialTheme.typography.bodySmall)
                                                Text(booking.proposedAt?.take(16)?.replace("T", " ") ?: "-", fontWeight = FontWeight.Bold)
                                                Spacer(Modifier.height(8.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Button(onClick = { viewModel.acceptProposal(booking.id, req.id) }, modifier = Modifier.weight(1f)) {
                                                        Text("Accept")
                                                    }
                                                    OutlinedButton(onClick = { viewModel.rejectProposal(booking.id, req.id) }, modifier = Modifier.weight(1f)) {
                                                        Text("Reject")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    "SCHEDULED", "IN_PROGRESS" -> {
                                        OutlinedButton(onClick = { /* Placeholder */ }, modifier = Modifier.fillMaxWidth()) {
                                            Text("Track Booking")
                                        }
                                    }
                                    "COMPLETED" -> {
                                        Button(onClick = { /* Placeholder */ }, modifier = Modifier.fillMaxWidth()) {
                                            Text("Leave Review")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Text("No booking yet for this request.", modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
