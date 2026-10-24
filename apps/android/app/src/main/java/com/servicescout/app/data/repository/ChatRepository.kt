package com.servicescout.app.data.repository

import com.servicescout.app.data.model.ChatMessage
import com.servicescout.app.data.model.ChatThread
import com.servicescout.app.data.model.SendMessageRequest
import com.servicescout.app.data.remote.ChatApi
import javax.inject.Inject
import javax.inject.Singleton

/** Which conversation: a booking's (C13, T5) or a maintenance plan's (My plan, T10). */
data class ChatTarget(val id: String, val plan: Boolean = false)

/** Chat between a booking's (or plan's) customer and technician. */
@Singleton
class ChatRepository @Inject constructor(
    private val api: ChatApi
) {
    /** All messages, or only those after [after] (ISO time) when polling. */
    suspend fun getMessages(target: ChatTarget, after: String? = null): ChatThread =
        if (target.plan) api.getPlanMessages(target.id, after) else api.getMessages(target.id, after)

    suspend fun send(target: ChatTarget, content: String): ChatMessage =
        if (target.plan) api.sendPlanMessage(target.id, SendMessageRequest(content)) else api.sendMessage(target.id, SendMessageRequest(content))
}
