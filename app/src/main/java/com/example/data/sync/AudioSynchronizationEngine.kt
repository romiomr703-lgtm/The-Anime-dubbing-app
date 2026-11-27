package com.example.data.sync

import com.example.backend.BackendValidationLimits
import com.example.data.subtitles.EditableSubtitleCue
import com.example.data.subtitles.SubtitleEngine
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

enum class SegmentSyncStatus(val label: String) {
    ALIGNED("Aligned"),
    SPEED_ADJUSTED("Speed Adjusted"),
    PAUSE_EXTENDED("Pause Extended"),
    SPLIT_SEGMENT("Split & Aligned"),
    MANUAL_ADJUSTED("Manual Override"),
    FLAGGED_CANNOT_FIT("Flagged: Overflow"),
    PENDING_TTS_DURATION("Awaiting TTS Audio")
}

data class DialogueSyncSegment(
    val segmentId: String = UUID.randomUUID().toString(),
    val index: Int,
    val originalStartMs: Long,
    val originalEndMs: Long,
    val generatedAudioDurationMs: Long = 0L,
    val adjustedStartMs: Long = originalStartMs,
    val adjustedEndMs: Long = originalEndMs,
    val appliedSpeedFactor: Float = 1.0f,
    val speakerId: String = "speaker_1",
    val speakerLabel: String = "Speaker 1",
    val characterId: Long? = null,
    val characterName: String = "",
    val originalText: String = "",
    val translatedText: String = "",
    val syncStatus: SegmentSyncStatus = SegmentSyncStatus.PENDING_TTS_DURATION,
    val flagReason: String? = null,
    val isSplitChild: Boolean = false,
    val sceneBoundaryMs: Long? = null
) {
    val originalDurationMs: Long get() = (originalEndMs - originalStartMs).coerceAtLeast(0L)
    val adjustedDurationMs: Long get() = (adjustedEndMs - adjustedStartMs).coerceAtLeast(0L)
    val durationDeltaMs: Long
        get() = if (generatedAudioDurationMs > 0L) {
            generatedAudioDurationMs - originalDurationMs
        } else {
            0L
        }
}

data class AudioMixSettings(
    val originalDialogueVolume: Float = 0.0f,
    val dubbedVoiceVolume: Float = 1.0f,
    val backgroundMusicVolume: Float = 0.85f,
    val soundEffectsVolume: Float = 0.90f,
    val preserveBackgroundAudio: Boolean = true,
    val suppressOriginalDialogueWhenDubbing: Boolean = true,
    val speakerVolumes: Map<String, Float> = emptyMap()
) {
    /**
     * Prevents duplicate original dialogue from bleeding over dubbed voices
     * when dubbed speech is enabled and dialogue suppression is active.
     */
    fun effectiveOriginalDialogueVolume(): Float {
        if (suppressOriginalDialogueWhenDubbing && dubbedVoiceVolume > 0.01f) {
            return 0.0f
        }
        return originalDialogueVolume.coerceIn(0f, 1f)
    }

    fun volumeForSpeaker(speakerId: String): Float =
        (speakerVolumes[speakerId] ?: 1.0f).coerceIn(0f, 1.5f)
}

data class LipSyncSettings(
    val enabled: Boolean = false,
    val sceneBoundarySensitivity: Float = 0.65f,
    val preserveOriginalVideoWhenUnavailable: Boolean = true
)

data class SyncFittingConfig(
    val minSafeSpeed: Float = 0.85f,
    val maxSafeSpeed: Float = 1.28f,
    val minInterSegmentGapMs: Long = 80L,
    val maxPauseBorrowRatio: Float = 0.75f,
    val maxSegmentDurationMs: Long = 12_000L,
    val maxVideoDurationMs: Long = BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS * 1_000L
)

data class SyncComputationResult(
    val segments: List<DialogueSyncSegment>,
    val alignedCount: Int,
    val speedAdjustedCount: Int,
    val pauseExtendedCount: Int,
    val splitSegmentCount: Int,
    val flaggedSegmentCount: Int,
    val pendingAudioCount: Int,
    val overlapCount: Int,
    val maxEndMs: Long,
    val validationError: String?,
    val ffmpegFilterGraphSpec: String
)

sealed interface ManualTimingAdjustmentResult {
    data class Valid(val updatedSegments: List<DialogueSyncSegment>) : ManualTimingAdjustmentResult
    data class Invalid(val message: String) : ManualTimingAdjustmentResult
}

