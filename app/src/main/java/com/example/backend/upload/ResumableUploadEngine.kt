package com.example.backend.upload

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import com.example.backend.BackendResult
import com.example.backend.BackendValidationLimits
import com.example.backend.InitResumableUploadRequest
import com.example.backend.service.DubbingBackendGateway
import com.example.data.media.ExtractedVideoMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import kotlin.math.ceil

data class ChunkByteRange(
    val index: Int,
    val startByte: Long,
    val endByteInclusive: Long,
    val totalBytes: Long
) {
    val sizeBytes: Long get() = (endByteInclusive - startByte + 1L).coerceAtLeast(0L)
    val contentRangeHeader: String get() = "bytes $startByte-$endByteInclusive/$totalBytes"
}

data class ResumableUploadPlan(
    val contentUri: String,
    val fileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val durationSeconds: Long,
    val chunkSizeBytes: Long,
    val totalChunks: Int,
    val maxDurationLimitSeconds: Long = BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS
) {
    fun buildChunkRange(chunkIndex: Int): ChunkByteRange {
        val start = chunkIndex.toLong() * chunkSizeBytes
        val end = ((start + chunkSizeBytes) - 1L).coerceAtMost(fileSizeBytes - 1L)
        return ChunkByteRange(
            index = chunkIndex,
            startByte = start,
            endByteInclusive = end,
            totalBytes = fileSizeBytes
        )
    }
}

sealed interface UploadError {
    val title: String
    val message: String
    val retryable: Boolean

    data class DurationLimitExceeded(
        val durationSeconds: Long,
        val maxSeconds: Long = BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS
    ) : UploadError {
        override val title: String = "Video Duration Limit Exceeded"
        override val message: String =
            "Selected video is ${durationSeconds}s long, exceeding the exact maximum allowed limit of $maxSeconds seconds (6 hours)."
        override val retryable: Boolean = false
    }

    data class InvalidMedia(override val message: String) : UploadError {
        override val title: String = "Invalid Video File"
        override val retryable: Boolean = false
    }

    data class FileUnreadable(val uri: String) : UploadError {
        override val title: String = "Video Source Unreadable"
        override val message: String =
            "Cannot open video stream from device URI. Re-select the video from Gallery or Files to refresh access."
        override val retryable: Boolean = false
    }

    data class WifiRequired(val fileSizeBytes: Long) : UploadError {
        override val title: String = "Wi-Fi Required for Upload"
        override val message: String =
            "Your Upload Settings restrict large video uploads to Wi-Fi only. Connect to Wi-Fi or disable Wi-Fi-only uploads in Settings."
        override val retryable: Boolean = true
    }

    data class BackendNotConnected(
        override val title: String,
        override val message: String
    ) : UploadError {
        override val retryable: Boolean = false
    }

    data class TransferFailed(
        val chunkIndex: Int,
        val totalChunks: Int,
        override val message: String,
        override val retryable: Boolean = true
    ) : UploadError {
        override val title: String = "Chunk Upload Failed (Chunk ${chunkIndex + 1}/$totalChunks)"
    }
}

sealed interface UploadPreparationState {
    data object Idle : UploadPreparationState
    data class PlanReady(val plan: ResumableUploadPlan) : UploadPreparationState
    data class PreparingSession(val plan: ResumableUploadPlan) : UploadPreparationState
    data class Uploading(
        val plan: ResumableUploadPlan,
        val sessionId: String,
        val completedChunks: Int,
        val bytesUploaded: Long
    ) : UploadPreparationState

    data class Completed(
        val plan: ResumableUploadPlan,
        val sessionId: String
    ) : UploadPreparationState

    data class Failed(
        val error: UploadError,
        val plan: ResumableUploadPlan? = null
    ) : UploadPreparationState
}

/**
 * Memory-safe, large-video resumable chunk upload engine.
 * - Computes chunk manifests compatible with RFC Content-Range resumable uploads.
 * - Streams fixed-size byte chunks directly from Android content:// or file:// URIs without
 *   loading multi-gigabyte 6-hour videos into memory.
 * - Validates duration (<= 21,600s), URI readability, and Wi-Fi constraints.
 * - Never simulates successful uploads or fake progress when backend is not connected.
 */
