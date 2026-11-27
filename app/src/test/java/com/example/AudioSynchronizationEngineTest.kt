package com.example

import com.example.backend.BackendResult
import com.example.backend.LipSyncAnalyzeRequest
import com.example.backend.SaveAudioSyncMetadataRequest
import com.example.backend.service.UnconfiguredDubbingBackend
import com.example.data.sync.AudioMixSettings
import com.example.data.sync.AudioSynchronizationEngine
import com.example.data.sync.DialogueSyncSegment
import com.example.data.sync.ManualTimingAdjustmentResult
import com.example.data.sync.SegmentSyncStatus
import com.example.data.sync.SyncFittingConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioSynchronizationEngineTest {

    @Test
    fun synchronize_alignsFittingSegmentsBorrowsNaturalPauseAndAdjustsSpeedWithoutOverlap() {
        val segments = listOf(
            // Fits directly (2400ms audio in 3000ms slot)
            DialogueSyncSegment(
                segmentId = "s1",
                index = 1,
                originalStartMs = 1_000L,
                originalEndMs = 4_000L,
                generatedAudioDurationMs = 2_400L,
                speakerId = "spk_1",
                speakerLabel = "Speaker 1",
                translatedText = "Hello there."
            ),
            // Needs natural pause borrow (3600ms audio in 3000ms slot with 2000ms pause after)
            DialogueSyncSegment(
                segmentId = "s2",
                index = 2,
                originalStartMs = 5_000L,
                originalEndMs = 8_000L,
                generatedAudioDurationMs = 3_600L,
                speakerId = "spk_2",
                speakerLabel = "Speaker 2",
                translatedText = "We have plenty of natural silence after this line."
            ),
            // Needs safe speed adjustment (3700ms audio in 3000ms slot right before next speaker)
            DialogueSyncSegment(
                segmentId = "s3",
                index = 3,
                originalStartMs = 10_000L,
                originalEndMs = 13_000L,
                generatedAudioDurationMs = 3_700L,
                speakerId = "spk_1",
                speakerLabel = "Speaker 1",
                translatedText = "Quick response right before the next turn."
            ),
            DialogueSyncSegment(
                segmentId = "s4",
                index = 4,
                originalStartMs = 13_200L,
                originalEndMs = 16_000L,
                generatedAudioDurationMs = 2_500L,
                speakerId = "spk_2",
                speakerLabel = "Speaker 2",
                translatedText = "Understood."
            )
        )

        val result = AudioSynchronizationEngine.synchronize(segments)
        assertNull(result.validationError)
        assertEquals(0, result.overlapCount)
        assertEquals(SegmentSyncStatus.ALIGNED, result.segments[0].syncStatus)
        assertEquals(1.0f, result.segments[0].appliedSpeedFactor, 0.001f)

        assertEquals(SegmentSyncStatus.PAUSE_EXTENDED, result.segments[1].syncStatus)
        assertEquals(1.0f, result.segments[1].appliedSpeedFactor, 0.001f)

        assertEquals(SegmentSyncStatus.SPEED_ADJUSTED, result.segments[2].syncStatus)
        assertTrue(result.segments[2].appliedSpeedFactor in 1.05f..1.28f)
        assertTrue(result.segments[2].adjustedEndMs < result.segments[3].adjustedStartMs)
    }

    @Test
    fun synchronize_flagsOverflowWithoutSilentlyRemovingDialogue() {
        val fullSentence = "This translated dialogue sentence is much longer than the tiny two second window and must never be silently truncated."
        val segments = listOf(
            DialogueSyncSegment(
                segmentId = "overflow_1",
                index = 1,
                originalStartMs = 1_000L,
                originalEndMs = 3_000L,
                generatedAudioDurationMs = 6_500L,
                speakerId = "spk_1",
                translatedText = fullSentence
            ),
            DialogueSyncSegment(
                segmentId = "next_1",
                index = 2,
                originalStartMs = 3_150L,
                originalEndMs = 5_000L,
                generatedAudioDurationMs = 1_500L,
                speakerId = "spk_2",
                translatedText = "Next line."
            )
        )

        val result = AudioSynchronizationEngine.synchronize(segments)
        assertEquals(1, result.flaggedSegmentCount)
        assertEquals(0, result.overlapCount)
        assertEquals(SegmentSyncStatus.FLAGGED_CANNOT_FIT, result.segments[0].syncStatus)
        assertNotNull(result.segments[0].flagReason)
        // Strict rule: full text preserved intact
        assertEquals(fullSentence, result.segments[0].translatedText)
    }

    @Test
    fun splitLongDialogueSegments_preservesAllWordsInExactOrder() {
        val longText = "First we cross the northern valley before sunset. Then we establish camp near the river ridge. Finally we signal the main fleet at dawn."
        val longSegment = DialogueSyncSegment(
            segmentId = "long_1",
            index = 1,
            originalStartMs = 0L,
            originalEndMs = 26_000L,
            generatedAudioDurationMs = 25_000L,
            translatedText = longText
        )

        val split = AudioSynchronizationEngine.splitLongDialogueSegments(
            listOf(longSegment),
            SyncFittingConfig(maxSegmentDurationMs = 12_000L)
        )
        assertTrue(split.size >= 2)
        val rejoinedWords = split.joinToString(" ") { it.translatedText }.trim().split(Regex("\\s+"))
        val originalWords = longText.trim().split(Regex("\\s+"))
        assertEquals(originalWords, rejoinedWords)
        assertEquals(25_000L, split.sumOf { it.generatedAudioDurationMs })
    }

    @Test
    fun manualTimingAdjustment_validatesOverlapsAndSixHourCeiling() {
        val segments = listOf(
            DialogueSyncSegment("a", 1, 1_000L, 4_000L, 2_500L, 1_000L, 4_000L),
            DialogueSyncSegment("b", 2, 5_000L, 8_000L, 2_500L, 5_000L, 8_000L)
        )

        // Overlap with previous segment rejected
        val overlap = AudioSynchronizationEngine.applyManualTimingAdjustment(
            segments = segments,
            segmentId = "b",
            newAdjustedStartMs = 3_500L,
            newAdjustedEndMs = 8_000L,
            newGeneratedDurationMs = 2_500L,
            newSpeedFactor = 1.0f
        )
        assertTrue(overlap is ManualTimingAdjustmentResult.Invalid)

        // > 21,600s rejected
        val overLimit = AudioSynchronizationEngine.applyManualTimingAdjustment(
            segments = segments,
            segmentId = "b",
            newAdjustedStartMs = 21_598_000L,
            newAdjustedEndMs = 21_600_001L,
            newGeneratedDurationMs = 1_500L,
            newSpeedFactor = 1.0f
        )
        assertTrue(overLimit is ManualTimingAdjustmentResult.Invalid)

        // Valid manual adjustment accepted
        val valid = AudioSynchronizationEngine.applyManualTimingAdjustment(
            segments = segments,
            segmentId = "b",
            newAdjustedStartMs = 4_500L,
            newAdjustedEndMs = 8_500L,
            newGeneratedDurationMs = 3_200L,
            newSpeedFactor = 1.0f
        )
        assertTrue(valid is ManualTimingAdjustmentResult.Valid)
        val updated = (valid as ManualTimingAdjustmentResult.Valid).updatedSegments[1]
        assertEquals(SegmentSyncStatus.MANUAL_ADJUSTED, updated.syncStatus)
        assertEquals(4_500L, updated.adjustedStartMs)
    }

    @Test
    fun audioMixingGuardAndFfmpegFilterGraph_suppressesDuplicateDialogueAndBuildsValidGraph() {
        val mix = AudioMixSettings(
            originalDialogueVolume = 0.8f,
            dubbedVoiceVolume = 1.0f,
            backgroundMusicVolume = 0.80f,
            soundEffectsVolume = 0.90f,
            preserveBackgroundAudio = true,
            suppressOriginalDialogueWhenDubbing = true,
            speakerVolumes = mapOf("spk_1" to 1.15f)
        )
        // Guard prevents duplicate original dialogue when dubbed voice is enabled
        assertEquals(0.0f, mix.effectiveOriginalDialogueVolume(), 0.001f)

        val segs = listOf(
            DialogueSyncSegment(
                segmentId = "s1",
                index = 1,
                originalStartMs = 1_500L,
                originalEndMs = 4_500L,
                generatedAudioDurationMs = 3_400L,
                adjustedStartMs = 1_500L,
                adjustedEndMs = 4_500L,
                appliedSpeedFactor = 1.133f,
                speakerId = "spk_1"
            )
        )
        val graph = AudioSynchronizationEngine.buildFfmpegAudioSyncFilterGraph(segs, mix)
        assertTrue(graph.contains("[0:a]volume=0.85[bed_base]"))
        assertTrue(graph.contains("atempo=1.133"))
        assertTrue(graph.contains("adelay=1500|1500"))
        assertTrue(graph.contains("amix=inputs=2"))
        assertTrue(graph.contains("[dubbed_master_out]"))
    }

    @Test
    fun sixHourDurationLimitAndUnconfiguredBackend_behaveHonestly() = runBlocking {
        val sixHourResult = AudioSynchronizationEngine.synchronize(
            rawSegments = listOf(
                DialogueSyncSegment("last", 1, 21_595_000L, 21_600_000L, 4_000L)
            ),
            videoDurationMs = 21_600_000L
        )
        assertNull(sixHourResult.validationError)

        val overSixHour = AudioSynchronizationEngine.synchronize(
            rawSegments = emptyList(),
            videoDurationMs = 21_601_000L
        )
        assertNotNull(overSixHour.validationError)

        val backend = UnconfiguredDubbingBackend()
        val lipSyncRes = backend.analyzeLipSync(
            LipSyncAnalyzeRequest(assetId = "ep_1", videoDurationSeconds = 120L)
        )
        assertTrue(lipSyncRes is BackendResult.NotConnected)

        val saveRes = backend.saveAudioSyncMetadata(
            projectKey = "episode_1",
            request = SaveAudioSyncMetadataRequest(projectKey = "episode_1", videoDurationSeconds = 120L)
        )
        assertTrue(saveRes is BackendResult.NotConnected)

        val invalidDurationSave = backend.saveAudioSyncMetadata(
            projectKey = "episode_1",
            request = SaveAudioSyncMetadataRequest(projectKey = "episode_1", videoDurationSeconds = 21_601L)
        )
        assertTrue(invalidDurationSave is BackendResult.ValidationError)

        val retryRes = backend.retryJob("job_1")
        assertTrue(retryRes is BackendResult.NotConnected)

        val cancelRes = backend.cancelJob("job_1")
        assertTrue(cancelRes is BackendResult.NotConnected)
    }
}
