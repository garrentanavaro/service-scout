package com.servicescout.app.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.R
import com.servicescout.app.data.repository.AuthRepository
import com.servicescout.app.ui.components.BottomActionPanel
import com.servicescout.app.ui.components.InputField
import com.servicescout.app.ui.components.PillButton
import com.servicescout.app.ui.components.ToastHost
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.components.rememberToastState
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ResetStep { Email, Code, NewPassword }

data class ResetState(
    val step: ResetStep = ResetStep.Email,
    val email: String = "",
    val sentTo: String = "",
    val expiresInMinutes: Int = 10,
    /** False when the server has no email setup, so the code is in its log. */
    val byEmail: Boolean = true,
    /** Seconds until "Resend code" is allowed; counts down on the Code step. */
    val resendIn: Int = 0,
    val resetToken: String? = null,
    val loading: Boolean = false,
    val error: String? = null,
    /** One-shot: a new code was sent from the Code step. */
    val resent: Boolean = false,
    /** Set once the password is changed: the email to log in with. */
    val doneEmail: String? = null,
)

/** A5 Forgot password: email → 6-digit code → new password. */
@HiltViewModel
class ForgotPasswordViewModel @Inject constructor(
    private val repository: AuthRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(ResetState())
    val state: StateFlow<ResetState> = _state

    fun sendCode(email: String, resend: Boolean = false) = run {
        val sent = repository.forgotPassword(email.trim())
        _state.value = _state.value.copy(
            step = ResetStep.Code, email = email.trim(), sentTo = sent.sentTo, expiresInMinutes = sent.expiresInMinutes, byEmail = sent.byEmail,
            resendIn = sent.resendInSeconds, resent = resend,
        )
    }

    fun verify(code: String) = run {
        val token = repository.verifyResetCode(_state.value.email, code)
        _state.value = _state.value.copy(step = ResetStep.NewPassword, resetToken = token)
    }

    fun save(password: String) = run {
        val email = repository.resetPassword(_state.value.resetToken ?: return@run, password)
        _state.value = _state.value.copy(doneEmail = email)
    }

    fun tick() {
        if (_state.value.resendIn > 0) _state.value = _state.value.copy(resendIn = _state.value.resendIn - 1)
    }

    fun consumeResent() { _state.value = _state.value.copy(resent = false) }

    fun clearError() { _state.value = _state.value.copy(error = null) }

    /** Back from a later step goes to the one before it. Returns false on the first step. */
    fun back(): Boolean {
        val previous = when (_state.value.step) {
            ResetStep.Email -> return false
            ResetStep.Code -> ResetStep.Email
            ResetStep.NewPassword -> ResetStep.Code
        }
        _state.value = _state.value.copy(step = previous, error = null)
        return true
    }

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            try {
                block()
                _state.value = _state.value.copy(loading = false)
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, error = parseApiError(e))
            }
        }
    }
}

