package com.servicescout.app.ui.customer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.data.model.ServiceCategory
import com.servicescout.app.ui.auth.AuthViewModel

fun categoryIcon(name: String) = when {
    name.contains("AC", ignoreCase = true) -> Icons.Default.AcUnit
    name.contains("Washing", ignoreCase = true) -> Icons.Default.LocalLaundryService
    name.contains("Refrigerator", ignoreCase = true) -> Icons.Default.Kitchen
    name.contains("Water", ignoreCase = true) -> Icons.Default.WaterDrop
    else -> Icons.Default.Build
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerHomeScreen(
    onCategorySelected: (ServiceCategory) -> Unit,
    onRequestSelected: (String) -> Unit,
    onHistorySelected: () -> Unit,
    onLogout: () -> Unit
) {
    val viewModel: CustomerHomeViewModel = hiltViewModel()
    val authViewModel: AuthViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()

    // Refresh when screen is displayed
    LaunchedEffect(Unit) { viewModel.load() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ServiceScout", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onHistorySelected) {
                        Icon(Icons.Default.History, contentDescription = "Booking History")
                    }
                    IconButton(onClick = { authViewModel.logout(onLogout) }) {
                        Icon(Icons.Default.Logout, contentDescription = "Logout")
                    }
                }
            )
        }
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (state.error != null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Error loading data", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(state.error ?: "", color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { viewModel.load() }) { Text("Retry") }
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
                item {
                    Text("What needs fixing?", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(vertical = 16.dp))
                }
                item {
                    val cats = state.categories
                    Column {
                        for (row in cats.chunked(2)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                row.forEach { cat ->
                                    Card(
                                        modifier = Modifier.weight(1f).aspectRatio(1f).clickable { onCategorySelected(cat) },
                                        elevation = CardDefaults.cardElevation(2.dp)
                                    ) {
                                        Column(
                                            Modifier.fillMaxSize().padding(16.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Icon(categoryIcon(cat.name), contentDescription = cat.name, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                                            Spacer(Modifier.height(8.dp))
                                            Text(cat.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text("Rp ${cat.basePrice.toLong()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
                item {
                    Text("My Requests", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 12.dp))
                }
                if (state.myRequests.isEmpty()) {
                    item { Text("No requests yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else {
                    items(state.myRequests.take(5)) { req ->
                        Card(Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { onRequestSelected(req.id) }) {
                            ListItem(
                                headlineContent = { Text(req.category?.name ?: "Unknown Category") },
                                supportingContent = { Text(req.description.take(60), maxLines = 1) },
                                trailingContent = {
                                    Column(horizontalAlignment = Alignment.End) {
                                        AssistChip(onClick = {}, label = { Text(req.status, style = MaterialTheme.typography.labelSmall) })
                                        if (!req.bookings.isNullOrEmpty()) {
                                            Text("Booking: ${req.bookings.first().status}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            )
                        }
                    }
                    item {
                        TextButton(onClick = onHistorySelected, modifier = Modifier.fillMaxWidth()) {
                            Text("View All Bookings")
                        }
                    }
                }
            }
        }
    }
}
