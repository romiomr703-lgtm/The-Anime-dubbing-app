package com.example.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import com.example.backend.BackendResult
import com.example.backend.BackendValidationLimits
import com.example.backend.CompleteUploadRequest
import com.example.backend.InitResumableUploadRequest
import com.example.backend.StorageQuotaResponse
import com.example.backend.service.DubbingBackendGateway
import com.example.backend.upload.ResumableUploadManager
import com.example.backend.upload.ResumableUploadPlan
import com.example.backend.upload.UploadTaskStatus
import com.example.backend.upload.UploadTransferEngine
import com.example.data.local.ProcessingJobEntity
import com.example.data.local.UploadQueueDao
import com.example.data.local.UploadSessionEntity
import com.example.data.media.VideoInspectionResult
import com.example.data.media.VideoMetadataExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

sealed interface EnqueueUploadResult {
    data class Created(val session: UploadSessionEntity) : EnqueueUploadResult
    data class DuplicateActive(val existing: UploadSessionEntity) : EnqueueUploadResult
    data class Rejected(val reason: String) : EnqueueUploadResult
}

/**
 * Part 11 repository managing:
 * - Persistent resumable chunk upload sessions in Room (survives app restart)
 * - Streaming fixed-size byte chunks directly from URI/file without loading whole files into RAM
 * - SHA-256 integrity headers, Pause/Resume/Retry/Cancel/Abort, network interruption detection
 * - Persistent Processing Queue job records synced with backend when connected
 * - Zero fake progress or simulated uploads
 */