@Composable
fun ForgotPasswordScreen(initialEmail: String, onBack: () -> Unit, onDone: (String) -> Unit) {
    val viewModel: ForgotPasswordViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val toastState = rememberToastState()
    val resentText = stringResource(R.string.reset_code_resent)
    val goBack = { if (!viewModel.back()) onBack() }
    BackHandler { goBack() }

    LaunchedEffect(state.doneEmail) { state.doneEmail?.let(onDone) }
    LaunchedEffect(state.resent) { if (state.resent) { toastState.show(resentText); viewModel.consumeResent() } }
    // Resend countdown while the code step is open
    LaunchedEffect(state.step, state.resendIn > 0) {
        while (state.step == ResetStep.Code && state.resendIn > 0) {
            delay(1000)
            viewModel.tick()
        }
    }

    Box(Modifier.fillMaxSize().canvasBackground()) {
        ResetContent(
            state = state,
            initialEmail = initialEmail,
            onBack = goBack,
            onSendCode = { viewModel.sendCode(it) },
            onResend = { viewModel.sendCode(state.email, resend = true) },
            onVerify = { viewModel.verify(it) },
            onSave = { viewModel.save(it) },
            onEdit = { viewModel.clearError() },
        )
        ToastHost(toastState, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
    }
}

@Composable
private fun ResetContent(
    state: ResetState,
    initialEmail: String,
    onBack: () -> Unit,
    onSendCode: (String) -> Unit,
    onResend: () -> Unit,
    onVerify: (String) -> Unit,
    onSave: (String) -> Unit,
    onEdit: () -> Unit,
) {
    var email by remember { mutableStateOf(initialEmail.takeIf { '@' in it }.orEmpty()) }
    var code by remember(state.step, state.sentTo) { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showMismatch by remember { mutableStateOf(false) }

    val emailValid = android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val (title, body) = when (state.step) {
        ResetStep.Email -> stringResource(R.string.reset_email_title) to stringResource(R.string.reset_email_body)
        ResetStep.Code -> stringResource(R.string.reset_code_title) to pluralStringResource(R.plurals.reset_code_body, state.expiresInMinutes, state.sentTo, state.expiresInMinutes)
        ResetStep.NewPassword -> stringResource(R.string.reset_new_title) to stringResource(R.string.reset_new_body)
    }
    val submit: () -> Unit = {
        when (state.step) {
            ResetStep.Email -> if (emailValid) onSendCode(email)
            ResetStep.Code -> if (code.length == 6) onVerify(code)
            ResetStep.NewPassword -> if (password.length >= 6 && password == confirm) onSave(password) else showMismatch = true
        }
    }
    val canSubmit = when (state.step) {
        ResetStep.Email -> emailValid
        ResetStep.Code -> code.length == 6
        ResetStep.NewPassword -> password.length >= 6 && confirm.isNotEmpty()
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(null, onBack = onBack)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
        ) {
            Spacer(Modifier.height(8.dp))
            Text(title, style = AppType.SerifName, color = AppColors.InkPrimary)
            Spacer(Modifier.height(6.dp))
            Text(body, style = AppType.Body, color = AppColors.InkSecondary)
            Spacer(Modifier.height(24.dp))
            when (state.step) {
                ResetStep.Email -> InputField(
                    email, { email = it; onEdit() },
                    label = stringResource(R.string.field_email),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
                ResetStep.Code -> {
                    CodeBoxes(code, onChange = { code = it; onEdit() }, onDone = submit)
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.reset_didnt_get) + " ", style = AppType.BodyMuted)
                        if (state.resendIn > 0) {
                            Text(
                                stringResource(R.string.reset_resend_in, "0:" + state.resendIn.toString().padStart(2, '0')),
                                style = AppType.Label,
                                color = AppColors.InkTertiary,
                            )
                        } else {
                            Text(
                                stringResource(R.string.reset_resend),
                                style = AppType.Body.copy(fontWeight = FontWeight.SemiBold),
                                color = AppColors.Primary,
                                modifier = Modifier.clickable(enabled = !state.loading, onClick = onResend),
                            )
                        }
                    }
                    if (!state.byEmail) {
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.reset_code_demo), style = AppType.Micro, color = AppColors.InkTertiary)
                    }
                }
                ResetStep.NewPassword -> {
                    InputField(
                        password, { password = it; showMismatch = false; onEdit() },
                        label = stringResource(R.string.field_new_password),
                        visualTransformation = PasswordVisualTransformation(),
                        error = if (showMismatch && password.length < 6) stringResource(R.string.reset_too_short) else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                    )
                    Spacer(Modifier.height(16.dp))
                    InputField(
                        confirm, { confirm = it; showMismatch = false; onEdit() },
                        label = stringResource(R.string.field_confirm_new_password),
                        visualTransformation = PasswordVisualTransformation(),
                        error = if (showMismatch && password.length >= 6 && password != confirm) stringResource(R.string.reset_mismatch) else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        BottomActionPanel {
            state.error?.let {
                Text(it, style = AppType.Label, color = AppColors.Ember[0], textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            PillButton(
                stringResource(
                    when (state.step) {
                        ResetStep.Email -> R.string.reset_send_code
                        ResetStep.Code -> R.string.reset_verify
                        ResetStep.NewPassword -> R.string.reset_save
                    },
                ),
                submit,
                Modifier.fillMaxWidth(),
                enabled = canSubmit,
                loading = state.loading,
            )
        }
    }
}

/** Six boxes over one hidden field, so paste and the keyboard's code suggestion both work. */
@Composable
private fun CodeBoxes(code: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val label = stringResource(R.string.reset_code_label)
    BasicTextField(
        value = code,
        onValueChange = { input -> onChange(input.filter(Char::isDigit).take(6)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.focusRequester(focus),
        decorationBox = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(6) { i ->
                    val active = i == code.length
                    Box(
                        Modifier.size(width = 48.dp, height = 58.dp).clip(AppShapes.Inner)
                            .background(if (active) AppColors.Surface else AppColors.SurfaceSunken)
                            .then(if (active) Modifier.border(2.dp, AppColors.Primary, AppShapes.Inner) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(code.getOrNull(i)?.toString().orEmpty(), style = AppType.SerifName.copy(fontSize = 24.sp), color = AppColors.InkPrimary)
                    }
                }
            }
        },
    )
    // Screen readers get one labelled field rather than six boxes
    Text(label, style = AppType.Micro, color = AppColors.InkTertiary, modifier = Modifier.padding(top = 6.dp))
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun ResetCodePreview() {
    Box(Modifier.canvasBackground()) {
        ResetContent(ResetState(step = ResetStep.Code, sentTo = "rin•••••@gmail.com", resendIn = 42), "", {}, {}, {}, {}, {}, {})
    }
}
