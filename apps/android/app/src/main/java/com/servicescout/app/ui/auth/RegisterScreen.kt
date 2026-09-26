package com.servicescout.app.ui.auth

import android.util.Patterns
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.servicescout.app.data.remote.RegisterRequest

// Client-side validation matching backend Zod schema exactly:
//   name: min 2 chars
//   email: valid email format
//   phone: min 8 chars
//   password: min 6 chars
//   role: "CUSTOMER" | "TECHNICIAN" (never lowercase, never ADMIN)
fun validateRegisterForm(
    name: String, email: String, phone: String, password: String
): Map<String, String> {
    val errors = mutableMapOf<String, String>()
    if (name.trim().length < 2) errors["name"] = "Name must be at least 2 characters"
    if (!Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) errors["email"] = "Enter a valid email address"
    if (phone.trim().length < 8) errors["phone"] = "Phone must be at least 8 digits"
    if (password.length < 6) errors["password"] = "Password must be at least 6 characters"
    return errors
}

@Composable
fun RegisterScreen(
    viewModel: AuthViewModel,
    onNavigateToLogin: () -> Unit,
    onRegisterSuccess: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isTechnician by remember { mutableStateOf(false) }
    var fieldErrors by remember { mutableStateOf(mapOf<String, String>()) }

    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState) {
        if (uiState is AuthUiState.Success) {
            onRegisterSuccess((uiState as AuthUiState.Success).user.role)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Name field
        OutlinedTextField(
            value = name,
            onValueChange = { name = it; fieldErrors = fieldErrors - "name" },
            label = { Text("Name") },
            isError = fieldErrors.containsKey("name"),
            supportingText = { fieldErrors["name"]?.let { Text(it, color = MaterialTheme.colorScheme.error) } },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(4.dp))

        // Email field
        OutlinedTextField(
            value = email,
            onValueChange = { email = it; fieldErrors = fieldErrors - "email" },
            label = { Text("Email") },
            isError = fieldErrors.containsKey("email"),
            supportingText = { fieldErrors["email"]?.let { Text(it, color = MaterialTheme.colorScheme.error) } },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(4.dp))

        // Phone field
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it; fieldErrors = fieldErrors - "phone" },
            label = { Text("Phone (min 8 digits)") },
            isError = fieldErrors.containsKey("phone"),
            supportingText = { fieldErrors["phone"]?.let { Text(it, color = MaterialTheme.colorScheme.error) } },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(4.dp))

        // Password field
        OutlinedTextField(
            value = password,
            onValueChange = { password = it; fieldErrors = fieldErrors - "password" },
            label = { Text("Password (min 6 chars)") },
            visualTransformation = PasswordVisualTransformation(),
            isError = fieldErrors.containsKey("password"),
            supportingText = { fieldErrors["password"]?.let { Text(it, color = MaterialTheme.colorScheme.error) } },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))

        // Role toggle
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = isTechnician, onCheckedChange = { isTechnician = it })
            Text(if (isTechnician) "Registering as: Technician" else "Registering as: Customer")
        }

        Spacer(modifier = Modifier.height(16.dp))

        // API-level error
        if (uiState is AuthUiState.Error) {
            Text(
                text = (uiState as AuthUiState.Error).message,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        Button(
            onClick = {
                // Validate client-side first — never send invalid payload to backend
                val errors = validateRegisterForm(name, email, phone, password)
                if (errors.isNotEmpty()) {
                    fieldErrors = errors
                    return@Button
                }
                fieldErrors = emptyMap()
                // role is always uppercase enum value — guaranteed by this code path
                val role = if (isTechnician) "TECHNICIAN" else "CUSTOMER"
                viewModel.register(RegisterRequest(
                    email = email.trim(),
                    phone = phone.trim(),
                    password = password,
                    name = name.trim(),
                    role = role
                ))
            },
            enabled = uiState !is AuthUiState.Loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (uiState is AuthUiState.Loading) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            } else {
                Text("Register")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        TextButton(onClick = onNavigateToLogin) {
            Text("Already have an account? Login")
        }
    }
}
