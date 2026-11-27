package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CharacterVoiceProfileEntity
import com.example.data.repository.UniversalProviderCatalog
import com.example.data.subtitles.EditableSubtitleCue
import com.example.data.subtitles.SubtitleDisplayMode
import com.example.data.subtitles.SubtitleEngine
import com.example.data.sync.AudioMixSettings
import com.example.data.sync.DialogueSyncSegment
import com.example.data.sync.LipSyncSettings
import com.example.data.sync.SegmentSyncStatus
import com.example.data.sync.SyncFittingConfig
import com.example.ui.components.EmptyStudioState
import com.example.ui.components.PremiumStudioCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioVideoPlayer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCardElevated
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusDisconnected
import com.example.ui.theme.StatusReady
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AudioSyncWorkspaceState
import com.example.ui.viewmodel.SyncPreviewAudioMode
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SyncPreviewScreen(
    state: AudioSyncWorkspaceState,
    providerCatalog: UniversalProviderCatalog,
    voiceProfiles: List<CharacterVoiceProfileEntity>,
    hasSubtitleCuesToImport: Boolean,
    onNavigateBack: () -> Unit,
    onPreviewModeChange: (SyncPreviewAudioMode) -> Unit,
    onPreviewSeekConsumed: () -> Unit,
    onPreviewSegment: (DialogueSyncSegment) -> Unit,
    onImportSubtitleCues: () -> Unit,
    onAddSegment: (
        startMs: Long,
        endMs: Long,
        generatedDurationMs: Long,
        speakerLabel: String,
        characterId: Long?,
        originalText: String,
        translatedText: String
    ) -> String?,
    onDeleteSegment: (String) -> Unit,
    onRunAutoFitting: () -> Unit,
    onApplyManualTiming: (
        segmentId: String,
        adjustedStartMs: Long,
        adjustedEndMs: Long,
        generatedDurationMs: Long,
        speedFactor: Float
    ) -> String?,
    onUpdateMixSettings: ((AudioMixSettings) -> AudioMixSettings) -> Unit,
    onUpdateFittingConfig: ((SyncFittingConfig) -> SyncFittingConfig) -> Unit,
    onUpdateLipSyncSettings: ((LipSyncSettings) -> LipSyncSettings) -> Unit,
    onSaveSyncMetadata: () -> Unit,
    onRunBackendAudioSync: () -> Unit,
    onAnalyzeLipSync: () -> Unit,
    onRenderFfmpegMp4: () -> Unit,
    onRetryJob: () -> Unit,
    onCancelJob: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onNavigateBack() }

    var showAddSegmentDialog by remember { mutableStateOf(false) }
    var editingSegment by remember { mutableStateOf<DialogueSyncSegment?>(null) }

    val uniqueSpeakers = remember(state.segments) {
        state.segments.map { it.speakerId to it.speakerLabel }.distinctBy { it.first }
    }

    val overlaySubtitleCues = remember(state.segments) {
        state.segments.mapIndexed { idx, seg ->
            EditableSubtitleCue(
                localId = seg.segmentId,
                index = idx + 1,
                startMs = seg.adjustedStartMs,
                endMs = seg.adjustedEndMs,
                originalText = seg.originalText,
                translatedText = seg.translatedText
            )
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("sync_preview_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header with Back + Save Metadata
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("sync_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                    Column {
                        Text(
                            text = "Sync & Mix Preview",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = state.videoTitle.ifBlank { "No video loaded yet" },
                            style = MaterialTheme.typography.bodySmall,
                            color = GlowCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Button(
                    onClick = onSaveSyncMetadata,
                    enabled = !state.isSavingMetadata,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.hasUnsavedChanges) ElectricViolet else NavyCardElevated
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("sync_save_metadata_button")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (state.hasUnsavedChanges) "Save*" else "Save")
                }
            }
        }

        // Video Comparison Player (Original / Dubbed / Compare A/B)
        item {
            PremiumStudioCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "A/B Synchronization Preview",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    StatusPill(
                        text = "${state.overlapCount} OVERLAPS",
                        accentColor = if (state.overlapCount == 0) StatusReady else StatusDisconnected
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SyncPreviewAudioMode.entries.forEach { mode ->
                        val selected = state.previewMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onPreviewModeChange(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricViolet.copy(alpha = 0.28f),
                                selectedLabelColor = TextPrimary
                            ),
                            modifier = Modifier.testTag("sync_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val activeUri: String? = when (state.previewMode) {
                    SyncPreviewAudioMode.ORIGINAL -> state.originalVideoUri
                    SyncPreviewAudioMode.DUBBED -> state.dubbedVideoUri
                    SyncPreviewAudioMode.COMPARE -> state.dubbedVideoUri ?: state.originalVideoUri
                }

                if (state.previewMode == SyncPreviewAudioMode.DUBBED && state.dubbedVideoUri.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianBlack,
                        border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Dubbed MP4 Not Rendered Yet",
                                style = MaterialTheme.typography.titleSmall,
                                color = StatusWarning,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "No fake dubbed audio or video is shown. Run FFmpeg Final Video Rendering with your connected backend to play and compare the actual dubbed MP4.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                } else if (!activeUri.isNullOrBlank()) {
                    val badge = when (state.previewMode) {
                        SyncPreviewAudioMode.ORIGINAL -> "ORIGINAL AUDIO"
                        SyncPreviewAudioMode.DUBBED -> "DUBBED MASTER"
                        SyncPreviewAudioMode.COMPARE ->
                            if (!state.dubbedVideoUri.isNullOrBlank()) "COMPARE: DUBBED READY" else "COMPARE: ORIGINAL (AWAITING RENDER)"
                    }
                    StudioVideoPlayer(
                        videoUriString = activeUri,
                        videoTitle = state.videoTitle.ifBlank { "Sync Preview" },
                        audioBadgeLabel = badge,
                        subtitleCues = overlaySubtitleCues,
                        subtitleDisplayMode = if (overlaySubtitleCues.isNotEmpty()) {
                            SubtitleDisplayMode.BOTH_LANGUAGES
                        } else {
                            SubtitleDisplayMode.NO_SUBTITLES
                        },
                        externalSeekMs = state.previewSeekRequestMs,
                        onExternalSeekConsumed = onPreviewSeekConsumed,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    EmptyStudioState(
                        icon = Icons.Rounded.Sync,
                        title = "No Video Linked",
                        description = "Import a video in Dubbing Studio or open an episode first to preview synchronization and audio mixing."
                    )
                }

                if (!state.savedStatusMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = state.savedStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusReady
                    )
                }
            }
        }

        // Exact Real Sync Telemetry & Automatic Fitting Controls (Zero fake percentages!)
        item {
            PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Automatic Audio Fitting & Safe Speed Limits",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(text = "${state.segments.size} SEGMENTS", accentColor = GlowCyan)
                    StatusPill(text = "${state.alignedCount} ALIGNED", accentColor = StatusReady)
                    StatusPill(text = "${state.speedAdjustedCount} SPEED-FIT", accentColor = ElectricCyan)
                    StatusPill(text = "${state.pauseExtendedCount} PAUSE-FIT", accentColor = NeonViolet)
                    if (state.splitSegmentCount > 0) {
                        StatusPill(text = "${state.splitSegmentCount} SPLIT", accentColor = ElectricViolet)
                    }
                    if (state.flaggedSegmentCount > 0) {
                        StatusPill(text = "${state.flaggedSegmentCount} FLAGGED", accentColor = StatusDisconnected)
                    }
                    if (state.pendingAudioCount > 0) {
                        StatusPill(text = "${state.pendingAudioCount} AWAITING TTS", accentColor = StatusWarning)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Safe Speed Window: ${String.format(Locale.US, "%.2fx", state.fittingConfig.minSafeSpeed)} – ${String.format(Locale.US, "%.2fx", state.fittingConfig.maxSafeSpeed)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
                Slider(
                    value = state.fittingConfig.maxSafeSpeed,
                    onValueChange = { maxSpd ->
                        onUpdateFittingConfig { it.copy(maxSafeSpeed = maxSpd.coerceIn(1.05f, 1.50f)) }
                    },
                    valueRange = 1.05f..1.50f,
                    colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan),
                    modifier = Modifier.testTag("sync_max_safe_speed_slider")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onRunAutoFitting,
                        enabled = state.segments.isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sync_run_autofit_button")
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Auto-Fit & Split")
                    }
                    OutlinedButton(
                        onClick = { showAddSegmentDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GlowCyan.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sync_add_segment_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Segment", color = GlowCyan)
                    }
                    if (hasSubtitleCuesToImport) {
                        OutlinedButton(
                            onClick = onImportSubtitleCues,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("sync_import_subtitles_button")
                        ) {
                            Icon(Icons.Rounded.ClosedCaption, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Load Subtitles", color = TextPrimary)
                        }
                    }
                }
            }
        }

        // Dialogue Timing Segment Timeline List
        item {
            Text(
                text = "Dialogue Timing Segments (${state.segments.size})",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (state.segments.isEmpty()) {
            item {
                EmptyStudioState(
                    icon = Icons.Rounded.Sync,
                    title = "No Dialogue Segments Yet",
                    description = "Load timestamped dialogue from Subtitles Studio or add segments manually to inspect audio fitting, prevent overlap, and tune timestamps.",
                    actionLabel = "Add Dialogue Segment",
                    onAction = { showAddSegmentDialog = true },
                    actionTestTag = "sync_empty_add_segment_button"
                )
            }
        } else {
            items(state.segments, key = { it.segmentId }) { segment ->
                DialogueSyncSegmentCard(
                    segment = segment,
                    isSelected = state.selectedSegmentId == segment.segmentId,
                    onPreview = { onPreviewSegment(segment) },
                    onEditTiming = { editingSegment = segment },
                    onDelete = { onDeleteSegment(segment.segmentId) }
                )
            }
        }

        // Audio Mixing Console
        item {
            AudioMixingConsoleCard(
                mixSettings = state.mixSettings,
                speakers = uniqueSpeakers,
                onUpdateMix = onUpdateMixSettings
            )
        }

        // Optional Lip-Sync Support
        item {
            LipSyncControlCard(
                lipSyncSettings = state.lipSyncSettings,
                providerStatus = providerCatalog.providerStatus,
                isAnalyzing = state.isAnalyzingLipSync,
                statusMessage = state.lipSyncStatusMessage,
                onUpdateLipSync = onUpdateLipSyncSettings,
                onAnalyzeSceneBoundaries = onAnalyzeLipSync
            )
        }

        // FFmpeg Rendering & Job Controls
        item {
            FfmpegRenderingControlCard(
                state = state,
                providerStatus = providerCatalog.providerStatus,
                onRunBackendSync = onRunBackendAudioSync,
                onRenderFfmpegMp4 = onRenderFfmpegMp4,
                onRetryJob = onRetryJob,
                onCancelJob = onCancelJob
            )
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showAddSegmentDialog) {
        val nextStart = (state.segments.maxOfOrNull { it.adjustedEndMs } ?: 0L) + 250L
        AddSyncSegmentDialog(
            suggestedStartMs = nextStart,
            profiles = voiceProfiles,
            onDismiss = { showAddSegmentDialog = false },
            onConfirm = onAddSegment
        )
    }

    editingSegment?.let { seg ->
        ManualTimingAdjustmentDialog(
            segment = seg,
            onDismiss = { editingSegment = null },
            onConfirm = { sMs, eMs, genMs, spd ->
                onApplyManualTiming(seg.segmentId, sMs, eMs, genMs, spd)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogueSyncSegmentCard(
    segment: DialogueSyncSegment,
    isSelected: Boolean,
    onPreview: () -> Unit,
    onEditTiming: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColor = when (segment.syncStatus) {
        SegmentSyncStatus.ALIGNED, SegmentSyncStatus.MANUAL_ADJUSTED -> StatusReady
        SegmentSyncStatus.SPEED_ADJUSTED, SegmentSyncStatus.SPLIT_SEGMENT -> ElectricCyan
        SegmentSyncStatus.PAUSE_EXTENDED -> NeonViolet
        SegmentSyncStatus.FLAGGED_CANNOT_FIT -> StatusDisconnected
        SegmentSyncStatus.PENDING_TTS_DURATION -> StatusWarning
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = NavyCardElevated,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = when {
                segment.syncStatus == SegmentSyncStatus.FLAGGED_CANNOT_FIT -> StatusDisconnected.copy(alpha = 0.75f)
                isSelected -> GlowCyan
                else -> NavyBorder.copy(alpha = 0.75f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sync_segment_card_${segment.index}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "#${segment.index} • ${segment.speakerLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (segment.characterName.isNotBlank()) {
                        StatusPill(text = segment.characterName, accentColor = ElectricViolet)
                    }
                }
                StatusPill(text = segment.syncStatus.label.uppercase(), accentColor = statusColor)
            }

            // Timestamps & duration metrics
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Original: ${SubtitleEngine.formatSrtTimestamp(segment.originalStartMs)} → ${SubtitleEngine.formatSrtTimestamp(segment.originalEndMs)} (${segment.originalDurationMs} ms)",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Text(
                    text = "Adjusted: ${SubtitleEngine.formatSrtTimestamp(segment.adjustedStartMs)} → ${SubtitleEngine.formatSrtTimestamp(segment.adjustedEndMs)} • Speed ${String.format(Locale.US, "%.2fx", segment.appliedSpeedFactor)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = GlowCyan
                )
                Text(
                    text = if (segment.generatedAudioDurationMs > 0L) {
                        "Generated TTS Audio: ${segment.generatedAudioDurationMs} ms (Δ ${if (segment.durationDeltaMs >= 0) "+" else ""}${segment.durationDeltaMs} ms)"
                    } else {
                        "Generated TTS Audio: Pending TTS synthesis"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            if (segment.originalText.isNotBlank()) {
                Text(
                    text = "Orig: ${segment.originalText}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            if (segment.translatedText.isNotBlank()) {
                Text(
                    text = "Dub: ${segment.translatedText}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
            }

            if (!segment.flagReason.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = StatusDisconnected.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, StatusDisconnected.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = "Timing overflow warning",
                            tint = StatusDisconnected,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = segment.flagReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusDisconnected
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onPreview,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, GlowCyan.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("sync_segment_preview_${segment.index}")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Preview", color = GlowCyan)
                }
                OutlinedButton(
                    onClick = onEditTiming,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("sync_segment_edit_${segment.index}")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = NeonViolet, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Adjust Timing", color = TextPrimary)
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("sync_segment_delete_${segment.index}")
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete segment", tint = StatusDisconnected)
                }
            }
        }
    }
}
