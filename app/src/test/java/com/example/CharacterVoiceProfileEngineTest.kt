package com.example

import com.example.backend.BackendResult
import com.example.backend.CreateCharacterVoiceProfileRequest
import com.example.backend.UpdateCharacterVoiceProfileRequest
import com.example.backend.service.UnconfiguredDubbingBackend
import com.example.data.local.CharacterVoiceProfileEntity
import com.example.data.model.TtsVoiceDescriptor
import com.example.data.model.VoiceGender
import com.example.data.repository.UniversalProviderCatalog
import com.example.data.voices.CharacterVoiceValidationEngine
import com.example.data.voices.SeriesVoiceCastEngine
import com.example.data.voices.VoiceAvailabilityStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterVoiceProfileEngineTest {

    private val deviceVoice = TtsVoiceDescriptor(
        id = "en-us-x-sfg-local",
        displayName = "English (US) • #1 Male",
        gender = VoiceGender.MALE,
        languageCode = "en",
        localeTag = "en-US",
        timbre = "Studio HQ • On-Device",
        recommendedFor = "en-us-x-sfg-local",
        providerName = "Android System TTS",
        supportsPreview = true,
        supportsPitch = true,
        supportsSpeed = true,
        supportsStyle = false,
        isAvailableNow = true
    )

    private val cloudVoice = TtsVoiceDescriptor(
        id = "cloud_jp_heroine_v2",
        displayName = "Sakura Neural",
        gender = VoiceGender.FEMALE,
        languageCode = "ja",
        localeTag = "ja-JP",
        timbre = "Neural Expressive",
        recommendedFor = "Anime Lead",
        providerName = "Cloud Neural TTS",
        supportsPreview = true,
        supportsPitch = true,
        supportsSpeed = true,
        supportsStyle = true,
        isAvailableNow = true
    )

    private fun sampleProfile(
        id: Long,
        name: String,
        seriesId: Long? = 1L,
        seriesTag: String = "Neon Ronin",
        providerName: String = "Android System TTS",
        voiceId: String = "en-us-x-sfg-local",
        voiceName: String = "English (US) • #1 Male",
        languageCode: String = "en",
        speaker: String = ""
    ) = CharacterVoiceProfileEntity(
        id = id,
        characterName = name,
        seriesId = seriesId,
        seriesTag = seriesTag,
        providerName = providerName,
        ttsVoiceId = voiceId,
        voiceName = voiceName,
        languageCode = languageCode,
        pitch = 1.05f,
        speed = 0.95f,
        supportsPitch = true,
        supportsSpeed = true,
        supportsStyle = false,
        assignedSpeakerLabel = speaker
    )

    @Test
    fun `character voice validation rejects empty name missing voice id and out of range controls`() {
        assertTrue(
            CharacterVoiceValidationEngine.validateInput(
                characterName = "   ",
                providerName = "Android System TTS",
                ttsVoiceId = "en-us-x-sfg-local",
                voiceName = "English",
                languageCode = "en",
                pitch = 1.0f,
                speed = 1.0f,
                assignedSpeakerLabel = "Speaker 1",
                notes = ""
            ).isFailure
        )
        assertTrue(
            CharacterVoiceValidationEngine.validateInput(
                characterName = "Kenji",
                providerName = "Android System TTS",
                ttsVoiceId = "",
                voiceName = "",
                languageCode = "en",
                pitch = 1.0f,
                speed = 1.0f,
                assignedSpeakerLabel = "",
                notes = ""
            ).isFailure
        )
        assertTrue(
            CharacterVoiceValidationEngine.validateInput(
                characterName = "Kenji",
                providerName = "Android System TTS",
                ttsVoiceId = "en-us-x-sfg-local",
                voiceName = "English",
                languageCode = "en",
                pitch = 3.5f,
                speed = 1.0f,
                assignedSpeakerLabel = "",
                notes = ""
            ).isFailure
        )
        val valid = CharacterVoiceValidationEngine.validateInput(
            characterName = "  Kenji   Sato ",
            providerName = "Android System TTS",
            ttsVoiceId = "en-us-x-sfg-local",
            voiceName = "English (US) • #1 Male",
            languageCode = "EN",
            pitch = 1.1f,
            speed = 0.9f,
            assignedSpeakerLabel = " Speaker 1 ",
            notes = "Calm lead"
        ).getOrThrow()
        assertEquals("Kenji Sato", valid.characterName)
        assertEquals("en", valid.languageCode)
        assertEquals("Speaker 1", valid.assignedSpeakerLabel)
    }

    @Test
    fun `voice availability guard never silently replaces missing provider voice`() {
        val catalog = UniversalProviderCatalog(availableVoices = listOf(deviceVoice))

        val availableProfile = sampleProfile(id = 1L, name = "Kenji", voiceId = deviceVoice.id)
        val resolvedAvailable = CharacterVoiceValidationEngine.resolveVoiceAvailability(availableProfile, catalog)
        assertTrue(resolvedAvailable is VoiceAvailabilityStatus.Available)
        assertEquals(deviceVoice.id, (resolvedAvailable as VoiceAvailabilityStatus.Available).descriptor.id)

        val missingCloudProfile = sampleProfile(
            id = 2L,
            name = "Hana",
            providerName = "Cloud Neural TTS",
            voiceId = "cloud_jp_heroine_v2",
            voiceName = "Sakura Neural",
            languageCode = "ja"
        )
        val resolvedMissing = CharacterVoiceValidationEngine.resolveVoiceAvailability(missingCloudProfile, catalog)
        assertTrue(resolvedMissing is VoiceAvailabilityStatus.Unavailable)
        val reason = (resolvedMissing as VoiceAvailabilityStatus.Unavailable).reason
        assertTrue(reason.contains("cloud_jp_heroine_v2"))
        assertTrue(reason.contains("NOT replaced silently"))
    }

    @Test
    fun `supported voice settings strictly match provider capabilities`() {
        val deviceControls = CharacterVoiceValidationEngine.supportedControlsFor(deviceVoice)
        assertTrue(deviceControls.supportsPitch)
        assertTrue(deviceControls.supportsSpeed)
        assertFalse(deviceControls.supportsStyle)
        assertTrue(deviceControls.supportsPreview)

        val cloudControls = CharacterVoiceValidationEngine.supportedControlsFor(cloudVoice)
        assertTrue(cloudControls.supportsPitch)
        assertTrue(cloudControls.supportsSpeed)
        assertTrue(cloudControls.supportsStyle)
        assertTrue(cloudControls.supportsPreview)
    }

    @Test
    fun `series cast engine preserves distinct characters and speaker slots across episodes`() {
        val p1 = sampleProfile(id = 1L, name = "Kenji", seriesId = 10L, voiceId = "voice_kenji", speaker = "Speaker 1")
        val p2 = sampleProfile(id = 2L, name = "Hana", seriesId = 10L, voiceId = "voice_hana", voiceName = "Sakura Neural", speaker = "Speaker 2")
        val p3 = sampleProfile(id = 3L, name = "Narrator", seriesId = null, seriesTag = "", voiceId = "voice_narrator", speaker = "Narrator")

        val seriesCast = SeriesVoiceCastEngine.profilesForSeries(listOf(p2, p3, p1), 10L)
        assertEquals(listOf(1L, 2L), seriesCast.map { it.id })

        val speakerMap = SeriesVoiceCastEngine.defaultSpeakerAssignmentsForSeries(listOf(p1, p2, p3), 10L)
        assertEquals("voice_kenji", speakerMap["Speaker 1"]?.ttsVoiceId)
        assertEquals("voice_hana", speakerMap["Speaker 2"]?.ttsVoiceId)
        assertFalse(speakerMap.containsKey("Narrator"))

        val unlinked = SeriesVoiceCastEngine.filterProfiles(
            profiles = listOf(p1, p2, p3),
            selectedSeriesId = SeriesVoiceCastEngine.FILTER_UNLINKED_SERIES_ID,
            searchQuery = ""
        )
        assertEquals(listOf(3L), unlinked.map { it.id })

        val searchByVoice = SeriesVoiceCastEngine.filterProfiles(
            profiles = listOf(p1, p2, p3),
            selectedSeriesId = null,
            searchQuery = "Sakura"
        )
        assertEquals(listOf(2L), searchByVoice.map { it.id })
    }

    @Test
    fun `unconfigured backend validates character profile requests and reports NotConnected honestly`() = runBlocking {
        val backend = UnconfiguredDubbingBackend()

        assertTrue(
            backend.createRemoteCharacterVoiceProfile(
                CreateCharacterVoiceProfileRequest(characterName = " ", providerName = "TTS", voiceId = "v1")
            ) is BackendResult.ValidationError
        )
        assertTrue(
            backend.createRemoteCharacterVoiceProfile(
                CreateCharacterVoiceProfileRequest(characterName = "Kenji", providerName = "TTS", voiceId = "")
            ) is BackendResult.ValidationError
        )
        assertTrue(backend.syncCharacterVoiceProfiles() is BackendResult.NotConnected)
        assertTrue(
            backend.createRemoteCharacterVoiceProfile(
                CreateCharacterVoiceProfileRequest(characterName = "Kenji", providerName = "TTS", voiceId = "v1")
            ) is BackendResult.NotConnected
        )
        assertTrue(
            backend.updateRemoteCharacterVoiceProfile(
                profileId = "char_1",
                request = UpdateCharacterVoiceProfileRequest(characterName = "Kenji", providerName = "TTS", voiceId = "v1")
            ) is BackendResult.NotConnected
        )
        assertTrue(backend.deleteRemoteCharacterVoiceProfile("char_1") is BackendResult.NotConnected)
    }
}
