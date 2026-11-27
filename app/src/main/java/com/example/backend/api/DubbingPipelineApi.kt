package com.example.backend.api

import com.example.backend.AudioExtractionRequest
import com.example.backend.AudioExtractionResponse
import com.example.backend.AudioSyncRequest
import com.example.backend.AudioSyncResponse
import com.example.backend.ChunkUploadResponse
import com.example.backend.CreateDubbingJobRequest
import com.example.backend.DubbingJobStatusResponse
import com.example.backend.InitResumableUploadRequest
import com.example.backend.InitResumableUploadResponse
import com.example.backend.LanguageDetectionRequest
import com.example.backend.LanguageDetectionResponse
import com.example.backend.ProviderCapabilitiesResponse
import com.example.backend.RemoteStorageAssetDto
import com.example.backend.SignedDownloadResponse
import com.example.backend.SpeechToTextRequest
import com.example.backend.SpeechToTextResponse
import com.example.backend.TranslationRequest
import com.example.backend.TranslationResponse
import com.example.backend.TtsSynthesisRequest
import com.example.backend.TtsSynthesisResponse
import com.example.backend.VideoRenderRequest
import com.example.backend.VideoRenderResponse
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * Retrofit contract prepared for Stage 2–13 backend integration.
 * Authentication tokens and provider secrets MUST remain server-side or in runtime secret config;
 * no API keys or credentials are stored in frontend source code.
 */
interface DubbingPipelineApi {

    // 0. Connected Provider Capabilities (Languages & Voices)
    @GET("v1/providers/capabilities")
    suspend fun getProviderCapabilities(): ProviderCapabilitiesResponse

    // 1 & 2. Video Upload + Resumable Chunk Upload (Part 11 complete protocol)
    @POST("v1/uploads/sessions")
    suspend fun initResumableUpload(
        @Body request: InitResumableUploadRequest
    ): InitResumableUploadResponse

    @GET("v1/uploads/sessions/{sessionId}")
    suspend fun getUploadSessionStatus(
        @Path("sessionId") sessionId: String
    ): com.example.backend.UploadSessionStatusResponse

    @PUT("v1/uploads/sessions/{sessionId}/chunks/{chunkIndex}")
    suspend fun uploadChunk(
        @Path("sessionId") sessionId: String,
        @Path("chunkIndex") chunkIndex: Int,
        @Header("Content-Range") contentRange: String,
        @Header("X-Chunk-SHA256") chunkSha256: String? = null,
        @Body chunkBody: RequestBody
    ): ChunkUploadResponse

    @POST("v1/uploads/sessions/{sessionId}/complete")
    suspend fun completeResumableUpload(
        @Path("sessionId") sessionId: String,
        @Body request: com.example.backend.CompleteUploadRequest
    ): com.example.backend.CompleteUploadResponse

    @DELETE("v1/uploads/sessions/{sessionId}")
    suspend fun abortResumableUpload(
        @Path("sessionId") sessionId: String
    ): com.example.backend.AbortUploadResponse

    @GET("v1/storage/quota")
    suspend fun getStorageQuota(): com.example.backend.StorageQuotaResponse

    // 3A. Audio Extraction
    @POST("v1/pipeline/audio-extract")
    suspend fun requestAudioExtraction(
        @Body request: AudioExtractionRequest
    ): AudioExtractionResponse

    // 3B. Spoken Language Detection & Speech-to-Text
    @POST("v1/pipeline/detect-language")
    suspend fun detectSpokenLanguage(
        @Body request: LanguageDetectionRequest
    ): LanguageDetectionResponse

    @POST("v1/pipeline/stt")
    suspend fun requestTranscription(
        @Body request: SpeechToTextRequest
    ): SpeechToTextResponse

    // 4. Translation
    @POST("v1/pipeline/translate")
    suspend fun requestTranslation(
        @Body request: TranslationRequest
    ): TranslationResponse

    // 5. Text-to-Speech
    @POST("v1/pipeline/tts")
    suspend fun requestTtsSynthesis(
        @Body request: TtsSynthesisRequest
    ): TtsSynthesisResponse

    // 6. Audio Synchronization
    @POST("v1/pipeline/audio-sync")
    suspend fun requestAudioSync(
        @Body request: AudioSyncRequest
    ): AudioSyncResponse

