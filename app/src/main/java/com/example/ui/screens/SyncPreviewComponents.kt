package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CharacterVoiceProfileEntity
import com.example.data.model.PipelineProviderStatus
import com.example.data.model.ProviderConnectionStatus
import com.example.data.subtitles.SubtitleEngine
import com.example.data.sync.AudioMixSettings
import com.example.data.sync.DialogueSyncSegment
import com.example.data.sync.LipSyncSettings
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.PremiumStudioCard
import com.example.ui.components.StatusPill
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
import java.util.Locale

@Composable
fun AudioMixingConsoleCard(
    mixSettings: AudioMixSettings,
    speakers: List<Pair<String, String>>,
    onUpdateMix: ((AudioMixSettings) -> AudioMixSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    PremiumStudioCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sync_audio_mixing_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Audio Mixing Console",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            StatusPill(
                text = if (mixSettings.suppressOriginalDialogueWhenDubbing) "ANTI-DUPLICATE ON" else "MANUAL MIX",
                accentColor = if (mixSettings.suppressOriginalDialogueWhenDubbing) StatusReady else StatusWarning
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Prevent duplicate original dialogue toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Suppress Original Dialogue When Dubbing",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Mutes original spoken vocals automatically when dubbed voices are active to prevent duplicate voices.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Switch(
                checked = mixSettings.suppressOriginalDialogueWhenDubbing,
                onCheckedChange = { checked ->
                    onUpdateMix {
                        it.copy(
                            suppressOriginalDialogueWhenDubbing = checked,
                            originalDialogueVolume = if (checked) 0f else it.originalDialogueVolume
                        )
                    }
                },
                colors = SwitchDefaults.colors(checkedTrackColor = ElectricViolet),
                modifier = Modifier.testTag("sync_suppress_original_dialogue_switch")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        val effectiveOriginalVol = mixSettings.effectiveOriginalDialogueVolume()
        MixSliderRow(
            label = if (mixSettings.suppressOriginalDialogueWhenDubbing && mixSettings.dubbedVoiceVolume > 0.01f) {
                "Original Dialogue Volume (Muted by Guard)"
            } else {
                "Original Dialogue Volume"
            },
            value = effectiveOriginalVol,
            enabled = !(mixSettings.suppressOriginalDialogueWhenDubbing && mixSettings.dubbedVoiceVolume > 0.01f),
            valueRange = 0f..1f,
            accent = ElectricCyan,
            onValueChange = { v -> onUpdateMix { it.copy(originalDialogueVolume = v) } },
            testTag = "sync_slider_original_dialogue"
        )

        MixSliderRow(
            label = "Dubbed Voice Volume",
            value = mixSettings.dubbedVoiceVolume,
            enabled = true,
            valueRange = 0f..1.5f,
            accent = ElectricViolet,
            onValueChange = { v -> onUpdateMix { it.copy(dubbedVoiceVolume = v) } },
            testTag = "sync_slider_dubbed_voice"
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Preserve Background Audio (BGM & SFX)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Retains separated music & sound effects bed where stem separation is supported by the backend.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Switch(
                checked = mixSettings.preserveBackgroundAudio,
                onCheckedChange = { enabled ->
                    onUpdateMix { it.copy(preserveBackgroundAudio = enabled) }
                },
                colors = SwitchDefaults.colors(checkedTrackColor = ElectricCyan),
                modifier = Modifier.testTag("sync_preserve_bgm_switch")
            )
        }

        if (mixSettings.preserveBackgroundAudio) {
            Spacer(modifier = Modifier.height(6.dp))
            MixSliderRow(
                label = "Background Music (BGM) Volume",
                value = mixSettings.backgroundMusicVolume,
                enabled = true,
                valueRange = 0f..1.5f,
                accent = GlowCyan,
                onValueChange = { v -> onUpdateMix { it.copy(backgroundMusicVolume = v) } },
                testTag = "sync_slider_bgm"
            )
            MixSliderRow(
                label = "Sound Effects (SFX) Volume",
                value = mixSettings.soundEffectsVolume,
                enabled = true,
                valueRange = 0f..1.5f,
                accent = NeonViolet,
                onValueChange = { v -> onUpdateMix { it.copy(soundEffectsVolume = v) } },
                testTag = "sync_slider_sfx"
            )
        }

        if (speakers.isNotEmpty()) {
            HorizontalDivider(color = NavyBorder.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 10.dp))
            Text(
                text = "Per-Speaker Volume Controls",
                style = MaterialTheme.typography.labelLarge,
                color = GlowCyan,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            speakers.forEach { (speakerId, speakerLabel) ->
                val currentVol = mixSettings.volumeForSpeaker(speakerId)
                MixSliderRow(
                    label = speakerLabel,
                    value = currentVol,
                    enabled = true,
                    valueRange = 0f..1.5f,
                    accent = ElectricViolet,
                    onValueChange = { v ->
                        onUpdateMix {
                            it.copy(speakerVolumes = it.speakerVolumes + (speakerId to v))
                        }
                    },
                    testTag = "sync_slider_speaker_$speakerId"
                )
            }
        }
    }
}

