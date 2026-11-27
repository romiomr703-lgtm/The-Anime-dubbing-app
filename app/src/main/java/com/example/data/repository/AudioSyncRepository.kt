package com.example.data.repository

import com.example.backend.AudioMixConfigDto
import com.example.backend.AudioSyncRequest
import com.example.backend.AudioSyncResponse
import com.example.backend.BackendResult
import com.example.backend.CancelJobResponse
import com.example.backend.DialogueSyncSegmentDto
import com.example.backend.DubbingJobStatusResponse
import com.example.backend.LipSyncAnalyzeRequest
import com.example.backend.LipSyncAnalyzeResponse
import com.example.backend.LipSyncConfigDto
import com.example.backend.RemoteAudioSyncMetadataDto
import com.example.backend.SaveAudioSyncMetadataRequest
import com.example.backend.VideoRenderRequest
import com.example.backend.VideoRenderResponse
import com.example.backend.service.DubbingBackendGateway
import com.example.data.local.AudioSyncDao
import com.example.data.local.SyncSegmentEntity
import com.example.data.local.SyncSessionEntity
import com.example.data.sync.AudioMixSettings
import com.example.data.sync.DialogueSyncSegment
import com.example.data.sync.LipSyncSettings
import com.example.data.sync.SegmentSyncStatus
import com.example.data.sync.SyncFittingConfig
import kotlinx.coroutines.flow.Flow
import java.util.Locale

data class AudioSyncSaveOutcome(
    val savedLocally: Boolean,
    val remoteSynced: Boolean,
    val remoteSyncMessage: String? = null,
    val remoteSyncSessionId: String? = null
)

/**
 * Part 9 repository persisting audio synchronization sessions, dialogue segment timings,
 * mixing levels, and lip-sync preferences in Room SQLite and connecting to existing backend
 * Audio Sync, Lip-Sync Analysis, FFmpeg Video Render, and Job Status APIs.
 */
