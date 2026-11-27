package com.example.backend.upload

import com.example.backend.BackendValidationLimits
import java.security.MessageDigest
import java.util.Locale

enum class UploadTaskStatus(val label: String) {
    QUEUED("Queued"),
    PREPARING("Preparing"),
    UPLOADING("Uploading"),
    PAUSED("Paused"),
    RESUMING("Resuming"),
    NETWORK_INTERRUPTED("Network Interrupted"),
    FAILED("Failed"),
    PROCESSING("Processing"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    val isActiveTransfer: Boolean
        get() = this == PREPARING || this == UPLOADING || this == RESUMING

    val canPause: Boolean
        get() = this == UPLOADING || this == RESUMING || this == PREPARING

    val canResume: Boolean
        get() = this == PAUSED || this == NETWORK_INTERRUPTED || this == QUEUED

    val canRetry: Boolean
        get() = this == FAILED || this == NETWORK_INTERRUPTED
}

data class TransferTelemetry(
    val percentage: Int,
    val bytesPerSecond: Long,
    val estimatedRemainingSeconds: Long?
)

/**
 * Pure deterministic engine for Part 11 resumable large-video uploads:
 * - SHA-256 chunk integrity digests
 * - Confirmed chunk index persistence (CSV) & resume set calculation
 * - Real byte-based percentage, transfer speed (bytes/sec), and ETA computation
 * - Exact 21,600-second (6-hour) validation ceiling
 */
object UploadTransferEngine {

    const val MAX_VIDEO_DURATION_SECONDS: Long = BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS

    fun computeSha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            sb.append(String.format(Locale.US, "%02x", b))
        }
        return sb.toString()
    }

    fun parseChunkIndicesCsv(csv: String): Set<Int> {
        if (csv.isBlank()) return emptySet()
        return csv.split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it >= 0 }
            .toSortedSet()
    }

    fun encodeChunkIndicesCsv(indices: Set<Int>): String =
        indices.filter { it >= 0 }.toSortedSet().joinToString(",")

    fun remainingChunkIndices(totalChunks: Int, uploadedIndices: Set<Int>): List<Int> {
        if (totalChunks <= 0) return emptyList()
        return (0 until totalChunks).filter { it !in uploadedIndices }
    }

    fun calculateConfirmedBytes(plan: ResumableUploadPlan, uploadedIndices: Set<Int>): Long {
        if (plan.totalChunks <= 0) return 0L
        var sum = 0L
        for (idx in uploadedIndices) {
            if (idx in 0 until plan.totalChunks) {
                sum += plan.buildChunkRange(idx).sizeBytes
            }
        }
        return sum.coerceIn(0L, plan.fileSizeBytes)
    }

    fun calculateTelemetry(
        bytesUploaded: Long,
        totalBytes: Long,
        recentBytesTransferred: Long,
        elapsedMillis: Long
    ): TransferTelemetry {
        val safeTotal = totalBytes.coerceAtLeast(0L)
        val safeUploaded = bytesUploaded.coerceIn(0L, safeTotal)
        val pct = if (safeTotal > 0L) {
            ((safeUploaded * 100L) / safeTotal).toInt().coerceIn(0, 100)
        } else {
            0
        }
        val speedBps = if (elapsedMillis > 0L && recentBytesTransferred > 0L) {
            (recentBytesTransferred * 1000L) / elapsedMillis
        } else {
            0L
        }
        val remainingBytes = (safeTotal - safeUploaded).coerceAtLeast(0L)
        val etaSec = if (speedBps > 0L && remainingBytes > 0L) {
            (remainingBytes / speedBps).coerceAtLeast(1L)
        } else {
            null
        }
        return TransferTelemetry(
            percentage = pct,
            bytesPerSecond = speedBps,
            estimatedRemainingSeconds = etaSec
        )
    }

    fun formatSpeed(bytesPerSecond: Long): String {
        if (bytesPerSecond <= 0L) return "—"
        val kb = bytesPerSecond / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB/s", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f KB/s", kb)
            else -> "$bytesPerSecond B/s"
        }
    }

    fun formatEta(seconds: Long?): String {
        if (seconds == null || seconds <= 0L) return "—"
        val hrs = seconds / 3600L
        val mins = (seconds % 3600L) / 60L
        val secs = seconds % 60L
        return when {
            hrs > 0L -> "${hrs}h ${mins}m left"
            mins > 0L -> "${mins}m ${secs}s left"
            else -> "${secs}s left"
        }
    }
}
