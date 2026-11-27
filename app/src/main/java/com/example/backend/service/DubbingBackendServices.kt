package com.example.backend.service

import com.example.backend.AudioExtractionRequest
import com.example.backend.AudioExtractionResponse
import com.example.backend.AudioSyncRequest
import com.example.backend.AudioSyncResponse
import com.example.backend.BackendCapability
import com.example.backend.BackendConnectionState
import com.example.backend.BackendResult
import com.example.backend.BackendValidationLimits
import com.example.backend.ChunkUploadResponse
import com.example.backend.CreateDubbingJobRequest
import com.example.backend.CreateEpisodeRequest
import com.example.backend.CreateSeasonRequest
import com.example.backend.CreateSeriesRequest
import com.example.backend.DubbingJobStatusResponse
import com.example.backend.InitResumableUploadRequest
import com.example.backend.InitResumableUploadResponse
import com.example.backend.LanguageDetectionRequest
import com.example.backend.LanguageDetectionResponse
import com.example.backend.ProviderCapabilitiesResponse
import com.example.backend.RemoteEpisodeDto
import com.example.backend.RemoteSeasonDto
import com.example.backend.RemoteSeriesDto
import com.example.backend.RemoteStorageAssetDto
import com.example.backend.SaveCompletedVideoRequest
import com.example.backend.SignedDownloadResponse
import com.example.backend.SpeechToTextRequest
import com.example.backend.SpeechToTextResponse
import com.example.backend.TranslationRequest
import com.example.backend.TranslationResponse
import com.example.backend.TtsSynthesisRequest
import com.example.backend.TtsSynthesisResponse
import com.example.backend.UpdateEpisodeRequest
import com.example.backend.UpdateSeasonRequest
import com.example.backend.UpdateSeriesRequest
import com.example.backend.VideoRenderRequest
import com.example.backend.VideoRenderResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface ProviderCapabilitiesService {
    suspend fun fetchProviderCapabilities(): BackendResult<ProviderCapabilitiesResponse>
}

interface VideoUploadService {
    suspend fun initResumableUpload(
        request: InitResumableUploadRequest
    ): BackendResult<InitResumableUploadResponse>

    suspend fun getUploadSessionStatus(
        sessionId: String
    ): BackendResult<com.example.backend.UploadSessionStatusResponse>

    suspend fun uploadChunk(
        sessionId: String,
        chunkIndex: Int,
        contentRangeHeader: String,
        chunkBytes: ByteArray,
        chunkSha256: String? = null
    ): BackendResult<ChunkUploadResponse>

    suspend fun completeResumableUpload(
        sessionId: String,
        request: com.example.backend.CompleteUploadRequest
    ): BackendResult<com.example.backend.CompleteUploadResponse>

    suspend fun abortResumableUpload(
        sessionId: String
    ): BackendResult<com.example.backend.AbortUploadResponse>

    suspend fun getStorageQuota(): BackendResult<com.example.backend.StorageQuotaResponse>
}

interface AudioExtractionService {
    suspend fun extractAudioTrack(
        request: AudioExtractionRequest
    ): BackendResult<AudioExtractionResponse>
}

interface SpeechToTextService {
    suspend fun detectLanguage(
        request: LanguageDetectionRequest
    ): BackendResult<LanguageDetectionResponse>

    suspend fun transcribe(request: SpeechToTextRequest): BackendResult<SpeechToTextResponse>
}

interface TranslationService {
    suspend fun translate(request: TranslationRequest): BackendResult<TranslationResponse>
}

interface TextToSpeechService {
    suspend fun synthesize(request: TtsSynthesisRequest): BackendResult<TtsSynthesisResponse>
    suspend fun previewVoiceSample(voiceId: String, languageCode: String): BackendResult<String>
}

interface AudioSyncService {
    suspend fun synchronize(request: AudioSyncRequest): BackendResult<AudioSyncResponse>
}

interface VideoRenderService {
    suspend fun render(request: VideoRenderRequest): BackendResult<VideoRenderResponse>
}

interface JobStatusService {
    suspend fun createDubbingJob(
        request: CreateDubbingJobRequest
    ): BackendResult<DubbingJobStatusResponse>

