package com.servicescout.app.data.remote

import com.servicescout.app.BuildConfig

/**
 * The API server, set per build type in app/build.gradle.kts: debug defaults to http://10.0.2.2:4000/
 * (the emulator's alias for the computer's localhost), release needs an HTTPS address.
 */
val API_BASE_URL: String = BuildConfig.API_BASE_URL

/** Uploaded photos come back as "/uploads/…"; images need the full address. */
fun mediaUrl(path: String?): String? = when {
    path.isNullOrBlank() -> null
    path.startsWith("http://") || path.startsWith("https://") -> path
    else -> API_BASE_URL.trimEnd('/') + "/" + path.trimStart('/')
}
