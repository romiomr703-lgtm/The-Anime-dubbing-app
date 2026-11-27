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
import com.example.backend.RenameStoredAssetRequest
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
import com.example.backend.api.DubbingPipelineApi
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Production Retrofit implementation of [DubbingBackendGateway].
 * Activated automatically when a valid backend endpoint URL is provided via build/runtime config.
 * Enforces exact 21,600-second (6-hour) duration and payload validation before sending requests,
 * keeps provider API keys strictly server-side, and never simulates translation or dubbing on error.
 */
class RetrofitDubbingBackend(
    baseUrl: String,
    private val authTokenProvider: () -> String? = { null }
) : DubbingBackendGateway {

    private val normalizedBaseUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val builder = chain.request().newBuilder()
                .header("X-Private-Scope", "user")
            val token = authTokenProvider()?.trim()
            if (!token.isNullOrEmpty()) {
                builder.header("Authorization", "Bearer $token")
            }
            chain.proceed(builder.build())
        }
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val api: DubbingPipelineApi = Retrofit.Builder()
        .baseUrl(normalizedBaseUrl)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(DubbingPipelineApi::class.java)

    private val _connectionState = MutableStateFlow<BackendConnectionState>(
        BackendConnectionState.Connected(normalizedBaseUrl)
    )
    override val connectionState: StateFlow<BackendConnectionState> = _connectionState.asStateFlow()

    override val capabilities: List<BackendCapability> = BackendCapability.entries

    private suspend fun <T> execute(
        capability: BackendCapability,
        call: suspend () -> T
    ): BackendResult<T> {
        return try {
            val response = call()
            _connectionState.value = BackendConnectionState.Connected(normalizedBaseUrl)
            BackendResult.Success(response)
        } catch (e: HttpException) {
            val code = e.code()
            val message = when (code) {
                401, 403 -> "${capability.displayName} rejected request (HTTP $code). Verify backend server authentication."
                503 -> "${capability.displayName} provider is currently unavailable on the backend server (HTTP 503)."
                else -> "${capability.displayName} failed with HTTP $code: ${e.message()}"
            }
            if (code == 503 || code == 502 || code == 504) {
                BackendResult.NotConnected(
                    capability = capability,
                    title = "${capability.displayName} Provider Unavailable",
                    detail = message
                )
            } else {
                BackendResult.Failure(message)
            }
        } catch (e: IOException) {
            _connectionState.value = BackendConnectionState.Disconnected(
                e.localizedMessage ?: "Network unreachable"
            )
            BackendResult.NotConnected(
                capability = capability,
                title = "${capability.displayName} Unreachable",
                detail = "Unable to reach backend server at $normalizedBaseUrl: ${e.localizedMessage ?: "Network error"}."
            )
        } catch (e: Exception) {
            BackendResult.Failure(
                e.localizedMessage ?: "${capability.displayName} failed unexpectedly."
            )
        }
    }

    override suspend fun fetchProviderCapabilities(): BackendResult<ProviderCapabilitiesResponse> =
        execute(BackendCapability.SPEECH_TO_TEXT) { api.getProviderCapabilities() }

    override suspend fun initResumableUpload(
        request: InitResumableUploadRequest
    ): BackendResult<InitResumableUploadResponse> {
        BackendValidationLimits.validateUploadRequest(request)?.let { err ->
            return BackendResult.ValidationError(err)
        }
        return execute(BackendCapability.RESUMABLE_CHUNK_UPLOAD) {
            api.initResumableUpload(request)
        }
    }

    override suspend fun getUploadSessionStatus(
        sessionId: String
    ): BackendResult<com.example.backend.UploadSessionStatusResponse> {
        if (sessionId.isBlank()) return BackendResult.ValidationError("Upload session ID is required.")
        return execute(BackendCapability.RESUMABLE_CHUNK_UPLOAD) {
            api.getUploadSessionStatus(sessionId)
        }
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
        return execute(BackendCapability.RESUMABLE_CHUNK_UPLOAD) {
            val body = chunkBytes.toRequestBody("application/octet-stream".toMediaType())
            api.uploadChunk(sessionId, chunkIndex, contentRangeHeader, chunkSha256, body)
        }
    }

    override suspend fun completeResumableUpload(
        sessionId: String,
        request: com.example.backend.CompleteUploadRequest
    ): BackendResult<com.example.backend.CompleteUploadResponse> {
        if (sessionId.isBlank() || request.totalChunks <= 0 || request.totalBytes <= 0L) {
            return BackendResult.ValidationError("Valid session ID, chunk count, and byte size are required to complete upload.")
        }
        return execute(BackendCapability.RESUMABLE_CHUNK_UPLOAD) {
            api.completeResumableUpload(sessionId, request)
        }
    }

    override suspend fun abortResumableUpload(
        sessionId: String
    ): BackendResult<com.example.backend.AbortUploadResponse> {
        if (sessionId.isBlank()) return BackendResult.ValidationError("Upload session ID is required to abort.")
        return execute(BackendCapability.RESUMABLE_CHUNK_UPLOAD) {
            api.abortResumableUpload(sessionId)
        }
    }

    override suspend fun getStorageQuota(): BackendResult<com.example.backend.StorageQuotaResponse> =
        execute(BackendCapability.PERMANENT_STORAGE) { api.getStorageQuota() }

    override suspend fun listProcessingJobs(): BackendResult<List<DubbingJobStatusResponse>> =
        execute(BackendCapability.JOB_STATUS) { api.listProcessingJobs() }

    override suspend fun extractAudioTrack(
        request: AudioExtractionRequest
    ): BackendResult<AudioExtractionResponse> =
        execute(BackendCapability.AUDIO_EXTRACTION) { api.requestAudioExtraction(request) }

    override suspend fun detectLanguage(
        request: LanguageDetectionRequest
    ): BackendResult<LanguageDetectionResponse> =
        execute(BackendCapability.SPEECH_TO_TEXT) { api.detectSpokenLanguage(request) }

    override suspend fun transcribe(
        request: SpeechToTextRequest
    ): BackendResult<SpeechToTextResponse> =
        execute(BackendCapability.SPEECH_TO_TEXT) { api.requestTranscription(request) }

    override suspend fun translate(
        request: TranslationRequest
    ): BackendResult<TranslationResponse> =
        execute(BackendCapability.TRANSLATION) { api.requestTranslation(request) }

    override suspend fun synthesize(
        request: TtsSynthesisRequest
    ): BackendResult<TtsSynthesisResponse> =
        execute(BackendCapability.TEXT_TO_SPEECH) { api.requestTtsSynthesis(request) }

    override suspend fun previewVoiceSample(
        voiceId: String,
        languageCode: String
    ): BackendResult<String> = BackendResult.NotConnected(
        capability = BackendCapability.TEXT_TO_SPEECH,
        title = "Cloud Voice Sample Endpoint Pending",
        detail = "Use on-device Android TTS preview for installed voices or configure a cloud voice sample route for \"$voiceId\"."
    )

    override suspend fun synchronize(
        request: AudioSyncRequest
    ): BackendResult<AudioSyncResponse> {
        if (request.videoDurationSeconds > 0L) {
            BackendValidationLimits.validateDurationSeconds(request.videoDurationSeconds)?.let { err ->
                return BackendResult.ValidationError(err)
            }
        }
        return execute(BackendCapability.AUDIO_SYNCHRONIZATION) { api.requestAudioSync(request) }
    }

    override suspend fun render(
        request: VideoRenderRequest
    ): BackendResult<VideoRenderResponse> =
        execute(BackendCapability.VIDEO_RENDERING) { api.requestVideoRender(request) }

    override suspend fun createDubbingJob(
        request: CreateDubbingJobRequest
    ): BackendResult<DubbingJobStatusResponse> {
        BackendValidationLimits.validateDurationSeconds(request.durationSeconds)?.let { err ->
            return BackendResult.ValidationError(err)
        }
        return execute(BackendCapability.JOB_STATUS) { api.createDubbingJob(request) }
    }

    override suspend fun getJobStatus(jobId: String): BackendResult<DubbingJobStatusResponse> =
        execute(BackendCapability.JOB_STATUS) { api.getJobStatus(jobId) }

    override suspend fun retryJob(
        jobId: String,
        resumeFromLastCompletedStage: Boolean
    ): BackendResult<DubbingJobStatusResponse> {
        if (jobId.isBlank()) return BackendResult.ValidationError("Job ID is required to retry.")
        return execute(BackendCapability.JOB_STATUS) {
            api.retryJob(jobId, com.example.backend.RetryJobRequest(resumeFromLastCompletedStage))
        }
    }

    override suspend fun cancelJob(jobId: String): BackendResult<com.example.backend.CancelJobResponse> {
        if (jobId.isBlank()) return BackendResult.ValidationError("Job ID is required to cancel.")
        return execute(BackendCapability.JOB_STATUS) { api.cancelJob(jobId) }
    }

    override suspend fun syncLibrary(
        languageFilter: String?,
        statusFilter: String?,
        searchQuery: String?
    ): BackendResult<List<RemoteStorageAssetDto>> =
        execute(BackendCapability.PERMANENT_STORAGE) {
            api.listStoredAssets(
                language = languageFilter?.takeIf { it.isNotBlank() },
                status = statusFilter?.takeIf { it.isNotBlank() },
                query = searchQuery?.takeIf { it.isNotBlank() }
            )
        }

    override suspend fun saveCompletedVideo(
        request: SaveCompletedVideoRequest
    ): BackendResult<RemoteStorageAssetDto> {
        BackendValidationLimits.validateDurationSeconds(request.durationSeconds)?.let { err ->
            return BackendResult.ValidationError(err)
        }
        if (request.title.isBlank()) {
            return BackendResult.ValidationError("Video title cannot be blank.")
        }
        if (request.storageUrl.isBlank()) {
            return BackendResult.ValidationError("Permanent storage URL is required before marking video completed.")
        }
        return execute(BackendCapability.PERMANENT_STORAGE) {
            api.saveCompletedVideoAsset(request)
        }
    }

    override suspend fun renameAsset(
        assetId: String,
        newTitle: String
    ): BackendResult<RemoteStorageAssetDto> {
        val trimmed = newTitle.trim()
        if (assetId.isBlank()) {
            return BackendResult.ValidationError("Asset ID is required to rename remote video.")
        }
        if (trimmed.isBlank()) {
            return BackendResult.ValidationError("Video title cannot be blank.")
        }
        return execute(BackendCapability.PERMANENT_STORAGE) {
            api.renameStoredAsset(assetId, RenameStoredAssetRequest(title = trimmed))
        }
    }

    override suspend fun getDownloadUrl(assetId: String): BackendResult<SignedDownloadResponse> =
        execute(BackendCapability.DOWNLOAD) { api.getSignedDownloadUrl(assetId) }

    override suspend fun deleteAsset(assetId: String): BackendResult<Unit> =
        execute(BackendCapability.PERMANENT_STORAGE) { api.deleteStoredAsset(assetId) }

    override suspend fun syncSeriesCatalog(query: String?): BackendResult<List<RemoteSeriesDto>> =
        execute(BackendCapability.PERMANENT_STORAGE) {
            api.listSeries(query = query?.takeIf { it.isNotBlank() })
        }

    override suspend fun createRemoteSeries(request: CreateSeriesRequest): BackendResult<RemoteSeriesDto> {
        if (request.title.trim().isBlank()) return BackendResult.ValidationError("Series title cannot be empty.")
        return execute(BackendCapability.PERMANENT_STORAGE) { api.createSeries(request) }
    }

    override suspend fun updateRemoteSeries(
        seriesId: String,
        request: UpdateSeriesRequest
    ): BackendResult<RemoteSeriesDto> {
        if (request.title.trim().isBlank()) return BackendResult.ValidationError("Series title cannot be empty.")
        return execute(BackendCapability.PERMANENT_STORAGE) { api.updateSeries(seriesId, request) }
    }

    override suspend fun deleteRemoteSeries(seriesId: String): BackendResult<Unit> =
        execute(BackendCapability.PERMANENT_STORAGE) { api.deleteSeries(seriesId) }

    override suspend fun createRemoteSeason(
        seriesId: String,
        request: CreateSeasonRequest
    ): BackendResult<RemoteSeasonDto> {
        if (request.seasonNumber <= 0) return BackendResult.ValidationError("Season number must be positive.")
        return execute(BackendCapability.PERMANENT_STORAGE) { api.createSeason(seriesId, request) }
    }

    override suspend fun updateRemoteSeason(
        seasonId: String,
        request: UpdateSeasonRequest
    ): BackendResult<RemoteSeasonDto> {
        if (request.title.trim().isBlank()) return BackendResult.ValidationError("Season title cannot be empty.")
        return execute(BackendCapability.PERMANENT_STORAGE) { api.updateSeason(seasonId, request) }
    }

    override suspend fun deleteRemoteSeason(seasonId: String): BackendResult<Unit> =
        execute(BackendCapability.PERMANENT_STORAGE) { api.deleteSeason(seasonId) }

    override suspend fun createRemoteEpisode(
        seasonId: String,
        request: CreateEpisodeRequest
    ): BackendResult<RemoteEpisodeDto> {
        if (request.episodeNumber <= 0) return BackendResult.ValidationError("Episode number must be positive.")
        BackendValidationLimits.validateDurationSeconds(request.durationSeconds)?.let {
            return BackendResult.ValidationError(it)
        }
        return execute(BackendCapability.PERMANENT_STORAGE) { api.createEpisode(seasonId, request) }
    }

    override suspend fun updateRemoteEpisode(
        episodeId: String,
        request: UpdateEpisodeRequest
    ): BackendResult<RemoteEpisodeDto> {
        if (request.title.trim().isBlank()) return BackendResult.ValidationError("Episode title cannot be empty.")
        return execute(BackendCapability.PERMANENT_STORAGE) { api.updateEpisode(episodeId, request) }
    }

    override suspend fun deleteRemoteEpisode(episodeId: String): BackendResult<Unit> =
        execute(BackendCapability.PERMANENT_STORAGE) { api.deleteEpisode(episodeId) }

    override suspend fun syncCharacterVoiceProfiles(
        seriesId: String?
    ): BackendResult<List<com.example.backend.RemoteCharacterVoiceProfileDto>> =
        execute(BackendCapability.PERMANENT_STORAGE) {
            api.listCharacterVoiceProfiles(seriesId = seriesId?.takeIf { it.isNotBlank() })
        }

    override suspend fun createRemoteCharacterVoiceProfile(
        request: com.example.backend.CreateCharacterVoiceProfileRequest
    ): BackendResult<com.example.backend.RemoteCharacterVoiceProfileDto> {
        if (request.characterName.trim().isBlank()) {
            return BackendResult.ValidationError("Character name cannot be empty.")
        }
        if (request.voiceId.trim().isBlank()) {
            return BackendResult.ValidationError("A supported TTS voice ID is required.")
        }
        return execute(BackendCapability.PERMANENT_STORAGE) {
            api.createCharacterVoiceProfile(request)
        }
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
        return execute(BackendCapability.PERMANENT_STORAGE) {
            api.updateCharacterVoiceProfile(profileId, request)
        }
    }

    override suspend fun deleteRemoteCharacterVoiceProfile(profileId: String): BackendResult<Unit> =
        execute(BackendCapability.PERMANENT_STORAGE) {
            api.deleteCharacterVoiceProfile(profileId)
        }

    override suspend fun detectEpisodeSpeakers(
        request: com.example.backend.SpeakerDiarizationRequest
    ): BackendResult<com.example.backend.SpeakerDiarizationResponse> {
        BackendValidationLimits.validateDurationSeconds(request.durationSeconds)?.let { err ->
            return BackendResult.ValidationError(err)
        }
        return execute(BackendCapability.SPEECH_TO_TEXT) {
            api.detectSpeakers(request)
        }
    }

    override suspend fun fetchEpisodeVoiceMatching(
        episodeId: String
    ): BackendResult<com.example.backend.RemoteEpisodeVoiceMatchingDto> =
        execute(BackendCapability.PERMANENT_STORAGE) {
            api.getEpisodeVoiceMatching(episodeId)
        }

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
        return execute(BackendCapability.PERMANENT_STORAGE) {
            api.saveEpisodeVoiceMatching(episodeId, request)
        }
    }

    override suspend fun fetchEpisodeSubtitles(
        episodeId: String
    ): BackendResult<com.example.backend.RemoteEpisodeSubtitlesDto> =
        execute(BackendCapability.PERMANENT_STORAGE) {
            api.getEpisodeSubtitles(episodeId)
        }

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
        return execute(BackendCapability.PERMANENT_STORAGE) {
            api.saveEpisodeSubtitles(episodeId, request)
        }
    }

    override suspend fun analyzeLipSync(
        request: com.example.backend.LipSyncAnalyzeRequest
    ): BackendResult<com.example.backend.LipSyncAnalyzeResponse> {
        BackendValidationLimits.validateDurationSeconds(request.videoDurationSeconds)?.let { err ->
            return BackendResult.ValidationError(err)
        }
        return execute(BackendCapability.VIDEO_RENDERING) {
            api.analyzeLipSync(request)
        }
    }

    override suspend fun fetchAudioSyncMetadata(
        projectKey: String
    ): BackendResult<com.example.backend.RemoteAudioSyncMetadataDto> =
        execute(BackendCapability.PERMANENT_STORAGE) {
            api.getAudioSyncMetadata(projectKey)
        }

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
        return execute(BackendCapability.PERMANENT_STORAGE) {
            api.saveAudioSyncMetadata(projectKey, request)
        }
    }

    override suspend fun getStreamingSession(
        assetId: String
    ): BackendResult<com.example.backend.StreamingSessionResponse> {
        if (assetId.isBlank()) {
            return BackendResult.ValidationError("Asset ID is required to open an authenticated video stream.")
        }
        return execute(BackendCapability.PERMANENT_STORAGE) {
            api.getStreamingSession(assetId)
        }
    }

    override suspend fun fetchPlaybackProgress(
        mediaKey: String
    ): BackendResult<com.example.backend.RemotePlaybackProgressDto> =
        execute(BackendCapability.PERMANENT_STORAGE) {
            api.getPlaybackProgress(mediaKey)
        }

    override suspend fun savePlaybackProgress(
        mediaKey: String,
        request: com.example.backend.SavePlaybackProgressRequest
    ): BackendResult<com.example.backend.RemotePlaybackProgressDto> {
        if (mediaKey.isBlank()) return BackendResult.ValidationError("Media key is required.")
        if (request.positionMs < 0L || request.durationMs < 0L) {
            return BackendResult.ValidationError("Playback timestamps cannot be negative.")
        }
        return execute(BackendCapability.PERMANENT_STORAGE) {
            api.savePlaybackProgress(mediaKey, request)
        }
    }
}
