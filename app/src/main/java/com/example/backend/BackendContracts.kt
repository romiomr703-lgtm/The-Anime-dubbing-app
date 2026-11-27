package com.example.backend

import com.squareup.moshi.JsonClass

/**
 * Authoritative video duration & upload limits shared across frontend validation
 * and backend request validation (exact 6-hour / 21,600-second ceiling).
 */
object BackendValidationLimits {
    const val MAX_VIDEO_DURATION_SECONDS: Long = 21_600L // Exactly 6 hours
    const val MIN_CHUNK_SIZE_BYTES: Long = 1L * 1024L * 1024L // 1 MB
    const val MAX_CHUNK_SIZE_BYTES: Long = 128L * 1024L * 1024L // 128 MB

    fun validateDurationSeconds(durationSeconds: Long): String? {
        return when {
            durationSeconds < 0L -> "Invalid video duration detected."
            durationSeconds > MAX_VIDEO_DURATION_SECONDS ->
                "Video duration (${durationSeconds}s) exceeds the maximum allowed limit of $MAX_VIDEO_DURATION_SECONDS seconds (6 hours)."
            else -> null
        }
    }

    fun validateUploadRequest(request: InitResumableUploadRequest): String? {
        validateDurationSeconds(request.durationSeconds)?.let { return it }
        if (request.fileName.isBlank()) return "Video filename cannot be empty."
        if (request.fileSizeBytes <= 0L) {
            return "Unable to determine video file size. Re-select the video before uploading."
        }
        if (request.chunkSizeBytes !in MIN_CHUNK_SIZE_BYTES..MAX_CHUNK_SIZE_BYTES) {
            return "Resumable chunk size must be between 1 MB and 128 MB."
        }
        if (!request.mimeType.startsWith("video/", ignoreCase = true)) {
            return "Unsupported MIME type (${request.mimeType}). Only video MIME types are accepted."
        }
        return null
    }
}

enum class BackendCapability(
    val displayName: String,
    val stageTag: String,
    val description: String
) {
    VIDEO_UPLOAD(
        displayName = "Video Upload",
        stageTag = "Stage 2",
        description = "Direct upload of local media assets to cloud ingest storage."
    ),
    RESUMABLE_CHUNK_UPLOAD(
        displayName = "Resumable Chunk Upload",
        stageTag = "Stage 3",
        description = "Multi-part resumable uploads supporting up to 6-hour (21,600s) videos."
    ),
    AUDIO_EXTRACTION(
        displayName = "Audio Extraction",
        stageTag = "Stage 4A",
        description = "Demuxes embedded audio track from video for speech recognition and BGM separation."
    ),
    SPEECH_TO_TEXT(
        displayName = "Speech-to-Text (STT)",
        stageTag = "Stage 4",
        description = "Time-aligned dialogue transcription with automatic spoken language detection."
    ),
    TRANSLATION(
        displayName = "Neural Translation",
        stageTag = "Stage 5",
        description = "Context-aware any-to-any script & subtitle translation."
    ),
    TEXT_TO_SPEECH(
        displayName = "Text-to-Speech (TTS)",
        stageTag = "Stage 6",
        description = "Expressive neural voice synthesis with character pitch, speed & style."
    ),
    AUDIO_SYNCHRONIZATION(
        displayName = "Audio Synchronization",
        stageTag = "Stage 7",
        description = "Frame-accurate lip/timing alignment and BGM/SFX stem preservation."
    ),
    VIDEO_RENDERING(
        displayName = "Video Rendering",
        stageTag = "Stage 8",
        description = "Cloud muxing and final dubbed video encoding."
    ),
    JOB_STATUS(
        displayName = "Job Status Pipeline",
        stageTag = "Stage 9",
        description = "Real-time job queue telemetry, webhooks, and retry orchestration."
    ),
    PERMANENT_STORAGE(
        displayName = "Permanent Video Storage",
        stageTag = "Stage 10",
        description = "Durable cloud library storage for original and dubbed masters."
    ),
    DOWNLOAD(
        displayName = "Signed Media Download",
        stageTag = "Stage 11",
        description = "Resumable signed download URLs for dubbed videos and subtitle tracks."
    )
}