    // 7. Video Rendering
    @POST("v1/pipeline/render")
    suspend fun requestVideoRender(
        @Body request: VideoRenderRequest
    ): VideoRenderResponse

    // 8. Dubbing Job Orchestration & Status
    @POST("v1/jobs/dubbing")
    suspend fun createDubbingJob(
        @Body request: CreateDubbingJobRequest
    ): DubbingJobStatusResponse

    @GET("v1/jobs")
    suspend fun listProcessingJobs(): List<DubbingJobStatusResponse>

    @GET("v1/jobs/{jobId}")
    suspend fun getJobStatus(
        @Path("jobId") jobId: String
    ): DubbingJobStatusResponse

    @POST("v1/jobs/{jobId}/retry")
    suspend fun retryJob(
        @Path("jobId") jobId: String,
        @Body request: com.example.backend.RetryJobRequest
    ): DubbingJobStatusResponse

    @POST("v1/jobs/{jobId}/cancel")
    suspend fun cancelJob(
        @Path("jobId") jobId: String
    ): com.example.backend.CancelJobResponse

    // 9 & 10. Permanent Storage, Library Metadata & Signed Downloads
    @GET("v1/storage/assets")
    suspend fun listStoredAssets(
        @retrofit2.http.Query("language") language: String? = null,
        @retrofit2.http.Query("status") status: String? = null,
        @retrofit2.http.Query("q") query: String? = null
    ): List<RemoteStorageAssetDto>

    @POST("v1/storage/assets")
    suspend fun saveCompletedVideoAsset(
        @Body request: com.example.backend.SaveCompletedVideoRequest
    ): RemoteStorageAssetDto

    @retrofit2.http.PATCH("v1/storage/assets/{assetId}")
    suspend fun renameStoredAsset(
        @Path("assetId") assetId: String,
        @Body request: com.example.backend.RenameStoredAssetRequest
    ): RemoteStorageAssetDto

    @GET("v1/storage/assets/{assetId}/download")
    suspend fun getSignedDownloadUrl(
        @Path("assetId") assetId: String
    ): SignedDownloadResponse

    @DELETE("v1/storage/assets/{assetId}")
    suspend fun deleteStoredAsset(
        @Path("assetId") assetId: String
    )

    // 11. Part 4 — Persistent Series -> Season -> Episode Catalog APIs
    @GET("v1/series")
    suspend fun listSeries(
        @retrofit2.http.Query("q") query: String? = null
    ): List<com.example.backend.RemoteSeriesDto>

    @POST("v1/series")
    suspend fun createSeries(
        @Body request: com.example.backend.CreateSeriesRequest
    ): com.example.backend.RemoteSeriesDto

    @retrofit2.http.PATCH("v1/series/{seriesId}")
    suspend fun updateSeries(
        @Path("seriesId") seriesId: String,
        @Body request: com.example.backend.UpdateSeriesRequest
    ): com.example.backend.RemoteSeriesDto

    @DELETE("v1/series/{seriesId}")
    suspend fun deleteSeries(
        @Path("seriesId") seriesId: String
    )

    @POST("v1/series/{seriesId}/seasons")
    suspend fun createSeason(
        @Path("seriesId") seriesId: String,
        @Body request: com.example.backend.CreateSeasonRequest
    ): com.example.backend.RemoteSeasonDto

    @retrofit2.http.PATCH("v1/seasons/{seasonId}")
    suspend fun updateSeason(
        @Path("seasonId") seasonId: String,
        @Body request: com.example.backend.UpdateSeasonRequest
    ): com.example.backend.RemoteSeasonDto

    @DELETE("v1/seasons/{seasonId}")
    suspend fun deleteSeason(
        @Path("seasonId") seasonId: String
    )

    @POST("v1/seasons/{seasonId}/episodes")
    suspend fun createEpisode(
        @Path("seasonId") seasonId: String,
        @Body request: com.example.backend.CreateEpisodeRequest
    ): com.example.backend.RemoteEpisodeDto

    @retrofit2.http.PATCH("v1/episodes/{episodeId}")
    suspend fun updateEpisode(
        @Path("episodeId") episodeId: String,
        @Body request: com.example.backend.UpdateEpisodeRequest
    ): com.example.backend.RemoteEpisodeDto

