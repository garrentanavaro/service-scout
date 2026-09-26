package com.servicescout.app.ui.customer

import androidx.compose.foundation.clickable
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
fun MatchingScreen(
    requestId: String,
    onBack: () -> Unit,
    onTechnicianSelected: (TechnicianMatch) -> Unit
) {
    val viewModel: MatchingViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()

    LaunchedEffect(requestId) { viewModel.loadMatches(requestId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Available Technicians") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val s = state) {
                is MatchingState.Loading -> {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(16.dp))
                        Text("Finding technicians near you...")
                    }
                }
                is MatchingState.Error -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(s.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is MatchingState.Success -> {
                    if (s.matches.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No technicians available. Try broadening your request.", style = MaterialTheme.typography.bodyLarge)
                        }
                    } else {
                        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
                            items(s.matches) { tech ->
                                TechnicianMatchCard(tech = tech, onClick = { onTechnicianSelected(tech) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TechnicianMatchCard(tech: TechnicianMatch, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(bottom = 12.dp).clickable(onClick = onClick), elevation = CardDefaults.cardElevation(2.dp)) {
        Row(Modifier.padding(16.dp)) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(52.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(tech.name.take(1).uppercase(), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tech.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (!tech.bio.isNullOrBlank()) Text(tech.bio, style = MaterialTheme.typography.bodySmall, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Text(" %.1f".format(tech.rating), style = MaterialTheme.typography.bodyMedium)
                    Text(" (${tech.totalReviews} reviews)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("${tech.distanceKm} km away", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    Text("Rp ${tech.basePrice.toLong()}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
