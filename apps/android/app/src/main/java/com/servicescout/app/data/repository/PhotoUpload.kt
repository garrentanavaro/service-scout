package com.servicescout.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import com.servicescout.app.data.remote.UploadApi
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

/**
 * Profile photos: center-crops the picked image to a square, scales it to [size] px and uploads it
 * as a JPEG, so every avatar is round, sharp enough and small.
 */
suspend fun UploadApi.uploadSquareImage(context: Context, uri: Uri, size: Int = 512): String {
    val tempFile = withContext(Dispatchers.Default) {
        val source = decodeScaled(context, uri, size)
        val side = minOf(source.width, source.height)
        val square = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
        val scaled = if (side > size) Bitmap.createScaledBitmap(square, size, size, true) else square
        File.createTempFile("avatar_", ".jpg", context.cacheDir).also { file ->
            FileOutputStream(file).use { scaled.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        }
    }
    try {
        val part = MultipartBody.Part.createFormData("photo", tempFile.name, tempFile.asRequestBody("image/jpeg".toMediaTypeOrNull()))
        return uploadPhoto(part).url
    } finally {
        tempFile.delete()
    }
}

/** Decodes at roughly twice [size] on the short side, without loading a full 12 MP photo. Android 9+ also applies the photo's rotation. */
private fun decodeScaled(context: Context, uri: Uri, size: Int): Bitmap {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSampleSize((minOf(info.size.width, info.size.height) / (size * 2)).coerceAtLeast(1))
        }
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    val options = BitmapFactory.Options().apply { inSampleSize = (minOf(bounds.outWidth, bounds.outHeight) / (size * 2)).coerceAtLeast(1) }
    return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        ?: throw java.io.IOException("Can't read this photo")
}
