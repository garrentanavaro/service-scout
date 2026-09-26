package com.servicescout.app.ui.customer

import android.Manifest
import android.annotation.SuppressLint
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.google.android.gms.location.LocationServices
import com.servicescout.app.data.model.ServiceCategory

@SuppressLint("MissingPermission")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepairRequestScreen(
    category: ServiceCategory,
    onBack: () -> Unit,
    onSuccess: (String) -> Unit
) {
    val context = LocalContext.current
    val viewModel: RepairRequestViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val uploadedPhotoUrl by viewModel.uploadedPhotoUrl.collectAsState()
    val isUploading by viewModel.isUploading.collectAsState()

    var description by remember { mutableStateOf("") }
    var latitude by remember { mutableStateOf<Double?>(null) }
    var longitude by remember { mutableStateOf<Double?>(null) }
    var locationText by remember { mutableStateOf("Tap to get location") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }

    val isValid = description.length >= 10 && latitude != null && longitude != null
    // Once submitted successfully, keep button disabled to prevent double-tap navigation
    val isSubmitted = state is RepairRequestState.Success

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            viewModel.uploadPhoto(context, uri)
        }
    }

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val fused = LocationServices.getFusedLocationProviderClient(context)
            fused.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    latitude = loc.latitude
                    longitude = loc.longitude
                    locationText = "%.4f, %.4f".format(loc.latitude, loc.longitude)
                } else {
                    latitude = -6.2088
                    longitude = 106.8456
                    locationText = "Jakarta (default)"
                }
            }
        }
    }

    LaunchedEffect(state) {
        if (state is RepairRequestState.Success) {
            onSuccess((state as RepairRequestState.Success).request.id)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Request ${category.name} Repair") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Describe the problem (min 10 chars)") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
                supportingText = { Text("${description.length} chars") },
                isError = description.isNotEmpty() && description.length < 10
            )

            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Photo (optional)", style = MaterialTheme.typography.labelLarge)
                    if (selectedImageUri != null) {
                        AsyncImage(model = selectedImageUri, contentDescription = "Selected photo", modifier = Modifier.fillMaxWidth().height(160.dp))
                        if (isUploading) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (uploadedPhotoUrl != null) Text("✓ Photo uploaded", color = MaterialTheme.colorScheme.primary)
                    }
                    Button(onClick = { imagePicker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.PhotoCamera, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Choose from Gallery")
                    }
                }
            }

            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Location", style = MaterialTheme.typography.labelLarge)
                    Text(locationText, style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = {
                        locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("Get My Location")
                    }
                }
            }

            if (state is RepairRequestState.Error) {
                Text((state as RepairRequestState.Error).message, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = { viewModel.submit(category.id, description, latitude!!, longitude!!) },
                // Disable during loading AND after a successful submit (prevents double-tap navigating twice)
                enabled = isValid && state !is RepairRequestState.Loading && !isSubmitted,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state is RepairRequestState.Loading) CircularProgressIndicator(Modifier.size(24.dp))
                else Text("Find Technicians")
            }
        }
    }
}
