package com.servicescout.app.ui.util

import android.content.res.Resources
import androidx.annotation.StringRes
import com.servicescout.app.R
import org.json.JSONObject
import retrofit2.HttpException
import java.io.IOException

/**
 * App strings for code without a Context (ViewModels building error messages). Set once in
 * ServiceScoutApp.onCreate; reading through it follows the phone's current language.
 */
object AppText {
    private var lookup: ((Int) -> String)? = null

    fun init(res: Resources) { lookup = res::getString }

    /** Unit tests have no Resources; they pass their own lookup. */
    internal fun init(lookup: (Int) -> String) { this.lookup = lookup }

    fun get(@StringRes id: Int): String = lookup?.invoke(id).orEmpty()
}

/**
 * What to tell the user about a failed call: the API's own message (it's written for people),
 * "can't reach ServiceScout" when the network or server is down, or a generic error. Never the raw
 * exception text, which reads like "Failed to connect to /10.0.2.2:4000".
 */
fun userMessage(e: Throwable): String = when (e) {
    is HttpException -> apiMessage(e) ?: AppText.get(R.string.error_server)
    is IOException -> AppText.get(R.string.error_network)
    else -> AppText.get(R.string.error_generic)
}

/** The "message" in the API's { "error": { "code", "message" } } body. The body can only be read once. */
fun apiMessage(e: HttpException): String? = try {
    e.response()?.errorBody()?.string()?.takeIf { it.isNotBlank() }
        ?.let { JSONObject(it).optJSONObject("error")?.optString("message") }
        ?.takeIf { it.isNotBlank() }
} catch (_: Exception) {
    null
}
