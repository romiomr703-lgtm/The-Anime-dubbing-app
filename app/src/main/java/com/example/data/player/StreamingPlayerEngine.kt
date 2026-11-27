package com.example.data.player

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale

enum class PlayerAudioVersion(val label: String) {
    ORIGINAL("Original Video"),
    DUBBED("Dubbed Video"),
    COMPARE_AB("Compare A/B")
}

data class EmbeddedAudioTrackOption(
    val trackIndex: Int,
    val languageCode: String,
    val displayLabel: String
)

sealed interface StreamingRangeSupport {
    data object Unknown : StreamingRangeSupport
    data object LocalDeviceMedia : StreamingRangeSupport
    data class HttpRangeVerified(val contentLengthBytes: Long) : StreamingRangeSupport
    data class HttpRangeUnsupported(val reason: String) : StreamingRangeSupport
    data class AuthRequired(val reason: String) : StreamingRangeSupport
    data class Unreachable(val reason: String) : StreamingRangeSupport
}

/**
 * Pure deterministic engine for Part 10 Advanced Streaming Video Player:
 * - Playback speed catalog (0.5x..2x) & 10-second skip clamping
 * - Real playback resume threshold logic (never mocks progress)
 * - HTTP Byte-Range header construction, Content-Range parsing, and lightweight 1-byte Range probe
 */
object StreamingPlayerEngine {

    val SUPPORTED_PLAYBACK_SPEEDS: List<Float> = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    const val SKIP_INTERVAL_MS: Long = 10_000L
    const val MIN_RESUME_SAVE_MS: Long = 3_000L
    const val COMPLETION_RESET_RATIO: Float = 0.96f

    fun clampSeekPositionMs(
        currentMs: Long,
        deltaMs: Long,
        durationMs: Long
    ): Long {
        if (durationMs <= 0L) return (currentMs + deltaMs).coerceAtLeast(0L)
        return (currentMs + deltaMs).coerceIn(0L, durationMs)
    }

    fun normalizeSpeed(speed: Float): Float {
        return SUPPORTED_PLAYBACK_SPEEDS.minByOrNull { kotlin.math.abs(it - speed) } ?: 1.0f
    }

    fun formatSpeedLabel(speed: Float): String {
        return if (speed == speed.toInt().toFloat()) {
            "${speed.toInt()}x"
        } else {
            val formatted = String.format(Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.')
            "${formatted}x"
        }
    }

    fun calculateProgressFraction(positionMs: Long, durationMs: Long): Float {
        if (durationMs <= 0L || positionMs <= 0L) return 0f
        return (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Determines what position should be persisted:
     * - Returns 0L if watched to completion (>= 96%) so next open starts from beginning.
     * - Returns null if < 3s watched (avoids cluttering resume history on accidental tap).
     * - Otherwise returns exact real playback position in milliseconds.
     */
    fun computePersistableResumePositionMs(positionMs: Long, durationMs: Long): Long? {
        if (durationMs <= 0L || positionMs < 0L) return null
        val clamped = positionMs.coerceIn(0L, durationMs)
        val ratio = clamped.toFloat() / durationMs.toFloat()
        if (ratio >= COMPLETION_RESET_RATIO) return 0L
        if (clamped < MIN_RESUME_SAVE_MS) return null
        return clamped
    }

    fun buildByteRangeHeader(startByte: Long, endByte: Long? = null): String {
        val safeStart = startByte.coerceAtLeast(0L)
        return if (endByte != null && endByte >= safeStart) {
            "bytes=$safeStart-$endByte"
        } else {
            "bytes=$safeStart-"
        }
    }

    /**
     * Parses HTTP 206 `Content-Range` headers like `bytes 0-0/104857600` or unknown-total wildcards.
     */
    fun parseContentRangeTotalBytes(contentRangeHeader: String?): Long? {
        val raw = contentRangeHeader?.trim() ?: return null
        val slashIdx = raw.lastIndexOf('/')
        if (slashIdx < 0 || slashIdx == raw.lastIndex) return null
        val totalPart = raw.substring(slashIdx + 1).trim()
        if (totalPart == "*") return null
        return totalPart.toLongOrNull()?.takeIf { it >= 0L }
    }

    fun isRemoteHttpUrl(uri: String?): Boolean {
        val u = uri?.trim().orEmpty()
        return u.startsWith("http://", ignoreCase = true) || u.startsWith("https://", ignoreCase = true)
    }

    /**
     * Performs a lightweight 1-byte HTTP Range probe (`Range: bytes=0-0`) against a remote
     * streaming URL to verify true HTTP 206 Partial Content support without downloading the file.
     */
    suspend fun inspectHttpRangeSupport(
        client: OkHttpClient,
        streamUrl: String,
        authHeaders: Map<String, String> = emptyMap()
    ): StreamingRangeSupport = withContext(Dispatchers.IO) {
        if (!isRemoteHttpUrl(streamUrl)) {
            return@withContext StreamingRangeSupport.LocalDeviceMedia
        }
        val reqBuilder = Request.Builder()
            .url(streamUrl)
            .get()
            .header("Range", buildByteRangeHeader(0L, 0L))
        authHeaders.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) {
                reqBuilder.header(k, v)
            }
        }
        try {
            client.newCall(reqBuilder.build()).execute().use { response ->
                val code = response.code
                val acceptRanges = response.header("Accept-Ranges").orEmpty()
                val contentRange = response.header("Content-Range")
                val contentLength = response.header("Content-Length")?.toLongOrNull() ?: 0L
                when {
                    code == 206 -> {
                        val total = parseContentRangeTotalBytes(contentRange) ?: contentLength
                        StreamingRangeSupport.HttpRangeVerified(total)
                    }
                    code == 401 || code == 403 -> {
                        StreamingRangeSupport.AuthRequired(
                            "Streaming endpoint rejected request (HTTP $code). Authenticated stream token required."
                        )
                    }
                    code == 200 && acceptRanges.equals("bytes", ignoreCase = true) -> {
                        StreamingRangeSupport.HttpRangeVerified(contentLength)
                    }
                    code == 200 -> {
                        StreamingRangeSupport.HttpRangeUnsupported(
                            "Server returned HTTP 200 without HTTP 206 byte-range support; seeking while streaming may be limited."
                        )
                    }
                    else -> {
                        StreamingRangeSupport.Unreachable("Streaming server returned HTTP $code.")
                    }
                }
            }
        } catch (e: IOException) {
            StreamingRangeSupport.Unreachable(
                "Unable to reach streaming URL: ${e.localizedMessage ?: "Network interrupted"}"
            )
        } catch (e: Exception) {
            StreamingRangeSupport.Unreachable(
                e.localizedMessage ?: "Streaming probe failed."
            )
        }
    }
}