class UploadQueueRepository(
    private val context: Context,
    private val dao: UploadQueueDao,
    private val metadataExtractor: VideoMetadataExtractor,
    private val resumableUploadManager: ResumableUploadManager,
    private val backendGateway: DubbingBackendGateway
) {
    val allUploadSessions: Flow<List<UploadSessionEntity>> = dao.observeAllUploadSessions()
    val allProcessingJobs: Flow<List<ProcessingJobEntity>> = dao.observeAllProcessingJobs()

    private val pauseFlags = ConcurrentHashMap<String, Boolean>()
    private val cancelFlags = ConcurrentHashMap<String, Boolean>()

    suspend fun fetchStorageQuota(): BackendResult<StorageQuotaResponse> =
        backendGateway.getStorageQuota()

    suspend fun enqueueVideo(
        uri: Uri,
        chunkSizeMb: Int
    ): EnqueueUploadResult = withContext(Dispatchers.IO) {
        val uriString = uri.toString()
        val existingActive = dao.findActiveUploadByUri(uriString)
        if (existingActive != null) {
            return@withContext EnqueueUploadResult.DuplicateActive(existingActive)
        }

        val metadata = when (val inspection = metadataExtractor.inspect(uri)) {
            is VideoInspectionResult.Success -> inspection.metadata
            is VideoInspectionResult.Error -> {
                return@withContext EnqueueUploadResult.Rejected(inspection.message)
            }
        }

        BackendValidationLimits.validateDurationSeconds(metadata.durationSeconds)?.let { err ->
            return@withContext EnqueueUploadResult.Rejected(err)
        }
        if (metadata.fileSizeBytes <= 0L) {
            return@withContext EnqueueUploadResult.Rejected(
                "Unable to determine video file size (0 bytes). Re-select a valid video file."
            )
        }
        if (!metadata.mimeType.startsWith("video/", ignoreCase = true)) {
            return@withContext EnqueueUploadResult.Rejected(
                "Unsupported file type (${metadata.mimeType}). Only valid video files are accepted."
            )
        }

        val plan = resumableUploadManager.buildUploadPlan(metadata, chunkSizeMb).getOrElse { ex ->
            return@withContext EnqueueUploadResult.Rejected(ex.message ?: "Invalid upload plan.")
        }

        val now = System.currentTimeMillis()
        val entity = UploadSessionEntity(
            sessionId = "upl_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            contentUri = metadata.uri,
            fileName = metadata.title,
            mimeType = metadata.mimeType,
            thumbnailPath = metadata.thumbnailPath,
            fileSizeBytes = plan.fileSizeBytes,
            durationSeconds = plan.durationSeconds,
            chunkSizeBytes = plan.chunkSizeBytes,
            totalChunks = plan.totalChunks,
            uploadedChunkIndicesCsv = "",
            bytesUploaded = 0L,
            bytesPerSecond = 0L,
            status = UploadTaskStatus.QUEUED.name,
            errorMessage = null,
            createdAt = now,
            updatedAt = now
        )
        dao.upsertUploadSession(entity)
        EnqueueUploadResult.Created(entity)
    }

    suspend fun requestPause(sessionId: String) {
        pauseFlags[sessionId] = true
        val existing = dao.getUploadSession(sessionId) ?: return
        if (existing.status == UploadTaskStatus.UPLOADING.name ||
            existing.status == UploadTaskStatus.PREPARING.name ||
            existing.status == UploadTaskStatus.RESUMING.name ||
            existing.status == UploadTaskStatus.QUEUED.name
        ) {
            dao.upsertUploadSession(
                existing.copy(
                    status = UploadTaskStatus.PAUSED.name,
                    bytesPerSecond = 0L,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun cancelAndAbort(sessionId: String): String {
        cancelFlags[sessionId] = true
        pauseFlags.remove(sessionId)
        val existing = dao.getUploadSession(sessionId) ?: return "Upload session not found."
        var detail = "Cancelled upload session."
        if (!existing.remoteSessionId.isNullOrBlank()) {
            when (val abortRes = backendGateway.abortResumableUpload(existing.remoteSessionId)) {
                is BackendResult.Success -> {
                    detail = "Aborted remote upload session and cleaned temporary chunks."
                }
                is BackendResult.NotConnected -> {
                    detail = "Cancelled locally (${abortRes.title})."
                }
                is BackendResult.ValidationError -> {
                    detail = "Cancelled locally (${abortRes.message})."
                }
                is BackendResult.Failure -> {
                    detail = "Cancelled locally (remote cleanup notice: ${abortRes.message})."
                }
            }
        }
        dao.upsertUploadSession(
            existing.copy(
                status = UploadTaskStatus.CANCELLED.name,
                bytesPerSecond = 0L,
                errorMessage = detail,
                updatedAt = System.currentTimeMillis()
            )
        )
        return detail
    }

    suspend fun removeSessionRecord(sessionId: String) {
        cancelFlags.remove(sessionId)
        pauseFlags.remove(sessionId)
        dao.deleteUploadSession(sessionId)
    }

    /**
     * Starts or resumes a real chunked resumable upload session.
     * - Checks server storage quota when backend is connected.
     * - Queries existing remote session status when resuming so already confirmed chunks are skipped.
     * - Streams 1 chunk at a time directly from storage (never loads entire 6h video into RAM).
     * - Computes SHA-256 per chunk, updates real bytes transferred & speed in Room.
     * - Never fakes progress when backend is unconfigured or offline.
     */
    suspend fun runOrResumeSession(
        sessionId: String,
        wifiOnly: Boolean,
        autoRetryChunks: Boolean
    ): UploadSessionEntity? = withContext(Dispatchers.IO) {
        val initial = dao.getUploadSession(sessionId) ?: return@withContext null
        pauseFlags[sessionId] = false
        cancelFlags[sessionId] = false

        val plan = ResumableUploadPlan(
            contentUri = initial.contentUri,
            fileName = initial.fileName,
            mimeType = initial.mimeType,
            fileSizeBytes = initial.fileSizeBytes,
            durationSeconds = initial.durationSeconds,
            chunkSizeBytes = initial.chunkSizeBytes,
            totalChunks = initial.totalChunks
        )

        val isResuming = initial.bytesUploaded > 0L || !initial.remoteSessionId.isNullOrBlank()
        var current = initial.copy(
            status = if (isResuming) UploadTaskStatus.RESUMING.name else UploadTaskStatus.PREPARING.name,
            errorMessage = null,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertUploadSession(current)

        // Validate network / Wi-Fi constraints honestly
        if (!hasInternetConnection()) {
            current = current.copy(
                status = UploadTaskStatus.NETWORK_INTERRUPTED.name,
                bytesPerSecond = 0L,
                errorMessage = "Network connection unavailable. Confirmed chunks are preserved; tap Resume when back online.",
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertUploadSession(current)
            return@withContext current
        }

        if (wifiOnly && !isOnWifiNetwork()) {
            current = current.copy(
                status = UploadTaskStatus.PAUSED.name,
                bytesPerSecond = 0L,
                errorMessage = "Paused: Wi-Fi-only upload is enabled in Settings. Connect to Wi-Fi or toggle Wi-Fi-only off.",
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertUploadSession(current)
            return@withContext current
        }

        // Check server storage quota if available
        when (val quotaRes = backendGateway.getStorageQuota()) {
            is BackendResult.Success -> {
                val quota = quotaRes.data
                if (quota.availableBytes in 1 until plan.fileSizeBytes) {
                    current = current.copy(
                        status = UploadTaskStatus.FAILED.name,
                        bytesPerSecond = 0L,
                        errorMessage = "Insufficient server storage available for this video file.",
                        updatedAt = System.currentTimeMillis()
                    )
                    dao.upsertUploadSession(current)
                    return@withContext current
                }
                if (quota.maxFileSizeBytes != null && plan.fileSizeBytes > quota.maxFileSizeBytes) {
                    current = current.copy(
                        status = UploadTaskStatus.FAILED.name,
                        bytesPerSecond = 0L,
                        errorMessage = "File exceeds configured server storage limit.",
                        updatedAt = System.currentTimeMillis()
                    )
                    dao.upsertUploadSession(current)
                    return@withContext current
                }
            }
            else -> Unit
        }

        val confirmedChunks = UploadTransferEngine.parseChunkIndicesCsv(current.uploadedChunkIndicesCsv)
            .toMutableSet()

        // Create or query remote resumable upload session
        val remoteSessionId = if (!current.remoteSessionId.isNullOrBlank()) {
            when (val statusRes = backendGateway.getUploadSessionStatus(current.remoteSessionId!!)) {
                is BackendResult.Success -> {
                    confirmedChunks.addAll(statusRes.data.uploadedChunkIndices)
                    current.remoteSessionId!!
                }
                is BackendResult.NotConnected -> {
                    current = current.copy(
                        status = UploadTaskStatus.NETWORK_INTERRUPTED.name,
                        bytesPerSecond = 0L,
                        errorMessage = "${statusRes.title}: ${statusRes.detail}",
                        updatedAt = System.currentTimeMillis()
                    )
                    dao.upsertUploadSession(current)
                    return@withContext current
                }
                is BackendResult.ValidationError -> {
                    current = current.copy(
                        status = UploadTaskStatus.FAILED.name,
                        bytesPerSecond = 0L,
                        errorMessage = statusRes.message,
                        updatedAt = System.currentTimeMillis()
                    )
                    dao.upsertUploadSession(current)
                    return@withContext current
                }
                is BackendResult.Failure -> {
                    current = current.copy(
                        status = UploadTaskStatus.NETWORK_INTERRUPTED.name,
                        bytesPerSecond = 0L,
                        errorMessage = "Unable to verify remote session: ${statusRes.message}",
                        updatedAt = System.currentTimeMillis()
                    )
                    dao.upsertUploadSession(current)
                    return@withContext current
                }
            }
        } else {
            val initReq = InitResumableUploadRequest(
                fileName = plan.fileName,
                fileSizeBytes = plan.fileSizeBytes,
                durationSeconds = plan.durationSeconds,
                chunkSizeBytes = plan.chunkSizeBytes,
                mimeType = plan.mimeType
            )
            when (val initRes = backendGateway.initResumableUpload(initReq)) {
                is BackendResult.Success -> initRes.data.uploadSessionId
                is BackendResult.NotConnected -> {
                    current = current.copy(
                        status = UploadTaskStatus.FAILED.name,
                        bytesPerSecond = 0L,
                        errorMessage = "${initRes.title}: ${initRes.detail}",
                        updatedAt = System.currentTimeMillis()
                    )
                    dao.upsertUploadSession(current)
                    return@withContext current
                }
                is BackendResult.ValidationError -> {
                    current = current.copy(
                        status = UploadTaskStatus.FAILED.name,
                        bytesPerSecond = 0L,
                        errorMessage = initRes.message,
                        updatedAt = System.currentTimeMillis()
                    )
                    dao.upsertUploadSession(current)
                    return@withContext current
                }
                is BackendResult.Failure -> {
                    current = current.copy(
                        status = UploadTaskStatus.NETWORK_INTERRUPTED.name,
                        bytesPerSecond = 0L,
                        errorMessage = initRes.message,
                        updatedAt = System.currentTimeMillis()
                    )
                    dao.upsertUploadSession(current)
                    return@withContext current
                }
            }
        }

        current = current.copy(
            remoteSessionId = remoteSessionId,
            status = UploadTaskStatus.UPLOADING.name,
            uploadedChunkIndicesCsv = UploadTransferEngine.encodeChunkIndicesCsv(confirmedChunks),
            bytesUploaded = UploadTransferEngine.calculateConfirmedBytes(plan, confirmedChunks),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertUploadSession(current)

        val remaining = UploadTransferEngine.remainingChunkIndices(plan.totalChunks, confirmedChunks)
        val chunkChecksums = mutableMapOf<String, String>()
        val maxRetriesPerChunk = if (autoRetryChunks) 3 else 1

        for (chunkIndex in remaining) {
            if (cancelFlags[sessionId] == true) {
                return@withContext dao.getUploadSession(sessionId)
            }
            if (pauseFlags[sessionId] == true) {
                current = current.copy(
                    status = UploadTaskStatus.PAUSED.name,
                    bytesPerSecond = 0L,
                    updatedAt = System.currentTimeMillis()
                )
                dao.upsertUploadSession(current)
                return@withContext current
            }

            val range = plan.buildChunkRange(chunkIndex)
            val chunkBytes = readChunkAtOffset(plan.contentUri, range.startByte, range.sizeBytes.toInt())
            if (chunkBytes == null || chunkBytes.isEmpty()) {
                current = current.copy(
                    status = UploadTaskStatus.FAILED.name,
                    bytesPerSecond = 0L,
                    errorMessage = "Could not read chunk ${chunkIndex + 1}/${plan.totalChunks} from device video URI. Re-select video if storage permission expired.",
                    updatedAt = System.currentTimeMillis()
                )
                dao.upsertUploadSession(current)
                return@withContext current
            }

            val sha256 = UploadTransferEngine.computeSha256Hex(chunkBytes)
            var attempt = 0
            var chunkSucceeded = false
            var lastChunkErr: String? = null
            val chunkStartMs = System.currentTimeMillis()

            while (attempt < maxRetriesPerChunk && !chunkSucceeded) {
                attempt += 1
                if (cancelFlags[sessionId] == true || pauseFlags[sessionId] == true) break

                when (
                    val chunkRes = backendGateway.uploadChunk(
                        sessionId = remoteSessionId,
                        chunkIndex = chunkIndex,
                        contentRangeHeader = range.contentRangeHeader,
                        chunkBytes = chunkBytes,
                        chunkSha256 = sha256
                    )
                ) {
                    is BackendResult.Success -> {
                        chunkSucceeded = true
                        confirmedChunks.add(chunkIndex)
                        chunkChecksums[chunkIndex.toString()] = sha256
                        val elapsed = (System.currentTimeMillis() - chunkStartMs).coerceAtLeast(1L)
                        val speed = (chunkBytes.size.toLong() * 1000L) / elapsed
                        current = current.copy(
                            uploadedChunkIndicesCsv = UploadTransferEngine.encodeChunkIndicesCsv(confirmedChunks),
                            bytesUploaded = UploadTransferEngine.calculateConfirmedBytes(plan, confirmedChunks),
                            bytesPerSecond = speed,
                            status = UploadTaskStatus.UPLOADING.name,
                            errorMessage = null,
                            updatedAt = System.currentTimeMillis()
                        )
                        dao.upsertUploadSession(current)
                    }

                    is BackendResult.NotConnected -> {
                        lastChunkErr = "${chunkRes.title}: ${chunkRes.detail}"
                        break
                    }

                    is BackendResult.ValidationError -> {
                        lastChunkErr = chunkRes.message
                        break
                    }

                    is BackendResult.Failure -> {
                        lastChunkErr = chunkRes.message
                    }
                }
            }

            if (cancelFlags[sessionId] == true) return@withContext dao.getUploadSession(sessionId)
            if (pauseFlags[sessionId] == true) {
                current = current.copy(
                    status = UploadTaskStatus.PAUSED.name,
                    bytesPerSecond = 0L,
                    updatedAt = System.currentTimeMillis()
                )
                dao.upsertUploadSession(current)
                return@withContext current
            }

            if (!chunkSucceeded) {
                current = current.copy(
                    status = UploadTaskStatus.NETWORK_INTERRUPTED.name,
                    bytesPerSecond = 0L,
                    errorMessage = "Chunk ${chunkIndex + 1}/${plan.totalChunks} interrupted (${confirmedChunks.size}/${plan.totalChunks} confirmed): ${lastChunkErr ?: "Network error"}",
                    updatedAt = System.currentTimeMillis()
                )
                dao.upsertUploadSession(current)
                return@withContext current
            }
        }

        // Assemble and verify uploaded chunks on backend before dubbing begins
        val completeRes = backendGateway.completeResumableUpload(
            sessionId = remoteSessionId,
            request = CompleteUploadRequest(
                totalChunks = plan.totalChunks,
                totalBytes = plan.fileSizeBytes,
                chunkChecksums = chunkChecksums
            )
        )
        when (completeRes) {
            is BackendResult.Success -> {
                current = current.copy(
                    status = UploadTaskStatus.COMPLETED.name,
                    bytesUploaded = plan.fileSizeBytes,
                    bytesPerSecond = 0L,
                    remoteAssetId = completeRes.data.assetId,
                    errorMessage = null,
                    updatedAt = System.currentTimeMillis()
                )
                dao.upsertUploadSession(current)
            }
            is BackendResult.NotConnected -> {
                current = current.copy(
                    status = UploadTaskStatus.NETWORK_INTERRUPTED.name,
                    bytesPerSecond = 0L,
                    errorMessage = "All chunks sent, awaiting final assembly verification: ${completeRes.detail}",
                    updatedAt = System.currentTimeMillis()
                )
                dao.upsertUploadSession(current)
            }
            is BackendResult.ValidationError -> {
                current = current.copy(
                    status = UploadTaskStatus.FAILED.name,
                    bytesPerSecond = 0L,
                    errorMessage = completeRes.message,
                    updatedAt = System.currentTimeMillis()
                )
                dao.upsertUploadSession(current)
            }
            is BackendResult.Failure -> {
                current = current.copy(
                    status = UploadTaskStatus.FAILED.name,
                    bytesPerSecond = 0L,
                    errorMessage = "Upload assembly failed: ${completeRes.message}",
                    updatedAt = System.currentTimeMillis()
                )
                dao.upsertUploadSession(current)
            }
        }
        current
    }

    suspend fun syncProcessingJobsFromBackend(): BackendResult<Int> {
        return when (val res = backendGateway.listProcessingJobs()) {
            is BackendResult.Success -> {
                val now = System.currentTimeMillis()
                res.data.forEach { dto ->
                    val existing = dao.getProcessingJob(dto.jobId)
                    dao.upsertProcessingJob(
                        ProcessingJobEntity(
                            id = existing?.id ?: 0L,
                            jobId = dto.jobId,
                            uploadSessionId = existing?.uploadSessionId,
                            libraryVideoId = existing?.libraryVideoId,
                            episodeId = existing?.episodeId,
                            title = existing?.title ?: "Dubbing Job ${dto.jobId.take(8)}",
                            thumbnailPath = existing?.thumbnailPath,
                            sourceLanguageCode = existing?.sourceLanguageCode ?: "auto",
                            targetLanguageCode = existing?.targetLanguageCode ?: "en",
                            durationSeconds = existing?.durationSeconds ?: 0L,
                            stage = dto.currentStage.ifBlank { dto.status },
                            progressPercent = dto.progressPercent.coerceIn(0, 100),
                            errorMessage = dto.errorMessage,
                            canRetry = dto.status.equals("FAILED", ignoreCase = true) ||
                                dto.currentStage.equals("FAILED", ignoreCase = true),
                            createdAt = existing?.createdAt ?: now,
                            updatedAt = now
                        )
                    )
                }
                BackendResult.Success(res.data.size)
            }
            is BackendResult.NotConnected -> res
            is BackendResult.ValidationError -> res
            is BackendResult.Failure -> res
        }
    }

    suspend fun recordProcessingJob(job: ProcessingJobEntity) {
        dao.upsertProcessingJob(job)
    }

    suspend fun retryProcessingJob(jobId: String): BackendResult<Unit> {
        return when (val res = backendGateway.retryJob(jobId, resumeFromLastCompletedStage = true)) {
            is BackendResult.Success -> {
                val existing = dao.getProcessingJob(jobId)
                if (existing != null) {
                    dao.upsertProcessingJob(
                        existing.copy(
                            stage = res.data.currentStage.ifBlank { res.data.status },
                            progressPercent = res.data.progressPercent,
                            errorMessage = res.data.errorMessage,
                            canRetry = res.data.status.equals("FAILED", ignoreCase = true) ||
                                res.data.currentStage.equals("FAILED", ignoreCase = true),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
                BackendResult.Success(Unit)
            }
            is BackendResult.NotConnected -> res
            is BackendResult.ValidationError -> res
            is BackendResult.Failure -> res
        }
    }

    suspend fun cancelProcessingJob(jobId: String): BackendResult<Unit> {
        return when (val res = backendGateway.cancelJob(jobId)) {
            is BackendResult.Success -> {
                val existing = dao.getProcessingJob(jobId)
                if (existing != null) {
                    dao.upsertProcessingJob(
                        existing.copy(
                            stage = "CANCELLED",
                            canRetry = false,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
                BackendResult.Success(Unit)
            }
            is BackendResult.NotConnected -> res
            is BackendResult.ValidationError -> res
            is BackendResult.Failure -> res
        }
    }

    private fun readChunkAtOffset(uriString: String, startOffset: Long, length: Int): ByteArray? {
        return try {
            val stream = openVideoStream(uriString) ?: return null
            stream.use { input ->
                var remainingSkip = startOffset
                while (remainingSkip > 0L) {
                    val skipped = input.skip(remainingSkip)
                    if (skipped <= 0L) {
                        val b = input.read()
                        if (b == -1) return null
                        remainingSkip -= 1L
                    } else {
                        remainingSkip -= skipped
                    }
                }
                val buffer = ByteArray(length)
                var readTotal = 0
                while (readTotal < length) {
                    val n = input.read(buffer, readTotal, length - readTotal)
                    if (n == -1) break
                    readTotal += n
                }
                if (readTotal == length) buffer else buffer.copyOf(readTotal)
            }
        } catch (_: Exception) {
            null
        }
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

    private fun hasInternetConnection(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun isOnWifiNetwork(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}
