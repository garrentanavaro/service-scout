package com.servicescout.app.ui.customer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.data.model.TechnicianMatch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TechnicianDetailScreen(
    match: TechnicianMatch,
    requestId: String,
    onBack: () -> Unit,
    onBook: () -> Unit
) {
    val viewModel: BookingViewModel = hiltViewModel()
    val profileState by viewModel.profileState.collectAsState()
    val repairRequest by viewModel.repairRequest.collectAsState()

    LaunchedEffect(match.id) { viewModel.loadTechnicianProfile(match.id) }
    LaunchedEffect(requestId) { viewModel.loadRepairRequest(requestId) }

    // Only show the book button if the request is still PENDING
    val requestIsPending = repairRequest == null || repairRequest?.status == "PENDING"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(match.name) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } }
            )
        },
        bottomBar = {
            BottomAppBar {
                if (requestIsPending) {
                    Button(onClick = onBook, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Text("Book This Technician – Rp ${match.basePrice.toLong()}")
                    }
                } else {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    ) {
                        Text(
                            "This request has already been booked.",
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    ) { padding ->
        if (profileState.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(72.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(match.name.take(1).uppercase(), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(match.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Star, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text(" %.1f (${match.totalReviews} reviews)".format(match.rating))
                            }
                            Text("${match.distanceKm} km away", color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
                item {
                    if (!match.bio.isNullOrBlank()) {
                        Text("About", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(match.bio ?: "")
                        Spacer(Modifier.height(12.dp))
                    }
                }
                item {
                    Text("Service Categories", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    match.serviceCategories.forEach { cat ->
                        AssistChip(onClick = {}, label = { Text(cat) }, modifier = Modifier.padding(end = 8.dp, top = 4.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                }
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Price Estimate", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            val fee = match.basePrice * 0.05
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Service price"); Text("Rp ${match.basePrice.toLong()}")
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Service fee (5%)"); Text("Rp ${fee.toLong()}")
                            }
                            HorizontalDivider(Modifier.padding(vertical = 8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Total", fontWeight = FontWeight.Bold); Text("Rp ${(match.basePrice + fee).toLong()}", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
                item {
                    Text("Reviews", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                }
                val reviews = profileState.reviews?.reviews ?: emptyList()
                if (reviews.isEmpty()) {
                    item { Text("No reviews yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else {
                    items(reviews) { review ->
                        Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    repeat(review.rating) { Icon(Icons.Default.Star, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp)) }
                                    Text(" ${review.customer?.name ?: "Customer"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (!review.comment.isNullOrBlank()) Text(review.comment ?: "", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}
