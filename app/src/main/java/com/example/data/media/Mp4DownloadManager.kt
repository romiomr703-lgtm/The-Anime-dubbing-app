package com.example.data.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.library.LibraryPersistenceValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.concurrent.TimeUnit

sealed interface Mp4DownloadResult {
    data class Success(
        val savedUri: String,
        val fileName: String,
        val bytesWritten: Long
    ) : Mp4DownloadResult

    data class Error(val message: String) : Mp4DownloadResult
}

/**
 * Play-policy-compliant MP4 download manager using Android Scoped Storage (MediaStore.Downloads
 * on API 29+ and app-scoped Downloads directory on API 24–28; zero broad storage permissions).
 * Streams ONLY real verified signed cloud URLs or verified local files — never fabricates files.
 */
class Mp4DownloadManager(
    context: Context
) {
    private val appContext = context.applicationContext

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun downloadRemoteMp4(
        signedUrl: String,
        desiredTitle: String,
        onProgress: (bytesDownloaded: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): Mp4DownloadResult = withContext(Dispatchers.IO) {
        if (!signedUrl.startsWith("http://", ignoreCase = true) &&
            !signedUrl.startsWith("https://", ignoreCase = true)
        ) {
            return@withContext Mp4DownloadResult.Error(
                "Invalid download URL returned by storage backend."
            )
        }

        val fileName = LibraryPersistenceValidator.sanitizeMp4FileName(desiredTitle)
        try {
            val request = Request.Builder().url(signedUrl).get().build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Mp4DownloadResult.Error(
                        "MP4 download failed from storage provider (HTTP ${response.code})."
                    )
                }
                val body = response.body ?: return@withContext Mp4DownloadResult.Error(
                    "Storage provider returned an empty response body."
                )
                val contentLength = body.contentLength()
                writeStreamToDownloads(
                    inputStream = body.byteStream(),
                    fileName = fileName,
                    totalBytes = contentLength,
                    onProgress = onProgress
                )
            }
        } catch (e: Exception) {
            Mp4DownloadResult.Error(
                "Unable to download MP4: ${e.localizedMessage ?: "Network or storage I/O error"}."
            )
        }
    }

    suspend fun exportLocalVideoToMp4Downloads(
        sourceUriString: String,
        desiredTitle: String,
        onProgress: (bytesCopied: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): Mp4DownloadResult = withContext(Dispatchers.IO) {
        val fileName = LibraryPersistenceValidator.sanitizeMp4FileName(desiredTitle)
        try {
            val uri = Uri.parse(sourceUriString)
            val stream = appContext.contentResolver.openInputStream(uri)
                ?: return@withContext Mp4DownloadResult.Error(
                    "Source video file is no longer accessible on this device."
                )
            stream.use { input ->
                writeStreamToDownloads(
                    inputStream = input,
                    fileName = fileName,
                    totalBytes = -1L,
                    onProgress = onProgress
                )
            }
        } catch (e: Exception) {
            Mp4DownloadResult.Error(
                "Unable to save MP4 copy: ${e.localizedMessage ?: "Storage error"}."
            )
        }
    }

    private fun writeStreamToDownloads(
        inputStream: InputStream,
        fileName: String,
        totalBytes: Long,
        onProgress: (bytesWritten: Long, totalBytes: Long) -> Unit
    ): Mp4DownloadResult {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "video/mp4")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/AI Dub Studio")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val targetUri = resolver.insert(collection, values)
                ?: return Mp4DownloadResult.Error("Device Downloads storage is unavailable.")

            try {
                var written = 0L
                resolver.openOutputStream(targetUri)?.use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = inputStream.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        written += read
                        onProgress(written, totalBytes)
                    }
                    out.flush()
                } ?: throw IllegalStateException("Cannot open Downloads output stream.")

                if (written <= 0L) {
                    resolver.delete(targetUri, null, null)
                    return Mp4DownloadResult.Error("Downloaded MP4 stream contained 0 bytes.")
                }

                val finalizeValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(targetUri, finalizeValues, null, null)
                Mp4DownloadResult.Success(
                    savedUri = targetUri.toString(),
                    fileName = fileName,
                    bytesWritten = written
                )
            } catch (e: Exception) {
                runCatching { resolver.delete(targetUri, null, null) }
                Mp4DownloadResult.Error(
                    "Failed saving MP4 to Downloads: ${e.localizedMessage ?: "Storage write error"}."
                )
            }
        } else {
            val dir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: appContext.filesDir
            val studioDir = File(dir, "AI Dub Studio").apply { mkdirs() }
            val outFile = File(studioDir, fileName)
            val studioCanonical = studioDir.canonicalPath
            val outCanonical = outFile.canonicalPath
            if (!outCanonical.startsWith(studioCanonical + File.separator)) {
                return Mp4DownloadResult.Error("Rejected unsafe download file path.")
            }
            try {
                var written = 0L
                FileOutputStream(outFile).use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = inputStream.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        written += read
                        onProgress(written, totalBytes)
                    }
                    out.flush()
                }
                if (written <= 0L) {
                    outFile.delete()
                    return Mp4DownloadResult.Error("Downloaded MP4 stream contained 0 bytes.")
                }
                Mp4DownloadResult.Success(
                    savedUri = Uri.fromFile(outFile).toString(),
                    fileName = fileName,
                    bytesWritten = written
                )
            } catch (e: Exception) {
                runCatching { outFile.delete() }
                Mp4DownloadResult.Error(
                    "Failed writing MP4 file: ${e.localizedMessage ?: "Storage write error"}."
                )
            }
        }
    }
}
