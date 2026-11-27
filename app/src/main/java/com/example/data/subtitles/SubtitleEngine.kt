package com.example.data.subtitles

import com.example.backend.BackendValidationLimits
import java.util.Locale
import java.util.UUID

enum class SubtitleTrackType(val label: String) {
    ORIGINAL("Original"),
    TRANSLATED("Translated")
}

enum class SubtitleDisplayMode(val label: String, val shortLabel: String) {
    ORIGINAL_ONLY("Original Language", "Original"),
    TRANSLATED_ONLY("Translated Language", "Translated"),
    BOTH_LANGUAGES("Both Languages", "Both"),
    NO_SUBTITLES("No Subtitles", "Off")
}

enum class SubtitleRenderMode(val label: String, val description: String) {
    SOFT_SUBTITLES("Soft Subtitles", "Selectable subtitle track muxed into MP4/MKV container"),
    EMBEDDED_BURN_IN("Permanently Embedded", "Hardcoded burn-in onto rendered video frames")
}

enum class SubtitleFontStyle(val label: String) {
    SANS_SERIF("Modern Sans"),
    BOLD_CINEMA("Bold Cinema"),
    SERIF("Classic Serif"),
    MONOSPACE("Timecode Mono")
}

enum class SubtitlePosition(val label: String) {
    BOTTOM("Bottom"),
    MIDDLE("Middle"),
    TOP("Top")
}