    @DELETE("v1/episodes/{episodeId}")
    suspend fun deleteEpisode(
        @Path("episodeId") episodeId: String
    )

    // 12. Part 5 — Persistent Character Voice Profile APIs
    @GET("v1/voice-profiles")
    suspend fun listCharacterVoiceProfiles(
        @retrofit2.http.Query("seriesId") seriesId: String? = null
    ): List<com.example.backend.RemoteCharacterVoiceProfileDto>

    @POST("v1/voice-profiles")
    suspend fun createCharacterVoiceProfile(
        @Body request: com.example.backend.CreateCharacterVoiceProfileRequest
    ): com.example.backend.RemoteCharacterVoiceProfileDto

    @retrofit2.http.PATCH("v1/voice-profiles/{profileId}")
    suspend fun updateCharacterVoiceProfile(
        @Path("profileId") profileId: String,
        @Body request: com.example.backend.UpdateCharacterVoiceProfileRequest
    ): com.example.backend.RemoteCharacterVoiceProfileDto

    @DELETE("v1/voice-profiles/{profileId}")
    suspend fun deleteCharacterVoiceProfile(
        @Path("profileId") profileId: String
    )

    // 13. Part 6 — Speaker Diarization & Episode Voice Matching APIs
    @POST("v1/pipeline/diarize")
    suspend fun detectSpeakers(
        @Body request: com.example.backend.SpeakerDiarizationRequest
    ): com.example.backend.SpeakerDiarizationResponse

    @GET("v1/episodes/{episodeId}/voice-matching")
    suspend fun getEpisodeVoiceMatching(
        @Path("episodeId") episodeId: String
    ): com.example.backend.RemoteEpisodeVoiceMatchingDto

    @PUT("v1/episodes/{episodeId}/voice-matching")
    suspend fun saveEpisodeVoiceMatching(
        @Path("episodeId") episodeId: String,
        @Body request: com.example.backend.SaveEpisodeVoiceMatchingRequest
    ): com.example.backend.RemoteEpisodeVoiceMatchingDto

    // 14. Part 7 — Persistent Episode Subtitles (Original + Translated Tracks)
    @GET("v1/episodes/{episodeId}/subtitles")
    suspend fun getEpisodeSubtitles(
        @Path("episodeId") episodeId: String
    ): com.example.backend.RemoteEpisodeSubtitlesDto

    @PUT("v1/episodes/{episodeId}/subtitles")
    suspend fun saveEpisodeSubtitles(
        @Path("episodeId") episodeId: String,
        @Body request: com.example.backend.SaveEpisodeSubtitlesRequest
    ): com.example.backend.RemoteEpisodeSubtitlesDto

    // 15. Part 9 — Optional Lip-Sync Analysis & Persistent Audio Synchronization Metadata
    @POST("v1/pipeline/lipsync/analyze")
    suspend fun analyzeLipSync(
        @Body request: com.example.backend.LipSyncAnalyzeRequest
    ): com.example.backend.LipSyncAnalyzeResponse

    @GET("v1/sync/{projectKey}")
    suspend fun getAudioSyncMetadata(
        @Path("projectKey") projectKey: String
    ): com.example.backend.RemoteAudioSyncMetadataDto

    @PUT("v1/sync/{projectKey}")
    suspend fun saveAudioSyncMetadata(
        @Path("projectKey") projectKey: String,
        @Body request: com.example.backend.SaveAudioSyncMetadataRequest
    ): com.example.backend.RemoteAudioSyncMetadataDto

    // 16. Part 10 — Authenticated HTTP Range Streaming & Playback Progress APIs
    @GET("v1/stream/assets/{assetId}")
    suspend fun getStreamingSession(
        @Path("assetId") assetId: String
    ): com.example.backend.StreamingSessionResponse

    @GET("v1/playback/progress/{mediaKey}")
    suspend fun getPlaybackProgress(
        @Path("mediaKey") mediaKey: String
    ): com.example.backend.RemotePlaybackProgressDto

    @PUT("v1/playback/progress/{mediaKey}")
    suspend fun savePlaybackProgress(
        @Path("mediaKey") mediaKey: String,
        @Body request: com.example.backend.SavePlaybackProgressRequest
    ): com.example.backend.RemotePlaybackProgressDto
}
