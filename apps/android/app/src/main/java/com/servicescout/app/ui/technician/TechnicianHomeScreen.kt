package com.servicescout.app.ui.technician

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.data.model.TechnicianBooking
import com.servicescout.app.ui.components.StatusChip
import com.servicescout.app.ui.components.bookingStatusOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TechnicianHomeScreen(
    onRequestSelected: (String) -> Unit,
    onViewAllRequests: () -> Unit,
    onViewAllJobs: () -> Unit,
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit
) {
    val viewModel: TechnicianHomeViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ServiceScout") },
                actions = {
                    state.profile?.let { profile ->
                        Text(
                            if (profile.isAvailable) "Available" else "Offline",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (profile.isAvailable) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Switch(
                            checked = profile.isAvailable,
                            onCheckedChange = { viewModel.toggleAvailability(profile.isAvailable) },
                            enabled = !state.isTogglingAvailability
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = onLogout) { Icon(Icons.Default.ExitToApp, "Logout") }
                }
            )
        },
        bottomBar = { TechnicianBottomBar("tech_home", onNavigate) }
    ) { padding ->
        when {
            state.isLoading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
            state.error != null -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Error: ${state.error}", color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { viewModel.load() }) { Text("Retry") }
                }
            }
            else -> {
                val bookings = state.bookings
                val pending = bookings.filter { it.status == "PENDING_ACCEPTANCE" }
                val active = bookings.filter { it.status in listOf("SCHEDULED", "IN_PROGRESS") }
                val profile = state.profile

                LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
                    // Stats row
                    item {
                        Spacer(Modifier.height(16.dp))
                        profile?.let {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatCard("Today's Jobs", "${active.size}", Modifier.weight(1f))
                                StatCard("Rating", "%.1f".format(it.rating), Modifier.weight(1f))
                                StatCard("Reviews", "${it.totalReviews}", Modifier.weight(1f))
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }

                    // Pending Requests section
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Pending Requests", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (pending.size > 3) TextButton(onClick = onViewAllRequests) { Text("View All") }
                        }
                        Spacer(Modifier.height(8.dp))
                    }

                    if (pending.isEmpty()) {
                        item { Text("No pending requests.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(pending.take(3)) { booking ->
                            BookingCard(booking, onClick = { onRequestSelected(booking.id) })
                        }
                    }

                    // Active Jobs section
                    item {
                        Spacer(Modifier.height(24.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Active Jobs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (active.size > 3) TextButton(onClick = onViewAllJobs) { Text("View All") }
                        }
                        Spacer(Modifier.height(8.dp))
                    }

                    if (active.isEmpty()) {
                        item { Text("No active jobs.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(active.take(3)) { booking ->
                            BookingCard(booking, onClick = { onRequestSelected(booking.id) })
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun BookingCard(booking: TechnicianBooking, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable(onClick = onClick)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(booking.customer.name, fontWeight = FontWeight.SemiBold)
                Text(booking.repairRequest.category.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    booking.repairRequest.description.take(60) + if (booking.repairRequest.description.length > 60) "…" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                StatusChip(bookingStatusOf(booking.status))
                Spacer(Modifier.height(4.dp))
                Text("Rp ${booking.totalPrice.toLong()}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