    suspend fun listProcessingJobs(): BackendResult<List<DubbingJobStatusResponse>>

    suspend fun getJobStatus(jobId: String): BackendResult<DubbingJobStatusResponse>

    suspend fun retryJob(
        jobId: String,
        resumeFromLastCompletedStage: Boolean = true
    ): BackendResult<DubbingJobStatusResponse>

    suspend fun cancelJob(jobId: String): BackendResult<com.example.backend.CancelJobResponse>
}

interface PermanentStorageService {
    suspend fun syncLibrary(
        languageFilter: String? = null,
        statusFilter: String? = null,
        searchQuery: String? = null
    ): BackendResult<List<RemoteStorageAssetDto>>

    suspend fun saveCompletedVideo(
        request: SaveCompletedVideoRequest
    ): BackendResult<RemoteStorageAssetDto>

    suspend fun renameAsset(
        assetId: String,
        newTitle: String
    ): BackendResult<RemoteStorageAssetDto>

    suspend fun getDownloadUrl(assetId: String): BackendResult<SignedDownloadResponse>
    suspend fun deleteAsset(assetId: String): BackendResult<Unit>
}

interface SeriesCatalogService {
    suspend fun syncSeriesCatalog(query: String? = null): BackendResult<List<RemoteSeriesDto>>
    suspend fun createRemoteSeries(request: CreateSeriesRequest): BackendResult<RemoteSeriesDto>
    suspend fun updateRemoteSeries(seriesId: String, request: UpdateSeriesRequest): BackendResult<RemoteSeriesDto>
    suspend fun deleteRemoteSeries(seriesId: String): BackendResult<Unit>
    suspend fun createRemoteSeason(seriesId: String, request: CreateSeasonRequest): BackendResult<RemoteSeasonDto>
    suspend fun updateRemoteSeason(seasonId: String, request: UpdateSeasonRequest): BackendResult<RemoteSeasonDto>
    suspend fun deleteRemoteSeason(seasonId: String): BackendResult<Unit>
    suspend fun createRemoteEpisode(seasonId: String, request: CreateEpisodeRequest): BackendResult<RemoteEpisodeDto>
    suspend fun updateRemoteEpisode(episodeId: String, request: UpdateEpisodeRequest): BackendResult<RemoteEpisodeDto>
    suspend fun deleteRemoteEpisode(episodeId: String): BackendResult<Unit>
}

interface CharacterVoiceProfileService {
    suspend fun syncCharacterVoiceProfiles(seriesId: String? = null): BackendResult<List<com.example.backend.RemoteCharacterVoiceProfileDto>>
    suspend fun createRemoteCharacterVoiceProfile(request: com.example.backend.CreateCharacterVoiceProfileRequest): BackendResult<com.example.backend.RemoteCharacterVoiceProfileDto>
    suspend fun updateRemoteCharacterVoiceProfile(
        profileId: String,
        request: com.example.backend.UpdateCharacterVoiceProfileRequest
    ): BackendResult<com.example.backend.RemoteCharacterVoiceProfileDto>
    suspend fun deleteRemoteCharacterVoiceProfile(profileId: String): BackendResult<Unit>
}

interface EpisodeVoiceMatchingService {
    suspend fun detectEpisodeSpeakers(
        request: com.example.backend.SpeakerDiarizationRequest
    ): BackendResult<com.example.backend.SpeakerDiarizationResponse>

    suspend fun fetchEpisodeVoiceMatching(
        episodeId: String
    ): BackendResult<com.example.backend.RemoteEpisodeVoiceMatchingDto>

    suspend fun saveEpisodeVoiceMatching(
        episodeId: String,
        request: com.example.backend.SaveEpisodeVoiceMatchingRequest
    ): BackendResult<com.example.backend.RemoteEpisodeVoiceMatchingDto>
}

interface SubtitleBackendService {
    suspend fun fetchEpisodeSubtitles(
        episodeId: String
    ): BackendResult<com.example.backend.RemoteEpisodeSubtitlesDto>