/**
 * Pure deterministic Part 9 Audio Synchronization, Automatic Audio Fitting, and FFmpeg Mix Graph Engine.
 *
 * Design guarantees:
 * - Supports videos up to exactly 21,600 seconds (21,600,000 ms / 6 hours).
 * - Never silently removes, cuts, or truncates dialogue text to fit a slot.
 * - Prevents dialogue overlap between speakers using chronological slot scheduling and min gap enforcement.
 * - Borrows natural trailing pauses safely before increasing TTS playback speed within [minSafeSpeed..maxSafeSpeed].
 * - Splits overly long dialogue segments cleanly at sentence/word boundaries without dropping words.
 * - Flags any segment that still exceeds its slot + safe speed limit so the user or translator can refine it.
 * - Builds an exact FFmpeg `filter_complex` string (atempo, adelay, per-speaker volume, BGM/SFX mix)
 *   for the backend FFmpeg renderer — never invents fake sync percentages or fake audio.
 */
object AudioSynchronizationEngine {

    const val MAX_TIMELINE_MS: Long = BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS * 1_000L

    /**
     * Converts Part 7 subtitle cues into initial synchronization segments while preserving
     * exact original start/end timestamps, text, and assigned speaker/character metadata.
     */
    fun segmentsFromSubtitleCues(
        cues: List<EditableSubtitleCue>,
        defaultSpeakerId: String = "speaker_1",
        defaultSpeakerLabel: String = "Speaker 1",
        defaultCharacterId: Long? = null,
        defaultCharacterName: String = ""
    ): List<DialogueSyncSegment> {
        return SubtitleEngine.sortAndReindex(cues).mapIndexed { idx, cue ->
            DialogueSyncSegment(
                segmentId = cue.localId,
                index = idx + 1,
                originalStartMs = cue.startMs,
                originalEndMs = cue.endMs,
                generatedAudioDurationMs = 0L,
                adjustedStartMs = cue.startMs,
                adjustedEndMs = cue.endMs,
                appliedSpeedFactor = 1.0f,
                speakerId = defaultSpeakerId,
                speakerLabel = defaultSpeakerLabel,
                characterId = defaultCharacterId,
                characterName = defaultCharacterName,
                originalText = cue.originalText,
                translatedText = cue.translatedText,
                syncStatus = SegmentSyncStatus.PENDING_TTS_DURATION
            )
        }
    }

    /**
     * Splits overly long dialogue segments (> [SyncFittingConfig.maxSegmentDurationMs]) into
     * manageable sub-segments at natural sentence/clause/word boundaries without ever dropping
     * or truncating words.
     */
    fun splitLongDialogueSegments(
        segments: List<DialogueSyncSegment>,
        config: SyncFittingConfig = SyncFittingConfig()
    ): List<DialogueSyncSegment> {
        val result = mutableListOf<DialogueSyncSegment>()
        for (segment in segments) {
            val slotMs = segment.originalDurationMs
            val textToSplit = segment.translatedText.ifBlank { segment.originalText }.trim()
            val shouldSplit = slotMs > config.maxSegmentDurationMs && textToSplit.contains(" ")
            if (!shouldSplit) {
                result.add(segment)
                continue
            }

            val partsCount = ceil(slotMs.toDouble() / config.maxSegmentDurationMs.toDouble())
                .toInt()
                .coerceIn(2, 8)
            val translatedChunks = splitTextPreservingAllWords(segment.translatedText, partsCount)
            val originalChunks = splitTextPreservingAllWords(segment.originalText, partsCount)
            val effectiveCount = max(translatedChunks.size, originalChunks.size).coerceAtLeast(1)

            if (effectiveCount <= 1) {
                result.add(segment)
                continue
            }

            val weights = (0 until effectiveCount).map { idx ->
                val tLen = translatedChunks.getOrNull(idx)?.length ?: 0
                val oLen = originalChunks.getOrNull(idx)?.length ?: 0
                max(tLen, oLen).coerceAtLeast(1).toDouble()
            }
            val totalWeight = weights.sum().coerceAtLeast(1.0)

            var cursorStartMs = segment.originalStartMs
            var remainingAudioMs = segment.generatedAudioDurationMs
            for (partIdx in 0 until effectiveCount) {
                val isLast = partIdx == effectiveCount - 1
                val ratio = weights[partIdx] / totalWeight
                val partOriginalEndMs = if (isLast) {
                    segment.originalEndMs
                } else {
                    (cursorStartMs + (slotMs * ratio).roundToLong())
                        .coerceIn(cursorStartMs + 250L, segment.originalEndMs - 250L)
                }
                val partGeneratedMs = when {
                    segment.generatedAudioDurationMs <= 0L -> 0L
                    isLast -> remainingAudioMs.coerceAtLeast(1L)
                    else -> {
                        val alloc = (segment.generatedAudioDurationMs * ratio).roundToLong()
                            .coerceIn(1L, (remainingAudioMs - 1L).coerceAtLeast(1L))
                        remainingAudioMs -= alloc
                        alloc
                    }
                }
                result.add(
                    segment.copy(
                        segmentId = "${segment.segmentId}_part_${partIdx + 1}",
                        originalStartMs = cursorStartMs,
                        originalEndMs = partOriginalEndMs,
                        generatedAudioDurationMs = partGeneratedMs,
                        adjustedStartMs = cursorStartMs,
                        adjustedEndMs = partOriginalEndMs,
                        originalText = originalChunks.getOrNull(partIdx).orEmpty(),
                        translatedText = translatedChunks.getOrNull(partIdx).orEmpty(),
                        isSplitChild = true,
                        syncStatus = if (partGeneratedMs > 0L) {
                            SegmentSyncStatus.SPLIT_SEGMENT
                        } else {
                            SegmentSyncStatus.PENDING_TTS_DURATION
                        }
                    )
                )
                cursorStartMs = partOriginalEndMs
            }
        }
        return result.mapIndexed { idx, seg -> seg.copy(index = idx + 1) }
    }

