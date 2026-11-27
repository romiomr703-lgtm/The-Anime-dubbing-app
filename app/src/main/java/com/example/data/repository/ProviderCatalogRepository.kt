package com.example.data.repository

import com.example.backend.BackendResult
import com.example.backend.ProviderCapabilitiesResponse
import com.example.backend.service.DubbingBackendGateway
import com.example.data.media.DeviceTtsState
import com.example.data.media.DeviceTtsVoiceProvider
import com.example.data.model.LanguageOption
import com.example.data.model.PipelineProviderStatus
import com.example.data.model.ProviderConnectionStatus
import com.example.data.model.StudioCatalog
import com.example.data.model.TtsVoiceDescriptor
import com.example.data.model.VoiceGender
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import java.util.Locale

data class UniversalProviderCatalog(
    val providerStatus: PipelineProviderStatus = PipelineProviderStatus(),
    val availableSourceLanguages: List<LanguageOption> = StudioCatalog.knownLanguages,
    val availableTargetLanguages: List<LanguageOption> = emptyList(),
    val availableVoices: List<TtsVoiceDescriptor> = emptyList(),
    val engineSummary: String = "Initializing connected providers...",
    val isPreviewPlaying: Boolean = false,
    val previewingVoiceId: String? = null,
    val isRefreshing: Boolean = false,
    val providerErrorMessage: String? = null
)

/**
 * Pure deterministic merger combining on-device Android TTS capabilities with live cloud
 * backend provider capabilities (STT, Translation, Cloud TTS).
 */
object UniversalCatalogMerger {

    fun merge(
        deviceTts: DeviceTtsState,
        cloud: ProviderCapabilitiesResponse?,
        isRefreshing: Boolean = false,
        cloudError: String? = null
    ): UniversalProviderCatalog {
        val cloudLanguages = cloud?.languages.orEmpty().map { dto ->
            val code = dto.code.lowercase(Locale.US).substringBefore('-').substringBefore('_')
            val fallback = StudioCatalog.findLanguageByCode(code)
            LanguageOption(
                code = code,
                name = dto.name.ifBlank { fallback.name },
                nativeName = dto.nativeName.ifBlank { fallback.nativeName },
                region = dto.region.ifBlank { fallback.region },
                supportsStt = dto.supportsStt,
                supportsTranslation = dto.supportsTranslation,
                supportsTts = dto.supportsTts
            )
        }

        val cloudVoices = if (cloud?.ttsConnected == true) {
            cloud.voices.map { dto ->
                val normalizedLang = dto.languageCode.lowercase(Locale.US)
                    .substringBefore('-')
                    .substringBefore('_')
                val parsedGender = when (dto.gender?.trim()?.lowercase(Locale.US)) {
                    "male", "m" -> VoiceGender.MALE
                    "female", "f" -> VoiceGender.FEMALE
                    else -> null
                }
                TtsVoiceDescriptor(
                    id = dto.id,
                    displayName = dto.displayName,
                    gender = parsedGender,
                    languageCode = normalizedLang,
                    localeTag = dto.localeTag.ifBlank { normalizedLang },
                    timbre = dto.timbre,
                    recommendedFor = dto.recommendedFor,
                    providerName = dto.providerName.ifBlank { cloud.ttsProviderName },
                    supportsPreview = dto.supportsPreview,
                    supportsPitch = dto.supportsPitch,
                    supportsSpeed = dto.supportsSpeed,
                    supportsStyle = dto.supportsStyle,
                    isAvailableNow = true
                )
            }
        } else {
            emptyList()
        }

        // Merge Target Languages STRICTLY from connected providers (Cloud TTS + Installed Device TTS)
        val targetMap = linkedMapOf<String, LanguageOption>()
        if (cloud?.ttsConnected == true) {
            cloudLanguages.filter { it.supportsTts }.forEach { lang ->
                targetMap[lang.code] = lang
            }
            cloudVoices.forEach { voice ->
                if (!targetMap.containsKey(voice.languageCode)) {
                    targetMap[voice.languageCode] = StudioCatalog.findLanguageByCode(voice.languageCode)
                        .copy(supportsTts = true, supportsTranslation = cloud.translationConnected)
                }
            }
        }
        deviceTts.availableLanguages.forEach { deviceLang ->
            val existing = targetMap[deviceLang.code]
            targetMap[deviceLang.code] = if (existing != null) {
                existing.copy(supportsTts = true)
            } else {
                deviceLang.copy(supportsTts = true)
            }
        }
        val availableTargetLanguages = targetMap.values.sortedBy { it.name }

        // Merge Source Languages: connected Cloud STT/Translation languages when connected,
        // otherwise known studio + device languages (clearly preserving false STT/Translation flags).
        val sourceMap = linkedMapOf<String, LanguageOption>()
        val connectedCloudSources = cloudLanguages.filter { it.supportsStt || it.supportsTranslation }
        if (connectedCloudSources.isNotEmpty()) {
            connectedCloudSources.forEach { lang ->
                sourceMap[lang.code] = lang
            }
        } else {
            StudioCatalog.knownLanguages.forEach { lang ->
                sourceMap[lang.code] = lang
            }
            deviceTts.availableLanguages.forEach { devLang ->
                val existing = sourceMap[devLang.code]
                sourceMap[devLang.code] = existing?.copy(supportsTts = true) ?: devLang
            }
        }
        val availableSourceLanguages = sourceMap.values.sortedBy { it.name }

        // Merge Voices: Cloud TTS voices first (if connected), then installed Android System TTS voices
        val voiceMap = linkedMapOf<String, TtsVoiceDescriptor>()
        cloudVoices.forEach { voiceMap[it.id] = it }
        deviceTts.availableVoices.forEach { voice ->
            if (!voiceMap.containsKey(voice.id)) {
                voiceMap[voice.id] = voice
            }
        }
        val mergedVoices = voiceMap.values.toList()

        val ttsStatus = when {
            cloud?.ttsConnected == true -> ProviderConnectionStatus.CONNECTED_CLOUD
            deviceTts.status == ProviderConnectionStatus.CONNECTED_DEVICE -> ProviderConnectionStatus.CONNECTED_DEVICE
            else -> ProviderConnectionStatus.NOT_CONFIGURED
        }
        val sttStatus = if (cloud?.sttConnected == true) {
            ProviderConnectionStatus.CONNECTED_CLOUD
        } else {
            ProviderConnectionStatus.NOT_CONFIGURED
        }
        val translationStatus = if (cloud?.translationConnected == true) {
            ProviderConnectionStatus.CONNECTED_CLOUD
        } else {
            ProviderConnectionStatus.NOT_CONFIGURED
        }

        val engineSummary = when {
            cloud?.ttsConnected == true && deviceTts.status == ProviderConnectionStatus.CONNECTED_DEVICE ->
                "${cloud.ttsProviderName} + ${deviceTts.engineLabel}"
            cloud?.ttsConnected == true ->
                "${cloud.ttsProviderName} (${availableTargetLanguages.size} languages, ${mergedVoices.size} voices)"
            else -> deviceTts.engineLabel
        }

        val combinedError = cloudError ?: deviceTts.errorMessage

        val diarizationStatus = if (cloud?.supportsSpeakerDiarization == true) {
            ProviderConnectionStatus.CONNECTED_CLOUD
        } else {
            ProviderConnectionStatus.NOT_CONFIGURED
        }
        val refAudioStatus = if (cloud?.supportsReferenceAudioVoice == true) {
            ProviderConnectionStatus.CONNECTED_CLOUD
        } else {
            ProviderConnectionStatus.NOT_CONFIGURED
        }

        return UniversalProviderCatalog(
            providerStatus = PipelineProviderStatus(
                audioExtraction = ProviderConnectionStatus.CONNECTED_DEVICE,
                speechRecognition = sttStatus,
                sttProviderName = cloud?.sttProviderName?.ifBlank { "Not Connected" } ?: "Not Connected",
                translation = translationStatus,
                translationProviderName = cloud?.translationProviderName?.ifBlank { "Not Connected" } ?: "Not Connected",
                textToSpeech = ttsStatus,
                ttsProviderName = engineSummary,
                speakerDiarization = diarizationStatus,
                diarizationProviderName = cloud?.diarizationProviderName?.ifBlank { "Not Connected" } ?: "Not Connected",
                referenceAudioVoice = refAudioStatus,
                referenceAudioProviderName = cloud?.referenceAudioProviderName?.ifBlank { "Not Supported" } ?: "Not Supported",
                supportsSoftSubtitles = cloud?.supportsSoftSubtitles == true,
                supportsEmbeddedSubtitles = cloud?.supportsEmbeddedSubtitles == true,
                lipSync = if (cloud?.lipSyncConnected == true) {
                    ProviderConnectionStatus.CONNECTED_CLOUD
                } else {
                    ProviderConnectionStatus.NOT_CONFIGURED
                },
                lipSyncProviderName = cloud?.lipSyncProviderName?.ifBlank { "Not Connected" } ?: "Not Connected",
                ffmpegRendering = if (cloud?.ffmpegRenderingConnected == true) {
                    ProviderConnectionStatus.CONNECTED_CLOUD
                } else {
                    ProviderConnectionStatus.NOT_CONFIGURED
                },
                ffmpegProviderName = cloud?.ffmpegProviderName?.ifBlank { "FFmpeg Backend Not Connected" }
                    ?: "FFmpeg Backend Not Connected"
            ),
            availableSourceLanguages = availableSourceLanguages,
            availableTargetLanguages = availableTargetLanguages,
            availableVoices = mergedVoices,
            engineSummary = engineSummary,
            isPreviewPlaying = deviceTts.isPreviewPlaying,
            previewingVoiceId = deviceTts.previewingVoiceId,
            isRefreshing = isRefreshing,
            providerErrorMessage = combinedError
        )
    }
}

