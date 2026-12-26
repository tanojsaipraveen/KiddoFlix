package com.example.data.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ExtractedMediaMetadata(
    val title: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val thumbnailPath: String?
)

class LocalVideoImporter(private val context: Context) {

    fun persistReadPermission(uri: Uri) {
        runCatching {
            val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, takeFlags)
        }
    }

    suspend fun inspectUri(uri: Uri): Result<ExtractedMediaMetadata> = withContext(Dispatchers.IO) {
        runCatching {
            var displayName = "Imported Video"
            var sizeBytes = 0L

            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx)
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }

            val cleanTitle = displayName
                .substringBeforeLast('.')
                .replace('_', ' ')
                .replace('-', ' ')
                .trim()
                .ifBlank { "My Video" }

            var durationMs = 0L
            var thumbnailPath: String? = null
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.frameAtTime
                if (frame != null) {
                    thumbnailPath = saveThumbnail(frame, "saf_${System.currentTimeMillis()}")
                    frame.recycle()
                }
            } catch (_: Exception) {
                // Gracefully fall back if metadata extraction isn't supported for this URI.
            } finally {
                runCatching { retriever.release() }
            }

            ExtractedMediaMetadata(
                title = cleanTitle,
                durationMs = durationMs,
                fileSizeBytes = sizeBytes,
                thumbnailPath = thumbnailPath
            )
        }
    }

    suspend fun extractFromFile(file: File, baseName: String): Pair<Long, String?> =
        withContext(Dispatchers.IO) {
            var durationMs = 0L
            var thumbnailPath: String? = null
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.frameAtTime
                if (frame != null) {
                    thumbnailPath = saveThumbnail(frame, baseName)
                    frame.recycle()
                }
            } catch (_: Exception) {
                // Leave defaults when codec cannot extract frame.
            } finally {
                runCatching { retriever.release() }
            }
            durationMs to thumbnailPath
        }

    fun isUriStillReadable(uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return runCatching {
            val uri = Uri.parse(uriString)
            when (uri.scheme) {
                "file" -> File(uri.path ?: return false).exists()
                "content" -> {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
                }
                else -> false
            }
        }.getOrDefault(false)
    }

    private fun saveThumbnail(bitmap: Bitmap, name: String): String? = runCatching {
        val dir = File(context.filesDir, "thumbnails").apply { mkdirs() }
        val scaled = scaleDown(bitmap, maxWidth = 640)
        val outFile = File(dir, "$name.jpg")
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
        }
        if (scaled !== bitmap) scaled.recycle()
        outFile.absolutePath
    }.getOrNull()

    private fun scaleDown(bitmap: Bitmap, maxWidth: Int): Bitmap {
        if (bitmap.width <= maxWidth) return bitmap
        val ratio = maxWidth.toFloat() / bitmap.width.toFloat()
        val height = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, maxWidth, height, true)
    }
}
