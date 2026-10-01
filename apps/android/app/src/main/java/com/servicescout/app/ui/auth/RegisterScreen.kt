package com.servicescout.app.ui.auth

import android.util.Patterns
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.servicescout.app.R
import com.servicescout.app.data.remote.RegisterRequest
import com.servicescout.app.ui.components.BottomActionPanel
import com.servicescout.app.ui.components.CircleIconButton
import com.servicescout.app.ui.components.InputField
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.SegmentedControl
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType

// Client-side validation matching backend Zod schema exactly:
//   name: min 2 chars
//   email: valid email format
//   phone: min 8 chars
//   password: min 6 chars
//   role: "CUSTOMER" | "TECHNICIAN" (never lowercase, never ADMIN)
// Returns field key → error string resource.
fun validateRegisterForm(
    name: String, email: String, phone: String, password: String
): Map<String, Int> {
    val errors = mutableMapOf<String, Int>()
    if (name.trim().length < 2) errors["name"] = R.string.error_name_short
    if (!Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) errors["email"] = R.string.error_email_invalid
    if (phone.trim().length < 8) errors["phone"] = R.string.error_phone_short
    if (password.length < 6) errors["password"] = R.string.error_password_short
    return errors
}

@Composable
fun RegisterScreen(
    viewModel: AuthViewModel,
    onNavigateToLogin: () -> Unit,
    onRegisterSuccess: (String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState) {
        if (uiState is AuthUiState.Success) {
            onRegisterSuccess((uiState as AuthUiState.Success).user.role)
        }
    }

    RegisterContent(
        loading = uiState is AuthUiState.Loading,
        apiError = (uiState as? AuthUiState.Error)?.message,
        onRegister = { viewModel.register(it) },
        onNavigateToLogin = onNavigateToLogin,
    )
}

/** A4 Register: back, serif title, role segmented control, four fields, Log in link above the CTA. */
@Composable
private fun RegisterContent(
    loading: Boolean,
    apiError: String?,
    onRegister: (RegisterRequest) -> Unit,
    onNavigateToLogin: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var roleIndex by remember { mutableIntStateOf(0) } // 0 = customer, 1 = technician
    var fieldErrors by remember { mutableStateOf(mapOf<String, Int>()) }
    val focusManager = LocalFocusManager.current

    val submit = {
        // Validate client-side first — never send invalid payload to backend
        val errors = validateRegisterForm(name, email, phone, password)
        fieldErrors = errors
        if (errors.isEmpty()) {
            focusManager.clearFocus()
            // role is always uppercase enum value — guaranteed by this code path
            val role = if (roleIndex == 1) "TECHNICIAN" else "CUSTOMER"
            onRegister(RegisterRequest(email = email.trim(), phone = phone.trim(), password = password, name = name.trim(), role = role))
        }
    }
    val errorOf = @Composable { key: String -> fieldErrors[key]?.let { stringResource(it) } }

    Column(Modifier.fillMaxSize().canvasBackground().imePadding()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = AppSpacing.ScreenMargin),
        ) {
            Spacer(Modifier.height(16.dp))
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), onNavigateToLogin)
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.register_title), style = AppType.SerifDisplay, color = AppColors.InkPrimary)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.register_subtitle), style = AppType.BodyMuted)
            Spacer(Modifier.height(20.dp))
            SegmentedControl(
                options = listOf(stringResource(R.string.role_customer), stringResource(R.string.role_technician)),
                selected = roleIndex,
                onSelect = { roleIndex = it },
                fillWidth = true,
            )
            Spacer(Modifier.height(20.dp))
            InputField(
                value = name,
                onValueChange = { name = it; fieldErrors = fieldErrors - "name" },
                label = stringResource(R.string.field_name),
                error = errorOf("name"),
                enabled = !loading,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            )
            Spacer(Modifier.height(16.dp))
            InputField(
                value = email,
                onValueChange = { email = it; fieldErrors = fieldErrors - "email" },
                label = stringResource(R.string.field_email),
                error = errorOf("email"),
                enabled = !loading,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            )
            Spacer(Modifier.height(16.dp))
            InputField(
                value = phone,
                onValueChange = { phone = it; fieldErrors = fieldErrors - "phone" },
                label = stringResource(R.string.field_phone),
                error = errorOf("phone"),
                enabled = !loading,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
            )
            Spacer(Modifier.height(16.dp))
            InputField(
                value = password,
                onValueChange = { password = it; fieldErrors = fieldErrors - "password" },
                label = stringResource(R.string.field_password),
                error = errorOf("password"),
                hint = stringResource(R.string.password_hint),
                enabled = !loading,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
            Spacer(Modifier.height(24.dp))
        }
        BottomActionPanel {
            if (apiError != null) {
                Text(apiError, style = AppType.Label, color = AppColors.Ember[0], textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.register_have_account) + " ", style = AppType.BodyMuted)
                Text(
                    stringResource(R.string.register_login),
                    style = AppType.Body.copy(fontWeight = FontWeight.SemiBold),
                    color = AppColors.Primary,
                    modifier = Modifier.clickable(enabled = !loading, onClick = onNavigateToLogin),
                )
            }
            PillButton(stringResource(R.string.register_cta), { submit() }, Modifier.fillMaxWidth(), loading = loading)
        }
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun RegisterPreview() {
    RegisterContent(loading = false, apiError = null, onRegister = {}, onNavigateToLogin = {})
}
