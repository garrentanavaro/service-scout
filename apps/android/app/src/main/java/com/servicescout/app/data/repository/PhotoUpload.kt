package com.servicescout.app.data.repository

import android.content.Context
import android.net.Uri
import com.servicescout.app.data.remote.UploadApi
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.FileOutputStream

/** Copies a picked image to a temp file, uploads it as "photo" (JPG/PNG, max 5 MB) and returns its URL. */
suspend fun UploadApi.uploadImage(context: Context, uri: Uri): String {
    val contentResolver = context.contentResolver
    val mimeType = contentResolver.getType(uri) ?: "image/jpeg"
    val ext = if (mimeType.contains("png")) ".png" else ".jpg"
    val tempFile = File.createTempFile("upload_", ext, context.cacheDir)
    try {
        contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { output -> input.copyTo(output) }
        }
        val requestBody = tempFile.asRequestBody(mimeType.toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("photo", tempFile.name, requestBody)
        return uploadPhoto(part).url
    } finally {
        tempFile.delete()
    }
}
