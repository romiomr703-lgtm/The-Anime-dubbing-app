package com.example.ui.viewmodel

import com.example.data.model.DubbingStatus
import com.example.data.sync.AudioMixSettings
import com.example.data.sync.DialogueSyncSegment
import com.example.data.sync.LipSyncSettings
import com.example.data.sync.SyncFittingConfig

enum class SyncPreviewAudioMode(val label: String) {
    ORIGINAL("Original Video"),
    DUBBED("Dubbed Video"),
    COMPARE("Compare A/B")
}

data class AudioSyncWorkspaceState(
    val projectKey: String = "",
    val linkedEpisodeId: Long? = null,
    val linkedLibraryVideoId: Long? = null,
    val videoTitle: String = "",
    val originalVideoUri: String? = null,
    val dubbedVideoUri: String? = null,
    val videoDurationMs: Long = 0L,
    val previewMode: SyncPreviewAudioMode = SyncPreviewAudioMode.ORIGINAL,
    val selectedSegmentId: String? = null,
    val previewSeekRequestMs: Long? = null,
    val segments: List<DialogueSyncSegment> = emptyList(),
    val mixSettings: AudioMixSettings = AudioMixSettings(),
    val fittingConfig: SyncFittingConfig = SyncFittingConfig(),
    val lipSyncSettings: LipSyncSettings = LipSyncSettings(),
    val alignedCount: Int = 0,
    val speedAdjustedCount: Int = 0,
    val pauseExtendedCount: Int = 0,
    val splitSegmentCount: Int = 0,
    val flaggedSegmentCount: Int = 0,
    val pendingAudioCount: Int = 0,
    val overlapCount: Int = 0,
    val ffmpegFilterGraph: String = "",
    val remoteSyncSessionId: String? = null,
    val activeRenderJobId: String? = null,
    val currentJobStage: DubbingStatus = DubbingStatus.LOCAL_IMPORTED,
    val backendJobProgressPercent: Int? = null,
    val isSyncingBackend: Boolean = false,
    val isAnalyzingLipSync: Boolean = false,
    val isRenderingFfmpeg: Boolean = false,
    val isSavingMetadata: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val syncErrorMessage: String? = null,
    val lipSyncStatusMessage: String? = null,
    val renderStatusMessage: String? = null,
    val savedStatusMessage: String? = null
)
