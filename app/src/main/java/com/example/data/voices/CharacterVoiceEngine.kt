package com.example.data.voices

import com.example.data.local.CharacterVoiceProfileEntity
import com.example.data.model.StudioCatalog
import com.example.data.model.TtsVoiceDescriptor
import com.example.data.repository.UniversalProviderCatalog
import java.util.Locale

data class ValidatedCharacterProfileInput(
    val characterName: String,
    val providerName: String,
    val ttsVoiceId: String,
    val voiceName: String,
    val languageCode: String,
    val pitch: Float,
    val speed: Float,
    val assignedSpeakerLabel: String,
    val notes: String
)

data class SupportedVoiceControls(
    val supportsPitch: Boolean,
    val supportsSpeed: Boolean,
    val supportsStyle: Boolean,
    val supportsPreview: Boolean
)

sealed interface VoiceAvailabilityStatus {
    data class Available(val descriptor: TtsVoiceDescriptor) : VoiceAvailabilityStatus
    data class Unavailable(val reason: String) : VoiceAvailabilityStatus
}

/**
 * Pure validation & voice-integrity guardrails for Part 5 Character Voice Profiles.
 * Enforces strict preservation of saved provider Voice IDs (never silently swaps voices).
 */
object CharacterVoiceValidationEngine {

    const val MAX_CHARACTER_NAME_LENGTH: Int = 80
    const val MAX_SPEAKER_LABEL_LENGTH: Int = 40
    const val MAX_NOTES_LENGTH: Int = 300
    const val MIN_PITCH: Float = 0.5f
    const val MAX_PITCH: Float = 2.0f
    const val MIN_SPEED: Float = 0.5f
    const val MAX_SPEED: Float = 2.0f

    val standardSpeakerSlots: List<String> = listOf(
        "Speaker 1",
        "Speaker 2",
        "Speaker 3",
        "Speaker 4",
        "Narrator"
    )

    fun validateInput(
        characterName: String,
        providerName: String,
        ttsVoiceId: String,
        voiceName: String,
        languageCode: String,
        pitch: Float,
        speed: Float,
        assignedSpeakerLabel: String,
        notes: String
    ): Result<ValidatedCharacterProfileInput> {
        val cleanName = characterName.trim().replace(Regex("\\s+"), " ")
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Character name cannot be empty."))
        }
        if (cleanName.length > MAX_CHARACTER_NAME_LENGTH) {
            return Result.failure(
                IllegalArgumentException("Character name cannot exceed $MAX_CHARACTER_NAME_LENGTH characters.")
            )
        }
        val cleanVoiceId = ttsVoiceId.trim()
        if (cleanVoiceId.isBlank()) {
            return Result.failure(
                IllegalArgumentException("Select a supported AI TTS voice before saving this character profile.")
            )
        }
        val cleanLang = languageCode.trim().lowercase(Locale.US)
        if (cleanLang.isBlank() || cleanLang == "auto") {
            return Result.failure(IllegalArgumentException("Select a valid target language for this character."))
        }
        if (pitch !in MIN_PITCH..MAX_PITCH) {
            return Result.failure(IllegalArgumentException("Pitch must be between $MIN_PITCH and $MAX_PITCH."))
        }
        if (speed !in MIN_SPEED..MAX_SPEED) {
            return Result.failure(IllegalArgumentException("Speed must be between $MIN_SPEED and $MAX_SPEED."))
        }

        val cleanProvider = providerName.trim().ifBlank { "Connected TTS Provider" }
        val cleanVoiceName = voiceName.trim().ifBlank { cleanVoiceId }
        val cleanSpeaker = assignedSpeakerLabel.trim().replace(Regex("\\s+"), " ")
            .take(MAX_SPEAKER_LABEL_LENGTH)
        val cleanNotes = notes.trim().take(MAX_NOTES_LENGTH)

