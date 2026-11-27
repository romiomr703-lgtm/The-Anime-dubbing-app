package com.example.backend.validation

import com.example.backend.BackendValidationLimits
import com.example.data.model.LanguageOption
import com.example.data.model.PipelineProviderStatus
import com.example.data.model.ProviderConnectionStatus
import com.example.data.model.StudioCatalog
import com.example.data.model.TtsVoiceDescriptor

data class DubbingValidationInput(
    val hasVideo: Boolean,
    val videoDurationSeconds: Long,
    val hasAudioTrack: Boolean,
    val autoDetectSource: Boolean,
    val sourceLanguageCode: String,
    val detectedSourceLanguageCode: String?,
    val targetLanguageCode: String,
    val selectedVoiceId: String?,
    val availableTargetLanguages: List<LanguageOption>,
    val availableVoicesForTarget: List<TtsVoiceDescriptor>,
    val originalAudioVolume: Float,
    val dubbedAudioVolume: Float,
    val providerStatus: PipelineProviderStatus
)

sealed interface DubbingValidationResult {
    data object ValidForPipelineSubmission : DubbingValidationResult
    data class ProviderConfigurationMissing(
        val missingProviders: List<String>,
        val summary: String
    ) : DubbingValidationResult

    data class InvalidConfiguration(
        val field: String,
        val message: String
    ) : DubbingValidationResult
}

/**
 * Validates Part 1 & Part 2 dubbing rules before any backend submission:
 * - Video duration <= 21,600s (6 hours exact)
 * - Presence of an audio track in the video
 * - Source & target language compatibility (blocks unsupported target languages & identical pairs)
 * - Selected voice availability in the active target language
 * - Real backend provider readiness (never pretends cloud STT/Translation/Dubbing is connected)
 */
object DubbingValidationEngine {

    fun validate(input: DubbingValidationInput): DubbingValidationResult {
        if (!input.hasVideo) {
            return DubbingValidationResult.InvalidConfiguration(
                field = "video",
                message = "Please import a video before starting dubbing."
            )
        }

        BackendValidationLimits.validateDurationSeconds(input.videoDurationSeconds)?.let { err ->
            return DubbingValidationResult.InvalidConfiguration(
                field = "duration",
                message = err
            )
        }

        if (!input.hasAudioTrack) {
            return DubbingValidationResult.InvalidConfiguration(
                field = "audio",
                message = "Selected video has no audio track. Speech recognition requires original video audio."
            )
        }

        if (input.availableTargetLanguages.isEmpty()) {
            return DubbingValidationResult.ProviderConfigurationMissing(
                missingProviders = listOf("Text-to-Speech (TTS)"),
                summary = "No supported target languages are available because no TTS provider or installed device TTS voices were detected."
            )
        }

        val targetSupported = input.availableTargetLanguages.any {
            it.code.equals(input.targetLanguageCode, ignoreCase = true)
        }
        if (!targetSupported) {
            val targetName = StudioCatalog.findLanguageByCode(input.targetLanguageCode).name
            return DubbingValidationResult.InvalidConfiguration(
                field = "target_language",
                message = "Target language \"$targetName\" is not supported by any connected TTS provider. Choose an available supported language."
            )
        }

        val effectiveSourceCode = if (input.autoDetectSource) {
            input.detectedSourceLanguageCode
        } else {
            input.sourceLanguageCode.takeIf { it != "auto" && it.isNotBlank() }
        }

        if (!input.autoDetectSource && effectiveSourceCode == null) {
            return DubbingValidationResult.InvalidConfiguration(
                field = "source_language",
                message = "Select a manual source language or enable Auto Detect Language."
            )
        }

        if (effectiveSourceCode != null &&
            effectiveSourceCode.equals(input.targetLanguageCode, ignoreCase = true)
        ) {
            val langName = StudioCatalog.findLanguageByCode(effectiveSourceCode).name
            return DubbingValidationResult.InvalidConfiguration(
                field = "language_pair",
                message = "Source language ($langName) and Target language ($langName) cannot be the same. Select a different target dubbing language."
            )
        }

        val voiceId = input.selectedVoiceId
        if (voiceId.isNullOrBlank()) {
            return DubbingValidationResult.InvalidConfiguration(
                field = "voice",
                message = "Select an available voice for the chosen target language before dubbing."
            )
        }

        val selectedVoice = input.availableVoicesForTarget.firstOrNull { it.id == voiceId }
        if (selectedVoice == null || !selectedVoice.isAvailableNow) {
            return DubbingValidationResult.InvalidConfiguration(
                field = "voice",
                message = "Selected voice \"$voiceId\" is not available for ${StudioCatalog.findLanguageByCode(input.targetLanguageCode).name}. Choose an available voice from the list."
            )
        }

        if (input.dubbedAudioVolume <= 0.01f) {
            return DubbingValidationResult.InvalidConfiguration(
                field = "dubbed_volume",
                message = "Dubbed audio volume is set to 0%. Increase dubbed audio volume so the dubbed voice is audible."
            )
        }

        // Verify real backend pipeline connections (Audio Extraction -> STT -> Translation -> TTS)
        val missing = mutableListOf<String>()
        if (input.providerStatus.speechRecognition != ProviderConnectionStatus.CONNECTED_CLOUD) {
            missing += "Speech Recognition (STT)"
        }
        if (input.providerStatus.translation != ProviderConnectionStatus.CONNECTED_CLOUD) {
            missing += "Translation Provider"
        }
        if (input.providerStatus.textToSpeech != ProviderConnectionStatus.CONNECTED_CLOUD) {
            missing += "Cloud TTS / Video Dubbing Render Server"
        }

        if (missing.isNotEmpty()) {
            return DubbingValidationResult.ProviderConfigurationMissing(
                missingProviders = missing,
                summary = "Missing provider connections or API credentials for: ${missing.joinToString(", ")}. Configure your backend pipeline to execute Audio Extraction → Speech Recognition → Translation → Text-to-Speech without simulated dubbing."
            )
        }

        return DubbingValidationResult.ValidForPipelineSubmission
    }
}