class ResumableUploadManager(
    private val context: Context,
    private val backendGateway: DubbingBackendGateway
) {

    fun buildUploadPlan(
        metadata: ExtractedVideoMetadata,
        chunkSizeMb: Int
    ): Result<ResumableUploadPlan> {
        BackendValidationLimits.validateDurationSeconds(metadata.durationSeconds)?.let { err ->
            return Result.failure(IllegalArgumentException(err))
        }
        val chunkBytes = (chunkSizeMb.coerceIn(1, 128)).toLong() * 1024L * 1024L
        val safeFileSize = metadata.fileSizeBytes.coerceAtLeast(0L)
        val totalChunks = if (safeFileSize > 0L) {
            ceil(safeFileSize.toDouble() / chunkBytes.toDouble()).toInt().coerceAtLeast(1)
        } else {
            0
        }

        return Result.success(
            ResumableUploadPlan(
                contentUri = metadata.uri,
                fileName = metadata.title,
                mimeType = metadata.mimeType,
                fileSizeBytes = safeFileSize,
                durationSeconds = metadata.durationSeconds,
                chunkSizeBytes = chunkBytes,
                totalChunks = totalChunks
            )
        )
    }

    /**
     * Initiates a real resumable upload session and streams chunks ONLY when a real backend
     * endpoint responds with a valid session ID. Returns structured [UploadPreparationState.Failed]
     * on any validation, network, URI, or backend-disconnected condition.
     */
    suspend fun executeResumableUpload(
        metadata: ExtractedVideoMetadata,
        chunkSizeMb: Int,
        wifiOnly: Boolean,
        onProgress: (UploadPreparationState) -> Unit
    ): UploadPreparationState = withContext(Dispatchers.IO) {
        if (metadata.durationSeconds > BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS) {
            return@withContext UploadPreparationState.Failed(
                error = UploadError.DurationLimitExceeded(metadata.durationSeconds)
            )
        }

        if (metadata.fileSizeBytes <= 0L) {
            return@withContext UploadPreparationState.Failed(
                error = UploadError.InvalidMedia(
                    "Video file size could not be resolved (0 bytes). Re-select the video before uploading."
                )
            )
        }

        val plan = buildUploadPlan(metadata, chunkSizeMb).getOrElse { ex ->
            return@withContext UploadPreparationState.Failed(
                error = UploadError.InvalidMedia(ex.message ?: "Invalid upload parameters.")
            )
        }

        if (!isUriReadable(metadata.uri)) {
            return@withContext UploadPreparationState.Failed(
                error = UploadError.FileUnreadable(metadata.uri),
                plan = plan
            )
        }

        if (wifiOnly && !isOnWifiNetwork()) {
            return@withContext UploadPreparationState.Failed(
                error = UploadError.WifiRequired(metadata.fileSizeBytes),
                plan = plan
            )
        }

        onProgress(UploadPreparationState.PreparingSession(plan))

        val initRequest = InitResumableUploadRequest(
            fileName = plan.fileName,
            fileSizeBytes = plan.fileSizeBytes,
            durationSeconds = plan.durationSeconds,
            chunkSizeBytes = plan.chunkSizeBytes,
            mimeType = plan.mimeType
        )

        val session = when (val initResult = backendGateway.initResumableUpload(initRequest)) {
            is BackendResult.Success -> initResult.data
            is BackendResult.NotConnected -> {
                return@withContext UploadPreparationState.Failed(
                    error = UploadError.BackendNotConnected(
                        title = initResult.title,
                        message = initResult.detail
                    ),
                    plan = plan
                )
            }

            is BackendResult.ValidationError -> {
                return@withContext UploadPreparationState.Failed(
                    error = UploadError.InvalidMedia(initResult.message),
                    plan = plan
                )
            }

            is BackendResult.Failure -> {
                return@withContext UploadPreparationState.Failed(
                    error = UploadError.TransferFailed(
                        chunkIndex = 0,
                        totalChunks = plan.totalChunks,
                        message = initResult.message,
                        retryable = true
                    ),
                    plan = plan
                )
            }
        }

        // Stream chunks sequentially when a real connected backend returns an upload session
        val inputStream = openVideoStream(plan.contentUri)
            ?: return@withContext UploadPreparationState.Failed(
                error = UploadError.FileUnreadable(plan.contentUri),
                plan = plan
            )

        inputStream.use { stream ->
            var bytesSent = 0L
            for (chunkIndex in 0 until plan.totalChunks) {
                val range = plan.buildChunkRange(chunkIndex)
                val bufferSize = range.sizeBytes.toInt()
                val chunkBytes = readExactBytes(stream, bufferSize)
                if (chunkBytes.isEmpty()) {
                    return@withContext UploadPreparationState.Failed(
                        error = UploadError.TransferFailed(
                            chunkIndex = chunkIndex,
                            totalChunks = plan.totalChunks,
                            message = "Unexpected end of video stream while reading chunk ${chunkIndex + 1}.",
                            retryable = false
                        ),
                        plan = plan
                    )
                }

                when (
                    val chunkResult = backendGateway.uploadChunk(
                        sessionId = session.uploadSessionId,
                        chunkIndex = chunkIndex,
                        contentRangeHeader = range.contentRangeHeader,
                        chunkBytes = chunkBytes
                    )
                ) {
                    is BackendResult.Success -> {
                        bytesSent += chunkBytes.size
                        onProgress(
                            UploadPreparationState.Uploading(
                                plan = plan,
                                sessionId = session.uploadSessionId,
                                completedChunks = chunkIndex + 1,
                                bytesUploaded = bytesSent
                            )
                        )
                    }

                    is BackendResult.NotConnected -> {
                        return@withContext UploadPreparationState.Failed(
                            error = UploadError.BackendNotConnected(
                                title = chunkResult.title,
                                message = chunkResult.detail
                            ),
                            plan = plan
                        )
                    }

                    is BackendResult.ValidationError -> {
                        return@withContext UploadPreparationState.Failed(
                            error = UploadError.InvalidMedia(chunkResult.message),
                            plan = plan
                        )
                    }

                    is BackendResult.Failure -> {
                        return@withContext UploadPreparationState.Failed(
                            error = UploadError.TransferFailed(
                                chunkIndex = chunkIndex,
                                totalChunks = plan.totalChunks,
                                message = chunkResult.message,
                                retryable = true
                            ),
                            plan = plan
                        )
                    }
                }
            }
        }

        UploadPreparationState.Completed(
            plan = plan,
            sessionId = session.uploadSessionId
        )
    }

    private fun openVideoStream(uriString: String): InputStream? {
        return try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                uri.path?.let { File(it).inputStream() }
            } else {
                context.contentResolver.openInputStream(uri)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun isUriReadable(uriString: String): Boolean {
        return openVideoStream(uriString)?.use { true } ?: false
    }

    private fun readExactBytes(stream: InputStream, targetSize: Int): ByteArray {
        val buffer = ByteArray(targetSize)
        var offset = 0
        while (offset < targetSize) {
            val read = stream.read(buffer, offset, targetSize - offset)
            if (read == -1) break
            offset += read
        }
        return if (offset == targetSize) buffer else buffer.copyOf(offset)
    }

    private fun isOnWifiNetwork(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}
