package com.example

import com.example.backend.BackendCapability
import com.example.backend.BackendResult
import com.example.backend.PersistedSubtitleCueDto
import com.example.backend.SaveEpisodeSubtitlesRequest
import com.example.backend.SpeechToTextRequest
import com.example.backend.SubtitleSegmentDto
import com.example.backend.TranslationRequest
import com.example.backend.service.UnconfiguredDubbingBackend
import com.example.data.subtitles.EditableSubtitleCue
import com.example.data.subtitles.SubtitleDisplayMode
import com.example.data.subtitles.SubtitleEngine
import com.example.data.subtitles.SubtitleTrackType
import com.example.data.subtitles.SubtitleValidationResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleEngineTest {

    @Test
    fun parseAndFormatTimestamps_handlesSrtVttAndShortFormats() {
        assertEquals(3_723_456L, SubtitleEngine.parseTimestampMs("01:02:03,456"))
        assertEquals(3_723_456L, SubtitleEngine.parseTimestampMs("01:02:03.456"))
        assertEquals(125_500L, SubtitleEngine.parseTimestampMs("02:05.5"))
        assertEquals("01:02:03,456", SubtitleEngine.formatSrtTimestamp(3_723_456L))
        assertEquals("01:02:03.456", SubtitleEngine.formatVttTimestamp(3_723_456L))
        assertNull(SubtitleEngine.parseTimestampMs("00:65:00,000"))
        assertNull(SubtitleEngine.parseTimestampMs("not-a-timestamp"))
    }

    @Test
    fun validateCueAndTrack_rejectsNegativeInvertedOverSixHoursAndBlankText() {
        assertTrue(
            SubtitleEngine.validateCue(-100L, 1_000L, "Hello", "") is SubtitleValidationResult.Invalid
        )
        assertTrue(
            SubtitleEngine.validateCue(2_000L, 2_000L, "Hello", "") is SubtitleValidationResult.Invalid
        )
        assertTrue(
            SubtitleEngine.validateCue(5_000L, 4_000L, "Hello", "") is SubtitleValidationResult.Invalid
        )
        // 21,600 seconds (6 hours) is valid; 21,600.001 seconds is rejected
        assertTrue(
            SubtitleEngine.validateCue(21_595_000L, 21_600_000L, "Final line", "") is SubtitleValidationResult.Valid
        )
        assertTrue(
            SubtitleEngine.validateCue(21_595_000L, 21_600_001L, "Over limit", "") is SubtitleValidationResult.Invalid
        )
        assertTrue(
            SubtitleEngine.validateCue(0L, 1_500L, "   ", "") is SubtitleValidationResult.Invalid
        )
    }

    @Test
    fun exportToSrtAndVtt_supportsOriginalTranslatedBothAndRejectsNoSubtitles() {
        val cues = listOf(
            EditableSubtitleCue(
                index = 2,
                startMs = 5_000L,
                endMs = 8_500L,
                originalText = "Welcome to the studio.",
                translatedText = "स्टूडियो में आपका स्वागत है।"
            ),
            EditableSubtitleCue(
                index = 1,
                startMs = 1_000L,
                endMs = 4_000L,
                originalText = "Hello everyone!",
                translatedText = "सभी को नमस्ते!"
            )
        )

        val originalSrt = SubtitleEngine.exportToSrt(cues, SubtitleDisplayMode.ORIGINAL_ONLY).getOrThrow()
        assertTrue(originalSrt.contains("00:00:01,000 --> 00:00:04,000\nHello everyone!"))
        assertTrue(originalSrt.contains("00:00:05,000 --> 00:00:08,500\nWelcome to the studio."))

        val translatedVtt = SubtitleEngine.exportToVtt(cues, SubtitleDisplayMode.TRANSLATED_ONLY).getOrThrow()
        assertTrue(translatedVtt.startsWith("WEBVTT"))
        assertTrue(translatedVtt.contains("00:00:01.000 --> 00:00:04.000\nसभी को नमस्ते!"))

        val bothSrt = SubtitleEngine.exportToSrt(cues, SubtitleDisplayMode.BOTH_LANGUAGES).getOrThrow()
        assertTrue(bothSrt.contains("Hello everyone!\nसभी को नमस्ते!"))

        val disabledResult = SubtitleEngine.exportToSrt(cues, SubtitleDisplayMode.NO_SUBTITLES)
        assertTrue(disabledResult.isFailure)

        // Round-trip SRT & VTT parse preserves timing
        val parsedSrt = SubtitleEngine.parseSrtOrVtt(originalSrt, SubtitleTrackType.ORIGINAL).getOrThrow()
        assertEquals(2, parsedSrt.size)
        assertEquals(1_000L, parsedSrt[0].startMs)
        assertEquals(4_000L, parsedSrt[0].endMs)
        assertEquals("Hello everyone!", parsedSrt[0].originalText)

        val parsedVtt = SubtitleEngine.parseSrtOrVtt(translatedVtt, SubtitleTrackType.TRANSLATED).getOrThrow()
        assertEquals(2, parsedVtt.size)
        assertEquals(5_000L, parsedVtt[1].startMs)
        assertEquals("स्टूडियो में आपका स्वागत है।", parsedVtt[1].translatedText)
    }

    @Test
    fun activeCuesAt_returnsSynchronizedTimelineCue() {
        val cues = SubtitleEngine.sortAndReindex(
            listOf(
                EditableSubtitleCue(index = 1, startMs = 1_000L, endMs = 3_000L, originalText = "First"),
                EditableSubtitleCue(index = 2, startMs = 4_000L, endMs = 7_000L, originalText = "Second")
            )
        )
        assertTrue(SubtitleEngine.activeCuesAt(cues, 500L).isEmpty())
        assertEquals(listOf("First"), SubtitleEngine.activeCuesAt(cues, 2_000L).map { it.originalText })
        assertTrue(SubtitleEngine.activeCuesAt(cues, 3_500L).isEmpty())
        assertEquals(listOf("Second"), SubtitleEngine.activeCuesAt(cues, 4_000L).map { it.originalText })
    }

    @Test
    fun unconfiguredBackend_neverFabricatesSttTranslationOrCloudPersistence() = runBlocking {
        val backend = UnconfiguredDubbingBackend()

        val sttRes = backend.transcribe(
            SpeechToTextRequest(assetId = "ep_1", sourceLanguageCode = "en", autoDetect = true)
        )
        assertTrue(sttRes is BackendResult.NotConnected)
        assertEquals(BackendCapability.SPEECH_TO_TEXT, (sttRes as BackendResult.NotConnected).capability)

        val transRes = backend.translate(
            TranslationRequest(
                transcriptId = "tr_1",
                sourceLanguageCode = "en",
                targetLanguageCode = "hi",
                segments = listOf(SubtitleSegmentDto(1, 0L, 2_000L, "Hello"))
            )
        )
        assertTrue(transRes is BackendResult.NotConnected)
        assertEquals(BackendCapability.TRANSLATION, (transRes as BackendResult.NotConnected).capability)

        val invalidSave = backend.saveEpisodeSubtitles(
            episodeId = "ep_1",
            request = SaveEpisodeSubtitlesRequest(
                episodeId = "ep_1",
                sourceLanguageCode = "en",
                targetLanguageCode = "hi",
                displayMode = "BOTH_LANGUAGES",
                renderMode = "SOFT_SUBTITLES",
                cues = listOf(
                    PersistedSubtitleCueDto("ORIGINAL", "en", 1, 5_000L, 3_000L, "Bad range")
                )
            )
        )
        assertTrue(invalidSave is BackendResult.ValidationError)

        val validSave = backend.saveEpisodeSubtitles(
            episodeId = "ep_1",
            request = SaveEpisodeSubtitlesRequest(
                episodeId = "ep_1",
                sourceLanguageCode = "en",
                targetLanguageCode = "hi",
                displayMode = "BOTH_LANGUAGES",
                renderMode = "SOFT_SUBTITLES",
                cues = listOf(
                    PersistedSubtitleCueDto("ORIGINAL", "en", 1, 1_000L, 3_000L, "Hello")
                )
            )
        )
        assertTrue(validSave is BackendResult.NotConnected)
    }
}
