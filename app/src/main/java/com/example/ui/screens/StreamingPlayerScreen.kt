package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SubtitlesOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.StudioCatalog
import com.example.data.player.EmbeddedAudioTrackOption
import com.example.data.player.PlayerAudioVersion
import com.example.data.player.StreamingRangeSupport
import com.example.data.subtitles.SubtitleAppearanceSettings
import com.example.data.subtitles.SubtitleDisplayMode
import com.example.data.subtitles.SubtitlePosition
import com.example.ui.components.PremiumStudioCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioVideoPlayer
import com.example.ui.components.formatDurationMillis
import com.example.ui.components.formatDurationSeconds
import com.example.ui.components.formatFileSize
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCardElevated
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.StatusDisconnected
import com.example.ui.theme.StatusReady
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.StreamingPlayerWorkspaceState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StreamingPlayerScreen(
    state: StreamingPlayerWorkspaceState,
    onBack: () -> Unit,
    onSwitchAudioVersion: (PlayerAudioVersion) -> Unit,
    onToggleCompareAb: (Boolean) -> Unit,
    onPlaybackSpeedChanged: (Float) -> Unit,
    onEmbeddedAudioTracksDiscovered: (List<EmbeddedAudioTrackOption>) -> Unit,
    onSelectEmbeddedAudioTrack: (Int) -> Unit,
    onPlaybackProgress: (positionMs: Long, durationMs: Long) -> Unit,
    onSubtitleDisplayModeChange: (SubtitleDisplayMode) -> Unit,
    onUpdateSubtitleAppearance: ((SubtitleAppearanceSettings) -> SubtitleAppearanceSettings) -> Unit,
    onRetryStreamResolution: () -> Unit,
    onDownloadMp4: () -> Unit,
    onOpenSubtitlesStudio: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val srcLangName = StudioCatalog.findLanguageByCode(state.sourceLanguageCode).name
    val tgtLangName = StudioCatalog.findLanguageByCode(state.targetLanguageCode).name

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("streaming_player_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header Row
        item(key = "player_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("player_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = TextPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.title.ifBlank { stringResource(R.string.player_streaming_title) },
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaLine = buildString {
                        if (state.subtitleLabel.isNotBlank()) append(state.subtitleLabel)
                        if (state.durationSeconds > 0L) {
                            if (isNotEmpty()) append(" • ")
                            append(formatDurationSeconds(state.durationSeconds))
                        }
                        if (state.processingStatusLabel.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(state.processingStatusLabel)
                        }
                    }
                    if (metaLine.isNotBlank()) {
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (state.resumePositionMs >= 3_000L) {
                    StatusPill(
                        text = "RESUME ${formatDurationMillis(state.resumePositionMs)}",
                        accentColor = GlowCyan
                    )
                }
            }
        }

        // Main Hardware-Accelerated Streaming Video Player
        item(key = "player_viewport") {
            if (state.isResolvingStream) {
                PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = ElectricCyan,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "Resolving authenticated stream & verifying HTTP Byte-Range...",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                val activeBadge = when {
                    state.activeVersion == PlayerAudioVersion.COMPARE_AB && state.compareShowingDubbed ->
                        "COMPARE A/B • DUBBED ($tgtLangName)"
                    state.activeVersion == PlayerAudioVersion.COMPARE_AB ->
                        "COMPARE A/B • ORIGINAL ($srcLangName)"
                    state.activeVersion == PlayerAudioVersion.DUBBED ->
                        "DUBBED AUDIO • $tgtLangName"
                    else ->
                        "ORIGINAL AUDIO • $srcLangName"
                }

                StudioVideoPlayer(
                    videoUriString = state.resolvedStreamUrl.orEmpty(),
                    videoTitle = state.title,
                    initialPositionMs = state.resumePositionMs.toInt(),
                    autoPlay = false,
                    audioBadgeLabel = activeBadge,
                    subtitleCues = state.subtitleCues,
                    subtitleDisplayMode = state.subtitleDisplayMode,
                    subtitleAppearance = state.subtitleAppearance,
                    authHeaders = state.authHeaders,
                    initialPlaybackSpeed = state.playbackSpeed,
                    onPlaybackSpeedChanged = onPlaybackSpeedChanged,
                    selectedEmbeddedAudioTrackIndex = state.selectedEmbeddedAudioTrackIndex,
                    onEmbeddedAudioTracksDiscovered = onEmbeddedAudioTracksDiscovered,
                    onPlaybackProgress = onPlaybackProgress,
                    autoHideControls = true,
                    onRetryRequested = onRetryStreamResolution,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Original / Dubbed / Compare A/B & Embedded Audio Track Switcher
        item(key = "version_audio_card") {
            PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = GlowCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Video Version & Audio Tracks",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    StatusPill(
                        text = if (state.hasDubbedVideo) "ORIGINAL + DUBBED" else "ORIGINAL ONLY",
                        accentColor = if (state.hasDubbedVideo) StatusReady else ElectricCyan
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.activeVersion == PlayerAudioVersion.ORIGINAL,
                        onClick = { onSwitchAudioVersion(PlayerAudioVersion.ORIGINAL) },
                        enabled = state.hasOriginalVideo,
                        label = { Text("Original ($srcLangName)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricViolet.copy(alpha = 0.28f),
                            selectedLabelColor = TextPrimary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("player_version_original_chip")
                    )

                    FilterChip(
                        selected = state.activeVersion == PlayerAudioVersion.DUBBED,
                        onClick = { onSwitchAudioVersion(PlayerAudioVersion.DUBBED) },
                        label = {
                            Text(if (state.hasDubbedVideo) "Dubbed ($tgtLangName)" else "Dubbed (Not Ready)")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StatusReady.copy(alpha = 0.22f),
                            selectedLabelColor = StatusReady
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("player_version_dubbed_chip")
                    )

                    FilterChip(
                        selected = state.activeVersion == PlayerAudioVersion.COMPARE_AB,
                        onClick = { onSwitchAudioVersion(PlayerAudioVersion.COMPARE_AB) },
                        label = { Text("Compare A/B") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.CompareArrows,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                            selectedLabelColor = GlowCyan
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("player_version_compare_chip")
                    )
                }

                if (state.activeVersion == PlayerAudioVersion.COMPARE_AB) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onToggleCompareAb(false) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (!state.compareShowingDubbed) ElectricViolet else NavyCardElevated
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("player_compare_a_original_button")
                        ) {
                            Text("A: Original", color = TextPrimary)
                        }
                        Button(
                            onClick = { onToggleCompareAb(true) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.compareShowingDubbed) ElectricCyan else NavyCardElevated
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("player_compare_b_dubbed_button")
                        ) {
                            Text(
                                text = "B: Dubbed",
                                color = if (state.compareShowingDubbed) TextPrimary else GlowCyan
                            )
                        }
                    }
                    Text(
                        text = "Switches between Original and Dubbed streams while preserving your exact playback timestamp.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                // Live container audio track switcher (only displayed when container actually has > 1 audio track)
                if (state.embeddedAudioTracks.size > 1) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Embedded Audio Tracks (${state.embeddedAudioTracks.size} detected)",
                        style = MaterialTheme.typography.labelMedium,
                        color = GlowCyan
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.embeddedAudioTracks.forEach { track ->
                            val selected = track.trackIndex == state.selectedEmbeddedAudioTrackIndex
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectEmbeddedAudioTrack(track.trackIndex) },
                                label = { Text(track.displayLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCyan.copy(alpha = 0.25f),
                                    selectedLabelColor = GlowCyan
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("player_audio_track_chip_${track.trackIndex}")
                            )
                        }
                    }
                }
            }
        }

        // Streaming & HTTP 206 Byte-Range Verification Card
        item(key = "streaming_diagnostics_card") {
            val (badgeText, badgeColor, badgeIcon, explanation) = when (val rs = state.rangeSupport) {
                is StreamingRangeSupport.HttpRangeVerified -> Quad(
                    "HTTP 206 RANGE VERIFIED",
                    StatusReady,
                    Icons.Rounded.CloudDone,
                    buildString {
                        append("Progressive byte-range streaming active (HTTP 206 Partial Content). Seeking streams directly from backend without downloading the entire file.")
                        if (rs.contentLengthBytes > 0L) {
                            append(" Stream size: ${formatFileSize(rs.contentLengthBytes)}.")
                        }
                    }
                )
                is StreamingRangeSupport.LocalDeviceMedia -> Quad(
                    "LOCAL DEVICE STREAM",
                    ElectricCyan,
                    Icons.Rounded.Http,
                    "Playing directly from device storage descriptor without copying the full video into memory. Connect a cloud backend endpoint to stream remote MP4 assets via HTTP 206 Range."
                )
                is StreamingRangeSupport.HttpRangeUnsupported -> Quad(
                    "HTTP RANGE UNSUPPORTED",
                    StatusWarning,
                    Icons.Rounded.CloudOff,
                    rs.reason
                )
                is StreamingRangeSupport.AuthRequired -> Quad(
                    "AUTH TOKEN REQUIRED",
                    StatusDisconnected,
                    Icons.Rounded.Lock,
                    rs.reason
                )
                is StreamingRangeSupport.Unreachable -> Quad(
                    "STREAM UNREACHABLE",
                    StatusDisconnected,
                    Icons.Rounded.CloudOff,
                    rs.reason
                )
                StreamingRangeSupport.Unknown -> Quad(
                    "NO STREAM SOURCE",
                    TextMuted,
                    Icons.Rounded.CloudOff,
                    "No playable local file or remote streaming endpoint is currently attached to this item."
                )
            }

            PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = null,
                            tint = badgeColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Streaming & Range Status",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    StatusPill(text = badgeText, accentColor = badgeColor)
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                if (!state.streamStatusNotice.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = state.streamStatusNotice,
                        style = MaterialTheme.typography.labelSmall,
                        color = GlowCyan
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onRetryStreamResolution,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("player_retry_stream_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = GlowCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Verify Stream", color = GlowCyan)
                    }

                    Button(
                        onClick = onDownloadMp4,
                        enabled = !state.isDownloading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("player_download_mp4_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download MP4")
                    }
                }
            }
        }

        // Integrated Part 7 Live Subtitle Controls Card
        item(key = "subtitle_controls_card") {
            val subtitlesEnabled = state.subtitleDisplayMode != SubtitleDisplayMode.NO_SUBTITLES
            PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (subtitlesEnabled) Icons.Rounded.ClosedCaption else Icons.Rounded.SubtitlesOff,
                            contentDescription = null,
                            tint = if (subtitlesEnabled) GlowCyan else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Subtitles (Part 7 Sync)",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (state.subtitleCues.isNotEmpty()) {
                                    "${state.subtitleCues.size} synchronized subtitle cue(s) loaded"
                                } else {
                                    "No saved subtitle tracks attached to this video yet"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Switch(
                        checked = subtitlesEnabled,
                        onCheckedChange = { checked ->
                            onSubtitleDisplayModeChange(
                                if (checked) SubtitleDisplayMode.BOTH_LANGUAGES else SubtitleDisplayMode.NO_SUBTITLES
                            )
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = GlowCyan,
                            checkedTrackColor = ElectricViolet.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier.testTag("player_subtitle_toggle_switch")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Subtitle Language / Track Mode Chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        SubtitleDisplayMode.ORIGINAL_ONLY to "Original ($srcLangName)",
                        SubtitleDisplayMode.TRANSLATED_ONLY to "Translated ($tgtLangName)",
                        SubtitleDisplayMode.BOTH_LANGUAGES to "Both Languages",
                        SubtitleDisplayMode.NO_SUBTITLES to "Off"
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = state.subtitleDisplayMode == mode,
                            onClick = { onSubtitleDisplayModeChange(mode) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricViolet.copy(alpha = 0.28f),
                                selectedLabelColor = GlowCyan
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("player_subtitle_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                if (subtitlesEnabled) {
                    Spacer(modifier = Modifier.height(12.dp))

                    // Live Font Size Slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Subtitle Size", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Text(
                            text = "${state.subtitleAppearance.fontSizeSp.toInt()} sp",
                            style = MaterialTheme.typography.labelMedium,
                            color = GlowCyan
                        )
                    }
                    Slider(
                        value = state.subtitleAppearance.fontSizeSp,
                        onValueChange = { sz ->
                            onUpdateSubtitleAppearance { it.copy(fontSizeSp = sz) }
                        },
                        valueRange = 12f..30f,
                        colors = SliderDefaults.colors(
                            thumbColor = GlowCyan,
                            activeTrackColor = ElectricViolet,
                            inactiveTrackColor = NavyBorder
                        ),
                        modifier = Modifier.testTag("player_subtitle_size_slider")
                    )

                    // Live Background Opacity Slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Background Opacity", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Text(
                            text = "${(state.subtitleAppearance.backgroundOpacity * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = GlowCyan
                        )
                    }
                    Slider(
                        value = state.subtitleAppearance.backgroundOpacity,
                        onValueChange = { op ->
                            onUpdateSubtitleAppearance { it.copy(backgroundOpacity = op) }
                        },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricCyan,
                            activeTrackColor = ElectricCyan,
                            inactiveTrackColor = NavyBorder
                        ),
                        modifier = Modifier.testTag("player_subtitle_opacity_slider")
                    )

                    // Live Position Selector (Top / Middle / Bottom)
                    Text("Subtitle Position", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SubtitlePosition.entries.forEach { pos ->
                            FilterChip(
                                selected = state.subtitleAppearance.position == pos,
                                onClick = {
                                    onUpdateSubtitleAppearance { it.copy(position = pos) }
                                },
                                label = { Text(pos.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCyan.copy(alpha = 0.25f),
                                    selectedLabelColor = GlowCyan
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("player_subtitle_position_${pos.name.lowercase()}")
                            )
                        }
                    }
                }

                if (onOpenSubtitlesStudio != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenSubtitlesStudio,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NeonViolet.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("player_open_subtitles_studio_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ClosedCaption,
                            contentDescription = null,
                            tint = GlowCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit or Generate Subtitles in Subtitles Studio", color = TextPrimary)
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
