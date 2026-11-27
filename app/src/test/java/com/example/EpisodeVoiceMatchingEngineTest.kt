package com.example

import com.example.backend.BackendResult
import com.example.backend.SaveEpisodeVoiceMatchingRequest
import com.example.backend.SpeakerDiarizationRequest
import com.example.backend.SpeakerVoiceAssignmentDto
import com.example.backend.service.UnconfiguredDubbingBackend
import com.example.data.local.CharacterVoiceProfileEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.SeasonEntity
import com.example.data.local.SeasonWithEpisodes
import com.example.data.local.SeriesEntity
import com.example.data.local.SeriesWithSeasons
import com.example.data.model.PipelineProviderStatus
import com.example.data.model.ProviderConnectionStatus
import com.example.data.model.TtsVoiceDescriptor
import com.example.data.model.VoiceGender
import com.example.data.repository.UniversalProviderCatalog
import com.example.data.voices.EpisodeSpeakerRow
import com.example.data.voices.EpisodeVoiceMatchingEngine
import com.example.data.voices.EpisodeVoiceMatchingValidationInput
import com.example.data.voices.EpisodeVoiceMatchingValidationResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeVoiceMatchingEngineTest {

    private fun buildHindiCatalog(supportsRefAudio: Boolean = false): UniversalProviderCatalog {
        val voices = listOf(
            TtsVoiceDescriptor(
                id = "hi-IN-neural-hero-v1",
                displayName = "Aarav Neural (Hindi)",
                languageCode = "hi",
                localeTag = "hi-IN",
                gender = VoiceGender.MALE,
                providerName = "Cloud Neural TTS",
                timbre = "Heroic Baritone",
                recommendedFor = "Anime Protagonist",
                supportsPreview = true,
                supportsPitch = true,
                supportsSpeed = true,
                supportsStyle = true,
                isAvailableNow = true
            ),
            TtsVoiceDescriptor(
                id = "hi-IN-neural-heroine-v1",
                displayName = "Ananya Neural (Hindi)",
                languageCode = "hi",
                localeTag = "hi-IN",
                gender = VoiceGender.FEMALE,
                providerName = "Cloud Neural TTS",
                timbre = "Warm Clear",
                recommendedFor = "Lead Female",
                supportsPreview = true,
                supportsPitch = true,
                supportsSpeed = true,
                supportsStyle = true,
                isAvailableNow = true
            )
        )
        return UniversalProviderCatalog(
            availableVoices = voices,
            providerStatus = PipelineProviderStatus(
                textToSpeech = ProviderConnectionStatus.CONNECTED_CLOUD,
                ttsProviderName = "Cloud Neural TTS",
                referenceAudioVoice = if (supportsRefAudio) {
                    ProviderConnectionStatus.CONNECTED_CLOUD
                } else {
                    ProviderConnectionStatus.NOT_CONFIGURED
                }
            )
        )
    }

    private fun buildSeriesFixtures(): Pair<List<SeriesWithSeasons>, List<CharacterVoiceProfileEntity>> {
        val ep1CompletedJaToHi = EpisodeEntity(
            id = 101L,
            seasonId = 10L,
            episodeNumber = 1,
            title = "Awakening",
            videoUri = "content://videos/ep1_ja.mp4",
            dubbedVideoUri = "content://videos/ep1_hi_dubbed.mp4",
            sourceLanguageCode = "ja",
            targetLanguageCode = "hi",
            dubbingStatus = "COMPLETED",
            dubbedSavedPermanently = true
        )
        val ep2CurrentEnToHi = EpisodeEntity(
            id = 102L,
            seasonId = 10L,
            episodeNumber = 2,
            title = "Crossroads",
            videoUri = "content://videos/ep2_en.mp4",
            sourceLanguageCode = "en",
            targetLanguageCode = "hi",
            dubbingStatus = "LOCAL_IMPORTED"
        )
        val otherSeriesEp = EpisodeEntity(
            id = 201L,
            seasonId = 20L,
            episodeNumber = 1,
            title = "Pilot",
            videoUri = "content://videos/other_ep1.mp4",
            sourceLanguageCode = "ko",
            targetLanguageCode = "en",
            dubbingStatus = "LOCAL_IMPORTED"
        )
        val series1 = SeriesWithSeasons(
            series = SeriesEntity(id = 1L, title = "Blade of Dawn", defaultSourceLanguage = "ja", defaultTargetLanguage = "hi"),
            seasons = listOf(
                SeasonWithEpisodes(
                    season = SeasonEntity(id = 10L, seriesId = 1L, seasonNumber = 1, title = "Season 1"),
                    episodes = listOf(ep1CompletedJaToHi, ep2CurrentEnToHi)
                )
            )
        )
        val series2 = SeriesWithSeasons(
            series = SeriesEntity(id = 2L, title = "Other Show", defaultSourceLanguage = "ko", defaultTargetLanguage = "en"),
            seasons = listOf(
                SeasonWithEpisodes(
                    season = SeasonEntity(id = 20L, seriesId = 2L, seasonNumber = 1, title = "Season 1"),
                    episodes = listOf(otherSeriesEp)
                )
            )
        )
        val profiles = listOf(
            CharacterVoiceProfileEntity(
                id = 501L,
                seriesId = 1L,
                seriesTag = "Blade of Dawn",
                characterName = "Renji",
                providerName = "Cloud Neural TTS",
                ttsVoiceId = "hi-IN-neural-hero-v1",
                voiceName = "Aarav Neural (Hindi)",
                gender = "MALE",
                languageCode = "hi",
                pitch = 0.95f,
                speed = 1.05f,
                voiceStyle = "DRAMATIC",
                supportsPitch = true,
                supportsSpeed = true,
                supportsStyle = true,
                assignedSpeakerLabel = "Speaker 1"
            ),
            CharacterVoiceProfileEntity(
                id = 502L,
                seriesId = 1L,
                seriesTag = "Blade of Dawn",
                characterName = "Hana",
                providerName = "Cloud Neural TTS",
                ttsVoiceId = "hi-IN-neural-heroine-v1",
                voiceName = "Ananya Neural (Hindi)",
                gender = "FEMALE",
                languageCode = "hi",
                pitch = 1.12f,
                speed = 0.98f,
                voiceStyle = "WARM",
                supportsPitch = true,
                supportsSpeed = true,
                supportsStyle = true,
                assignedSpeakerLabel = "Speaker 2"
            )
        )
        return listOf(series1, series2) to profiles
    }

    @Test
    fun eligibleReferenceEpisodes_excludesCurrentAndPrioritizesSameSeriesCompleted() {
        val (series, profiles) = buildSeriesFixtures()
        val options = EpisodeVoiceMatchingEngine.eligibleReferenceEpisodes(
            allSeries = series,
            currentEpisodeId = 102L,
            currentSeriesId = 1L,
            allProfiles = profiles
        )
        assertEquals(2, options.size)
        assertFalse(options.any { it.episodeId == 102L })
        assertEquals(101L, options.first().episodeId)
        assertTrue(options.first().hasCompletedDubbedVideo)
        assertEquals("ja", options.first().originalLanguageCode)
        assertEquals("hi", options.first().dubbedLanguageCode)
        assertEquals(2, options.first().savedCharacterCount)
    }

    @Test
    fun validate_reusesExactSavedHindiVoicesAcrossDifferentSourceLanguageAndSpeakerOrder() {
        val (series, profiles) = buildSeriesFixtures()
        val refEp1 = EpisodeVoiceMatchingEngine.eligibleReferenceEpisodes(
            allSeries = series,
            currentEpisodeId = 102L,
            currentSeriesId = 1L,
            allProfiles = profiles
        ).first()

        // In Episode 2 (English source -> Hindi target), Speaker 1 is Hana (502) and Speaker 2 is Renji (501)
        // — proving we never assume speaker order matches Episode 1!
        val ep2Speakers = listOf(
            EpisodeSpeakerRow(
                speakerId = "spk_0",
                speakerLabel = "Speaker 1",
                isFromDiarization = true,
                segmentCount = 14,
                speakingSeconds = 92L,
                assignedProfileId = 502L
            ),
            EpisodeSpeakerRow(
                speakerId = "spk_1",
                speakerLabel = "Speaker 2",
                isFromDiarization = true,
                segmentCount = 19,
                speakingSeconds = 115L,
                assignedProfileId = 501L
            )
        )

        val result = EpisodeVoiceMatchingEngine.validate(
            EpisodeVoiceMatchingValidationInput(
                enabled = true,
                referenceEpisode = refEp1,
                availableProfiles = profiles,
                speakerRows = ep2Speakers,
                targetLanguageCode = "hi",
                assignmentsConfirmed = true,
                requireConfirmation = true,
                useReferenceAudio = false,
                referenceAudioSourceUri = null,
                referenceAudioRightsConfirmed = false,
                providerCatalog = buildHindiCatalog()
            )
        )

        assertTrue(result is EpisodeVoiceMatchingValidationResult.Valid)
        val valid = result as EpisodeVoiceMatchingValidationResult.Valid
        assertEquals(2, valid.resolvedAssignments.size)
        assertEquals("Speaker 1", valid.resolvedAssignments[0].speakerLabel)
        assertEquals("Hana", valid.resolvedAssignments[0].characterName)
        assertEquals("hi-IN-neural-heroine-v1", valid.resolvedAssignments[0].voiceId)
        assertEquals(1.12f, valid.resolvedAssignments[0].pitch, 0.001f)
        assertEquals(0.98f, valid.resolvedAssignments[0].speed, 0.001f)
        assertEquals("WARM", valid.resolvedAssignments[0].voiceStyle)

        assertEquals("Speaker 2", valid.resolvedAssignments[1].speakerLabel)
        assertEquals("Renji", valid.resolvedAssignments[1].characterName)
        assertEquals("hi-IN-neural-hero-v1", valid.resolvedAssignments[1].voiceId)
        assertEquals(0.95f, valid.resolvedAssignments[1].pitch, 0.001f)
        assertEquals(1.05f, valid.resolvedAssignments[1].speed, 0.001f)
    }

    @Test
    fun validate_blocksMissingReferenceUnassignedSpeakersUnavailableVoiceAndUnconfirmedLock() {
        val (series, profiles) = buildSeriesFixtures()
        val refEp1 = EpisodeVoiceMatchingEngine.eligibleReferenceEpisodes(
            allSeries = series,
            currentEpisodeId = 102L,
            currentSeriesId = 1L,
            allProfiles = profiles
        ).first()
        val catalog = buildHindiCatalog()

        // 1. Missing reference episode
        val missingRef = EpisodeVoiceMatchingEngine.validate(
            EpisodeVoiceMatchingValidationInput(
                enabled = true,
                referenceEpisode = null,
                availableProfiles = profiles,
                speakerRows = listOf(EpisodeSpeakerRow("s1", "Speaker 1", assignedProfileId = 501L)),
                targetLanguageCode = "hi",
                assignmentsConfirmed = true,
                requireConfirmation = true,
                useReferenceAudio = false,
                referenceAudioSourceUri = null,
                referenceAudioRightsConfirmed = false,
                providerCatalog = catalog
            )
        )
        assertTrue(missingRef is EpisodeVoiceMatchingValidationResult.Invalid)

        // 2. Unassigned speaker
        val unassigned = EpisodeVoiceMatchingEngine.validate(
            EpisodeVoiceMatchingValidationInput(
                enabled = true,
                referenceEpisode = refEp1,
                availableProfiles = profiles,
                speakerRows = listOf(
                    EpisodeSpeakerRow("s1", "Speaker 1", assignedProfileId = 501L),
                    EpisodeSpeakerRow("s2", "Speaker 2", assignedProfileId = null)
                ),
                targetLanguageCode = "hi",
                assignmentsConfirmed = true,
                requireConfirmation = true,
                useReferenceAudio = false,
                referenceAudioSourceUri = null,
                referenceAudioRightsConfirmed = false,
                providerCatalog = catalog
            )
        )
        assertTrue(unassigned is EpisodeVoiceMatchingValidationResult.Invalid)

        // 3. Saved voice ID unavailable in connected catalog (must NOT silently replace)
        val unavailableVoice = EpisodeVoiceMatchingEngine.validate(
            EpisodeVoiceMatchingValidationInput(
                enabled = true,
                referenceEpisode = refEp1,
                availableProfiles = profiles,
                speakerRows = listOf(EpisodeSpeakerRow("s1", "Speaker 1", assignedProfileId = 501L)),
                targetLanguageCode = "hi",
                assignmentsConfirmed = true,
                requireConfirmation = true,
                useReferenceAudio = false,
                referenceAudioSourceUri = null,
                referenceAudioRightsConfirmed = false,
                providerCatalog = UniversalProviderCatalog(availableVoices = emptyList())
            )
        )
        assertTrue(unavailableVoice is EpisodeVoiceMatchingValidationResult.Invalid)

        // 4. Assignments not confirmed yet
        val unconfirmed = EpisodeVoiceMatchingEngine.validate(
            EpisodeVoiceMatchingValidationInput(
                enabled = true,
                referenceEpisode = refEp1,
                availableProfiles = profiles,
                speakerRows = listOf(EpisodeSpeakerRow("s1", "Speaker 1", assignedProfileId = 501L)),
                targetLanguageCode = "hi",
                assignmentsConfirmed = false,
                requireConfirmation = true,
                useReferenceAudio = false,
                referenceAudioSourceUri = null,
                referenceAudioRightsConfirmed = false,
                providerCatalog = catalog
            )
        )
        assertTrue(unconfirmed is EpisodeVoiceMatchingValidationResult.Invalid)

        // 5. Reference audio requested on provider that does NOT support it
        val refAudioUnsupported = EpisodeVoiceMatchingEngine.validate(
            EpisodeVoiceMatchingValidationInput(
                enabled = true,
                referenceEpisode = refEp1,
                availableProfiles = profiles,
                speakerRows = listOf(EpisodeSpeakerRow("s1", "Speaker 1", assignedProfileId = 501L)),
                targetLanguageCode = "hi",
                assignmentsConfirmed = true,
                requireConfirmation = true,
                useReferenceAudio = true,
                referenceAudioSourceUri = "content://audio/sample.wav",
                referenceAudioRightsConfirmed = true,
                providerCatalog = buildHindiCatalog(supportsRefAudio = false)
            )
        )
        assertTrue(refAudioUnsupported is EpisodeVoiceMatchingValidationResult.Invalid)
    }

    @Test
    fun unconfiguredBackend_diarizationAndMatchingReturnHonestErrorsWithoutFakeSpeakers() = runBlocking {
        val backend = UnconfiguredDubbingBackend()

        // Duration over 21,600s rejected immediately
        val tooLong = backend.detectEpisodeSpeakers(
            SpeakerDiarizationRequest(
                assetId = "ep_2",
                audioMimeType = "audio/mp4a-latm",
                sampleRateHz = 48000,
                channelCount = 2,
                durationSeconds = 21601L
            )
        )
        assertTrue(tooLong is BackendResult.ValidationError)

        // Valid audio returns honest NotConnected (never fake detected speakers)
        val notConnectedDiar = backend.detectEpisodeSpeakers(
            SpeakerDiarizationRequest(
                assetId = "ep_2",
                audioMimeType = "audio/mp4a-latm",
                sampleRateHz = 48000,
                channelCount = 2,
                durationSeconds = 1440L
            )
        )
        assertTrue(notConnectedDiar is BackendResult.NotConnected)

        // Save matching validates assignments and returns NotConnected honestly
        val emptyAssignments = backend.saveEpisodeVoiceMatching(
            episodeId = "ep_2",
            request = SaveEpisodeVoiceMatchingRequest(
                currentEpisodeId = "ep_2",
                referenceEpisodeId = "ep_1",
                targetLanguageCode = "hi",
                assignments = emptyList()
            )
        )
        assertTrue(emptyAssignments is BackendResult.ValidationError)

        val validNotConnected = backend.saveEpisodeVoiceMatching(
            episodeId = "ep_2",
            request = SaveEpisodeVoiceMatchingRequest(
                currentEpisodeId = "ep_2",
                referenceEpisodeId = "ep_1",
                targetLanguageCode = "hi",
                assignments = listOf(
                    SpeakerVoiceAssignmentDto(
                        speakerLabel = "Speaker 1",
                        characterProfileId = "prof_1",
                        characterName = "Renji",
                        providerName = "Cloud Neural TTS",
                        voiceId = "hi-IN-neural-hero-v1",
                        voiceName = "Aarav Neural",
                        targetLanguageCode = "hi"
                    )
                )
            )
        )
        assertTrue(validNotConnected is BackendResult.NotConnected)
    }
}
