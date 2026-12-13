package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import java.io.ByteArrayOutputStream

object MediaUtils {

    /**
     * Compresses a user-picked image from Android Photo Picker into a compact JPEG data URI
     * (strictly <= 90KB) so it syncs reliably in real-time Firestore documents without external buckets.
     */
    fun encodeImageUriToDataUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 420,
        quality: Int = 68,
    ): String? {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            val original = input.use { BitmapFactory.decodeStream(it) } ?: return null
            val scale = minOf(
                1f,
                maxDimension.toFloat() / maxOf(original.width, original.height).coerceAtLeast(1).toFloat(),
            )
            val resized = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    original,
                    (original.width * scale).toInt().coerceAtLeast(1),
                    (original.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
            } else {
                original
            }
            val baos = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            val bytes = baos.toByteArray()
            if (resized != original) resized.recycle()
            original.recycle()
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (encoded.length > 110_000) null else "data:image/jpeg;base64,$encoded"
        } catch (_: Exception) {
            null
        }
    }

    fun decodeDataUriToBitmap(dataUri: String?): Bitmap? {
        if (dataUri.isNullOrBlank()) return null
        return try {
            val payload = if (dataUri.startsWith("data:image")) {
                dataUri.substringAfter("base64,", "")
            } else {
                dataUri
            }
            if (payload.isBlank()) return null
            val bytes = Base64.decode(payload, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun resolveDisplayFileName(context: Context, uri: Uri): String {
        var name = "StudyNotes.pdf"
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    name = cursor.getString(idx) ?: name
                }
            }
        } catch (_: Exception) {
        }
        return name.take(120)
    }
}