class AudioSyncRepository(
    private val audioSyncDao: AudioSyncDao,
    private val backendGateway: DubbingBackendGateway
) {

    val allSessions: Flow<List<SyncSessionEntity>> = audioSyncDao.observeAllSessions()

    suspend fun loadSession(projectKey: String): Pair<SyncSessionEntity?, List<DialogueSyncSegment>> {
        val session = audioSyncDao.getSession(projectKey)
        val entities = audioSyncDao.getSegments(projectKey)
        val segments = entities.map { entity ->
            DialogueSyncSegment(
                segmentId = entity.segmentId,
                index = entity.segmentIndex,
                originalStartMs = entity.originalStartMs,
                originalEndMs = entity.originalEndMs,
                generatedAudioDurationMs = entity.generatedAudioDurationMs,
                adjustedStartMs = entity.adjustedStartMs,
                adjustedEndMs = entity.adjustedEndMs,
                appliedSpeedFactor = entity.appliedSpeedFactor,
                speakerId = entity.speakerId,
                speakerLabel = entity.speakerLabel,
                characterId = entity.characterId,
                characterName = entity.characterName,
                originalText = entity.originalText,
                translatedText = entity.translatedText,
                syncStatus = runCatching { SegmentSyncStatus.valueOf(entity.syncStatus) }
                    .getOrDefault(SegmentSyncStatus.PENDING_TTS_DURATION),
                flagReason = entity.flagReason,
                isSplitChild = entity.isSplitChild,
                sceneBoundaryMs = entity.sceneBoundaryMs
            )
        }
        return session to segments
    }

    suspend fun saveSessionAndSyncCloud(
        projectKey: String,
        episodeId: Long?,
        libraryVideoId: Long?,
        videoTitle: String,
        originalVideoUri: String,
        dubbedVideoUri: String?,
        videoDurationMs: Long,
        mixSettings: AudioMixSettings,
        fittingConfig: SyncFittingConfig,
        lipSyncSettings: LipSyncSettings,
        segments: List<DialogueSyncSegment>,
        ffmpegFilterGraph: String,
        lastSyncStage: String,
        lastErrorMessage: String?,
        existingRemoteSyncSessionId: String?,
        existingRemoteRenderJobId: String?
    ): AudioSyncSaveOutcome {
        val now = System.currentTimeMillis()
        val existing = audioSyncDao.getSession(projectKey)
        val entity = SyncSessionEntity(
            id = existing?.id ?: 0L,
            projectKey = projectKey,
            episodeId = episodeId,
            libraryVideoId = libraryVideoId,
            videoTitle = videoTitle,
            originalVideoUri = originalVideoUri,
            dubbedVideoUri = dubbedVideoUri,
            videoDurationMs = videoDurationMs,
            originalDialogueVolume = mixSettings.originalDialogueVolume,
            dubbedVoiceVolume = mixSettings.dubbedVoiceVolume,
            backgroundMusicVolume = mixSettings.backgroundMusicVolume,
            soundEffectsVolume = mixSettings.soundEffectsVolume,
            preserveBackgroundAudio = mixSettings.preserveBackgroundAudio,
            suppressOriginalDialogueWhenDubbing = mixSettings.suppressOriginalDialogueWhenDubbing,
            speakerVolumesJson = encodeSpeakerVolumes(mixSettings.speakerVolumes),
            minSafeSpeed = fittingConfig.minSafeSpeed,
            maxSafeSpeed = fittingConfig.maxSafeSpeed,
            lipSyncEnabled = lipSyncSettings.enabled,
            lipSyncSceneSensitivity = lipSyncSettings.sceneBoundarySensitivity,
            preserveOriginalVideoWhenLipSyncUnavailable = lipSyncSettings.preserveOriginalVideoWhenUnavailable,
            remoteSyncSessionId = existingRemoteSyncSessionId ?: existing?.remoteSyncSessionId,
            remoteRenderJobId = existingRemoteRenderJobId ?: existing?.remoteRenderJobId,
            lastSyncStage = lastSyncStage,
            lastErrorMessage = lastErrorMessage,
            ffmpegFilterGraph = ffmpegFilterGraph,
            updatedAt = now
        )
        audioSyncDao.upsertSession(entity)

        val segmentEntities = segments.mapIndexed { idx, seg ->
            SyncSegmentEntity(
                projectKey = projectKey,
                segmentId = seg.segmentId,
                segmentIndex = idx + 1,
                originalStartMs = seg.originalStartMs,
                originalEndMs = seg.originalEndMs,
                generatedAudioDurationMs = seg.generatedAudioDurationMs,
                adjustedStartMs = seg.adjustedStartMs,
                adjustedEndMs = seg.adjustedEndMs,
                appliedSpeedFactor = seg.appliedSpeedFactor,
                speakerId = seg.speakerId,
                speakerLabel = seg.speakerLabel,
                characterId = seg.characterId,
                characterName = seg.characterName,
                originalText = seg.originalText,
                translatedText = seg.translatedText,
                syncStatus = seg.syncStatus.name,
                flagReason = seg.flagReason,
                isSplitChild = seg.isSplitChild,
                sceneBoundaryMs = seg.sceneBoundaryMs,
                updatedAt = now
            )
        }
        audioSyncDao.replaceSegmentsForProject(projectKey, segmentEntities)

        val remoteRequest = SaveAudioSyncMetadataRequest(
            projectKey = projectKey,
            videoDurationSeconds = (videoDurationMs / 1_000L).coerceAtLeast(1L),
            minSafeSpeed = fittingConfig.minSafeSpeed,
            maxSafeSpeed = fittingConfig.maxSafeSpeed,
            mixConfig = mixSettings.toDto(),
            lipSyncConfig = lipSyncSettings.toDto(),
            segments = segments.map { it.toDto() },
            ffmpegFilterGraph = ffmpegFilterGraph
        )

        return when (val res = backendGateway.saveAudioSyncMetadata(projectKey, remoteRequest)) {
            is BackendResult.Success -> {
                audioSyncDao.upsertSession(
                    entity.copy(
                        remoteSyncSessionId = res.data.syncSessionId,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                AudioSyncSaveOutcome(
                    savedLocally = true,
                    remoteSynced = true,
                    remoteSyncSessionId = res.data.syncSessionId
                )
            }

            is BackendResult.NotConnected -> AudioSyncSaveOutcome(
                savedLocally = true,
                remoteSynced = false,
                remoteSyncMessage = "Saved persistently on-device; cloud sync pending backend connection."
            )

            is BackendResult.ValidationError -> AudioSyncSaveOutcome(
                savedLocally = true,
                remoteSynced = false,
                remoteSyncMessage = res.message
            )

            is BackendResult.Failure -> AudioSyncSaveOutcome(
                savedLocally = true,
                remoteSynced = false,
                remoteSyncMessage = res.message
            )
        }
    }

    suspend fun requestBackendAudioSync(
        assetId: String,
        synthesizedTrackId: String,
        videoDurationSeconds: Long,
        mixSettings: AudioMixSettings,
        fittingConfig: SyncFittingConfig,
        lipSyncSettings: LipSyncSettings,
        segments: List<DialogueSyncSegment>,
        ffmpegFilterGraph: String
    ): BackendResult<AudioSyncResponse> {
        return backendGateway.synchronize(
            AudioSyncRequest(
                assetId = assetId,
                synthesizedTrackId = synthesizedTrackId,
                preserveOriginalBgm = mixSettings.preserveBackgroundAudio,
                videoDurationSeconds = videoDurationSeconds,
                minSafeSpeed = fittingConfig.minSafeSpeed,
                maxSafeSpeed = fittingConfig.maxSafeSpeed,
                mixConfig = mixSettings.toDto(),
                lipSyncConfig = lipSyncSettings.toDto(),
                segments = segments.map { it.toDto() },
                ffmpegFilterGraph = ffmpegFilterGraph
            )
        )
    }

    suspend fun requestLipSyncAnalysis(
        assetId: String,
        videoDurationSeconds: Long,
        lipSyncSettings: LipSyncSettings,
        segments: List<DialogueSyncSegment>
    ): BackendResult<LipSyncAnalyzeResponse> {
        return backendGateway.analyzeLipSync(
            LipSyncAnalyzeRequest(
                assetId = assetId,
                videoDurationSeconds = videoDurationSeconds,
                sceneBoundarySensitivity = lipSyncSettings.sceneBoundarySensitivity,
                segments = segments.map { it.toDto() }
            )
        )
    }

    suspend fun requestFfmpegFinalRender(
        assetId: String,
        syncedAudioTrackId: String,
        sampleRateHz: Int,
        bitrateKbps: Int,
        subtitleTrackId: String?,
        subtitleRenderMode: String?,
        syncSessionId: String?,
        mixSettings: AudioMixSettings,
        lipSyncSettings: LipSyncSettings,
        ffmpegFilterGraph: String
    ): BackendResult<VideoRenderResponse> {
        return backendGateway.render(
            VideoRenderRequest(
                assetId = assetId,
                syncedAudioTrackId = syncedAudioTrackId,
                sampleRateHz = sampleRateHz,
                bitrateKbps = bitrateKbps,
                subtitleTrackId = subtitleTrackId,
                subtitleRenderMode = subtitleRenderMode,
                syncSessionId = syncSessionId,
                audioMixConfig = mixSettings.toDto(),
                lipSyncConfig = lipSyncSettings.toDto(),
                preserveResolutionAndAspectRatio = true,
                maintainVideoDuration = true,
                outputFormat = "mp4",
                ffmpegFilterGraph = ffmpegFilterGraph,
                saveToMyLibrary = true
            )
        )
    }

    suspend fun fetchRemoteSyncMetadata(projectKey: String): BackendResult<RemoteAudioSyncMetadataDto> =
        backendGateway.fetchAudioSyncMetadata(projectKey)

    suspend fun getJobStatus(jobId: String): BackendResult<DubbingJobStatusResponse> =
        backendGateway.getJobStatus(jobId)

    suspend fun retryJob(
        jobId: String,
        resumeFromLastCompletedStage: Boolean = true
    ): BackendResult<DubbingJobStatusResponse> =
        backendGateway.retryJob(jobId, resumeFromLastCompletedStage)

    suspend fun cancelJob(jobId: String): BackendResult<CancelJobResponse> =
        backendGateway.cancelJob(jobId)

    companion object {
        fun encodeSpeakerVolumes(volumes: Map<String, Float>): String {
            if (volumes.isEmpty()) return ""
            return volumes.entries.joinToString(";") { (k, v) ->
                val cleanKey = k.replace(";", "_").replace("=", "_")
                String.format(Locale.US, "%s=%.2f", cleanKey, v.coerceIn(0f, 1.5f))
            }
        }

        fun decodeSpeakerVolumes(raw: String): Map<String, Float> {
            if (raw.isBlank()) return emptyMap()
            return raw.split(";")
                .mapNotNull { entry ->
                    val idx = entry.indexOf('=')
                    if (idx <= 0) return@mapNotNull null
                    val key = entry.substring(0, idx).trim()
                    val value = entry.substring(idx + 1).trim().toFloatOrNull() ?: return@mapNotNull null
                    if (key.isBlank()) null else key to value.coerceIn(0f, 1.5f)
                }
                .toMap()
        }

        fun AudioMixSettings.toDto(): AudioMixConfigDto = AudioMixConfigDto(
            originalDialogueVolume = effectiveOriginalDialogueVolume(),
            dubbedVoiceVolume = dubbedVoiceVolume.coerceIn(0f, 1.5f),
            backgroundMusicVolume = backgroundMusicVolume.coerceIn(0f, 1.5f),
            soundEffectsVolume = soundEffectsVolume.coerceIn(0f, 1.5f),
            preserveBackgroundAudio = preserveBackgroundAudio,
            suppressOriginalDialogueWhenDubbing = suppressOriginalDialogueWhenDubbing,
            speakerVolumes = speakerVolumes
        )

        fun LipSyncSettings.toDto(): LipSyncConfigDto = LipSyncConfigDto(
            enabled = enabled,
            sceneBoundarySensitivity = sceneBoundarySensitivity.coerceIn(0.1f, 1.0f),
            preserveOriginalVideoWhenUnavailable = preserveOriginalVideoWhenUnavailable
        )

        fun DialogueSyncSegment.toDto(): DialogueSyncSegmentDto = DialogueSyncSegmentDto(
            segmentId = segmentId,
            index = index,
            originalStartMs = originalStartMs,
            originalEndMs = originalEndMs,
            generatedAudioDurationMs = generatedAudioDurationMs,
            adjustedStartMs = adjustedStartMs,
            adjustedEndMs = adjustedEndMs,
            appliedSpeedFactor = appliedSpeedFactor,
            speakerId = speakerId,
            speakerLabel = speakerLabel,
            characterId = characterId?.toString(),
            characterName = characterName,
            originalText = originalText,
            translatedText = translatedText,
            syncStatus = syncStatus.name,
            flagReason = flagReason,
            isSplitChild = isSplitChild,
            sceneBoundaryMs = sceneBoundaryMs
        )
    }
}