sealed interface BackendConnectionState {
    data object NotConfigured : BackendConnectionState
    data class Disconnected(val reason: String) : BackendConnectionState
    data class Connected(val endpointLabel: String) : BackendConnectionState
}

sealed interface BackendResult<out T> {
    data class Success<T>(val data: T) : BackendResult<T>
    data class NotConnected(
        val capability: BackendCapability,
        val title: String,
        val detail: String
    ) : BackendResult<Nothing>

    data class ValidationError(val message: String) : BackendResult<Nothing>
    data class Failure(val message: String) : BackendResult<Nothing>
}

// Strongly-typed Backend API DTOs (Moshi codegen ready for Stage 2+)

@JsonClass(generateAdapter = true)
data class InitResumableUploadRequest(
    val fileName: String,
    val fileSizeBytes: Long,
    val durationSeconds: Long,
    val chunkSizeBytes: Long,
    val mimeType: String = "video/mp4",
    val maxAllowedDurationSeconds: Long = BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS
)

@JsonClass(generateAdapter = true)
data class InitResumableUploadResponse(
    val uploadSessionId: String,
    val totalChunks: Int,
    val expiresAtEpochMs: Long
)

@JsonClass(generateAdapter = true)
data class ChunkUploadResponse(
    val uploadSessionId: String,
    val chunkIndex: Int,
    val receivedBytes: Long,
    val complete: Boolean,
    val verifiedSha256: String? = null
)