enum class SubtitleAlignment(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

data class SubtitleAppearanceSettings(
    val fontSizeSp: Float = 18f,
    val fontStyle: SubtitleFontStyle = SubtitleFontStyle.BOLD_CINEMA,
    val textColorArgb: Long = 0xFFFFFFFFL,
    val backgroundOpacity: Float = 0.68f,
    val position: SubtitlePosition = SubtitlePosition.BOTTOM,
    val alignment: SubtitleAlignment = SubtitleAlignment.CENTER
)

data class EditableSubtitleCue(
    val localId: String = UUID.randomUUID().toString(),
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val originalText: String = "",
    val translatedText: String = ""
) {
    val startTimeFormatted: String get() = SubtitleEngine.formatSrtTimestamp(startMs)
    val endTimeFormatted: String get() = SubtitleEngine.formatSrtTimestamp(endMs)
}

sealed interface SubtitleValidationResult {
    data object Valid : SubtitleValidationResult
    data class Invalid(val message: String) : SubtitleValidationResult
}

/**
 * Pure deterministic engine for Part 7 Subtitles Studio:
 * - Timestamp parsing/formatting (SRT & VTT)
 * - Strict timestamp validation (never allows negative, inverted, or > 21,600s cues)
 * - Real SRT & VTT import and export (Original, Translated, or Both Languages)
 * - Synchronized timeline cue lookup for live video playback preview
 */
object SubtitleEngine {

    const val MAX_SUBTITLE_TIMECODE_MS: Long = BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS * 1_000L

    private val TIMESTAMP_REGEX = Regex(
        """^\s*(?:(\d{1,2}):)?(\d{1,2}):(\d{1,2})(?:[,.](\d{1,3}))?\s*$"""
    )

    fun parseTimestampMs(raw: String): Long? {
        val match = TIMESTAMP_REGEX.matchEntire(raw.trim()) ?: return null
        val hasHours = match.groupValues[1].isNotEmpty()
        val hours = if (hasHours) match.groupValues[1].toLongOrNull() ?: return null else 0L
        val minutes = match.groupValues[2].toLongOrNull() ?: return null
        val seconds = match.groupValues[3].toLongOrNull() ?: return null
        val millisRaw = match.groupValues[4]
        val millis = when (millisRaw.length) {
            0 -> 0L
            1 -> (millisRaw.toLongOrNull() ?: return null) * 100L
            2 -> (millisRaw.toLongOrNull() ?: return null) * 10L
            else -> millisRaw.take(3).toLongOrNull() ?: return null
        }
        if (minutes !in 0L..59L || seconds !in 0L..59L) return null
        return ((hours * 3600L) + (minutes * 60L) + seconds) * 1_000L + millis
    }

    fun formatSrtTimestamp(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val hours = clamped / 3_600_000L
        val minutes = (clamped % 3_600_000L) / 60_000L
        val seconds = (clamped % 60_000L) / 1_000L
        val millis = clamped % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }

    fun formatVttTimestamp(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val hours = clamped / 3_600_000L
        val minutes = (clamped % 3_600_000L) / 60_000L
        val seconds = (clamped % 60_000L) / 1_000L
        val millis = clamped % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d.%03d", hours, minutes, seconds, millis)
    }

    fun validateCue(
        startMs: Long,
        endMs: Long,
        originalText: String,
        translatedText: String,
        maxDurationMs: Long = MAX_SUBTITLE_TIMECODE_MS
    ): SubtitleValidationResult {
        if (startMs < 0L || endMs < 0L) {
            return SubtitleValidationResult.Invalid("Subtitle timestamps cannot be negative.")
        }
        if (endMs <= startMs) {
            return SubtitleValidationResult.Invalid(
                "End timestamp (${formatSrtTimestamp(endMs)}) must be strictly after start timestamp (${formatSrtTimestamp(startMs)})."
            )
        }
        if (endMs > maxDurationMs) {
            return SubtitleValidationResult.Invalid(
                "End timestamp exceeds the maximum video duration limit (${formatSrtTimestamp(maxDurationMs)})."
            )
        }
        if (originalText.isBlank() && translatedText.isBlank()) {
            return SubtitleValidationResult.Invalid("Enter subtitle text (original or translated) before saving.")
        }
        return SubtitleValidationResult.Valid
    }

    fun validateTrack(
        cues: List<EditableSubtitleCue>,
        maxDurationMs: Long = MAX_SUBTITLE_TIMECODE_MS
    ): SubtitleValidationResult {
        cues.forEachIndexed { idx, cue ->
            val check = validateCue(
                startMs = cue.startMs,
                endMs = cue.endMs,
                originalText = cue.originalText,
                translatedText = cue.translatedText,
                maxDurationMs = maxDurationMs
            )
            if (check is SubtitleValidationResult.Invalid) {
                return SubtitleValidationResult.Invalid("Cue #${idx + 1}: ${check.message}")
            }
        }
        return SubtitleValidationResult.Valid
    }

    fun sortAndReindex(cues: List<EditableSubtitleCue>): List<EditableSubtitleCue> {
        return cues.sortedWith(compareBy<EditableSubtitleCue> { it.startMs }.thenBy { it.endMs })
            .mapIndexed { idx, cue -> cue.copy(index = idx + 1) }
    }

    fun renderCueDisplayText(cue: EditableSubtitleCue, mode: SubtitleDisplayMode): String {
        val orig = cue.originalText.trim()
        val trans = cue.translatedText.trim()
        return when (mode) {
            SubtitleDisplayMode.NO_SUBTITLES -> ""
            SubtitleDisplayMode.ORIGINAL_ONLY -> orig
            SubtitleDisplayMode.TRANSLATED_ONLY -> trans.ifBlank { "" }
            SubtitleDisplayMode.BOTH_LANGUAGES -> when {
                orig.isNotBlank() && trans.isNotBlank() -> "$orig\n$trans"
                trans.isNotBlank() -> trans
                else -> orig
            }
        }
    }

    fun activeCuesAt(cues: List<EditableSubtitleCue>, positionMs: Long): List<EditableSubtitleCue> {
        if (positionMs < 0L || cues.isEmpty()) return emptyList()
        return cues.filter { positionMs in it.startMs..it.endMs }
    }

    fun parseSrtOrVtt(
        raw: String,
        targetTrackType: SubtitleTrackType = SubtitleTrackType.ORIGINAL
    ): Result<List<EditableSubtitleCue>> {
        val cleaned = raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .removePrefix("\uFEFF")
            .trim()
        if (cleaned.isBlank()) {
            return Result.failure(IllegalArgumentException("Subtitle file is empty."))
        }

        val withoutHeader = if (cleaned.startsWith("WEBVTT", ignoreCase = true)) {
            cleaned.substringAfter("\n", "").trim()
        } else {
            cleaned
        }
        val blocks = withoutHeader.split(Regex("\n\\s*\n"))
        val cues = mutableListOf<EditableSubtitleCue>()
        var autoIndex = 1
        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            if (lines.first().startsWith("NOTE", ignoreCase = true)) continue
            val timeLineIdx = lines.indexOfFirst { it.contains("-->") }
            if (timeLineIdx < 0) continue
            val parts = lines[timeLineIdx].split("-->")
            if (parts.size < 2) continue
            val startRaw = parts[0].trim()
            val endRaw = parts[1].trim().substringBefore(" ")
            val startMs = parseTimestampMs(startRaw)
                ?: return Result.failure(IllegalArgumentException("Invalid start timestamp \"$startRaw\" in cue #$autoIndex."))
            val endMs = parseTimestampMs(endRaw)
                ?: return Result.failure(IllegalArgumentException("Invalid end timestamp \"$endRaw\" in cue #$autoIndex."))
            if (endMs <= startMs) {
                return Result.failure(IllegalArgumentException("Invalid cue #$autoIndex: end time must be after start time."))
            }
            val cueText = lines.drop(timeLineIdx + 1).joinToString("\n").trim()
            if (cueText.isBlank()) continue
            cues.add(
                EditableSubtitleCue(
                    index = autoIndex++,
                    startMs = startMs,
                    endMs = endMs,
                    originalText = if (targetTrackType == SubtitleTrackType.ORIGINAL) cueText else "",
                    translatedText = if (targetTrackType == SubtitleTrackType.TRANSLATED) cueText else ""
                )
            )
        }
        if (cues.isEmpty()) {
            return Result.failure(IllegalArgumentException("No valid SRT or VTT subtitle cues were found in this file."))
        }
        return Result.success(sortAndReindex(cues))
    }

    fun exportToSrt(
        cues: List<EditableSubtitleCue>,
        displayMode: SubtitleDisplayMode
    ): Result<String> {
        if (displayMode == SubtitleDisplayMode.NO_SUBTITLES) {
            return Result.failure(IllegalArgumentException("Select Original, Translated, or Both Languages before exporting SRT."))
        }
        val validation = validateTrack(cues)
        if (validation is SubtitleValidationResult.Invalid) {
            return Result.failure(IllegalArgumentException(validation.message))
        }
        val ordered = sortAndReindex(cues)
        val sb = StringBuilder()
        var exportedCount = 0
        for (cue in ordered) {
            val text = renderCueDisplayText(cue, displayMode)
            if (text.isBlank()) continue
            exportedCount++
            if (sb.isNotEmpty()) sb.append("\n")
            sb.append(exportedCount).append("\n")
            sb.append(formatSrtTimestamp(cue.startMs))
                .append(" --> ")
                .append(formatSrtTimestamp(cue.endMs))
                .append("\n")
            sb.append(text).append("\n")
        }
        if (exportedCount == 0) {
            return Result.failure(
                IllegalArgumentException("No subtitle cues contain text for the selected language mode (${displayMode.label}).")
            )
        }
        return Result.success(sb.toString())
    }

    fun exportToVtt(
        cues: List<EditableSubtitleCue>,
        displayMode: SubtitleDisplayMode
    ): Result<String> {
        if (displayMode == SubtitleDisplayMode.NO_SUBTITLES) {
            return Result.failure(IllegalArgumentException("Select Original, Translated, or Both Languages before exporting VTT."))
        }
        val validation = validateTrack(cues)
        if (validation is SubtitleValidationResult.Invalid) {
            return Result.failure(IllegalArgumentException(validation.message))
        }
        val ordered = sortAndReindex(cues)
        val sb = StringBuilder("WEBVTT\n\n")
        var exportedCount = 0
        for (cue in ordered) {
            val text = renderCueDisplayText(cue, displayMode)
            if (text.isBlank()) continue
            exportedCount++
            if (exportedCount > 1) sb.append("\n")
            sb.append(exportedCount).append("\n")
            sb.append(formatVttTimestamp(cue.startMs))
                .append(" --> ")
                .append(formatVttTimestamp(cue.endMs))
                .append("\n")
            sb.append(text).append("\n")
        }
        if (exportedCount == 0) {
            return Result.failure(
                IllegalArgumentException("No subtitle cues contain text for the selected language mode (${displayMode.label}).")
            )
        }
        return Result.success(sb.toString())
    }
}