    suspend fun saveEpisodeSubtitles(
        episodeId: String,
        request: com.example.backend.SaveEpisodeSubtitlesRequest
    ): BackendResult<com.example.backend.RemoteEpisodeSubtitlesDto>
}

interface LipSyncService {
    suspend fun analyzeLipSync(
        request: com.example.backend.LipSyncAnalyzeRequest
    ): BackendResult<com.example.backend.LipSyncAnalyzeResponse>
}

interface AudioSyncPersistenceService {
    suspend fun fetchAudioSyncMetadata(
        projectKey: String
    ): BackendResult<com.example.backend.RemoteAudioSyncMetadataDto>

    suspend fun saveAudioSyncMetadata(
        projectKey: String,
        request: com.example.backend.SaveAudioSyncMetadataRequest
    ): BackendResult<com.example.backend.RemoteAudioSyncMetadataDto>
}

interface VideoStreamingService {
    suspend fun getStreamingSession(
        assetId: String
    ): BackendResult<com.example.backend.StreamingSessionResponse>
}

interface PlaybackProgressService {
    suspend fun fetchPlaybackProgress(
        mediaKey: String
    ): BackendResult<com.example.backend.RemotePlaybackProgressDto>

    suspend fun savePlaybackProgress(
        mediaKey: String,
        request: com.example.backend.SavePlaybackProgressRequest
    ): BackendResult<com.example.backend.RemotePlaybackProgressDto>
}

/**
 * Unified orchestrator facade consumed by repositories and ViewModels.
 * Swap [UnconfiguredDubbingBackend] with a Retrofit-backed implementation in Stage 2+
 * without changing any UI or ViewModel code.
 */
interface DubbingBackendGateway :
    ProviderCapabilitiesService,
    VideoUploadService,
    AudioExtractionService,
    SpeechToTextService,
    TranslationService,
    TextToSpeechService,
    AudioSyncService,
    VideoRenderService,
    JobStatusService,
    PermanentStorageService,
    SeriesCatalogService,
    CharacterVoiceProfileService,
    EpisodeVoiceMatchingService,
    SubtitleBackendService,
    LipSyncService,
    AudioSyncPersistenceService,
    VideoStreamingService,
    PlaybackProgressService {
    val connectionState: StateFlow<BackendConnectionState>
    val capabilities: List<BackendCapability>
}

/**
 * Honest Stage 1 implementation: enforces real backend-contract validation (including the exact
 * 21,600-second / 6-hour duration ceiling), never invents credentials, never fabricates AI or
 * upload progress, and returns explicit [BackendResult.NotConnected] diagnostics for unconnected APIs.
 */
class UnconfiguredDubbingBackend : DubbingBackendGateway {

    private val _connectionState = MutableStateFlow<BackendConnectionState>(
        BackendConnectionState.NotConfigured
    )
    override val connectionState: StateFlow<BackendConnectionState> =
        _connectionState.asStateFlow()

    override val capabilities: List<BackendCapability> = BackendCapability.entries

    private fun notConnected(capability: BackendCapability): BackendResult.NotConnected =
        BackendResult.NotConnected(
            capability = capability,
            title = "${capability.displayName} Not Connected",
            detail = "${capability.description} Connect your backend server and provider credentials (${capability.stageTag}) to activate this step. No simulated output or fake upload was generated."
        )

    override suspend fun fetchProviderCapabilities(): BackendResult<ProviderCapabilitiesResponse> =
        BackendResult.NotConnected(
            capability = BackendCapability.SPEECH_TO_TEXT,
            title = "Cloud Dubbing Backend Not Connected",
            detail = "No backend server URL is configured for Speech Recognition, Translation, or Cloud TTS providers. On-device Audio Extraction and Android System TTS voice preview remain active."
        )

    override suspend fun initResumableUpload(
        request: InitResumableUploadRequest
    ): BackendResult<InitResumableUploadResponse> {
        BackendValidationLimits.validateUploadRequest(request)?.let { error ->
            return BackendResult.ValidationError(error)
        }
        return notConnected(BackendCapability.RESUMABLE_CHUNK_UPLOAD)
    }

