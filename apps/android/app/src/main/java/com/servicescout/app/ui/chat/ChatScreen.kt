package com.servicescout.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.servicescout.app.push.PushRoute
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.servicescout.app.R
import com.servicescout.app.data.repository.ChatTarget
import com.servicescout.app.data.model.ChatMessage
import com.servicescout.app.ui.components.CenteredState
import com.servicescout.app.ui.components.EmptyState
import com.servicescout.app.ui.components.ErrorState
import com.servicescout.app.ui.components.LoadingPattern
import com.servicescout.app.ui.components.TopBar
import com.servicescout.app.ui.components.canvasBackground
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** How often an open chat checks for new messages. */
private const val CHAT_POLL_MS = 5_000L
private const val MESSAGE_MAX = 1_000

/**
 * C13 Chat (customer) and T5 chat (technician): one thread per booking.
 * New messages arrive by polling every [CHAT_POLL_MS] while the screen is open.
 */
@Composable
fun ChatScreen(
    bookingId: String,
    otherName: String,
    onBack: () -> Unit,
    /** True for a maintenance plan's chat ([bookingId] is then the plan's id). */
    plan: Boolean = false,
) {
    val target = ChatTarget(bookingId, plan)
    val viewModel: ChatViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()

    LifecycleResumeEffect(target.id) {
        PushRoute.openChatId = target.id
        onPauseOrDispose { PushRoute.openChatId = null }
    }

    LaunchedEffect(target) {
        viewModel.load(target)
        while (isActive) {
            delay(CHAT_POLL_MS)
            viewModel.poll(target)
        }
    }

    ChatContent(
        otherName = otherName,
        state = state,
        onBack = onBack,
        onRetry = { viewModel.load(target) },
        onSend = { text, clear -> viewModel.send(target, text, clear) },
        plan = plan,
    )
}

@Composable
private fun ChatContent(
    otherName: String,
    state: ChatState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSend: (String, () -> Unit) -> Unit,
    plan: Boolean = false,
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    // Keep the newest message in view as messages arrive
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.lastIndex)
    }

    Column(Modifier.fillMaxSize().canvasBackground().imePadding()) {
        TopBar(otherName, onBack = onBack)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.isLoading && state.messages.isEmpty() -> LoadingPattern(Modifier.padding(top = 8.dp))
                state.loadFailed && state.messages.isEmpty() -> CenteredState { ErrorState(onRetry = onRetry) }
                state.messages.isEmpty() -> CenteredState {
                    EmptyState(
                        Icons.Outlined.ChatBubbleOutline,
                        stringResource(R.string.chat_empty_title),
                        stringResource(if (plan) R.string.chat_empty_body_plan else R.string.chat_empty_body),
                    )
                }
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = AppSpacing.ScreenMargin, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.messages, key = { it.id }) { MessageBubble(it) }
                }
            }
        }
        if (state.canSend) {
            ChatInput(
                value = draft,
                onValueChange = { draft = it.take(MESSAGE_MAX) },
                sending = state.isSending,
                failed = state.sendFailed,
                onSend = { onSend(draft) { draft = "" } },
            )
        } else {
            Text(
                stringResource(R.string.chat_closed),
                style = AppType.Label,
                color = AppColors.InkSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
            )
        }
    }
}

/** Mine on the right in Primary, theirs on the left on Surface, with the time underneath. */
@Composable
private fun MessageBubble(message: ChatMessage) {
    val shape = if (message.mine) RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp) else RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (message.mine) Alignment.End else Alignment.Start) {
        Text(
            message.content,
            style = AppType.Body,
            color = if (message.mine) AppColors.OnPrimary else AppColors.InkPrimary,
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(shape)
                .background(if (message.mine) AppColors.Primary else AppColors.Surface)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
        Text(
            Formatters.time(message.createdAt),
            style = AppType.Micro.copy(fontSize = 11.sp),
            color = AppColors.InkTertiary,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun ChatInput(value: String, onValueChange: (String) -> Unit, sending: Boolean, failed: Boolean, onSend: () -> Unit) {
    val canSend = value.isNotBlank() && !sending
    Column(
        Modifier
            .fillMaxWidth()
            .background(AppColors.CanvasTop)
            .navigationBarsPadding()
            .padding(horizontal = AppSpacing.ScreenMargin, vertical = 10.dp),
    ) {
        if (failed) {
            Text(stringResource(R.string.chat_send_failed), style = AppType.Label, color = AppColors.Ember[0], modifier = Modifier.padding(bottom = 6.dp))
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(AppShapes.Inner)
                    .background(AppColors.Surface)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) Text(stringResource(R.string.chat_placeholder), style = AppType.Body, color = AppColors.InkTertiary)
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = AppType.Body.copy(color = AppColors.InkPrimary),
                    cursorBrush = SolidColor(AppColors.Primary),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.size(10.dp))
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (canSend) AppColors.Primary else AppColors.SurfaceSunken)
                    .clickable(enabled = canSend, role = Role.Button, onClick = onSend),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Send,
                    contentDescription = stringResource(R.string.chat_send),
                    tint = if (canSend) AppColors.OnPrimary else AppColors.InkTertiary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 700)
@Composable
private fun ChatPreview() {
    ChatContent(
        otherName = "Budi Santoso",
        state = ChatState(
            isLoading = false,
            messages = listOf(
                ChatMessage("1", "c", "Hi Budi, the gate code is 1234.", "2026-10-22T02:58:00.000Z", mine = true),
                ChatMessage("2", "t", "Thanks! I’ll be there around 10.", "2026-10-22T03:01:00.000Z", mine = false),
            ),
        ),
        onBack = {}, onRetry = {}, onSend = { _, _ -> },
    )
}
