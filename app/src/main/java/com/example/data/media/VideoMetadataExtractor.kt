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
import java.util.UUID

data class ExtractedVideoMetadata(
    val uri: String,
    val title: String,
    val durationSeconds: Long,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val thumbnailPath: String?,
    val mimeType: String = "video/mp4",
    val hasAudioTrack: Boolean = true,
    val rotationDegrees: Int = 0
)

sealed interface VideoInspectionResult {
    data class Success(val metadata: ExtractedVideoMetadata) : VideoInspectionResult
    data class Error(val message: String) : VideoInspectionResult
}

class VideoMetadataExtractor(private val context: Context) {

    private val thumbnailDir: File
        get() = File(context.filesDir, "video_thumbnails").apply {
            if (!exists()) mkdirs()
        }

    suspend fun inspect(uri: Uri): VideoInspectionResult = withContext(Dispatchers.IO) {
        if (uri.scheme.isNullOrBlank()) {
            return@withContext VideoInspectionResult.Error("Selected video URI is invalid.")
        }

        // Persist read access when supported (Photo Picker / SAF OpenDocument)
        if (uri.scheme == "content") {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Transient URI grants remain readable during active session.
            } catch (_: UnsupportedOperationException) {
                // Authority does not expose persistable grants.
            }
        }

        var displayName = "Imported Video"
        var fileSizeBytes = 0L
        var resolvedMimeType = context.contentResolver.getType(uri).orEmpty()

        if (uri.scheme == "file") {
            val file = uri.path?.let { File(it) }
            if (file == null || !file.exists() || !file.canRead()) {
                return@withContext VideoInspectionResult.Error("Video file cannot be read from device storage.")
            }
            displayName = file.nameWithoutExtension.ifBlank { displayName }
            fileSizeBytes = file.length()
        } else {
            try {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIndex >= 0) {
                            val rawName = cursor.getString(nameIndex)
                            if (!rawName.isNullOrBlank()) {
                                displayName = rawName.substringBeforeLast('.')
                            }
                        }
                        if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                            fileSizeBytes = cursor.getLong(sizeIndex)
                        }
                    }
                }
            } catch (_: Exception) {
                // Continue with AssetFileDescriptor fallback below.
            }

            // Fallback when Photo Picker / content provider omits OpenableColumns.SIZE
            if (fileSizeBytes <= 0L) {
                try {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                        if (afd.length > 0L) {
                            fileSizeBytes = afd.length
                        }
                    }
                } catch (_: Exception) {
                }
            }
        }

        var durationSeconds = 0L
        var width = 0
        var height = 0
        var rotationDegrees = 0
        var hasAudioTrack = true
        var thumbnailPath: String? = null

        val retriever = MediaMetadataRetriever()
        try {
            if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(context, uri)
            }

            val retrieverMime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
            if (resolvedMimeType.isBlank() && !retrieverMime.isNullOrBlank()) {
                resolvedMimeType = retrieverMime
            }

            // Ensure selected file actually contains a video track or video MIME
            val hasVideoFlag = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
            if (hasVideoFlag != null && !hasVideoFlag.equals("yes", ignoreCase = true) &&
                !resolvedMimeType.startsWith("video/", ignoreCase = true)
            ) {
                return@withContext VideoInspectionResult.Error(
                    "Selected file does not contain a valid video track."
                )
            }

            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            durationSeconds = (durationMs / 1000L).coerceAtLeast(0L)

            val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            rotationDegrees = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0

            if (rotationDegrees == 90 || rotationDegrees == 270) {
                width = rawHeight
                height = rawWidth
            } else {
                width = rawWidth
                height = rawHeight
            }

            val audioMeta = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
            hasAudioTrack = audioMeta == null || audioMeta.equals("yes", ignoreCase = true)

            val frameTimeUs = if (durationMs > 2_000L) 1_000_000L else 0L
            val bitmap = retriever.getFrameAtTime(
                frameTimeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            )
            if (bitmap != null) {
                thumbnailPath = saveThumbnailBitmap(bitmap)
                bitmap.recycle()
            }
        } catch (e: Exception) {
            return@withContext VideoInspectionResult.Error(
                "Could not read video metadata: ${e.localizedMessage ?: "Unsupported video container or unreadable URI."}"
            )
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        val finalMime = resolvedMimeType.ifBlank { "video/mp4" }

        VideoInspectionResult.Success(
            ExtractedVideoMetadata(
                uri = uri.toString(),
                title = displayName,
                durationSeconds = durationSeconds,
                width = width,
                height = height,
                fileSizeBytes = fileSizeBytes,
                thumbnailPath = thumbnailPath,
                mimeType = finalMime,
                hasAudioTrack = hasAudioTrack,
                rotationDegrees = rotationDegrees
            )
        )
    }

    /** Convenience wrapper for callers that only need metadata when valid. */
    suspend fun extract(uri: Uri): ExtractedVideoMetadata {
        return when (val result = inspect(uri)) {
            is VideoInspectionResult.Success -> result.metadata
            is VideoInspectionResult.Error -> ExtractedVideoMetadata(
                uri = uri.toString(),
                title = "Imported Video",
                durationSeconds = 0L,
                width = 0,
                height = 0,
                fileSizeBytes = 0L,
                thumbnailPath = null
            )
        }
    }

    suspend fun canReadUri(uriString: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                val file = uri.path?.let { File(it) }
                file != null && file.exists() && file.canRead()
            } else {
                context.contentResolver.openInputStream(uri)?.use { true } ?: false
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun clearThumbnailCache(): Long = withContext(Dispatchers.IO) {
        var bytesFreed = 0L
        thumbnailDir.listFiles()?.forEach { file ->
            bytesFreed += file.length()
            file.delete()
        }
        bytesFreed
    }

    suspend fun getThumbnailCacheBytes(): Long = withContext(Dispatchers.IO) {
        thumbnailDir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    fun deleteThumbnailFile(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            val file = File(path)
            if (file.exists()) file.delete()
        } catch (_: Exception) {
        }
    }

    private fun saveThumbnailBitmap(bitmap: Bitmap): String? {
        return try {
            val outFile = File(thumbnailDir, "thumb_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 84, stream)
            }
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }
}