class ProviderCatalogRepository(
    private val deviceTtsVoiceProvider: DeviceTtsVoiceProvider,
    private val backendGateway: DubbingBackendGateway
) {
    private val cloudCapabilities = MutableStateFlow<ProviderCapabilitiesResponse?>(null)
    private val isRefreshing = MutableStateFlow(false)
    private val cloudError = MutableStateFlow<String?>(null)

    val catalogFlow: Flow<UniversalProviderCatalog> = combine(
        deviceTtsVoiceProvider.state,
        cloudCapabilities,
        isRefreshing,
        cloudError
    ) { deviceTts, cloud, refreshing, error ->
        UniversalCatalogMerger.merge(
            deviceTts = deviceTts,
            cloud = cloud,
            isRefreshing = refreshing,
            cloudError = error
        )
    }

    suspend fun refreshProviders() {
        isRefreshing.value = true
        deviceTtsVoiceProvider.refreshInstalledVoices()
        when (val result = backendGateway.fetchProviderCapabilities()) {
            is BackendResult.Success -> {
                cloudCapabilities.value = result.data
                cloudError.value = null
            }

            is BackendResult.NotConnected -> {
                cloudCapabilities.value = null
                // Keep cloudError null when simply unconfigured so on-device TTS isn't cluttered with a red error;
                // PipelineReadinessStrip and Start Dubbing clearly display missing cloud providers.
                cloudError.value = null
            }

            is BackendResult.ValidationError -> {
                cloudError.value = result.message
            }

            is BackendResult.Failure -> {
                cloudError.value = result.message
            }
        }
        isRefreshing.value = false
    }
}
