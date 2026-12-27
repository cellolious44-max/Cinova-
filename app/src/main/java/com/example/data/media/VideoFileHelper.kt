package com.example.data.media

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns

data class SelectedVideoInfo(
    val uri: Uri,
    val fileName: String,
    val sizeBytes: Long,
    val mimeType: String,
)

object VideoFileHelper {
    fun readVideoInfo(context: Context, uri: Uri): SelectedVideoInfo {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri)?.takeIf { it.startsWith("video/") } ?: "video/mp4"
        var fileName = "movie.mp4"
        var sizeBytes = 0L

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { fileName = it }
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                    }
                }
            }

        return SelectedVideoInfo(
            uri = uri,
            fileName = fileName.take(200),
            sizeBytes = sizeBytes,
            mimeType = mimeType,
        )
    }

    fun safeFileExtension(fileName: String, mimeType: String): String {
        val fromName = fileName.substringAfterLast('.', "").lowercase()
        if (fromName in setOf("mp4", "mkv", "webm", "mov", "m4v", "avi", "ts", "3gp")) {
            return fromName
        }
        return when (mimeType.lowercase()) {
            "video/webm" -> "webm"
            "video/quicktime" -> "mov"
            "video/x-matroska" -> "mkv"
            "video/x-m4v" -> "m4v"
            else -> "mp4"
        }
    }
}