    override suspend fun getUploadSessionStatus(
        sessionId: String
    ): BackendResult<com.example.backend.UploadSessionStatusResponse> {
        if (sessionId.isBlank()) {
            return BackendResult.ValidationError("Upload session ID is required.")
        }
        return notConnected(BackendCapability.RESUMABLE_CHUNK_UPLOAD)
    }

    override suspend fun uploadChunk(
        sessionId: String,
        chunkIndex: Int,
        contentRangeHeader: String,
        chunkBytes: ByteArray,
        chunkSha256: String?
    ): BackendResult<ChunkUploadResponse> {
        if (sessionId.isBlank() || chunkIndex < 0 || chunkBytes.isEmpty()) {
            return BackendResult.ValidationError("Invalid resumable chunk payload.")
        }
        return notConnected(BackendCapability.RESUMABLE_CHUNK_UPLOAD)
    }

    override suspend fun completeResumableUpload(
        sessionId: String,
        request: com.example.backend.CompleteUploadRequest
    ): BackendResult<com.example.backend.CompleteUploadResponse> {
        if (sessionId.isBlank() || request.totalChunks <= 0 || request.totalBytes <= 0L) {
            return BackendResult.ValidationError("Valid session ID, chunk count, and byte size are required to complete upload.")
        }
        return notConnected(BackendCapability.RESUMABLE_CHUNK_UPLOAD)
    }

    override suspend fun abortResumableUpload(
        sessionId: String
    ): BackendResult<com.example.backend.AbortUploadResponse> {
        if (sessionId.isBlank()) {
            return BackendResult.ValidationError("Upload session ID is required to abort.")
        }
        return notConnected(BackendCapability.RESUMABLE_CHUNK_UPLOAD)
    }

    override suspend fun getStorageQuota(): BackendResult<com.example.backend.StorageQuotaResponse> =
        notConnected(BackendCapability.PERMANENT_STORAGE)

    override suspend fun listProcessingJobs(): BackendResult<List<DubbingJobStatusResponse>> =
        notConnected(BackendCapability.JOB_STATUS)

    override suspend fun extractAudioTrack(
        request: AudioExtractionRequest
    ): BackendResult<AudioExtractionResponse> =
        notConnected(BackendCapability.AUDIO_EXTRACTION)

    override suspend fun detectLanguage(
        request: LanguageDetectionRequest
    ): BackendResult<LanguageDetectionResponse> =
        BackendResult.NotConnected(
            capability = BackendCapability.SPEECH_TO_TEXT,
            title = "Speech Recognition Provider Not Connected",
            detail = "Audio stream verified on-device (${request.audioMimeType}, ${request.sampleRateHz} Hz, ${request.channelCount} ch), but no Speech-to-Text API credentials or server endpoint are configured to detect spoken language. Configure your STT provider or select the source language manually."
        )

    override suspend fun transcribe(
        request: SpeechToTextRequest
    ): BackendResult<SpeechToTextResponse> =
        notConnected(BackendCapability.SPEECH_TO_TEXT)

    override suspend fun translate(
        request: TranslationRequest
    ): BackendResult<TranslationResponse> =
        notConnected(BackendCapability.TRANSLATION)

    override suspend fun synthesize(
        request: TtsSynthesisRequest
    ): BackendResult<TtsSynthesisResponse> =
        notConnected(BackendCapability.TEXT_TO_SPEECH)

    override suspend fun previewVoiceSample(
        voiceId: String,
        languageCode: String
    ): BackendResult<String> =
        notConnected(BackendCapability.TEXT_TO_SPEECH)

    override suspend fun synchronize(
        request: AudioSyncRequest
    ): BackendResult<AudioSyncResponse> =
        notConnected(BackendCapability.AUDIO_SYNCHRONIZATION)

    override suspend fun render(
        request: VideoRenderRequest
    ): BackendResult<VideoRenderResponse> =
        notConnected(BackendCapability.VIDEO_RENDERING)

    override suspend fun createDubbingJob(
        request: CreateDubbingJobRequest
    ): BackendResult<DubbingJobStatusResponse> {
        BackendValidationLimits.validateDurationSeconds(request.durationSeconds)?.let { error ->
            return BackendResult.ValidationError(error)
        }
        return notConnected(BackendCapability.JOB_STATUS)
    }

