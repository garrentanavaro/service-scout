package com.servicescout.app.ui.customer

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.data.model.TechnicianMatch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingScreen(
    match: TechnicianMatch,
    requestId: String,
    onBack: () -> Unit,
    onConfirmed: () -> Unit,
    onNavigateHome: () -> Unit = {}
) {
    val context = LocalContext.current
    val viewModel: BookingViewModel = hiltViewModel()
    val bookingState by viewModel.bookingState.collectAsState()

    val timeSlots = listOf("08:00", "10:00", "13:00", "15:00", "17:00")
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    var selectedTime by remember { mutableStateOf(timeSlots[1]) }

    // Track if button has been tapped; only re-enable on Error
    var submitted by remember { mutableStateOf(false) }

    val dateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")
    val isValid = selectedDate != null

    // Re-enable button when API returns an error
    LaunchedEffect(bookingState) {
        when (bookingState) {
            is BookingState.Success -> onConfirmed()
            is BookingState.Error -> submitted = false  // re-enable so user can fix & retry
            else -> {}
        }
    }

    val datePicker = remember {
        val cal = Calendar.getInstance()
        DatePickerDialog(
            context,
            { _, y, m, d -> selectedDate = LocalDate.of(y, m + 1, d) },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).apply { datePicker.minDate = System.currentTimeMillis() + 86400000 }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Book ${match.name}") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Select Date", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { datePicker.show() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.CalendarToday, null)
                        Spacer(Modifier.width(8.dp))
                        Text(selectedDate?.format(dateFormatter) ?: "Choose a date")
                    }
                }
            }

            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Select Time", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Column(Modifier.selectableGroup()) {
                        timeSlots.forEach { slot ->
                            Row(
                                Modifier.fillMaxWidth().selectable(selected = selectedTime == slot, onClick = { selectedTime = slot }, role = Role.RadioButton).padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = selectedTime == slot, onClick = null)
                                Spacer(Modifier.width(8.dp))
                                Text(slot)
                            }
                        }
                    }
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Price Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val fee = match.basePrice * 0.05
                    val total = match.basePrice + fee
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Base price"); Text("Rp ${match.basePrice.toLong()}") }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Service fee (5%)"); Text("Rp ${fee.toLong()}") }
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Total", fontWeight = FontWeight.Bold); Text("Rp ${total.toLong()}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
                }
            }

            // Show parsed error message from backend, not raw HTTP string
            if (bookingState is BookingState.Error) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        (bookingState as BookingState.Error).message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Button(
                onClick = {
                    submitted = true
                    val dt = LocalDateTime.of(selectedDate!!, java.time.LocalTime.of(selectedTime.split(":")[0].toInt(), 0))
                    val iso = dt.atOffset(ZoneOffset.UTC).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                    viewModel.createBooking(requestId, match.id, iso)
                },
                // Disabled while loading OR after successful first tap (until error resets it)
                enabled = isValid && bookingState !is BookingState.Loading && !submitted,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (bookingState is BookingState.Loading) CircularProgressIndicator(Modifier.size(24.dp))
                else Text("Confirm Booking")
            }
        }
    }
}
