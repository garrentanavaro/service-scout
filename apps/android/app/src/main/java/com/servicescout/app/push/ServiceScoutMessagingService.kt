package com.servicescout.app.push

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.servicescout.app.MainActivity
import com.servicescout.app.R
import com.servicescout.app.data.repository.AuthRepository
import com.servicescout.app.ui.customer.firstName
import com.servicescout.app.ui.notifications.TYPE_TECHNICIAN_AVAILABLE
import com.servicescout.app.ui.notifications.notificationFromPush
import com.servicescout.app.ui.notifications.notificationRoute
import com.servicescout.app.ui.notifications.notificationText
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

private const val CHANNEL_UPDATES = "booking_updates"
private const val CHANNEL_CHAT = "chat"
private const val TYPE_CHAT = "CHAT"

/** Receives pushes, also while the app is closed, and turns them into notifications. */
@AndroidEntryPoint
class ServiceScoutMessagingService : FirebaseMessagingService() {
    @Inject lateinit var auth: AuthRepository
    @Inject lateinit var registrar: PushRegistrar

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        scope.launch { if (auth.authToken.first() != null) registrar.register(token) }
    }

    // Already on a background thread, so the short read of the login is fine
    override fun onMessageReceived(message: RemoteMessage) {
        if (runBlocking { auth.authToken.first() } == null) return
        showNotification(this, message.data)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

@SuppressLint("MissingPermission") // areNotificationsEnabled() below covers it
private fun showNotification(context: Context, data: Map<String, String>) {
    val manager = NotificationManagerCompat.from(context)
    if (!manager.areNotificationsEnabled()) return
    createChannels(manager, context)

    val n = notificationFromPush(data)
    val forTechnician = data["audience"] == "TECHNICIAN"
    val res = context.resources
    val isChat = n.type == TYPE_CHAT
    val threadId = n.bookingId ?: n.subscriptionId
    if (isChat && threadId == PushRoute.openChatId) return

    val title: String
    val text: String
    val route: String
    when {
        isChat -> {
            title = n.name
            text = data["body"].orEmpty()
            val plan = if (n.bookingId == null) "&plan=true" else ""
            route = "chat/$threadId?name=${Uri.encode(n.name)}$plan"
        }
        n.type == TYPE_TECHNICIAN_AVAILABLE -> {
            title = res.getString(R.string.push_technician_available_title)
            text = res.getString(R.string.push_technician_available_body, firstName(n.name), n.categoryName)
            route = notificationRoute(n, forTechnician)
        }
        else -> {
            title = n.categoryName
            text = notificationText(res, n, forTechnician)
            route = notificationRoute(n, forTechnician)
        }
    }

    // A chat keeps one notification, showing its latest message
    val id = (if (isChat) threadId else n.id).hashCode()
    val open = Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        .putExtra(PushRoute.EXTRA_ROUTE, route)
        .putExtra(PushRoute.EXTRA_PUSH_ID, n.id)
    val pending = PendingIntent.getActivity(context, id, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    val notification = NotificationCompat.Builder(context, if (isChat) CHANNEL_CHAT else CHANNEL_UPDATES)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(ContextCompat.getColor(context, R.color.ss_primary))
        .setContentTitle(title)
        .setContentText(text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        .setCategory(if (isChat) NotificationCompat.CATEGORY_MESSAGE else NotificationCompat.CATEGORY_STATUS)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(pending)
        .build()
    manager.notify(id, notification)
}

private fun createChannels(manager: NotificationManagerCompat, context: Context) {
    val channels = listOf(CHANNEL_UPDATES to R.string.push_channel_updates, CHANNEL_CHAT to R.string.push_channel_chat)
    manager.createNotificationChannelsCompat(
        channels.map { (id, name) ->
            NotificationChannelCompat.Builder(id, NotificationManagerCompat.IMPORTANCE_HIGH).setName(context.getString(name)).build()
        },
    )
}
