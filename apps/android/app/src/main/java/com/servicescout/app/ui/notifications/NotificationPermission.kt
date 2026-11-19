package com.servicescout.app.ui.notifications

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat

private fun notificationsOn(context: Context) = NotificationManagerCompat.from(context).areNotificationsEnabled()

/** Returns a function that asks for notifications when needed (Android 13+), then reports whether they are on. */
@Composable
fun rememberNotificationPermission(onResult: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val latest by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> latest(granted) }
    return {
        when {
            notificationsOn(context) -> latest(true)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> latest(false)
        }
    }
}

/** Asks when the screen opens, at a moment the alerts clearly help (a booking sent, a technician's home). */
@Composable
fun AskForNotifications() {
    val ask = rememberNotificationPermission { }
    LaunchedEffect(Unit) { ask() }
}
