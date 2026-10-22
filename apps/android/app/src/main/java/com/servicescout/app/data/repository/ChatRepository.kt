package com.servicescout.app.data.repository

import com.servicescout.app.data.model.ChatMessage
import com.servicescout.app.data.model.ChatThread
import com.servicescout.app.data.model.SendMessageRequest
import com.servicescout.app.data.remote.ChatApi
import javax.inject.Inject
import javax.inject.Singleton

/** Booking chat between its customer and technician (C13, T5). */
@Singleton
class ChatRepository @Inject constructor(
    private val api: ChatApi
) {
    /** All messages, or only those after [after] (ISO time) when polling. */
    suspend fun getMessages(bookingId: String, after: String? = null): ChatThread = api.getMessages(bookingId, after)

    suspend fun send(bookingId: String, content: String): ChatMessage = api.sendMessage(bookingId, SendMessageRequest(content))
}
