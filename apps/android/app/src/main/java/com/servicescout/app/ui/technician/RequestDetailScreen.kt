package com.servicescout.app.ui.technician

import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestDetailScreen(
    bookingId: String,
    onBack: () -> Unit
) {
    val viewModel: RequestDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    var showAcceptDialog by remember { mutableStateOf(false) }
    var showDeclineDialog by remember { mutableStateOf(false) }
    var proposedDateTimeIso by remember { mutableStateOf("") }

    LaunchedEffect(bookingId) { viewModel.load(bookingId) }
    LaunchedEffect(state.isDone) { if (state.isDone) onBack() }

    // Date+Time picker for proposal
    fun showDateTimePicker() {
        val cal = Calendar.getInstance()
        DatePickerDialog(context, { _, y, m, d ->
            TimePickerDialog(context, { _, h, min ->
                val iso = "%04d-%02d-%02dT%02d:%02d:00.000Z".format(y, m + 1, d, h, min)
                proposedDateTimeIso = iso
                viewModel.proposeTime(bookingId, iso)
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Request Details") },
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
                    // Customer Info
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Customer", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(booking.customer.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text("📞 ${booking.customer.phone ?: booking.customer.email}", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    // Request Info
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

                    // Booking Info
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                Text("Scheduled", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(booking.scheduledAt.take(16).replace("T", " "), fontWeight = FontWeight.SemiBold)
                            }
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                Text("Price", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Rp ${booking.totalPrice.toLong()}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    // Action error
                    if (state.actionError != null) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                            Text(state.actionError ?: "", Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }

                    // Action Buttons (only show if still PENDING_ACCEPTANCE)
                    if (booking.status == "PENDING_ACCEPTANCE") {
                        if (state.isActing) {
                            Box(Modifier.fillMaxWidth(), Alignment.Center) { CircularProgressIndicator() }
                        } else {
                            Button(onClick = { showAcceptDialog = true }, Modifier.fillMaxWidth()) { Text("✓ Accept Request") }
                            OutlinedButton(onClick = { showDateTimePicker() }, Modifier.fillMaxWidth()) { Text("🕐 Propose New Time") }
                            OutlinedButton(
                                onClick = { showDeclineDialog = true },
                                Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) { Text("✗ Decline") }
                        }
                    }
                }

                // Accept confirmation dialog
                if (showAcceptDialog) {
                    AlertDialog(
                        onDismissRequest = { showAcceptDialog = false },
                        title = { Text("Accept Request") },
                        text = { Text("Are you sure you want to accept this job from ${booking.customer.name}?") },
                        confirmButton = {
                            Button(onClick = { showAcceptDialog = false; viewModel.accept(bookingId) }) { Text("Accept") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showAcceptDialog = false }) { Text("Cancel") }
                        }
                    )
                }

                // Decline confirmation dialog
                if (showDeclineDialog) {
                    AlertDialog(
                        onDismissRequest = { showDeclineDialog = false },
                        title = { Text("Decline Request") },
                        text = { Text("Are you sure you want to decline this job?") },
                        confirmButton = {
                            Button(
                                onClick = { showDeclineDialog = false; viewModel.decline(bookingId) },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) { Text("Decline") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDeclineDialog = false }) { Text("Cancel") }
                        }
                    )
                }
            }
        }
    }
}
