package com.servicescout.app.ui.auth

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Box
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.ToastTone
import com.servicescout.app.ui.components.rememberToastState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.servicescout.app.R
import com.servicescout.app.data.remote.LoginRequest
import com.servicescout.app.ui.components.BottomActionPanel
import com.servicescout.app.ui.components.BrandLogo
import com.servicescout.app.ui.components.InputField
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onNavigateToRegister: () -> Unit,
    onLoginSuccess: (String) -> Unit,
    onForgotPassword: (String) -> Unit = {},
    /** Email whose password was just reset (A5): prefilled, with a toast. Consumed by [onResetShown]. */
    resetEmail: String? = null,
    onResetShown: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val toastState = rememberToastState()
    val resetText = stringResource(R.string.reset_done_toast)
    LaunchedEffect(resetEmail) {
        if (resetEmail != null) {
            toastState.show(resetText, ToastTone.Primary)
            onResetShown()
        }
    }

    LaunchedEffect(uiState) {
        if (uiState is AuthUiState.Success) {
            onLoginSuccess((uiState as AuthUiState.Success).user.role)
        }
    }

    Box(Modifier.fillMaxSize()) {
    LoginContent(
        loading = uiState is AuthUiState.Loading,
        apiError = when (val s = uiState) {
            is AuthUiState.Error -> s.message
            is AuthUiState.Suspended ->
                if (s.until == null) stringResource(R.string.login_suspended_indefinite)
                else stringResource(R.string.login_suspended_until, Formatters.dateTime(s.until))
            else -> null
        },
        onLogin = { emailOrPhone, password -> viewModel.login(LoginRequest(emailOrPhone, password)) },
        onNavigateToRegister = onNavigateToRegister,
        onForgotPassword = onForgotPassword,
        prefillEmail = resetEmail,
    )
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 180.dp))
    }
}

/** A3 Login: logo, serif welcome line, email/phone + password with "Forgot password?", Register link above the CTA. */
@Composable
private fun LoginContent(
    loading: Boolean,
    apiError: String?,
    onLogin: (String, String) -> Unit,
    onNavigateToRegister: () -> Unit,
    onForgotPassword: (String) -> Unit = {},
    prefillEmail: String? = null,
) {
    var emailOrPhone by remember { mutableStateOf("") }
    LaunchedEffect(prefillEmail) { if (prefillEmail != null) emailOrPhone = prefillEmail }
    var password by remember { mutableStateOf("") }
    var showEmptyError by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val submit = {
        if (emailOrPhone.isBlank() || password.isEmpty()) {
            showEmptyError = true
        } else {
            showEmptyError = false
            focusManager.clearFocus()
            onLogin(emailOrPhone.trim(), password)
        }
    }
    val errorText = if (showEmptyError) stringResource(R.string.error_login_empty) else apiError

    Column(Modifier.fillMaxSize().canvasBackground().imePadding()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = AppSpacing.ScreenMargin),
        ) {
            Spacer(Modifier.height(40.dp))
            BrandLogo(size = 72.dp)
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.login_title), style = AppType.SerifDisplay, color = AppColors.InkPrimary)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.login_subtitle), style = AppType.BodyMuted)
            Spacer(Modifier.height(24.dp))
            InputField(
                value = emailOrPhone,
                onValueChange = { emailOrPhone = it; showEmptyError = false },
                label = stringResource(R.string.field_email_or_phone),
                enabled = !loading,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            )
            Spacer(Modifier.height(16.dp))
            InputField(
                value = password,
                onValueChange = { password = it; showEmptyError = false },
                label = stringResource(R.string.field_password),
                enabled = !loading,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
            Text(
                stringResource(R.string.forgot_password_link),
                style = AppType.Body.copy(fontWeight = FontWeight.SemiBold),
                color = AppColors.Primary,
                modifier = Modifier
                    .align(Alignment.End)
                    .clickable(enabled = !loading) { onForgotPassword(emailOrPhone.trim()) }
                    .padding(vertical = 12.dp, horizontal = 4.dp),
            )
            Spacer(Modifier.height(12.dp))
        }
        BottomActionPanel {
            if (errorText != null) {
                Text(
                    errorText,
                    style = AppType.Label,
                    color = AppColors.Ember[0],
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.login_no_account) + " ", style = AppType.BodyMuted)
                Text(
                    stringResource(R.string.login_register),
                    style = AppType.Body.copy(fontWeight = FontWeight.SemiBold),
                    color = AppColors.Primary,
                    modifier = Modifier.clickable(enabled = !loading, onClick = onNavigateToRegister),
                )
            }
            PillButton(stringResource(R.string.login_cta), { submit() }, Modifier.fillMaxWidth(), loading = loading)
        }
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun LoginPreview() {
    LoginContent(loading = false, apiError = null, onLogin = { _, _ -> }, onNavigateToRegister = {})
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun LoginErrorPreview() {
    LoginContent(loading = false, apiError = "Invalid email/phone or password", onLogin = { _, _ -> }, onNavigateToRegister = {})
}
