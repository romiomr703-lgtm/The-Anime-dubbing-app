package com.example

import com.example.backend.BackendValidationLimits
import com.example.backend.validation.DubbingValidationEngine
import com.example.backend.validation.DubbingValidationInput
import com.example.backend.validation.DubbingValidationResult
import com.example.data.model.LanguageOption
import com.example.data.model.PipelineProviderStatus
import com.example.data.model.ProviderConnectionStatus
import com.example.data.model.TtsVoiceDescriptor
import com.example.data.model.VoiceGender
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DubbingValidationEngineTest {

    private val enLang = LanguageOption("en", "English", "English", "Global", supportsTts = true)
    private val esLang = LanguageOption("es", "Spanish", "Español", "Global", supportsTts = true)
    private val enMaleVoice = TtsVoiceDescriptor(
        id = "en-us-male-1",
        displayName = "English (US) • #1 Male",
        gender = VoiceGender.MALE,
        languageCode = "en",
        localeTag = "en-US",
        providerName = "Android System TTS",
        supportsPreview = true,
        isAvailableNow = true
    )

    private fun baseValidInput(
        providerStatus: PipelineProviderStatus = PipelineProviderStatus(
            audioExtraction = ProviderConnectionStatus.CONNECTED_DEVICE,
            speechRecognition = ProviderConnectionStatus.CONNECTED_CLOUD,
            translation = ProviderConnectionStatus.CONNECTED_CLOUD,
            textToSpeech = ProviderConnectionStatus.CONNECTED_CLOUD,
            ttsProviderName = "Cloud Neural TTS"
        )
    ): DubbingValidationInput = DubbingValidationInput(
        hasVideo = true,
        videoDurationSeconds = 3_600L,
        hasAudioTrack = true,
        autoDetectSource = false,
        sourceLanguageCode = "ja",
        detectedSourceLanguageCode = null,
        targetLanguageCode = "en",
        selectedVoiceId = enMaleVoice.id,
        availableTargetLanguages = listOf(enLang, esLang),
        availableVoicesForTarget = listOf(enMaleVoice),
        originalAudioVolume = 0.25f,
        dubbedAudioVolume = 1.0f,
        providerStatus = providerStatus
    )

    @Test
    fun rejectsIdenticalManualSourceAndTargetLanguage() {
        val result = DubbingValidationEngine.validate(
            baseValidInput().copy(sourceLanguageCode = "en", targetLanguageCode = "en")
        )
        assertTrue(result is DubbingValidationResult.InvalidConfiguration)
        assertEquals("language_pair", (result as DubbingValidationResult.InvalidConfiguration).field)
    }

    @Test
    fun rejectsIdenticalDetectedSourceAndTargetLanguage() {
        val result = DubbingValidationEngine.validate(
            baseValidInput().copy(
                autoDetectSource = true,
                detectedSourceLanguageCode = "en",
                targetLanguageCode = "en"
            )
        )
        assertTrue(result is DubbingValidationResult.InvalidConfiguration)
        assertEquals("language_pair", (result as DubbingValidationResult.InvalidConfiguration).field)
    }

    @Test
    fun rejectsUnsupportedTargetLanguage() {
        val result = DubbingValidationEngine.validate(
            baseValidInput().copy(targetLanguageCode = "ko")
        )
        assertTrue(result is DubbingValidationResult.InvalidConfiguration)
        assertEquals("target_language", (result as DubbingValidationResult.InvalidConfiguration).field)
    }

    @Test
    fun rejectsUnavailableVoiceSelection() {
        val result = DubbingValidationEngine.validate(
            baseValidInput().copy(selectedVoiceId = "non_existent_voice")
        )
        assertTrue(result is DubbingValidationResult.InvalidConfiguration)
        assertEquals("voice", (result as DubbingValidationResult.InvalidConfiguration).field)
    }

    @Test
    fun rejectsVideoWithoutAudioTrack() {
        val result = DubbingValidationEngine.validate(
            baseValidInput().copy(hasAudioTrack = false)
        )
        assertTrue(result is DubbingValidationResult.InvalidConfiguration)
        assertEquals("audio", (result as DubbingValidationResult.InvalidConfiguration).field)
    }

    @Test
    fun rejectsDurationOverSixHoursAndAllowsExactSixHours() {
        val overLimit = DubbingValidationEngine.validate(
            baseValidInput().copy(videoDurationSeconds = BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS + 1L)
        )
        assertTrue(overLimit is DubbingValidationResult.InvalidConfiguration)
        assertEquals("duration", (overLimit as DubbingValidationResult.InvalidConfiguration).field)

        val exactLimit = DubbingValidationEngine.validate(
            baseValidInput().copy(videoDurationSeconds = BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS)
        )
        assertEquals(DubbingValidationResult.ValidForPipelineSubmission, exactLimit)
    }

    @Test
    fun rejectsZeroDubbedAudioVolume() {
        val result = DubbingValidationEngine.validate(
            baseValidInput().copy(dubbedAudioVolume = 0f)
        )
        assertTrue(result is DubbingValidationResult.InvalidConfiguration)
        assertEquals("dubbed_volume", (result as DubbingValidationResult.InvalidConfiguration).field)
    }

    @Test
    fun reportsMissingCloudProvidersWhenOnlyOnDeviceServicesConnected() {
        val result = DubbingValidationEngine.validate(
            baseValidInput(
                providerStatus = PipelineProviderStatus(
                    audioExtraction = ProviderConnectionStatus.CONNECTED_DEVICE,
                    speechRecognition = ProviderConnectionStatus.NOT_CONFIGURED,
                    translation = ProviderConnectionStatus.NOT_CONFIGURED,
                    textToSpeech = ProviderConnectionStatus.CONNECTED_DEVICE,
                    ttsProviderName = "Android System TTS"
                )
            )
        )
        assertTrue(result is DubbingValidationResult.ProviderConfigurationMissing)
        val missing = (result as DubbingValidationResult.ProviderConfigurationMissing).missingProviders
        assertEquals(3, missing.size)
    }

    @Test
    fun passesWhenAllInputsAndCloudProvidersAreValid() {
        val result = DubbingValidationEngine.validate(baseValidInput())
        assertEquals(DubbingValidationResult.ValidForPipelineSubmission, result)
    }
}
