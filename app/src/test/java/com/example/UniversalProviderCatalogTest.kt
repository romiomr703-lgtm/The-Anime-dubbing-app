package com.example

import com.example.backend.ProviderCapabilitiesResponse
import com.example.backend.ProviderLanguageDto
import com.example.backend.ProviderVoiceDto
import com.example.backend.validation.DubbingValidationEngine
import com.example.backend.validation.DubbingValidationInput
import com.example.backend.validation.DubbingValidationResult
import com.example.data.media.DeviceTtsState
import com.example.data.model.LanguageOption
import com.example.data.model.ProviderConnectionStatus
import com.example.data.model.TtsVoiceDescriptor
import com.example.data.model.VoiceGender
import com.example.data.repository.UniversalCatalogMerger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UniversalProviderCatalogTest {

    private val deviceEnLang = LanguageOption(
        code = "en",
        name = "English",
        nativeName = "English",
        region = "Global",
        supportsTts = true
    )

    private val deviceVoice = TtsVoiceDescriptor(
        id = "android_en_us_female",
        displayName = "English (US) • #1 Female",
        gender = VoiceGender.FEMALE,
        languageCode = "en",
        localeTag = "en-US",
        providerName = "Android System TTS",
        supportsPreview = true,
        isAvailableNow = true
    )

    private val deviceStateConnected = DeviceTtsState(
        status = ProviderConnectionStatus.CONNECTED_DEVICE,
        engineLabel = "Android System TTS (1 languages, 1 voices)",
        availableLanguages = listOf(deviceEnLang),
        availableVoices = listOf(deviceVoice)
    )

    @Test
    fun mergeWithDeviceTtsOnlyExposesStrictlyInstalledTargetLanguagesAndFlagsMissingCloudProviders() {
        val catalog = UniversalCatalogMerger.merge(
            deviceTts = deviceStateConnected,
            cloud = null
        )

        assertEquals(ProviderConnectionStatus.CONNECTED_DEVICE, catalog.providerStatus.audioExtraction)
        assertEquals(ProviderConnectionStatus.CONNECTED_DEVICE, catalog.providerStatus.textToSpeech)
        assertEquals(ProviderConnectionStatus.NOT_CONFIGURED, catalog.providerStatus.speechRecognition)
        assertEquals(ProviderConnectionStatus.NOT_CONFIGURED, catalog.providerStatus.translation)
        assertFalse(catalog.providerStatus.isFullCloudDubbingReady)

        // Target languages must strictly reflect installed device TTS (never fabricate unsupported languages)
        assertEquals(listOf("en"), catalog.availableTargetLanguages.map { it.code })
        assertEquals(listOf("android_en_us_female"), catalog.availableVoices.map { it.id })
    }

    @Test
    fun mergeWithConnectedCloudProvidersCombinesLanguagesParsesGendersAndDeduplicatesVoices() {
        val cloudCapabilities = ProviderCapabilitiesResponse(
            sttConnected = true,
            sttProviderName = "Cloud Whisper STT",
            translationConnected = true,
            translationProviderName = "Cloud Neural Translate",
            ttsConnected = true,
            ttsProviderName = "Cloud Neural TTS",
            languages = listOf(
                ProviderLanguageDto(
                    code = "hi-IN",
                    name = "Hindi",
                    nativeName = "हिन्दी",
                    region = "South Asia",
                    supportsStt = true,
                    supportsTranslation = true,
                    supportsTts = true
                ),
                ProviderLanguageDto(
                    code = "ja-JP",
                    name = "Japanese",
                    nativeName = "日本語",
                    region = "East Asia",
                    supportsStt = true,
                    supportsTranslation = true,
                    supportsTts = true
                ),
                ProviderLanguageDto(
                    code = "ar-SA",
                    name = "Arabic",
                    nativeName = "العربية",
                    region = "Middle East",
                    supportsStt = true,
                    supportsTranslation = true,
                    supportsTts = true
                )
            ),
            voices = listOf(
                ProviderVoiceDto(
                    id = "cloud_ja_male_1",
                    displayName = "Kenji Neural",
                    languageCode = "ja-JP",
                    localeTag = "ja-JP",
                    gender = "male",
                    providerName = "Cloud Neural TTS",
                    supportsPreview = true
                ),
                ProviderVoiceDto(
                    id = "cloud_ja_female_1",
                    displayName = "Aoi Neural",
                    languageCode = "ja-JP",
                    localeTag = "ja-JP",
                    gender = "F",
                    providerName = "Cloud Neural TTS",
                    supportsPreview = true
                ),
                ProviderVoiceDto(
                    id = "cloud_ar_neutral_1",
                    displayName = "Tariq Narrator",
                    languageCode = "ar-SA",
                    localeTag = "ar-SA",
                    gender = "neutral",
                    providerName = "Cloud Neural TTS",
                    supportsPreview = false
                ),
                // Duplicate ID matching device voice — cloud entry should win without duplicates
                ProviderVoiceDto(
                    id = "android_en_us_female",
                    displayName = "Cloud Override Voice",
                    languageCode = "en-US",
                    localeTag = "en-US",
                    gender = "female",
                    providerName = "Cloud Neural TTS"
                )
            )
        )

        val catalog = UniversalCatalogMerger.merge(
            deviceTts = deviceStateConnected,
            cloud = cloudCapabilities
        )

        assertTrue(catalog.providerStatus.isFullCloudDubbingReady)
        assertEquals(ProviderConnectionStatus.CONNECTED_CLOUD, catalog.providerStatus.speechRecognition)
        assertEquals(ProviderConnectionStatus.CONNECTED_CLOUD, catalog.providerStatus.translation)
        assertEquals(ProviderConnectionStatus.CONNECTED_CLOUD, catalog.providerStatus.textToSpeech)

        // Merged target languages include cloud (ar, hi, ja) + device (en), sorted alphabetically
        assertEquals(listOf("ar", "en", "hi", "ja"), catalog.availableTargetLanguages.map { it.code })
        // Connected source languages strictly reflect connected STT/Translation languages
        assertEquals(listOf("ar", "hi", "ja"), catalog.availableSourceLanguages.map { it.code })

        // Voices deduplicated, cloud entries first, gender properly parsed
        assertEquals(4, catalog.availableVoices.size)
        val maleVoice = catalog.availableVoices.first { it.id == "cloud_ja_male_1" }
        val femaleVoice = catalog.availableVoices.first { it.id == "cloud_ja_female_1" }
        val neutralVoice = catalog.availableVoices.first { it.id == "cloud_ar_neutral_1" }
        val dedupedVoice = catalog.availableVoices.first { it.id == "android_en_us_female" }

        assertEquals(VoiceGender.MALE, maleVoice.gender)
        assertEquals("ja", maleVoice.languageCode)
        assertEquals(VoiceGender.FEMALE, femaleVoice.gender)
        assertNull(neutralVoice.gender)
        assertEquals("Cloud Override Voice", dedupedVoice.displayName)
    }

    @Test
    fun partialCloudConnectionReportsMissingTranslationProviderClearly() {
        val partialCloud = ProviderCapabilitiesResponse(
            sttConnected = true,
            sttProviderName = "Cloud STT",
            translationConnected = false,
            translationProviderName = "Not Connected",
            ttsConnected = true,
            ttsProviderName = "Cloud TTS",
            languages = listOf(
                ProviderLanguageDto(
                    code = "ko",
                    name = "Korean",
                    supportsStt = true,
                    supportsTranslation = false,
                    supportsTts = true
                ),
                ProviderLanguageDto(
                    code = "fr",
                    name = "French",
                    supportsStt = true,
                    supportsTranslation = false,
                    supportsTts = true
                )
            ),
            voices = listOf(
                ProviderVoiceDto(
                    id = "cloud_fr_female_1",
                    displayName = "Claire",
                    languageCode = "fr",
                    localeTag = "fr-FR",
                    gender = "female"
                )
            )
        )

        val catalog = UniversalCatalogMerger.merge(
            deviceTts = deviceStateConnected,
            cloud = partialCloud
        )

        assertEquals(ProviderConnectionStatus.CONNECTED_CLOUD, catalog.providerStatus.speechRecognition)
        assertEquals(ProviderConnectionStatus.NOT_CONFIGURED, catalog.providerStatus.translation)
        assertEquals(ProviderConnectionStatus.CONNECTED_CLOUD, catalog.providerStatus.textToSpeech)
        assertFalse(catalog.providerStatus.isFullCloudDubbingReady)

        val validation = DubbingValidationEngine.validate(
            DubbingValidationInput(
                hasVideo = true,
                videoDurationSeconds = 120L,
                hasAudioTrack = true,
                autoDetectSource = false,
                sourceLanguageCode = "ko",
                detectedSourceLanguageCode = null,
                targetLanguageCode = "fr",
                selectedVoiceId = "cloud_fr_female_1",
                availableTargetLanguages = catalog.availableTargetLanguages,
                availableVoicesForTarget = catalog.availableVoices.filter { it.languageCode == "fr" },
                originalAudioVolume = 0.25f,
                dubbedAudioVolume = 1.0f,
                providerStatus = catalog.providerStatus
            )
        )

        assertTrue(validation is DubbingValidationResult.ProviderConfigurationMissing)
        val missing = (validation as DubbingValidationResult.ProviderConfigurationMissing).missingProviders
        assertEquals(1, missing.size)
        assertTrue(missing.first().contains("Translation", ignoreCase = true))
    }

    @Test
    fun universalAnyToAnyPairsPassWhenSupportedAndRejectUnsupportedTargets() {
        val fullCloud = ProviderCapabilitiesResponse(
            sttConnected = true,
            translationConnected = true,
            ttsConnected = true,
            languages = listOf(
                ProviderLanguageDto("hi", "Hindi", supportsStt = true, supportsTranslation = true, supportsTts = true),
                ProviderLanguageDto("ja", "Japanese", supportsStt = true, supportsTranslation = true, supportsTts = true),
                ProviderLanguageDto("ar", "Arabic", supportsStt = true, supportsTranslation = true, supportsTts = true)
            ),
            voices = listOf(
                ProviderVoiceDto("v_ja_m", "Kenji", "ja", "ja-JP", "male"),
                ProviderVoiceDto("v_ar_f", "Layla", "ar", "ar-SA", "female")
            )
        )

        val catalog = UniversalCatalogMerger.merge(
            deviceTts = DeviceTtsState(status = ProviderConnectionStatus.NOT_CONFIGURED),
            cloud = fullCloud
        )

        // Hindi -> Japanese (manual source -> target)
        val hiToJa = DubbingValidationEngine.validate(
            DubbingValidationInput(
                hasVideo = true,
                videoDurationSeconds = 7_200L,
                hasAudioTrack = true,
                autoDetectSource = false,
                sourceLanguageCode = "hi",
                detectedSourceLanguageCode = null,
                targetLanguageCode = "ja",
                selectedVoiceId = "v_ja_m",
                availableTargetLanguages = catalog.availableTargetLanguages,
                availableVoicesForTarget = catalog.availableVoices.filter { it.languageCode == "ja" },
                originalAudioVolume = 0.2f,
                dubbedAudioVolume = 1.0f,
                providerStatus = catalog.providerStatus
            )
        )
        assertEquals(DubbingValidationResult.ValidForPipelineSubmission, hiToJa)

        // Auto Detect -> Arabic
        val autoToAr = DubbingValidationEngine.validate(
            DubbingValidationInput(
                hasVideo = true,
                videoDurationSeconds = 18_000L,
                hasAudioTrack = true,
                autoDetectSource = true,
                sourceLanguageCode = "auto",
                detectedSourceLanguageCode = "hi",
                targetLanguageCode = "ar",
                selectedVoiceId = "v_ar_f",
                availableTargetLanguages = catalog.availableTargetLanguages,
                availableVoicesForTarget = catalog.availableVoices.filter { it.languageCode == "ar" },
                originalAudioVolume = 0.2f,
                dubbedAudioVolume = 1.0f,
                providerStatus = catalog.providerStatus
            )
        )
        assertEquals(DubbingValidationResult.ValidForPipelineSubmission, autoToAr)

        // Unsupported target language ("de") must be rejected
        val unsupportedTarget = DubbingValidationEngine.validate(
            DubbingValidationInput(
                hasVideo = true,
                videoDurationSeconds = 60L,
                hasAudioTrack = true,
                autoDetectSource = false,
                sourceLanguageCode = "hi",
                detectedSourceLanguageCode = null,
                targetLanguageCode = "de",
                selectedVoiceId = "v_ja_m",
                availableTargetLanguages = catalog.availableTargetLanguages,
                availableVoicesForTarget = emptyList(),
                originalAudioVolume = 0.2f,
                dubbedAudioVolume = 1.0f,
                providerStatus = catalog.providerStatus
            )
        )
        assertTrue(unsupportedTarget is DubbingValidationResult.InvalidConfiguration)
        assertEquals("target_language", (unsupportedTarget as DubbingValidationResult.InvalidConfiguration).field)
    }
}