@Composable
private fun MixSliderRow(
    label: String,
    value: Float,
    enabled: Boolean,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: androidx.compose.ui.graphics.Color,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) TextPrimary else TextMuted
            )
            Text(
                text = "${(value * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) accent else TextMuted,
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
fun LipSyncControlCard(
    lipSyncSettings: LipSyncSettings,
    providerStatus: PipelineProviderStatus,
    isAnalyzing: Boolean,
    statusMessage: String?,
    onUpdateLipSync: ((LipSyncSettings) -> LipSyncSettings) -> Unit,
    onAnalyzeSceneBoundaries: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isConnected = providerStatus.lipSync == ProviderConnectionStatus.CONNECTED_CLOUD
    PremiumStudioCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sync_lipsync_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    Icons.Rounded.FaceRetouchingNatural,
                    contentDescription = null,
                    tint = GlowCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Optional Lip-Sync Integration",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = providerStatus.lipSyncProviderName,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            StatusPill(
                text = if (isConnected) "PROVIDER CONNECTED" else "NOT CONNECTED",
                accentColor = if (isConnected) StatusReady else StatusWarning
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Enable Lip-Sync Processing",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Runs only when a compatible lip-sync provider is connected. Original video frames are preserved when unavailable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Switch(
                checked = lipSyncSettings.enabled,
                onCheckedChange = { enabled ->
                    onUpdateLipSync { it.copy(enabled = enabled) }
                },
                colors = SwitchDefaults.colors(checkedTrackColor = ElectricViolet),
                modifier = Modifier.testTag("sync_lipsync_enable_switch")
            )
        }

        if (lipSyncSettings.enabled) {
            Spacer(modifier = Modifier.height(8.dp))
            MixSliderRow(
                label = "Scene Boundary Sensitivity",
                value = lipSyncSettings.sceneBoundarySensitivity,
                enabled = true,
                valueRange = 0.2f..1.0f,
                accent = GlowCyan,
                onValueChange = { v -> onUpdateLipSync { it.copy(sceneBoundarySensitivity = v) } },
                testTag = "sync_lipsync_sensitivity_slider"
            )
            OutlinedButton(
                onClick = onAnalyzeSceneBoundaries,
                enabled = !isAnalyzing,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("sync_lipsync_analyze_button")
            ) {
                if (isAnalyzing) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = GlowCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Analyzing Scene Boundaries...", color = GlowCyan)
                } else {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Analyze Dialogue & Scene Boundaries", color = TextPrimary)
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianBlack.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusWarning,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FfmpegRenderingControlCard(
    state: AudioSyncWorkspaceState,
    providerStatus: PipelineProviderStatus,
    onRunBackendSync: () -> Unit,
    onRenderFfmpegMp4: () -> Unit,
    onRetryJob: () -> Unit,
    onCancelJob: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ffmpegConnected = providerStatus.ffmpegRendering == ProviderConnectionStatus.CONNECTED_CLOUD
    PremiumStudioCard(
        highlighted = true,
        modifier = modifier
            .fillMaxWidth()
            .testTag("sync_ffmpeg_render_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    Icons.Rounded.MovieCreation,
                    contentDescription = null,
                    tint = ElectricViolet,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "FFmpeg Final Video Rendering",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = providerStatus.ffmpegProviderName,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            StatusPill(
                text = if (ffmpegConnected) "FFMPEG READY" else "BACKEND REQUIRED",
                accentColor = if (ffmpegConnected) StatusReady else StatusWarning
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Preserves original video resolution & aspect ratio • Maintains video duration • Keeps A/V synced • Exports MP4 to My Library.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        if (state.ffmpegFilterGraph.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianBlack,
                border = BorderStroke(1.dp, NavyBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "Generated FFmpeg filter_complex",
                        style = MaterialTheme.typography.labelSmall,
                        color = GlowCyan
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = state.ffmpegFilterGraph,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = TextSecondary,
                        maxLines = 4
                    )
                }
            }
        }

        if (!state.renderStatusMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = state.renderStatusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = GlowCyan
            )
        }

        if (!state.syncErrorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            ErrorBanner(message = state.syncErrorMessage)
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = onRunBackendSync,
            enabled = !state.isSyncingBackend,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("sync_run_backend_sync_button")
        ) {
            if (state.isSyncingBackend) {
                CircularProgressIndicator(strokeWidth = 2.dp, color = GlowCyan, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Running Backend Audio Sync...", color = GlowCyan)
            } else {
                Icon(Icons.Rounded.Sync, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Run Backend Audio Sync (POST /audio-sync)", color = TextPrimary)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        GradientPrimaryButton(
            text = if (state.isRenderingFfmpeg) "Submitting FFmpeg Render..." else "Render Final MP4 via FFmpeg",
            icon = Icons.Rounded.MovieCreation,
            enabled = !state.isRenderingFfmpeg,
            onClick = onRenderFfmpegMp4,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sync_render_ffmpeg_button")
        )

        if (!state.activeRenderJobId.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRetryJob,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, GlowCyan.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("sync_retry_job_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retry / Resume Job", color = GlowCyan)
                }
                OutlinedButton(
                    onClick = onCancelJob,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StatusDisconnected.copy(alpha = 0.7f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("sync_cancel_job_button")
                ) {
                    Icon(Icons.Rounded.Cancel, contentDescription = null, tint = StatusDisconnected, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cancel Job", color = StatusDisconnected)
                }
            }
        }
    }
}

@Composable
fun ManualTimingAdjustmentDialog(
    segment: DialogueSyncSegment,
    onDismiss: () -> Unit,
    onConfirm: (adjustedStartMs: Long, adjustedEndMs: Long, generatedDurationMs: Long, speedFactor: Float) -> String?
) {
    var startRaw by remember(segment.segmentId) {
        mutableStateOf(SubtitleEngine.formatSrtTimestamp(segment.adjustedStartMs))
    }
    var endRaw by remember(segment.segmentId) {
        mutableStateOf(SubtitleEngine.formatSrtTimestamp(segment.adjustedEndMs))
    }
    var generatedMsRaw by remember(segment.segmentId) {
        mutableStateOf(segment.generatedAudioDurationMs.toString())
    }
    var speedFactor by remember(segment.segmentId) {
        mutableFloatStateOf(segment.appliedSpeedFactor)
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCardElevated,
        title = {
            Text(
                text = "Adjust Timing — Segment #${segment.index}",
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Original slot: ${SubtitleEngine.formatSrtTimestamp(segment.originalStartMs)} → ${SubtitleEngine.formatSrtTimestamp(segment.originalEndMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = GlowCyan
                )
                OutlinedTextField(
                    value = startRaw,
                    onValueChange = { startRaw = it; errorMessage = null },
                    label = { Text("Adjusted Start (HH:MM:SS,mmm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = endRaw,
                    onValueChange = { endRaw = it; errorMessage = null },
                    label = { Text("Adjusted End (HH:MM:SS,mmm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = generatedMsRaw,
                    onValueChange = { generatedMsRaw = it.filter { ch -> ch.isDigit() }; errorMessage = null },
                    label = { Text("Measured TTS Duration (ms)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Speech Speed: ${String.format(Locale.US, "%.2fx", speedFactor)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
                Slider(
                    value = speedFactor,
                    onValueChange = { speedFactor = it },
                    valueRange = 0.65f..1.60f,
                    colors = SliderDefaults.colors(thumbColor = ElectricViolet, activeTrackColor = ElectricViolet)
                )
                if (!errorMessage.isNullOrBlank()) {
                    ErrorBanner(message = errorMessage!!)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sMs = SubtitleEngine.parseTimestampMs(startRaw)
                    val eMs = SubtitleEngine.parseTimestampMs(endRaw)
                    val genMs = generatedMsRaw.toLongOrNull() ?: 0L
                    if (sMs == null || eMs == null) {
                        errorMessage = "Enter valid timestamps in HH:MM:SS,mmm format."
                        return@Button
                    }
                    val err = onConfirm(sMs, eMs, genMs, speedFactor)
                    if (err != null) {
                        errorMessage = err
                    } else {
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
            ) {
                Text("Apply Timing")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddSyncSegmentDialog(
    suggestedStartMs: Long,
    profiles: List<CharacterVoiceProfileEntity>,
    onDismiss: () -> Unit,
    onConfirm: (
        startMs: Long,
        endMs: Long,
        generatedDurationMs: Long,
        speakerLabel: String,
        characterId: Long?,
        originalText: String,
        translatedText: String
    ) -> String?
) {
    var startRaw by remember { mutableStateOf(SubtitleEngine.formatSrtTimestamp(suggestedStartMs)) }
    var endRaw by remember { mutableStateOf(SubtitleEngine.formatSrtTimestamp(suggestedStartMs + 3_000L)) }
    var genMsRaw by remember { mutableStateOf("0") }
    var speakerLabel by remember { mutableStateOf("Speaker 1") }
    var selectedCharacterId by remember { mutableStateOf<Long?>(profiles.firstOrNull()?.id) }
    var originalText by remember { mutableStateOf("") }
    var translatedText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCardElevated,
        title = { Text("Add Dialogue Sync Segment", color = TextPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = startRaw,
                    onValueChange = { startRaw = it; errorMessage = null },
                    label = { Text("Original Start (HH:MM:SS,mmm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = endRaw,
                    onValueChange = { endRaw = it; errorMessage = null },
                    label = { Text("Original End (HH:MM:SS,mmm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = genMsRaw,
                    onValueChange = { genMsRaw = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Generated TTS Audio Duration (ms, 0 if pending)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = speakerLabel,
                    onValueChange = { speakerLabel = it },
                    label = { Text("Speaker Label (e.g. Speaker 1)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (profiles.isNotEmpty()) {
                    Text("Character Profile", style = MaterialTheme.typography.labelSmall, color = GlowCyan)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        profiles.take(6).forEach { profile ->
                            FilterChip(
                                selected = selectedCharacterId == profile.id,
                                onClick = {
                                    selectedCharacterId = if (selectedCharacterId == profile.id) null else profile.id
                                },
                                label = { Text(profile.characterName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricViolet.copy(alpha = 0.25f),
                                    selectedLabelColor = TextPrimary
                                )
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = originalText,
                    onValueChange = { originalText = it; errorMessage = null },
                    label = { Text("Original Dialogue") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = translatedText,
                    onValueChange = { translatedText = it; errorMessage = null },
                    label = { Text("Translated Dialogue") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (!errorMessage.isNullOrBlank()) {
                    ErrorBanner(message = errorMessage!!)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sMs = SubtitleEngine.parseTimestampMs(startRaw)
                    val eMs = SubtitleEngine.parseTimestampMs(endRaw)
                    val gMs = genMsRaw.toLongOrNull() ?: 0L
                    if (sMs == null || eMs == null) {
                        errorMessage = "Enter valid timestamps in HH:MM:SS,mmm format."
                        return@Button
                    }
                    val err = onConfirm(sMs, eMs, gMs, speakerLabel, selectedCharacterId, originalText, translatedText)
                    if (err != null) {
                        errorMessage = err
                    } else {
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
            ) {
                Text("Add Segment")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