    override suspend fun getJobStatus(jobId: String): BackendResult<DubbingJobStatusResponse> =
        notConnected(BackendCapability.JOB_STATUS)

    override suspend fun syncLibrary(
        languageFilter: String?,
        statusFilter: String?,
        searchQuery: String?
    ): BackendResult<List<RemoteStorageAssetDto>> =
        notConnected(BackendCapability.PERMANENT_STORAGE)

    override suspend fun saveCompletedVideo(
        request: SaveCompletedVideoRequest
    ): BackendResult<RemoteStorageAssetDto> {
        BackendValidationLimits.validateDurationSeconds(request.durationSeconds)?.let { error ->
            return BackendResult.ValidationError(error)
        }
        if (request.title.isBlank()) {
            return BackendResult.ValidationError("Video title cannot be empty.")
        }
        if (request.storageUrl.isBlank()) {
            return BackendResult.ValidationError("Video cannot be marked completed until its permanent storage URL is confirmed.")
        }
        return notConnected(BackendCapability.PERMANENT_STORAGE)
    }

    override suspend fun renameAsset(
        assetId: String,
        newTitle: String
    ): BackendResult<RemoteStorageAssetDto> {
        if (assetId.isBlank()) {
            return BackendResult.ValidationError("Missing remote asset ID for rename.")
        }
        if (newTitle.trim().isBlank()) {
            return BackendResult.ValidationError("New video title cannot be empty.")
        }
        return notConnected(BackendCapability.PERMANENT_STORAGE)
    }

    override suspend fun getDownloadUrl(assetId: String): BackendResult<SignedDownloadResponse> =
        notConnected(BackendCapability.DOWNLOAD)

    override suspend fun deleteAsset(assetId: String): BackendResult<Unit> =
        notConnected(BackendCapability.PERMANENT_STORAGE)

    override suspend fun syncSeriesCatalog(query: String?): BackendResult<List<RemoteSeriesDto>> =
        notConnected(BackendCapability.PERMANENT_STORAGE)

    override suspend fun createRemoteSeries(request: CreateSeriesRequest): BackendResult<RemoteSeriesDto> {
        if (request.title.trim().isBlank()) return BackendResult.ValidationError("Series title cannot be empty.")
        return notConnected(BackendCapability.PERMANENT_STORAGE)
    }

    override suspend fun updateRemoteSeries(
        seriesId: String,
        request: UpdateSeriesRequest
    ): BackendResult<RemoteSeriesDto> {
        if (request.title.trim().isBlank()) return BackendResult.ValidationError("Series title cannot be empty.")
        return notConnected(BackendCapability.PERMANENT_STORAGE)
    }

    override suspend fun deleteRemoteSeries(seriesId: String): BackendResult<Unit> =
        notConnected(BackendCapability.PERMANENT_STORAGE)

    override suspend fun createRemoteSeason(
        seriesId: String,
        request: CreateSeasonRequest
    ): BackendResult<RemoteSeasonDto> {
        if (request.seasonNumber <= 0) return BackendResult.ValidationError("Season number must be positive.")
        return notConnected(BackendCapability.PERMANENT_STORAGE)
    }

    override suspend fun updateRemoteSeason(
        seasonId: String,
        request: UpdateSeasonRequest
    ): BackendResult<RemoteSeasonDto> {
        if (request.title.trim().isBlank()) return BackendResult.ValidationError("Season title cannot be empty.")
        return notConnected(BackendCapability.PERMANENT_STORAGE)
    }

    override suspend fun deleteRemoteSeason(seasonId: String): BackendResult<Unit> =
        notConnected(BackendCapability.PERMANENT_STORAGE)

    override suspend fun createRemoteEpisode(
        seasonId: String,
        request: CreateEpisodeRequest
    ): BackendResult<RemoteEpisodeDto> {
        if (request.episodeNumber <= 0) return BackendResult.ValidationError("Episode number must be positive.")
        BackendValidationLimits.validateDurationSeconds(request.durationSeconds)?.let {
            return BackendResult.ValidationError(it)
        }
        return notConnected(BackendCapability.PERMANENT_STORAGE)
    }