        return Result.success(
            ValidatedCharacterProfileInput(
                characterName = cleanName,
                providerName = cleanProvider,
                ttsVoiceId = cleanVoiceId,
                voiceName = cleanVoiceName,
                languageCode = cleanLang,
                pitch = pitch,
                speed = speed,
                assignedSpeakerLabel = cleanSpeaker,
                notes = cleanNotes
            )
        )
    }

    /**
     * Checks strictly whether a saved character's exact provider Voice ID is available in the
     * currently connected TTS catalog. Never substitutes a random or fallback voice silently.
     */
    fun resolveVoiceAvailability(
        profile: CharacterVoiceProfileEntity,
        catalog: UniversalProviderCatalog
    ): VoiceAvailabilityStatus {
        val match = catalog.availableVoices.firstOrNull { voice ->
            voice.id == profile.ttsVoiceId && voice.isAvailableNow
        }
        if (match != null) {
            return VoiceAvailabilityStatus.Available(match)
        }

        val displayVoice = profile.voiceName.ifBlank { profile.ttsVoiceId }
        val providerLabel = profile.providerName.ifBlank { "saved TTS provider" }
        return VoiceAvailabilityStatus.Unavailable(
            reason = "Saved voice \"$displayVoice\" (ID: ${profile.ttsVoiceId}) from $providerLabel is currently unavailable. Reconnect the provider or edit \"${profile.characterName}\" to pick a new voice. The saved voice was NOT replaced silently."
        )
    }

    /**
     * Exposes ONLY voice settings genuinely supported by the selected connected TTS voice.
     */
    fun supportedControlsFor(voice: TtsVoiceDescriptor?): SupportedVoiceControls {
        if (voice == null) {
            return SupportedVoiceControls(
                supportsPitch = false,
                supportsSpeed = false,
                supportsStyle = false,
                supportsPreview = false
            )
        }
        return SupportedVoiceControls(
            supportsPitch = voice.supportsPitch,
            supportsSpeed = voice.supportsSpeed,
            supportsStyle = voice.supportsStyle,
            supportsPreview = voice.supportsPreview
        )
    }
}

/**
 * Deterministic organization & series-consistency helpers for Character Voice Profiles.
 */
object SeriesVoiceCastEngine {

    const val FILTER_UNLINKED_SERIES_ID: Long = -1L

    fun filterProfiles(
        profiles: List<CharacterVoiceProfileEntity>,
        selectedSeriesId: Long?,
        searchQuery: String
    ): List<CharacterVoiceProfileEntity> {
        val bySeries = when (selectedSeriesId) {
            null -> profiles
            FILTER_UNLINKED_SERIES_ID -> profiles.filter { it.seriesId == null }
            else -> profiles.filter { it.seriesId == selectedSeriesId }
        }
        val q = searchQuery.trim().lowercase(Locale.US)
        if (q.isEmpty()) return bySeries

        return bySeries.filter { p ->
            val langName = StudioCatalog.findLanguageByCode(p.languageCode).name.lowercase(Locale.US)
            p.characterName.lowercase(Locale.US).contains(q) ||
                p.voiceName.lowercase(Locale.US).contains(q) ||
                p.ttsVoiceId.lowercase(Locale.US).contains(q) ||
                p.providerName.lowercase(Locale.US).contains(q) ||
                p.seriesTag.lowercase(Locale.US).contains(q) ||
                p.assignedSpeakerLabel.lowercase(Locale.US).contains(q) ||
                langName.contains(q)
        }
    }

    /**
     * Returns all saved character profiles linked to a series in a stable deterministic order
     * so every episode in that series reuses the exact same character-to-voice bindings.
     */
    fun profilesForSeries(
        profiles: List<CharacterVoiceProfileEntity>,
        seriesId: Long
    ): List<CharacterVoiceProfileEntity> =
        profiles
            .filter { it.seriesId == seriesId }
            .sortedWith(
                compareBy<CharacterVoiceProfileEntity> { it.assignedSpeakerLabel.isBlank() }
                    .thenBy { it.assignedSpeakerLabel.lowercase(Locale.US) }
                    .thenBy { it.characterName.lowercase(Locale.US) }
            )

    /**
     * Builds the default Speaker Label -> Character Profile map for an episode of a series.
     */
    fun defaultSpeakerAssignmentsForSeries(
        profiles: List<CharacterVoiceProfileEntity>,
        seriesId: Long
    ): Map<String, CharacterVoiceProfileEntity> {
        val result = linkedMapOf<String, CharacterVoiceProfileEntity>()
        profilesForSeries(profiles, seriesId).forEach { profile ->
            val speaker = profile.assignedSpeakerLabel.trim()
            if (speaker.isNotEmpty() && !result.containsKey(speaker)) {
                result[speaker] = profile
            }
        }
        return result
    }
}
