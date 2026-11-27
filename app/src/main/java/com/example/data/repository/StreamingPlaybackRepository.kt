package com.example.data.repository

import com.example.backend.BackendResult
import com.example.backend.RemoteAudioTrackDto
import com.example.backend.RemoteSubtitleTrackDto
import com.example.backend.SavePlaybackProgressRequest
import com.example.backend.service.DubbingBackendGateway
import com.example.data.local.PlaybackProgressDao
import com.example.data.local.PlaybackProgressEntity
import com.example.data.player.StreamingPlayerEngine
import com.example.data.player.StreamingRangeSupport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

data class ResolvedStreamAccess(
    val streamUrl: String?,
    val authHeaders: Map<String, String> = emptyMap(),
    val rangeSupport: StreamingRangeSupport = StreamingRangeSupport.Unknown,
    val remoteAudioTracks: List<RemoteAudioTrackDto> = emptyList(),
    val remoteSubtitleTracks: List<RemoteSubtitleTrackDto> = emptyList(),
    val statusNotice: String? = null
)

/**
 * Part 10 repository managing authenticated streaming URL resolution, lightweight HTTP 206
 * Byte-Range verification, and persistent real playback progress (Room + optional backend sync).
 */
class StreamingPlaybackRepository(
    private val progressDao: PlaybackProgressDao,
    private val backendGateway: DubbingBackendGateway
) {

    private val probeClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    val allProgressByKey: Flow<Map<String, PlaybackProgressEntity>> =
        progressDao.observeAllProgress().map { list -> list.associateBy { it.mediaKey } }

    suspend fun getSavedProgress(mediaKey: String): PlaybackProgressEntity? {
        val local = progressDao.getProgress(mediaKey)
        if (local != null) return local
        return when (val remote = backendGateway.fetchPlaybackProgress(mediaKey)) {
            is BackendResult.Success -> {
                val dto = remote.data
                if (dto.positionMs > 0L) {
                    val entity = PlaybackProgressEntity(
                        mediaKey = mediaKey,
                        remoteAssetId = dto.assetId,
                        positionMs = dto.positionMs,
                        durationMs = dto.durationMs,
                        audioVersion = dto.audioVersion,
                        playbackSpeed = dto.playbackSpeed,
                        updatedAt = dto.updatedAtEpochMs
                    )
                    progressDao.upsertProgress(entity)
                    entity
                } else {
                    null
                }
            }
            else -> null
        }
    }

    suspend fun saveRealPlaybackProgress(
        mediaKey: String,
        libraryVideoId: Long?,
        episodeId: Long?,
        remoteAssetId: String?,
        positionMs: Long,
        durationMs: Long,
        audioVersion: String,
        playbackSpeed: Float,
        subtitleDisplayMode: String
    ) {
        val persistPosition = StreamingPlayerEngine.computePersistableResumePositionMs(
            positionMs = positionMs,
            durationMs = durationMs
        ) ?: return

        val existing = progressDao.getProgress(mediaKey)
        val entity = PlaybackProgressEntity(
            id = existing?.id ?: 0L,
            mediaKey = mediaKey,
            libraryVideoId = libraryVideoId ?: existing?.libraryVideoId,
            episodeId = episodeId ?: existing?.episodeId,
            remoteAssetId = remoteAssetId ?: existing?.remoteAssetId,
            positionMs = persistPosition,
            durationMs = durationMs,
            audioVersion = audioVersion,
            playbackSpeed = playbackSpeed,
            subtitleDisplayMode = subtitleDisplayMode,
            updatedAt = System.currentTimeMillis()
        )
        progressDao.upsertProgress(entity)

        // Best-effort sync to backend when connected; local Room record always preserved
        backendGateway.savePlaybackProgress(
            mediaKey = mediaKey,
            request = SavePlaybackProgressRequest(
                assetId = remoteAssetId,
                positionMs = persistPosition,
                durationMs = durationMs,
                audioVersion = audioVersion,
                playbackSpeed = playbackSpeed
            )
        )
    }

    /**
     * Resolves an authenticated streaming URL for a remote asset or verifies HTTP Range support
     * for a direct HTTP/HTTPS URL, while allowing local device URIs to play directly without
     * unnecessary full-file copying into memory.
     */
    suspend fun resolveStreamAccess(
        directSourceUri: String?,
        remoteAssetId: String?
    ): ResolvedStreamAccess {
        // 1. If a remote asset ID exists, prefer authenticated backend streaming endpoint
        if (!remoteAssetId.isNullOrBlank()) {
            when (val sessionRes = backendGateway.getStreamingSession(remoteAssetId)) {
                is BackendResult.Success -> {
                    val session = sessionRes.data
                    val headers = buildMap {
                        put("X-Private-Scope", "user")
                        if (!session.accessToken.isNullOrBlank()) {
                            put("Authorization", "Bearer ${session.accessToken}")
                        }
                    }
                    val probeResult = if (session.supportsByteRange) {
                        StreamingPlayerEngine.inspectHttpRangeSupport(
                            client = probeClient,
                            streamUrl = session.streamUrl,
                            authHeaders = headers
                        )
                    } else {
                        StreamingRangeSupport.HttpRangeUnsupported(
                            "Streaming endpoint declared byte-range streaming unsupported."
                        )
                    }
                    return ResolvedStreamAccess(
                        streamUrl = session.streamUrl,
                        authHeaders = headers,
                        rangeSupport = probeResult,
                        remoteAudioTracks = session.audioTracks,
                        remoteSubtitleTracks = session.subtitleTracks,
                        statusNotice = "Authenticated progressive stream resolved (${session.mimeType})."
                    )
                }

                is BackendResult.NotConnected -> {
                    if (!directSourceUri.isNullOrBlank()) {
                        return resolveDirectUri(
                            directUri = directSourceUri,
                            fallbackNotice = "${sessionRes.title}: Playing available direct source."
                        )
                    }
                    return ResolvedStreamAccess(
                        streamUrl = null,
                        rangeSupport = StreamingRangeSupport.Unreachable(sessionRes.detail),
                        statusNotice = "${sessionRes.title}: ${sessionRes.detail}"
                    )
                }

                is BackendResult.ValidationError -> {
                    if (!directSourceUri.isNullOrBlank()) {
                        return resolveDirectUri(directSourceUri, sessionRes.message)
                    }
                    return ResolvedStreamAccess(
                        streamUrl = null,
                        rangeSupport = StreamingRangeSupport.Unreachable(sessionRes.message),
                        statusNotice = sessionRes.message
                    )
                }

                is BackendResult.Failure -> {
                    if (!directSourceUri.isNullOrBlank()) {
                        return resolveDirectUri(directSourceUri, sessionRes.message)
                    }
                    return ResolvedStreamAccess(
                        streamUrl = null,
                        rangeSupport = StreamingRangeSupport.Unreachable(sessionRes.message),
                        statusNotice = sessionRes.message
                    )
                }
            }
        }

        // 2. Direct HTTP URL or local device URI
        if (!directSourceUri.isNullOrBlank()) {
            return resolveDirectUri(directSourceUri, null)
        }

        return ResolvedStreamAccess(
            streamUrl = null,
            rangeSupport = StreamingRangeSupport.Unknown,
            statusNotice = "No playable local file or streaming URL is attached yet."
        )
    }

    private suspend fun resolveDirectUri(
        directUri: String,
        fallbackNotice: String?
    ): ResolvedStreamAccess {
        return if (StreamingPlayerEngine.isRemoteHttpUrl(directUri)) {
            val rangeSupport = StreamingPlayerEngine.inspectHttpRangeSupport(
                client = probeClient,
                streamUrl = directUri
            )
            ResolvedStreamAccess(
                streamUrl = directUri,
                rangeSupport = rangeSupport,
                statusNotice = fallbackNotice
            )
        } else {
            ResolvedStreamAccess(
                streamUrl = directUri,
                rangeSupport = StreamingRangeSupport.LocalDeviceMedia,
                statusNotice = fallbackNotice
            )
        }
    }
}