    override suspend fun updateRemoteEpisode(
        episodeId: String,
        request: UpdateEpisodeRequest
    ): BackendResult<RemoteEpisodeDto> {
        if (request.title.trim().isBlank()) return BackendResult.ValidationError("Episode title cannot be empty.")
        return notConnected(BackendCapability.PERMANENT_STORAGE)
    }

    override suspend fun deleteRemoteEpisode(episodeId: String): BackendResult<Unit> =
        notConnected(BackendCapability.PERMANENT_STORAGE)

    override suspend fun syncCharacterVoiceProfiles(
        seriesId: String?
    ): BackendResult<List<com.example.backend.RemoteCharacterVoiceProfileDto>> =
        notConnected(BackendCapability.PERMANENT_STORAGE)

    override suspend fun createRemoteCharacterVoiceProfile(
        request: com.example.backend.CreateCharacterVoiceProfileRequest
    ): BackendResult<com.example.backend.RemoteCharacterVoiceProfileDto> {
        if (request.characterName.trim().isBlank()) {
            return BackendResult.ValidationError("Character name cannot be empty.")
        }
        if (request.voiceId.trim().isBlank()) {
            return BackendResult.ValidationError("A supported TTS voice ID is required.")
        }
        return notConnected(BackendCapability.PERMANENT_STORAGE)
    }

    override suspend fun updateRemoteCharacterVoiceProfile(
        profileId: String,
        request: com.example.backend.UpdateCharacterVoiceProfileRequest
    ): BackendResult<com.example.backend.RemoteCharacterVoiceProfileDto> {
        if (request.characterName.trim().isBlank()) {
            return BackendResult.ValidationError("Character name cannot be empty.")
        }
        if (request.voiceId.trim().isBlank()) {
            return BackendResult.ValidationError("A supported TTS voice ID is required.")
        }
        return notConnected(BackendCapability.PERMANENT_STORAGE)
    }

    override suspend fun deleteRemoteCharacterVoiceProfile(profileId: String): BackendResult<Unit> =
        notConnected(BackendCapability.PERMANENT_STORAGE)

    override suspend fun detectEpisodeSpeakers(
        request: com.example.backend.SpeakerDiarizationRequest
    ): BackendResult<com.example.backend.SpeakerDiarizationResponse> {
        BackendValidationLimits.validateDurationSeconds(request.durationSeconds)?.let { err ->
            return BackendResult.ValidationError(err)
        }
        return BackendResult.NotConnected(
            capability = BackendCapability.SPEECH_TO_TEXT,
            title = "Speaker Diarization Provider Not Connected",
            detail = "Audio stream verified on-device (${request.audioMimeType}, ${request.sampleRateHz} Hz, ${request.channelCount} ch), but no cloud speaker-diarization provider is connected. Connect a diarization-capable STT backend or add speaker slots manually. No fake speakers were generated."
        )
    }

    override suspend fun fetchEpisodeVoiceMatching(
        episodeId: String
    ): BackendResult<com.example.backend.RemoteEpisodeVoiceMatchingDto> =
        notConnected(BackendCapability.PERMANENT_STORAGE)

    override suspend fun saveEpisodeVoiceMatching(
        episodeId: String,
        request: com.example.backend.SaveEpisodeVoiceMatchingRequest
    ): BackendResult<com.example.backend.RemoteEpisodeVoiceMatchingDto> {
        if (request.referenceEpisodeId.isBlank()) {
            return BackendResult.ValidationError("Reference episode ID is required.")
        }
        if (request.assignments.isEmpty()) {
            return BackendResult.ValidationError("At least one speaker-to-character assignment is required.")
        }
        return notConnected(BackendCapability.PERMANENT_STORAGE)
    }

    override suspend fun fetchEpisodeSubtitles(
        episodeId: String
    ): BackendResult<com.example.backend.RemoteEpisodeSubtitlesDto> =
        notConnected(BackendCapability.PERMANENT_STORAGE)

