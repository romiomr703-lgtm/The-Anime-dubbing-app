package com.example.ui.viewmodel

import com.example.backend.RemoteAudioTrackDto
import com.example.backend.RemoteSubtitleTrackDto
import com.example.data.player.EmbeddedAudioTrackOption
import com.example.data.player.PlayerAudioVersion
import com.example.data.player.StreamingRangeSupport
import com.example.data.subtitles.EditableSubtitleCue
import com.example.data.subtitles.SubtitleAppearanceSettings
import com.example.data.subtitles.SubtitleDisplayMode

/**
 * UI state for the Part 10 Advanced Streaming Video Player screen.
 * Tracks real video sources (Original & Dubbed), authenticated streaming URL & HTTP 206 Range
 * verification status, real playback position/speed, embedded/remote audio tracks, and Part 7
 * live subtitle state.
 */
data class StreamingPlayerWorkspaceState(
    val mediaKey: String = "",
    val libraryVideoId: Long? = null,
    val episodeId: Long? = null,
    val seriesId: Long? = null,
    val title: String = "",
    val subtitleLabel: String = "",
    val sourceLanguageCode: String = "en",
    val targetLanguageCode: String = "hi",
    val processingStatusLabel: String = "",
    val durationSeconds: Long = 0L,
    val originalSourceUri: String? = null,
    val dubbedSourceUri: String? = null,
    val originalRemoteAssetId: String? = null,
    val dubbedRemoteAssetId: String? = null,
    val activeVersion: PlayerAudioVersion = PlayerAudioVersion.ORIGINAL,
    val compareShowingDubbed: Boolean = false,
    val resolvedStreamUrl: String? = null,
    val authHeaders: Map<String, String> = emptyMap(),
    val rangeSupport: StreamingRangeSupport = StreamingRangeSupport.Unknown,
    val streamStatusNotice: String? = null,
    val isResolvingStream: Boolean = false,
    val resumePositionMs: Long = 0L,
    val currentPositionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val embeddedAudioTracks: List<EmbeddedAudioTrackOption> = emptyList(),
    val selectedEmbeddedAudioTrackIndex: Int? = null,
    val remoteAudioTracks: List<RemoteAudioTrackDto> = emptyList(),
    val remoteSubtitleTracks: List<RemoteSubtitleTrackDto> = emptyList(),
    val subtitleCues: List<EditableSubtitleCue> = emptyList(),
    val subtitleDisplayMode: SubtitleDisplayMode = SubtitleDisplayMode.NO_SUBTITLES,
    val subtitleAppearance: SubtitleAppearanceSettings = SubtitleAppearanceSettings(),
    val isDownloading: Boolean = false,
    val downloadProgressLabel: String? = null
) {
    val hasOriginalVideo: Boolean
        get() = !originalSourceUri.isNullOrBlank() || !originalRemoteAssetId.isNullOrBlank()

    val hasDubbedVideo: Boolean
        get() = !dubbedSourceUri.isNullOrBlank() || !dubbedRemoteAssetId.isNullOrBlank()

    val isCurrentlyPlayingDubbed: Boolean
        get() = when (activeVersion) {
            PlayerAudioVersion.DUBBED -> true
            PlayerAudioVersion.ORIGINAL -> false
            PlayerAudioVersion.COMPARE_AB -> compareShowingDubbed
        }
}
