package com.servicescout.app.push

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.servicescout.app.data.remote.DeviceApi
import com.servicescout.app.data.remote.DeviceBody
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** Don't hold up logging out on a slow connection: the next login moves the phone to that account anyway. */
private const val UNREGISTER_TIMEOUT_MS = 3_000L

/** Tells the API which phone this is. Push is optional: every call quietly does nothing when it can't work. */
@Singleton
class PushRegistrar @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: DeviceApi,
) {
    /** False in a build without google-services.json. */
    val available: Boolean get() = FirebaseApp.getApps(context).isNotEmpty()

    suspend fun register() {
        currentToken()?.let { register(it) }
    }

    suspend fun register(token: String) {
        try {
            api.register(DeviceBody(token))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Offline: the app registers again the next time it opens
        }
    }

    /** Call before the login is cleared: the API needs it to know whose phone this was. */
    suspend fun unregister() {
        try {
            withTimeoutOrNull(UNREGISTER_TIMEOUT_MS) {
                currentToken()?.let { api.unregister(it) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Same as the timeout above
        }
    }

    private suspend fun currentToken(): String? {
        if (!available) return null
        return suspendCancellableCoroutine { continuation ->
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { continuation.resume(it) }
                .addOnFailureListener { continuation.resume(null) }
                .addOnCanceledListener { continuation.resume(null) }
        }
    }
}
