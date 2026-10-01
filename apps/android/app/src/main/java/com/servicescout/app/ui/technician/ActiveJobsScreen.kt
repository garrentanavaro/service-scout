package com.servicescout.app.ui.technician

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
fun ActiveJobsScreen(
    onNavigate: (String) -> Unit,
    onJobSelected: (String) -> Unit
) {
    val viewModel: ActiveJobsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Scheduled", "In Progress")

    Scaffold(
        topBar = { TopAppBar(title = { Text("Active Jobs") }) },
        bottomBar = { TechnicianBottomBar("tech_jobs", onNavigate) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = selectedTabIndex) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        text = { Text(title) }
                    )
                }
            }

            Box(Modifier.fillMaxSize()) {
                when {
                    state.isLoading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                    state.error != null -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(state.error ?: "", color = MaterialTheme.colorScheme.error)
                            Button(onClick = { viewModel.load() }) { Text("Retry") }
                        }
                    }
                    else -> {
                        val jobsToShow = if (selectedTabIndex == 0) state.scheduled else state.inProgress
                        if (jobsToShow.isEmpty()) {
                            Box(Modifier.fillMaxSize(), Alignment.Center) {
                                Text("No jobs found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
                                items(jobsToShow) { booking ->
                                    Card(Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { onJobSelected(booking.id) }) {
                                        Column(Modifier.padding(16.dp)) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Text(booking.customer.name, fontWeight = FontWeight.Bold)
                                                StatusChip(bookingStatusOf(booking.status))
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(booking.repairRequest.category.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                            Spacer(Modifier.height(8.dp))
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("📅 ${booking.scheduledAt.take(16).replace("T", " ")}", style = MaterialTheme.typography.labelSmall)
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
