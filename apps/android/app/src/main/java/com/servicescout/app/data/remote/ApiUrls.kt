package com.servicescout.app.data.remote

/** The API server. 10.0.2.2 is the emulator's alias for the computer's localhost (see PROJECT_GUIDE §11). */
const val API_BASE_URL = "http://10.0.2.2:4000/"

/** Uploaded photos come back as "/uploads/…"; images need the full address. */
fun mediaUrl(path: String?): String? = when {
    path.isNullOrBlank() -> null
    path.startsWith("http://") || path.startsWith("https://") -> path
    else -> API_BASE_URL.trimEnd('/') + "/" + path.trimStart('/')
}
