package com.example.data.voices

import com.example.backend.SpeakerVoiceAssignmentDto
import com.example.data.local.CharacterVoiceProfileEntity
import com.example.data.local.SeriesWithSeasons
import com.example.data.model.ProviderConnectionStatus
import com.example.data.repository.UniversalProviderCatalog
import com.example.data.series.SeriesValidationEngine

data class ReferenceEpisodeOption(
    val episodeId: Long,
    val remoteEpisodeId: String?,
    val seriesId: Long,
    val seriesTitle: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val originalLanguageCode: String,
    val dubbedLanguageCode: String,
    val hasCompletedDubbedVideo: Boolean,
    val dubbedAudioSourceUri: String?,
    val savedCharacterCount: Int
) {
    val displayLabel: String
        get() = "S$seasonNumber EP $episodeNumber — $title"
}

data class EpisodeSpeakerRow(
    val speakerId: String,
    val speakerLabel: String,
    val isFromDiarization: Boolean = false,
    val segmentCount: Int = 0,
    val speakingSeconds: Long = 0L,
    val assignedProfileId: Long? = null
)

sealed interface SpeakerDiarizationState {
    data object Idle : SpeakerDiarizationState
    data object Detecting : SpeakerDiarizationState
    data class Detected(val providerName: String, val speakerCount: Int) : SpeakerDiarizationState
    data class Unavailable(val message: String) : SpeakerDiarizationState
    data class Error(val message: String) : SpeakerDiarizationState
}

data class EpisodeVoiceMatchingValidationInput(
    val enabled: Boolean,
    val referenceEpisode: ReferenceEpisodeOption?,
    val availableProfiles: List<CharacterVoiceProfileEntity>,
    val speakerRows: List<EpisodeSpeakerRow>,
    val targetLanguageCode: String,
    val assignmentsConfirmed: Boolean,
    val requireConfirmation: Boolean,
    val useReferenceAudio: Boolean,
    val referenceAudioSourceUri: String?,
    val referenceAudioRightsConfirmed: Boolean,
    val providerCatalog: UniversalProviderCatalog
)

sealed interface EpisodeVoiceMatchingValidationResult {
    data object Disabled : EpisodeVoiceMatchingValidationResult
    data class Valid(val resolvedAssignments: List<SpeakerVoiceAssignmentDto>) : EpisodeVoiceMatchingValidationResult
    data class Invalid(val message: String) : EpisodeVoiceMatchingValidationResult
}

/**
 * Pure deterministic engine for Part 6: "Use Previous Episode Voice Profiles".
 * Enforces:
 * - Reference episode existence check.
 * - Saved character profile existence check.
 * - No assumption that speaker order matches across episodes (every speaker must be explicitly assigned).
 * - Exact reuse of saved Part 5 TTS Voice ID & settings (never randomly swaps voices).
 * - Strict verification of provider availability and authorized reference-audio capability.
 */
object EpisodeVoiceMatchingEngine {

    fun eligibleReferenceEpisodes(
        allSeries: List<SeriesWithSeasons>,
        currentEpisodeId: Long?,
        currentSeriesId: Long?,
        allProfiles: List<CharacterVoiceProfileEntity>
    ): List<ReferenceEpisodeOption> {
        val options = mutableListOf<ReferenceEpisodeOption>()
        for (seriesBlock in allSeries) {
            val seriesProfileCount = allProfiles.count { it.seriesId == seriesBlock.series.id }
            for (seasonBlock in seriesBlock.seasons) {
                for (ep in seasonBlock.episodes) {
                    if (currentEpisodeId != null && ep.id == currentEpisodeId) continue
                    val dubbedReady = SeriesValidationEngine.hasPlayableDubbedVideo(ep)
                    val dubbedSource = SeriesValidationEngine.resolvePlayableDubbedSource(ep)
                    options.add(
                        ReferenceEpisodeOption(
                            episodeId = ep.id,
                            remoteEpisodeId = ep.remoteEpisodeId,
                            seriesId = seriesBlock.series.id,
                            seriesTitle = seriesBlock.series.title,
                            seasonNumber = seasonBlock.season.seasonNumber,
                            episodeNumber = ep.episodeNumber,
                            title = ep.title,
                            originalLanguageCode = ep.sourceLanguageCode,
                            dubbedLanguageCode = ep.targetLanguageCode,
                            hasCompletedDubbedVideo = dubbedReady,
                            dubbedAudioSourceUri = dubbedSource,
                            savedCharacterCount = seriesProfileCount
                        )
                    )
                }
            }
        }
        return options.sortedWith(
            compareByDescending<ReferenceEpisodeOption> { currentSeriesId != null && it.seriesId == currentSeriesId }
                .thenByDescending { it.hasCompletedDubbedVideo }
                .thenByDescending { it.savedCharacterCount > 0 }
                .thenBy { it.seasonNumber }
                .thenBy { it.episodeNumber }
        )
    }

