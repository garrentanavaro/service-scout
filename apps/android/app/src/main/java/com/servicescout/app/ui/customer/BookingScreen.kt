package com.servicescout.app.ui.customer

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.data.model.TechnicianMatch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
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

    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    var selectedTime by remember { mutableStateOf<LocalTime?>(null) }

    // Prevent double-tap; re-enable only if API returns error
    var submitted by remember { mutableStateOf(false) }

    val dateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")
    val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    val isValid = selectedDate != null && selectedTime != null

    LaunchedEffect(bookingState) {
        when (bookingState) {
            is BookingState.Success -> onConfirmed()
            is BookingState.Error -> submitted = false
            else -> {}
        }
    }

    val cal = Calendar.getInstance()

    val datePicker = remember {
        DatePickerDialog(
            context,
            { _, y, m, d -> selectedDate = LocalDate.of(y, m + 1, d) },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).apply { datePicker.minDate = System.currentTimeMillis() + 86400000 }
    }

    val timePicker = remember {
        TimePickerDialog(
            context,
            { _, hour, minute -> selectedTime = LocalTime.of(hour, minute) },
            cal.get(Calendar.HOUR_OF_DAY),
            0, // default to top of hour
            true // 24-hour format
        )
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

            // Date picker card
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

            // Time picker card
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Select Time", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { timePicker.show() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Schedule, null)
                        Spacer(Modifier.width(8.dp))
                        Text(selectedTime?.format(timeFormatter) ?: "Choose a time")
                    }
                }
            }

            // Price breakdown
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Price Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val fee = match.basePrice * 0.05
                    val total = match.basePrice + fee
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Base price"); Text("Rp ${match.basePrice.toLong()}") }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Service fee (5%)"); Text("Rp ${fee.toLong()}") }
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total", fontWeight = FontWeight.Bold)
                        Text("Rp ${total.toLong()}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // Parsed backend error message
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
                    val dt = LocalDateTime.of(selectedDate!!, selectedTime!!)
                    val iso = dt.atOffset(ZoneOffset.UTC).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                    viewModel.createBooking(requestId, match.id, iso)
                },
                enabled = isValid && bookingState !is BookingState.Loading && !submitted,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (bookingState is BookingState.Loading) {
                    CircularProgressIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text("Send Request to Technician")
                }
            }
        }
    }
}