    override suspend fun saveEpisodeSubtitles(
        episodeId: String,
        request: com.example.backend.SaveEpisodeSubtitlesRequest
    ): BackendResult<com.example.backend.RemoteEpisodeSubtitlesDto> {
        if (episodeId.isBlank()) {
            return BackendResult.ValidationError("Episode ID is required to persist subtitles.")
        }
        for (cue in request.cues) {
            if (cue.startMs < 0L || cue.endMs <= cue.startMs) {
                return BackendResult.ValidationError("Invalid subtitle timestamps in cue #${cue.index}.")
            }
            if (cue.text.isBlank()) {
                return BackendResult.ValidationError("Subtitle cue #${cue.index} text cannot be blank.")
            }
        }
        return notConnected(BackendCapability.PERMANENT_STORAGE)
    }

    override suspend fun retryJob(
        jobId: String,
        resumeFromLastCompletedStage: Boolean
    ): BackendResult<DubbingJobStatusResponse> {
        if (jobId.isBlank()) return BackendResult.ValidationError("Job ID is required to retry.")
        return notConnected(BackendCapability.JOB_STATUS)
    }

    override suspend fun cancelJob(jobId: String): BackendResult<com.example.backend.CancelJobResponse> {
        if (jobId.isBlank()) return BackendResult.ValidationError("Job ID is required to cancel.")
        return notConnected(BackendCapability.JOB_STATUS)
    }

    override suspend fun analyzeLipSync(
        request: com.example.backend.LipSyncAnalyzeRequest
    ): BackendResult<com.example.backend.LipSyncAnalyzeResponse> {
        BackendValidationLimits.validateDurationSeconds(request.videoDurationSeconds)?.let { err ->
            return BackendResult.ValidationError(err)
        }
        return BackendResult.NotConnected(
            capability = BackendCapability.VIDEO_RENDERING,
            title = "Lip-Sync Provider Not Connected",
            detail = "No cloud lip-sync provider is configured on the backend server. Original video frames will be preserved untouched without claiming lip synchronization."
        )
    }

    override suspend fun fetchAudioSyncMetadata(
        projectKey: String
    ): BackendResult<com.example.backend.RemoteAudioSyncMetadataDto> =
        notConnected(BackendCapability.PERMANENT_STORAGE)

    override suspend fun saveAudioSyncMetadata(
        projectKey: String,
        request: com.example.backend.SaveAudioSyncMetadataRequest
    ): BackendResult<com.example.backend.RemoteAudioSyncMetadataDto> {
        if (projectKey.isBlank()) {
            return BackendResult.ValidationError("Project key is required to save synchronization metadata.")
        }
        BackendValidationLimits.validateDurationSeconds(request.videoDurationSeconds)?.let { err ->
            return BackendResult.ValidationError(err)
        }
        return notConnected(BackendCapability.PERMANENT_STORAGE)
    }

    override suspend fun getStreamingSession(
        assetId: String
    ): BackendResult<com.example.backend.StreamingSessionResponse> {
        if (assetId.isBlank()) {
            return BackendResult.ValidationError("Asset ID is required to open an authenticated video stream.")
        }
        return BackendResult.NotConnected(
            capability = BackendCapability.PERMANENT_STORAGE,
            title = "Cloud Video Streaming Endpoint Not Connected",
            detail = "No backend streaming server URL is configured for HTTP byte-range streaming of asset \"$assetId\". Local device videos continue playing directly via Android MediaPlayer."
        )
    }

    override suspend fun fetchPlaybackProgress(
        mediaKey: String
    ): BackendResult<com.example.backend.RemotePlaybackProgressDto> {
        if (mediaKey.isBlank()) return BackendResult.ValidationError("Media key is required.")
        return notConnected(BackendCapability.PERMANENT_STORAGE)
    }

    override suspend fun savePlaybackProgress(
        mediaKey: String,
        request: com.example.backend.SavePlaybackProgressRequest
    ): BackendResult<com.example.backend.RemotePlaybackProgressDto> {
        if (mediaKey.isBlank()) return BackendResult.ValidationError("Media key is required.")
        if (request.positionMs < 0L || request.durationMs < 0L) {
            return BackendResult.ValidationError("Playback timestamps cannot be negative.")
        }
        return notConnected(BackendCapability.PERMANENT_STORAGE)
    }
}