    fun candidateProfilesForReference(
        referenceEpisode: ReferenceEpisodeOption?,
        allProfiles: List<CharacterVoiceProfileEntity>,
        targetLanguageCode: String
    ): List<CharacterVoiceProfileEntity> {
        if (referenceEpisode == null) return allProfiles
        val sameSeries = allProfiles.filter { it.seriesId == referenceEpisode.seriesId }
        val others = allProfiles.filter { it.seriesId != referenceEpisode.seriesId }
        val ordered = sameSeries + others
        return ordered.sortedWith(
            compareByDescending<CharacterVoiceProfileEntity> { it.seriesId == referenceEpisode.seriesId }
                .thenByDescending { it.languageCode.equals(targetLanguageCode, ignoreCase = true) }
                .thenBy { it.characterName.lowercase() }
        )
    }

    fun validate(input: EpisodeVoiceMatchingValidationInput): EpisodeVoiceMatchingValidationResult {
        if (!input.enabled) return EpisodeVoiceMatchingValidationResult.Disabled

        val reference = input.referenceEpisode
            ?: return EpisodeVoiceMatchingValidationResult.Invalid(
                "Select a valid previous reference episode before using previous episode voice profiles."
            )

        if (input.availableProfiles.isEmpty()) {
            return EpisodeVoiceMatchingValidationResult.Invalid(
                "No saved Character Voice Profiles exist yet. Create and save character profiles (Part 5) before matching voices from ${reference.displayLabel}."
            )
        }

        if (input.speakerRows.isEmpty()) {
            return EpisodeVoiceMatchingValidationResult.Invalid(
                "No speakers are listed for this episode yet. Run Detect Speakers with a connected diarization provider or add speaker slots manually."
            )
        }

        val unassigned = input.speakerRows.filter { it.assignedProfileId == null }
        if (unassigned.isNotEmpty()) {
            val names = unassigned.joinToString(", ") { it.speakerLabel }
            return EpisodeVoiceMatchingValidationResult.Invalid(
                "Assign a saved character profile to every speaker before continuing. Unassigned: $names."
            )
        }

        val resolvedDtos = mutableListOf<SpeakerVoiceAssignmentDto>()
        for (row in input.speakerRows) {
            val profile = input.availableProfiles.firstOrNull { it.id == row.assignedProfileId }
                ?: return EpisodeVoiceMatchingValidationResult.Invalid(
                    "Assigned character for ${row.speakerLabel} no longer exists. Re-assign this speaker."
                )

            // Strict Part 5 + Part 6 check: provider voice MUST be available; never replace silently!
            when (val availability = CharacterVoiceValidationEngine.resolveVoiceAvailability(profile, input.providerCatalog)) {
                is VoiceAvailabilityStatus.Unavailable -> {
                    return EpisodeVoiceMatchingValidationResult.Invalid(
                        "${row.speakerLabel} → ${profile.characterName}: ${availability.reason}"
                    )
                }

                is VoiceAvailabilityStatus.Available -> {
                    resolvedDtos.add(
                        SpeakerVoiceAssignmentDto(
                            speakerLabel = row.speakerLabel,
                            characterProfileId = profile.remoteProfileId ?: "local_profile_${profile.id}",
                            characterName = profile.characterName,
                            providerName = profile.providerName.ifBlank { availability.descriptor.providerName },
                            voiceId = profile.ttsVoiceId,
                            voiceName = profile.voiceName.ifBlank { availability.descriptor.displayName },
                            targetLanguageCode = profile.languageCode,
                            pitch = profile.pitch,
                            speed = profile.speed,
                            voiceStyle = if (profile.supportsStyle) profile.voiceStyle else null
                        )
                    )
                }
            }
        }

        if (input.useReferenceAudio) {
            val supportsRefAudio = input.providerCatalog.providerStatus.referenceAudioVoice ==
                ProviderConnectionStatus.CONNECTED_CLOUD
            if (!supportsRefAudio) {
                return EpisodeVoiceMatchingValidationResult.Invalid(
                    "Reference-audio voice generation is not supported by the currently connected TTS provider. Disable Reference Audio to reuse the saved Part 5 TTS Voice IDs instead."
                )
            }
            if (input.referenceAudioSourceUri.isNullOrBlank()) {
                return EpisodeVoiceMatchingValidationResult.Invalid(
                    "Select a voice sample from ${reference.displayLabel} to use authorized reference-audio generation."
                )
            }
            if (!input.referenceAudioRightsConfirmed) {
                return EpisodeVoiceMatchingValidationResult.Invalid(
                    "Confirm that you hold appropriate rights and authorization before using reference-audio voice generation."
                )
            }
        }

        if (input.requireConfirmation && !input.assignmentsConfirmed) {
            return EpisodeVoiceMatchingValidationResult.Invalid(
                "Tap \"Confirm Voice Assignments\" to lock speaker-to-character voice mappings before starting dubbing."
            )
        }

        return EpisodeVoiceMatchingValidationResult.Valid(resolvedDtos)
    }
}
