package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class EncodedImageAsset(
    val base64Data: String,
    val mimeType: String = "image/jpeg",
    val previewBitmap: Bitmap,
)

/**
 * Compresses picked images via Android Photo Picker into compact JPEG base64 payloads
 * strictly sized below Firestore's 1MB document limit (max ~350-500KB base64).
 */
object ImageAssetHelper {

    suspend fun encodeUriToJpeg(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 960,
        maxBase64Chars: Int = 650_000,
    ): Result<EncodedImageAsset> = withContext(Dispatchers.IO) {
        try {
            val contentResolver = context.applicationContext.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return@withContext Result.failure(IllegalArgumentException("Unable to read selected image."))
            }

            var sampleSize = 1
            val largest = maxOf(bounds.outWidth, bounds.outHeight)
            while (largest / sampleSize > maxDimensionPx * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext Result.failure(IllegalArgumentException("Failed to decode image."))

            val scaled = scaleDown(decoded, maxDimensionPx)
            if (scaled !== decoded) decoded.recycle()

            var quality = 82
            var bytes: ByteArray
            var b64: String
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                bytes = out.toByteArray()
                b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                quality -= 12
            } while (b64.length > maxBase64Chars && quality >= 30)

            if (b64.length > 880_000) {
                return@withContext Result.failure(IllegalArgumentException("Selected image is too large. Please pick a smaller image."))
            }

            Result.success(EncodedImageAsset(base64Data = b64, mimeType = "image/jpeg", previewBitmap = scaled))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun decodeBase64ToBitmap(base64Data: String?): Bitmap? {
        if (base64Data.isNullOrBlank()) return null
        return try {
            val clean = base64Data.substringAfter("base64,", base64Data)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w.toFloat(), maxDim.toFloat() / h.toFloat())
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