@JsonClass(generateAdapter = true)
data class UploadSessionStatusResponse(
    val uploadSessionId: String,
    val totalChunks: Int,
    val uploadedChunkIndices: List<Int> = emptyList(),
    val receivedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val status: String = "UPLOADING",
    val expiresAtEpochMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class CompleteUploadRequest(
    val totalChunks: Int,
    val totalBytes: Long,
    val chunkChecksums: Map<String, String> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class CompleteUploadResponse(
    val uploadSessionId: String,
    val assetId: String,
    val verified: Boolean,
    val storageUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class AbortUploadResponse(
    val uploadSessionId: String,
    val aborted: Boolean,
    val tempChunksCleaned: Boolean = true
)

@JsonClass(generateAdapter = true)
data class StorageQuotaResponse(
    val availableBytes: Long,
    val usedBytes: Long = 0L,
    val maxFileSizeBytes: Long? = null,
    val maxDurationSeconds: Long = BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS
)

@JsonClass(generateAdapter = true)
data class CreateDubbingJobRequest(
    val assetId: String,
    val durationSeconds: Long,
    val sourceLanguageCode: String,
    val autoDetectSourceLanguage: Boolean,
    val targetLanguageCode: String,
    val voiceGender: String,
    val ttsVoiceId: String,
    val pitch: Float,
    val speed: Float,
    val voiceStyle: String,
    val originalAudioVolume: Float = 0.25f,
    val dubbedAudioVolume: Float = 1.0f,
    val subtitlePreference: String = "TARGET_ONLY",
    val preserveOriginalBgm: Boolean,
    val sampleRateHz: Int,
    val bitrateKbps: Int,
    val seriesId: String? = null,
    val episodeId: String? = null,
    val referenceEpisodeId: String? = null,
    val usePreviousEpisodeVoiceProfiles: Boolean = false,
    val useReferenceAudio: Boolean = false,
    val referenceAudioAssetId: String? = null,
    val characterProfileId: String? = null,
    val speakerAssignments: List<SpeakerVoiceAssignmentDto> = emptyList(),
    val maxAllowedDurationSeconds: Long = BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS
)

@JsonClass(generateAdapter = true)
data class DubbingJobStatusResponse(
    val jobId: String,
    val status: String,
    val currentStage: String,
    val progressPercent: Int,
    val outputAssetId: String? = null,
    val errorMessage: String? = null
)

@JsonClass(generateAdapter = true)
data class AudioExtractionRequest(
    val assetId: String,
    val targetSampleRateHz: Int = 16_000,
    val monoChannel: Boolean = true
)

@JsonClass(generateAdapter = true)
data class AudioExtractionResponse(
    val audioTrackId: String,
    val codecMimeType: String,
    val sampleRateHz: Int,
    val channelCount: Int,
    val durationSeconds: Long
)

@JsonClass(generateAdapter = true)
data class LanguageDetectionRequest(
    val assetId: String,
    val audioTrackId: String? = null,
    val audioMimeType: String,
    val sampleRateHz: Int,
    val channelCount: Int,
    val durationSeconds: Long
)

@JsonClass(generateAdapter = true)
data class LanguageDetectionResponse(
    val detectedLanguageCode: String,
    val confidence: Float,
    val providerName: String
)

@JsonClass(generateAdapter = true)
data class SubtitleSegmentDto(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String
)

@JsonClass(generateAdapter = true)
data class SpeechToTextRequest(
    val assetId: String,
    val sourceLanguageCode: String,
    val autoDetect: Boolean
)

@JsonClass(generateAdapter = true)
data class SpeechToTextResponse(
    val transcriptId: String,
    val detectedLanguageCode: String,
    val segmentCount: Int,
    val providerName: String = "",
    val segments: List<SubtitleSegmentDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TranslationRequest(
    val transcriptId: String,
    val sourceLanguageCode: String,
    val targetLanguageCode: String,
    val segments: List<SubtitleSegmentDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TranslationResponse(
    val translationId: String,
    val targetLanguageCode: String,
    val segmentCount: Int,
    val providerName: String = "",
    val segments: List<SubtitleSegmentDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TtsSynthesisRequest(
    val translationId: String,
    val voiceId: String,
    val pitch: Float,
    val speed: Float,
    val style: String
)

@JsonClass(generateAdapter = true)
data class TtsSynthesisResponse(
    val synthesizedTrackId: String,
    val durationSeconds: Long
)

@JsonClass(generateAdapter = true)
data class DialogueSyncSegmentDto(
    val segmentId: String,
    val index: Int,
    val originalStartMs: Long,
    val originalEndMs: Long,
    val generatedAudioDurationMs: Long = 0L,
    val adjustedStartMs: Long = originalStartMs,
    val adjustedEndMs: Long = originalEndMs,
    val appliedSpeedFactor: Float = 1.0f,
    val speakerId: String = "speaker_1",
    val speakerLabel: String = "Speaker 1",
    val characterId: String? = null,
    val characterName: String = "",
    val originalText: String = "",
    val translatedText: String = "",
    val syncStatus: String = "PENDING_TTS_DURATION",
    val flagReason: String? = null,
    val isSplitChild: Boolean = false,
    val sceneBoundaryMs: Long? = null
)

@JsonClass(generateAdapter = true)
data class AudioMixConfigDto(
    val originalDialogueVolume: Float = 0.0f,
    val dubbedVoiceVolume: Float = 1.0f,
    val backgroundMusicVolume: Float = 0.85f,
    val soundEffectsVolume: Float = 0.90f,
    val preserveBackgroundAudio: Boolean = true,
    val suppressOriginalDialogueWhenDubbing: Boolean = true,
    val speakerVolumes: Map<String, Float> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class LipSyncConfigDto(
    val enabled: Boolean = false,
    val sceneBoundarySensitivity: Float = 0.65f,
    val preserveOriginalVideoWhenUnavailable: Boolean = true
)

@JsonClass(generateAdapter = true)
data class AudioSyncRequest(
    val assetId: String,
    val synthesizedTrackId: String,
    val preserveOriginalBgm: Boolean,
    val videoDurationSeconds: Long = 0L,
    val minSafeSpeed: Float = 0.85f,
    val maxSafeSpeed: Float = 1.28f,
    val mixConfig: AudioMixConfigDto = AudioMixConfigDto(),
    val lipSyncConfig: LipSyncConfigDto = LipSyncConfigDto(),
    val segments: List<DialogueSyncSegmentDto> = emptyList(),
    val ffmpegFilterGraph: String = ""
)

@JsonClass(generateAdapter = true)
data class AudioSyncResponse(
    val syncedAudioTrackId: String,
    val offsetCorrectionMs: Int,
    val adjustedSegments: List<DialogueSyncSegmentDto> = emptyList(),
    val flaggedSegmentCount: Int = 0,
    val ffmpegFilterGraph: String = "",
    val lipSyncApplied: Boolean = false,
    val lipSyncStatusMessage: String? = null
)

@JsonClass(generateAdapter = true)
data class VideoRenderRequest(
    val assetId: String,
    val syncedAudioTrackId: String,
    val sampleRateHz: Int,
    val bitrateKbps: Int,
    val subtitleTrackId: String? = null,
    val subtitleRenderMode: String? = null,
    val syncSessionId: String? = null,
    val audioMixConfig: AudioMixConfigDto? = null,
    val lipSyncConfig: LipSyncConfigDto? = null,
    val preserveResolutionAndAspectRatio: Boolean = true,
    val maintainVideoDuration: Boolean = true,
    val outputFormat: String = "mp4",
    val ffmpegFilterGraph: String? = null,
    val saveToMyLibrary: Boolean = true
)

@JsonClass(generateAdapter = true)
data class VideoRenderResponse(
    val renderJobId: String,
    val outputAssetId: String,
    val outputStorageUrl: String? = null,
    val outputDownloadUrl: String? = null,
    val ffmpegEngineVersion: String? = null,
    val status: String = "RENDERING"
)

@JsonClass(generateAdapter = true)
data class RemoteStorageAssetDto(
    val assetId: String,
    val title: String,
    val durationSeconds: Long,
    val sourceLanguageCode: String,
    val targetLanguageCode: String,
    val storageUrl: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long = createdAtEpochMs,
    val thumbnailUrl: String? = null,
    val fileSizeBytes: Long = 0L,
    val status: String = "COMPLETED",
    val storageProvider: String = "Cloud Object Storage",
    val isSavedPermanently: Boolean = true,
    val ownerUserId: String? = null
)

@JsonClass(generateAdapter = true)
data class SaveCompletedVideoRequest(
    val title: String,
    val durationSeconds: Long,
    val sourceLanguageCode: String,
    val targetLanguageCode: String,
    val storageUrl: String,
    val thumbnailUrl: String? = null,
    val fileSizeBytes: Long = 0L,
    val jobId: String? = null
)

@JsonClass(generateAdapter = true)
data class RenameStoredAssetRequest(
    val title: String
)

@JsonClass(generateAdapter = true)
data class SignedDownloadResponse(
    val assetId: String,
    val downloadUrl: String,
    val expiresAtEpochMs: Long,
    val fileName: String? = null,
    val mimeType: String = "video/mp4",
    val fileSizeBytes: Long = 0L
)

@JsonClass(generateAdapter = true)
data class ProviderLanguageDto(
    val code: String,
    val name: String,
    val nativeName: String = "",
    val region: String = "Global",
    val supportsStt: Boolean = false,
    val supportsTranslation: Boolean = false,
    val supportsTts: Boolean = false
)

@JsonClass(generateAdapter = true)
data class ProviderVoiceDto(
    val id: String,
    val displayName: String,
    val languageCode: String,
    val localeTag: String = "",
    val gender: String? = null,
    val providerName: String = "Cloud TTS",
    val timbre: String = "Neural Voice",
    val recommendedFor: String = "Universal Dubbing",
    val supportsPreview: Boolean = false,
    val supportsPitch: Boolean = true,
    val supportsSpeed: Boolean = true,
    val supportsStyle: Boolean = true
)

@JsonClass(generateAdapter = true)
data class ProviderCapabilitiesResponse(
    val sttConnected: Boolean = false,
    val sttProviderName: String = "Not Connected",
    val translationConnected: Boolean = false,
    val translationProviderName: String = "Not Connected",
    val ttsConnected: Boolean = false,
    val ttsProviderName: String = "Not Connected",
    val supportsSpeakerDiarization: Boolean = false,
    val diarizationProviderName: String = "Not Connected",
    val supportsReferenceAudioVoice: Boolean = false,
    val referenceAudioProviderName: String = "Not Supported",
    val supportsSoftSubtitles: Boolean = false,
    val supportsEmbeddedSubtitles: Boolean = false,
    val lipSyncConnected: Boolean = false,
    val lipSyncProviderName: String = "Not Connected",
    val ffmpegRenderingConnected: Boolean = false,
    val ffmpegProviderName: String = "FFmpeg Backend Not Connected",
    val languages: List<ProviderLanguageDto> = emptyList(),
    val voices: List<ProviderVoiceDto> = emptyList()
)

// Part 4: Persistent Series -> Season -> Episode -> Original Video -> Dubbed Video DTOs

@JsonClass(generateAdapter = true)
data class RemoteEpisodeDto(
    val episodeId: String,
    val seasonId: String,
    val episodeNumber: Int,
    val title: String,
    val description: String = "",
    val sourceLanguageCode: String = "ja",
    val targetLanguageCode: String = "en",
    val durationSeconds: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val originalAssetId: String? = null,
    val originalStorageUrl: String? = null,
    val dubbedAssetId: String? = null,
    val dubbedStorageUrl: String? = null,
    val dubbedThumbnailUrl: String? = null,
    val dubbedSavedPermanently: Boolean = false,
    val dubbingStatus: String = "LOCAL_IMPORTED",
    val jobId: String? = null,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = createdAtEpochMs
)

@JsonClass(generateAdapter = true)
data class RemoteSeasonDto(
    val seasonId: String,
    val seriesId: String,
    val seasonNumber: Int,
    val title: String,
    val episodes: List<RemoteEpisodeDto> = emptyList(),
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = createdAtEpochMs
)

@JsonClass(generateAdapter = true)
data class RemoteSeriesDto(
    val seriesId: String,
    val title: String,
    val description: String = "",
    val posterUrl: String? = null,
    val defaultSourceLanguage: String = "ja",
    val defaultTargetLanguage: String = "en",
    val seasons: List<RemoteSeasonDto> = emptyList(),
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = createdAtEpochMs
)

@JsonClass(generateAdapter = true)
data class CreateSeriesRequest(
    val title: String,
    val description: String = "",
    val posterUrl: String? = null,
    val defaultSourceLanguage: String = "ja",
    val defaultTargetLanguage: String = "en"
)

@JsonClass(generateAdapter = true)
data class UpdateSeriesRequest(
    val title: String,
    val description: String = "",
    val posterUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class CreateSeasonRequest(
    val seasonNumber: Int,
    val title: String
)

@JsonClass(generateAdapter = true)
data class UpdateSeasonRequest(
    val title: String
)

@JsonClass(generateAdapter = true)
data class CreateEpisodeRequest(
    val episodeNumber: Int,
    val title: String,
    val description: String = "",
    val sourceLanguageCode: String = "ja",
    val targetLanguageCode: String = "en",
    val durationSeconds: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val originalAssetId: String? = null,
    val originalStorageUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class UpdateEpisodeRequest(
    val seasonId: String? = null,
    val episodeNumber: Int,
    val title: String,
    val description: String = "",
    val sourceLanguageCode: String = "ja",
    val targetLanguageCode: String = "en",
    val originalAssetId: String? = null,
    val originalStorageUrl: String? = null,
    val dubbedAssetId: String? = null,
    val dubbedStorageUrl: String? = null,
    val dubbingStatus: String? = null
)

// Part 5: Persistent Character Voice Profile & Series Speaker Assignment DTOs

@JsonClass(generateAdapter = true)
data class SpeakerVoiceAssignmentDto(
    val speakerLabel: String,
    val characterProfileId: String,
    val characterName: String,
    val providerName: String,
    val voiceId: String,
    val voiceName: String,
    val targetLanguageCode: String,
    val pitch: Float = 1.0f,
    val speed: Float = 1.0f,
    val voiceStyle: String? = null
)

@JsonClass(generateAdapter = true)
data class RemoteCharacterVoiceProfileDto(
    val characterId: String,
    val seriesId: String? = null,
    val seriesTitle: String = "",
    val characterName: String,
    val avatarUrl: String? = null,
    val providerName: String,
    val voiceId: String,
    val voiceName: String = "",
    val gender: String = "",
    val targetLanguageCode: String = "en",
    val pitch: Float = 1.0f,
    val speed: Float = 1.0f,
    val voiceStyle: String? = null,
    val supportsPitch: Boolean = true,
    val supportsSpeed: Boolean = true,
    val supportsStyle: Boolean = false,
    val extraSettingsJson: String = "",
    val assignedSpeakerLabel: String = "",
    val notes: String = "",
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = createdAtEpochMs
)

@JsonClass(generateAdapter = true)
data class CreateCharacterVoiceProfileRequest(
    val seriesId: String? = null,
    val seriesTitle: String = "",
    val characterName: String,
    val avatarUrl: String? = null,
    val providerName: String,
    val voiceId: String,
    val voiceName: String = "",
    val gender: String = "",
    val targetLanguageCode: String = "en",
    val pitch: Float = 1.0f,
    val speed: Float = 1.0f,
    val voiceStyle: String? = null,
    val supportsPitch: Boolean = true,
    val supportsSpeed: Boolean = true,
    val supportsStyle: Boolean = false,
    val extraSettingsJson: String = "",
    val assignedSpeakerLabel: String = "",
    val notes: String = ""
)

@JsonClass(generateAdapter = true)
data class UpdateCharacterVoiceProfileRequest(
    val seriesId: String? = null,
    val seriesTitle: String = "",
    val characterName: String,
    val avatarUrl: String? = null,
    val providerName: String,
    val voiceId: String,
    val voiceName: String = "",
    val gender: String = "",
    val targetLanguageCode: String = "en",
    val pitch: Float = 1.0f,
    val speed: Float = 1.0f,
    val voiceStyle: String? = null,
    val supportsPitch: Boolean = true,
    val supportsSpeed: Boolean = true,
    val supportsStyle: Boolean = false,
    val extraSettingsJson: String = "",
    val assignedSpeakerLabel: String = "",
    val notes: String = ""
)

// Part 6: Speaker Diarization & Episode Voice Matching DTOs

@JsonClass(generateAdapter = true)
data class SpeakerDiarizationRequest(
    val assetId: String,
    val audioMimeType: String,
    val sampleRateHz: Int,
    val channelCount: Int,
    val durationSeconds: Long,
    val expectedLanguageCode: String = "auto"
)

@JsonClass(generateAdapter = true)
data class DetectedSpeakerDto(
    val speakerId: String,
    val displayLabel: String,
    val segmentCount: Int = 0,
    val speakingSeconds: Long = 0L,
    val sampleStartMs: Long = 0L,
    val sampleEndMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class SpeakerDiarizationResponse(
    val assetId: String,
    val providerName: String,
    val speakers: List<DetectedSpeakerDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SaveEpisodeVoiceMatchingRequest(
    val currentEpisodeId: String,
    val referenceEpisodeId: String,
    val targetLanguageCode: String,
    val useReferenceAudio: Boolean = false,
    val referenceAudioAssetId: String? = null,
    val assignments: List<SpeakerVoiceAssignmentDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class RemoteEpisodeVoiceMatchingDto(
    val matchingId: String,
    val currentEpisodeId: String,
    val referenceEpisodeId: String,
    val targetLanguageCode: String,
    val useReferenceAudio: Boolean = false,
    val referenceAudioAssetId: String? = null,
    val assignments: List<SpeakerVoiceAssignmentDto> = emptyList(),
    val updatedAtEpochMs: Long = 0L
)

// Part 7: Persistent Episode Subtitles DTOs

@JsonClass(generateAdapter = true)
data class PersistedSubtitleCueDto(
    val trackType: String, // ORIGINAL or TRANSLATED
    val languageCode: String,
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String
)

@JsonClass(generateAdapter = true)
data class SaveEpisodeSubtitlesRequest(
    val episodeId: String,
    val sourceLanguageCode: String,
    val targetLanguageCode: String,
    val displayMode: String,
    val renderMode: String,
    val cues: List<PersistedSubtitleCueDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class RemoteEpisodeSubtitlesDto(
    val trackId: String,
    val episodeId: String,
    val sourceLanguageCode: String,
    val targetLanguageCode: String,
    val displayMode: String = "BOTH_LANGUAGES",
    val renderMode: String = "SOFT_SUBTITLES",
    val cues: List<PersistedSubtitleCueDto> = emptyList(),
    val updatedAtEpochMs: Long = 0L
)

// Part 8 & 9: Lip-Sync Analysis, Persistent Sync Metadata, and Real Job Retry/Cancel DTOs

@JsonClass(generateAdapter = true)
data class LipSyncAnalyzeRequest(
    val assetId: String,
    val videoDurationSeconds: Long,
    val sceneBoundarySensitivity: Float = 0.65f,
    val segments: List<DialogueSyncSegmentDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class LipSyncAnalyzeResponse(
    val providerName: String,
    val lipSyncSupported: Boolean,
    val sceneBoundaryTimestampsMs: List<Long> = emptyList(),
    val message: String = ""
)

@JsonClass(generateAdapter = true)
data class SaveAudioSyncMetadataRequest(
    val projectKey: String,
    val videoDurationSeconds: Long,
    val minSafeSpeed: Float = 0.85f,
    val maxSafeSpeed: Float = 1.28f,
    val mixConfig: AudioMixConfigDto = AudioMixConfigDto(),
    val lipSyncConfig: LipSyncConfigDto = LipSyncConfigDto(),
    val segments: List<DialogueSyncSegmentDto> = emptyList(),
    val ffmpegFilterGraph: String = ""
)

@JsonClass(generateAdapter = true)
data class RemoteAudioSyncMetadataDto(
    val syncSessionId: String,
    val projectKey: String,
    val mixConfig: AudioMixConfigDto = AudioMixConfigDto(),
    val lipSyncConfig: LipSyncConfigDto = LipSyncConfigDto(),
    val segments: List<DialogueSyncSegmentDto> = emptyList(),
    val ffmpegFilterGraph: String = "",
    val updatedAtEpochMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class RetryJobRequest(
    val resumeFromLastCompletedStage: Boolean = true
)

@JsonClass(generateAdapter = true)
data class CancelJobResponse(
    val jobId: String,
    val status: String,
    val preservedCompletedOutputs: Boolean = true
)

// Part 10: Authenticated HTTP Range Streaming & Persistent Playback Progress DTOs

@JsonClass(generateAdapter = true)
data class RemoteAudioTrackDto(
    val trackId: String,
    val languageCode: String,
    val label: String,
    val streamUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class RemoteSubtitleTrackDto(
    val trackId: String,
    val languageCode: String,
    val trackType: String, // ORIGINAL or TRANSLATED
    val label: String,
    val downloadUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class StreamingSessionResponse(
    val assetId: String,
    val streamUrl: String,
    val supportsByteRange: Boolean = true,
    val contentLengthBytes: Long = 0L,
    val durationSeconds: Long = 0L,
    val mimeType: String = "video/mp4",
    val accessToken: String? = null,
    val expiresAtEpochMs: Long? = null,
    val audioTracks: List<RemoteAudioTrackDto> = emptyList(),
    val subtitleTracks: List<RemoteSubtitleTrackDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SavePlaybackProgressRequest(
    val assetId: String? = null,
    val positionMs: Long,
    val durationMs: Long,
    val audioVersion: String = "ORIGINAL",
    val playbackSpeed: Float = 1.0f
)

@JsonClass(generateAdapter = true)
data class RemotePlaybackProgressDto(
    val mediaKey: String,
    val assetId: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val audioVersion: String = "ORIGINAL",
    val playbackSpeed: Float = 1.0f,
    val updatedAtEpochMs: Long = 0L
)



