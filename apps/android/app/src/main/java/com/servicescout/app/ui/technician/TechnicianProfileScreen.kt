package com.servicescout.app.ui.technician

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.data.model.ServiceCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TechnicianProfileScreen(
    onNavigate: (String) -> Unit
) {
    val viewModel: TechnicianProfileViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()

    var bio by remember { mutableStateOf("") }
    var basePrice by remember { mutableStateOf("") }
    var serviceAreasStr by remember { mutableStateOf("") }
    val selectedCategories = remember { mutableStateListOf<String>() }
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(state.profile) {
        if (!initialized && state.profile != null) {
            bio = state.profile?.bio ?: ""
            basePrice = state.profile?.basePrice?.toLong()?.toString() ?: ""
            serviceAreasStr = state.profile?.serviceAreas?.joinToString(", ") ?: ""
            selectedCategories.clear()
            state.profile?.services?.let { services ->
                selectedCategories.addAll(services.map { it.categoryId })
            }
            initialized = true
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Profile") }) },
        bottomBar = { TechnicianBottomBar("tech_profile", onNavigate) }
    ) { padding ->
        when {
            state.isLoading && !initialized -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
            state.error != null -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { Text(state.error ?: "") }
            else -> {
                Column(
                    Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    state.profile?.let { profile ->
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column {
                                Text(profile.user.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(profile.user.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Badge(containerColor = if (profile.verificationStatus == "VERIFIED") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) {
                                Text(profile.verificationStatus, Modifier.padding(4.dp))
                            }
                        }
                    }

                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = { Text("Bio") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3
                    )

                    OutlinedTextField(
                        value = basePrice,
                        onValueChange = { basePrice = it },
                        label = { Text("Base Price (Rp)") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    OutlinedTextField(
                        value = serviceAreasStr,
                        onValueChange = { serviceAreasStr = it },
                        label = { Text("Service Areas (comma separated)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Services Offered", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(8.dp)) {
                            state.allCategories.forEach { cat ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = selectedCategories.contains(cat.id),
                                        onCheckedChange = { checked ->
                                            if (checked) selectedCategories.add(cat.id)
                                            else selectedCategories.remove(cat.id)
                                        }
                                    )
                                    Text(cat.name)
                                }
                            }
                        }
                    }

                    if (state.saveError != null) {
                        Text(state.saveError ?: "", color = MaterialTheme.colorScheme.error)
                    }
                    if (state.saveSuccess) {
                        Text("Profile saved successfully", color = MaterialTheme.colorScheme.primary)
                    }

                    Button(
                        onClick = {
                            val price = basePrice.toDoubleOrNull() ?: 0.0
                            val areas = serviceAreasStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                            viewModel.save(bio, areas, price, selectedCategories)
                        },
                        Modifier.fillMaxWidth(),
                        enabled = !state.isSaving
                    ) {
                        if (state.isSaving) CircularProgressIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                        else Text("Save Profile")
                    }
                }
            }
        }
    }
}