    /**
     * Splits text into [targetParts] pieces strictly at punctuation/word boundaries.
     * Guarantees every single word from [text] appears in order with zero words dropped.
     */
    internal fun splitTextPreservingAllWords(text: String, targetParts: Int): List<String> {
        val cleaned = text.trim()
        if (cleaned.isBlank() || targetParts <= 1) return listOf(cleaned)
        val words = cleaned.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size <= 1) return listOf(cleaned)

        val effectiveParts = min(targetParts, words.size)
        val totalChars = cleaned.length
        val targetCharsPerPart = max(1, totalChars / effectiveParts)

        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var remainingParts = effectiveParts

        for (i in words.indices) {
            val word = words[i]
            val wordsRemainingAfter = words.size - 1 - i
            if (current.isNotEmpty()) current.append(' ')
            current.append(word)

            val endsSentenceOrClause = word.endsWith(".") || word.endsWith("!") ||
                word.endsWith("?") || word.endsWith(",") || word.endsWith(";") ||
                word.endsWith("।") || word.endsWith("。")

            val shouldBreakHere = remainingParts > 1 && wordsRemainingAfter >= (remainingParts - 1) && (
                (current.length >= targetCharsPerPart) ||
                    (endsSentenceOrClause && current.length >= (targetCharsPerPart * 0.65).toInt())
                )

            if (shouldBreakHere) {
                parts.add(current.toString().trim())
                current.clear()
                remainingParts--
            }
        }
        if (current.isNotEmpty()) {
            parts.add(current.toString().trim())
        }
        return parts
    }

    /**
     * Core deterministic audio synchronization and automatic audio fitting pass.
     * Computes exact non-overlapping adjusted timestamps and safe speech speeds,
     * preserves natural pauses, splits overly long dialogue without dropping words,
     * flags un-fittable segments, and generates the backend FFmpeg filtergraph.
     */
    fun synchronize(
        rawSegments: List<DialogueSyncSegment>,
        mixSettings: AudioMixSettings = AudioMixSettings(),
        config: SyncFittingConfig = SyncFittingConfig(),
        videoDurationMs: Long = config.maxVideoDurationMs
    ): SyncComputationResult {
        val ceilingMs = min(videoDurationMs.coerceAtLeast(1_000L), config.maxVideoDurationMs)
        if (videoDurationMs > config.maxVideoDurationMs) {
            return SyncComputationResult(
                segments = rawSegments,
                alignedCount = 0,
                speedAdjustedCount = 0,
                pauseExtendedCount = 0,
                splitSegmentCount = 0,
                flaggedSegmentCount = rawSegments.size,
                pendingAudioCount = 0,
                overlapCount = 0,
                maxEndMs = 0L,
                validationError = "Video duration (${videoDurationMs / 1000L}s) exceeds maximum 21,600 seconds (6 hours).",
                ffmpegFilterGraphSpec = ""
            )
        }
        if (rawSegments.isEmpty()) {
            return SyncComputationResult(
                segments = emptyList(),
                alignedCount = 0,
                speedAdjustedCount = 0,
                pauseExtendedCount = 0,
                splitSegmentCount = 0,
                flaggedSegmentCount = 0,
                pendingAudioCount = 0,
                overlapCount = 0,
                maxEndMs = 0L,
                validationError = null,
                ffmpegFilterGraphSpec = buildFfmpegAudioSyncFilterGraph(emptyList(), mixSettings)
            )
        }

        // Validate basic timestamps before fitting
        for ((idx, seg) in rawSegments.withIndex()) {
            if (seg.originalStartMs < 0L || seg.originalEndMs <= seg.originalStartMs) {
                return SyncComputationResult(
                    segments = rawSegments,
                    alignedCount = 0,
                    speedAdjustedCount = 0,
                    pauseExtendedCount = 0,
                    splitSegmentCount = 0,
                    flaggedSegmentCount = 1,
                    pendingAudioCount = 0,
                    overlapCount = 0,
                    maxEndMs = 0L,
                    validationError = "Segment #${idx + 1} has invalid timestamps (${seg.originalStartMs}ms..${seg.originalEndMs}ms).",
                    ffmpegFilterGraphSpec = ""
                )
            }
            if (seg.originalEndMs > config.maxVideoDurationMs) {
                return SyncComputationResult(
                    segments = rawSegments,
                    alignedCount = 0,
                    speedAdjustedCount = 0,
                    pauseExtendedCount = 0,
                    splitSegmentCount = 0,
                    flaggedSegmentCount = 1,
                    pendingAudioCount = 0,
                    overlapCount = 0,
                    maxEndMs = 0L,
                    validationError = "Segment #${idx + 1} end timestamp exceeds 21,600 seconds (6 hours).",
                    ffmpegFilterGraphSpec = ""
                )
            }
        }

        val sorted = rawSegments.sortedWith(
            compareBy<DialogueSyncSegment> { it.originalStartMs }.thenBy { it.originalEndMs }
        )
        val splitPrepared = splitLongDialogueSegments(sorted, config)

        val fitted = mutableListOf<DialogueSyncSegment>()
        var previousAdjustedEndMs = 0L

        for (i in splitPrepared.indices) {
            val seg = splitPrepared[i]
            val nextSeg = splitPrepared.getOrNull(i + 1)

            // Guarantee zero dialogue overlap with previous speaker
            val earliestNonOverlappingStart = if (i == 0) {
                seg.originalStartMs
            } else {
                max(seg.originalStartMs, previousAdjustedEndMs + config.minInterSegmentGapMs)
            }.coerceAtMost(ceilingMs)

            // Compute natural ceiling before next dialogue or scene boundary
            val nextHardBoundaryMs = listOfNotNull(
                nextSeg?.originalStartMs?.minus(config.minInterSegmentGapMs),
                seg.sceneBoundaryMs,
                ceilingMs
            ).minOrNull()?.coerceAtLeast(earliestNonOverlappingStart) ?: ceilingMs

            val originalSlotMs = (seg.originalEndMs - seg.originalStartMs).coerceAtLeast(100L)
            val baseEndMs = max(seg.originalEndMs, earliestNonOverlappingStart + 100L)
                .coerceAtMost(ceilingMs)

            val trailingNaturalPauseMs = (nextHardBoundaryMs - baseEndMs).coerceAtLeast(0L)
            val safeBorrowablePauseMs = (trailingNaturalPauseMs * config.maxPauseBorrowRatio).roundToLong()
            val maxUsableEndMs = (baseEndMs + safeBorrowablePauseMs).coerceAtMost(nextHardBoundaryMs)
            val maxUsableSlotMs = (maxUsableEndMs - earliestNonOverlappingStart).coerceAtLeast(100L)

            val genMs = seg.generatedAudioDurationMs

            if (genMs <= 0L) {
                // Real TTS audio duration not yet measured by connected TTS provider
                val pendingEnd = max(earliestNonOverlappingStart + originalSlotMs, baseEndMs)
                    .coerceAtMost(ceilingMs)
                val out = seg.copy(
                    index = i + 1,
                    adjustedStartMs = earliestNonOverlappingStart,
                    adjustedEndMs = pendingEnd,
                    appliedSpeedFactor = 1.0f,
                    syncStatus = SegmentSyncStatus.PENDING_TTS_DURATION,
                    flagReason = null
                )
                fitted.add(out)
                previousAdjustedEndMs = out.adjustedEndMs
                continue
            }

            // Case 1: Generated audio fits cleanly within original dialogue slot (preserve natural pauses!)
            if (genMs <= (baseEndMs - earliestNonOverlappingStart)) {
                // Only gently slow down if extremely short AND within minSafeSpeed; otherwise keep 1.0x natural pacing
                val appliedSpeed = 1.0f
                val adjustedEnd = (earliestNonOverlappingStart + genMs).coerceAtMost(ceilingMs)
                val status = if (seg.isSplitChild) {
                    SegmentSyncStatus.SPLIT_SEGMENT
                } else {
                    SegmentSyncStatus.ALIGNED
                }
                val out = seg.copy(
                    index = i + 1,
                    adjustedStartMs = earliestNonOverlappingStart,
                    adjustedEndMs = adjustedEnd,
                    appliedSpeedFactor = appliedSpeed,
                    syncStatus = status,
                    flagReason = null
                )
                fitted.add(out)
                previousAdjustedEndMs = out.adjustedEndMs
                continue
            }

            // Case 2: Generated audio fits by naturally borrowing trailing silence pause at 1.0x speed
            if (genMs <= maxUsableSlotMs) {
                val adjustedEnd = (earliestNonOverlappingStart + genMs).coerceAtMost(nextHardBoundaryMs)
                val out = seg.copy(
                    index = i + 1,
                    adjustedStartMs = earliestNonOverlappingStart,
                    adjustedEndMs = adjustedEnd,
                    appliedSpeedFactor = 1.0f,
                    syncStatus = SegmentSyncStatus.PAUSE_EXTENDED,
                    flagReason = null
                )
                fitted.add(out)
                previousAdjustedEndMs = out.adjustedEndMs
                continue
            }

            // Case 3: Adjust speaking speed within configured safe limits [minSafeSpeed..maxSafeSpeed]
            val requiredSpeed = (genMs.toFloat() / maxUsableSlotMs.toFloat())
            if (requiredSpeed <= config.maxSafeSpeed) {
                val clampedSpeed = requiredSpeed.coerceIn(config.minSafeSpeed, config.maxSafeSpeed)
                val actualPlayedMs = (genMs.toDouble() / clampedSpeed.toDouble()).roundToLong()
                val adjustedEnd = (earliestNonOverlappingStart + actualPlayedMs).coerceAtMost(nextHardBoundaryMs)
                val out = seg.copy(
                    index = i + 1,
                    adjustedStartMs = earliestNonOverlappingStart,
                    adjustedEndMs = adjustedEnd,
                    appliedSpeedFactor = clampedSpeed,
                    syncStatus = SegmentSyncStatus.SPEED_ADJUSTED,
                    flagReason = null
                )
                fitted.add(out)
                previousAdjustedEndMs = out.adjustedEndMs
                continue
            }

            // Case 4: Cannot fit naturally even at maxSafeSpeed + pause borrow -> FLAG, NEVER silently cut words!
            val speedAtLimit = config.maxSafeSpeed
            val playedAtMaxSpeedMs = (genMs.toDouble() / speedAtLimit.toDouble()).roundToLong()
            val overflowMs = (playedAtMaxSpeedMs - maxUsableSlotMs).coerceAtLeast(1L)
            val safeNonOverlappingEnd = maxUsableEndMs.coerceAtLeast(earliestNonOverlappingStart + 100L)
            val reason = "Generated TTS (${formatMsShort(genMs)}) exceeds available slot (${formatMsShort(maxUsableSlotMs)}) " +
                "by ${formatMsShort(overflowMs)} even at ${String.format(Locale.US, "%.2fx", speedAtLimit)} max safe speed. " +
                "Shorten translation or adjust timestamps manually; dialogue was NOT truncated."
            val out = seg.copy(
                index = i + 1,
                adjustedStartMs = earliestNonOverlappingStart,
                adjustedEndMs = safeNonOverlappingEnd,
                appliedSpeedFactor = speedAtLimit,
                syncStatus = SegmentSyncStatus.FLAGGED_CANNOT_FIT,
                flagReason = reason
            )
            fitted.add(out)
            previousAdjustedEndMs = out.adjustedEndMs
        }

        val overlaps = countOverlaps(fitted)
        val maxEnd = fitted.maxOfOrNull { it.adjustedEndMs } ?: 0L
        val filterGraph = buildFfmpegAudioSyncFilterGraph(fitted, mixSettings)

        return SyncComputationResult(
            segments = fitted,
            alignedCount = fitted.count { it.syncStatus == SegmentSyncStatus.ALIGNED },
            speedAdjustedCount = fitted.count { it.syncStatus == SegmentSyncStatus.SPEED_ADJUSTED },
            pauseExtendedCount = fitted.count { it.syncStatus == SegmentSyncStatus.PAUSE_EXTENDED },
            splitSegmentCount = fitted.count { it.isSplitChild },
            flaggedSegmentCount = fitted.count { it.syncStatus == SegmentSyncStatus.FLAGGED_CANNOT_FIT },
            pendingAudioCount = fitted.count { it.syncStatus == SegmentSyncStatus.PENDING_TTS_DURATION },
            overlapCount = overlaps,
            maxEndMs = maxEnd,
            validationError = null,
            ffmpegFilterGraphSpec = filterGraph
        )
    }

    /**
     * Applies a user's manual timing & speed adjustment to a single dialogue segment,
     * validating non-overlap, bounds (<= 21,600s), and safe speed range without discarding edits.
     */
    fun applyManualTimingAdjustment(
        segments: List<DialogueSyncSegment>,
        segmentId: String,
        newAdjustedStartMs: Long,
        newAdjustedEndMs: Long,
        newGeneratedDurationMs: Long,
        newSpeedFactor: Float,
        config: SyncFittingConfig = SyncFittingConfig()
    ): ManualTimingAdjustmentResult {
        if (newAdjustedStartMs < 0L || newAdjustedEndMs <= newAdjustedStartMs) {
            return ManualTimingAdjustmentResult.Invalid(
                "Adjusted end timestamp must be strictly after adjusted start timestamp."
            )
        }
        if (newAdjustedEndMs > config.maxVideoDurationMs) {
            return ManualTimingAdjustmentResult.Invalid(
                "Adjusted end timestamp exceeds maximum 21,600 seconds (6 hours)."
            )
        }
        if (newGeneratedDurationMs < 0L) {
            return ManualTimingAdjustmentResult.Invalid("Generated audio duration cannot be negative.")
        }
        val clampedSpeed = newSpeedFactor.coerceIn(0.5f, 2.0f)

        val targetIndex = segments.indexOfFirst { it.segmentId == segmentId }
        if (targetIndex < 0) {
            return ManualTimingAdjustmentResult.Invalid("Target dialogue segment not found.")
        }

        val updated = segments.toMutableList()
        val existing = updated[targetIndex]
        val prev = updated.getOrNull(targetIndex - 1)
        val next = updated.getOrNull(targetIndex + 1)

        if (prev != null && newAdjustedStartMs < prev.adjustedEndMs) {
            return ManualTimingAdjustmentResult.Invalid(
                "Start time overlaps previous segment #${prev.index} (ends at ${SubtitleEngine.formatSrtTimestamp(prev.adjustedEndMs)})."
            )
        }
        if (next != null && newAdjustedEndMs > next.adjustedStartMs) {
            return ManualTimingAdjustmentResult.Invalid(
                "End time overlaps next segment #${next.index} (starts at ${SubtitleEngine.formatSrtTimestamp(next.adjustedStartMs)})."
            )
        }

        val slotMs = newAdjustedEndMs - newAdjustedStartMs
        val effectivePlayedMs = if (newGeneratedDurationMs > 0L) {
            (newGeneratedDurationMs.toDouble() / clampedSpeed.toDouble()).roundToLong()
        } else {
            0L
        }
        val stillOverflows = effectivePlayedMs > slotMs + 50L
        val status = if (stillOverflows) {
            SegmentSyncStatus.FLAGGED_CANNOT_FIT
        } else {
            SegmentSyncStatus.MANUAL_ADJUSTED
        }
        val flagReason = if (stillOverflows) {
            "Manual slot (${formatMsShort(slotMs)}) is shorter than audio at ${String.format(Locale.US, "%.2fx", clampedSpeed)} (${formatMsShort(effectivePlayedMs)})."
        } else {
            null
        }

        updated[targetIndex] = existing.copy(
            generatedAudioDurationMs = newGeneratedDurationMs,
            adjustedStartMs = newAdjustedStartMs,
            adjustedEndMs = newAdjustedEndMs,
            appliedSpeedFactor = clampedSpeed,
            syncStatus = status,
            flagReason = flagReason
        )
        return ManualTimingAdjustmentResult.Valid(updated)
    }

    fun countOverlaps(segments: List<DialogueSyncSegment>): Int {
        if (segments.size <= 1) return 0
        val sorted = segments.sortedBy { it.adjustedStartMs }
        var count = 0
        for (i in 1 until sorted.size) {
            if (sorted[i].adjustedStartMs < sorted[i - 1].adjustedEndMs) {
                count++
            }
        }
        return count
    }

    fun activeSegmentsAt(
        segments: List<DialogueSyncSegment>,
        positionMs: Long
    ): List<DialogueSyncSegment> {
        if (positionMs < 0L || segments.isEmpty()) return emptyList()
        return segments.filter { positionMs in it.adjustedStartMs..it.adjustedEndMs }
    }

    /**
     * Generates a real, deterministic FFmpeg `filter_complex` audio synchronization & mixing graph
     * ready for backend FFmpeg execution:
     * - Input `[0:a]`: Original audio / separated background stems
     * - Inputs `[1:a]..[N:a]`: Synthesized per-segment TTS audio tracks
     * Applies safe `atempo`, exact millisecond `adelay`, per-speaker `volume`, dubbed master gain,
     * BGM/SFX preservation gain, and original dialogue suppression to prevent duplicate voices.
     */
    fun buildFfmpegAudioSyncFilterGraph(
        segments: List<DialogueSyncSegment>,
        mix: AudioMixSettings
    ): String {
        val chains = mutableListOf<String>()
        val origDialogueVol = mix.effectiveOriginalDialogueVolume()
        val bgmVol = if (mix.preserveBackgroundAudio) mix.backgroundMusicVolume.coerceIn(0f, 1.5f) else 0f
        val sfxVol = if (mix.preserveBackgroundAudio) mix.soundEffectsVolume.coerceIn(0f, 1.5f) else 0f
        val dubMasterVol = mix.dubbedVoiceVolume.coerceIn(0f, 1.5f)

        // Base bed from original audio stream (stem-separated on backend FFmpeg worker when supported)
        val bedGain = if (mix.preserveBackgroundAudio) {
            ((bgmVol + sfxVol) / 2f).coerceIn(0f, 1.5f)
        } else {
            origDialogueVol
        }
        chains.add(
            String.format(
                Locale.US,
                "[0:a]volume=%.2f[bed_base]",
                bedGain
            )
        )

        val mixInputs = mutableListOf("[bed_base]")
        segments.forEachIndexed { idx, seg ->
            val inputIdx = idx + 1
            val speakerGain = (mix.volumeForSpeaker(seg.speakerId) * dubMasterVol).coerceIn(0f, 2.0f)
            val delayMs = seg.adjustedStartMs.coerceAtLeast(0L)
            val atempoChain = buildAtempoChain(seg.appliedSpeedFactor)
            val segLabel = "[seg_${idx + 1}]"
            chains.add(
                String.format(
                    Locale.US,
                    "[%d:a]%svolume=%.2f,adelay=%d|%d%s",
                    inputIdx,
                    atempoChain,
                    speakerGain,
                    delayMs,
                    delayMs,
                    segLabel
                )
            )
            mixInputs.add(segLabel)
        }

        chains.add(
            "${mixInputs.joinToString("")}amix=inputs=${mixInputs.size}:duration=first:dropout_transition=0:normalize=0[dubbed_master_out]"
        )
        return chains.joinToString(";")
    }

    private fun buildAtempoChain(speedFactor: Float): String {
        val clamped = speedFactor.coerceIn(0.5f, 2.0f)
        if (abs(clamped - 1.0f) < 0.005f) return ""
        return String.format(Locale.US, "atempo=%.3f,", clamped)
    }

    private fun formatMsShort(ms: Long): String {
        val sec = ms / 1000.0
        return String.format(Locale.US, "%.2fs", sec)
    }
}
