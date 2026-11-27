package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.compose.material3.LinearProgressIndicator
import com.example.data.local.EpisodeEntity
import com.example.data.local.PlaybackProgressEntity
import com.example.data.model.DubbingStatus
import com.example.data.model.StudioCatalog
import com.example.data.player.StreamingPlayerEngine
import com.example.data.series.SeriesValidationEngine
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDurationMillis
import com.example.ui.components.formatDurationSeconds
import com.example.ui.components.formatFileSize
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
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EpisodeItemCard(
    episode: EpisodeEntity,
    isUploadingVideo: Boolean,
    isDownloadingDubbed: Boolean,
    downloadProgressLabel: String?,
    onUploadVideo: () -> Unit,
    onPreviewOriginalVideo: () -> Unit,
    onStartDubbing: () -> Unit,
    onPlayDubbedVideo: () -> Unit,
    onDownloadDubbedVideo: () -> Unit,
    onEditEpisode: () -> Unit,
    onDeleteEpisode: () -> Unit,
    hasSavedSubtitles: Boolean = false,
    onEditSubtitles: () -> Unit = {},
    savedProgress: PlaybackProgressEntity? = null,
    modifier: Modifier = Modifier
) {
    val hasOriginal = SeriesValidationEngine.hasPlayableOriginalVideo(episode)
    val hasDubbed = SeriesValidationEngine.hasPlayableDubbedVideo(episode)
    val status = runCatching { DubbingStatus.valueOf(episode.dubbingStatus) }
        .getOrDefault(DubbingStatus.LOCAL_IMPORTED)
    val srcLangName = StudioCatalog.findLanguageByCode(episode.sourceLanguageCode).name
    val tgtLangName = StudioCatalog.findLanguageByCode(episode.targetLanguageCode).name

    val isProcessing = status in setOf(
        DubbingStatus.UPLOADING,
        DubbingStatus.EXTRACTING_AUDIO,
        DubbingStatus.TRANSCRIBING,
        DubbingStatus.TRANSLATING,
        DubbingStatus.SYNTHESIZING,
        DubbingStatus.SYNCING,
        DubbingStatus.RENDERING
    )

    val statusColor = when {
        hasDubbed -> StatusReady
        status == DubbingStatus.FAILED -> StatusDisconnected
        isProcessing || status == DubbingStatus.PENDING_BACKEND -> StatusWarning
        hasOriginal -> ElectricCyan
        else -> TextMuted
    }

    val statusLabel = when {
        hasDubbed -> "DUBBED READY"
        status == DubbingStatus.FAILED -> "DUBBING FAILED"
        isProcessing || status == DubbingStatus.PENDING_BACKEND -> status.label.uppercase()
        hasOriginal -> "ORIGINAL READY"
        else -> "NO VIDEO YET"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = NavyCardElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (hasDubbed) StatusReady.copy(alpha = 0.45f) else NavyBorder.copy(alpha = 0.75f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("episode_card_${episode.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Thumbnail + Episode Metadata
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .width(104.dp)
                        .height(74.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianBlack),
                    contentAlignment = Alignment.Center
                ) {
                    val thumbModel: Any? = when {
                        !episode.thumbnailPath.isNullOrBlank() && File(episode.thumbnailPath).exists() ->
                            File(episode.thumbnailPath)
                        !episode.dubbedThumbnailUrl.isNullOrBlank() -> episode.dubbedThumbnailUrl
                        else -> null
                    }
                    if (thumbModel != null) {
                        AsyncImage(
                            model = thumbModel,
                            contentDescription = "Episode ${episode.episodeNumber} thumbnail",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = "No episode thumbnail",
                            tint = TextMuted,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    if (episode.durationSeconds > 0L) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ObsidianBlack.copy(alpha = 0.84f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                        ) {
                            Text(
                                text = formatDurationSeconds(episode.durationSeconds),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (savedProgress != null && savedProgress.positionMs > 0L) {
                        val fraction = StreamingPlayerEngine.calculateProgressFraction(
                            positionMs = savedProgress.positionMs,
                            durationMs = savedProgress.durationMs.takeIf { it > 0L } ?: (episode.durationSeconds * 1000L)
                        )
                        if (fraction > 0f) {
                            LinearProgressIndicator(
                                progress = { fraction },
                                color = GlowCyan,
                                trackColor = ObsidianBlack.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(3.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "EP ${episode.episodeNumber} — ${episode.title}",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onEditEpisode,
                                modifier = Modifier.testTag("episode_edit_button_${episode.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Rename or edit episode",
                                    tint = GlowCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = onDeleteEpisode,
                                modifier = Modifier.testTag("episode_delete_button_${episode.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete episode",
                                    tint = StatusDisconnected,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (episode.description.isNotBlank()) {
                        Text(
                            text = episode.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = "$srcLangName → $tgtLangName",
                        style = MaterialTheme.typography.labelMedium,
                        color = GlowCyan
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(text = statusLabel, accentColor = statusColor)
                        StatusPill(
                            text = if (hasOriginal) {
                                val sizeStr = if (episode.fileSizeBytes > 0L) " • ${formatFileSize(episode.fileSizeBytes)}" else ""
                                "ORIGINAL: ATTACHED$sizeStr"
                            } else {
                                "ORIGINAL: NONE"
                            },
                            accentColor = if (hasOriginal) ElectricCyan else TextMuted
                        )
                        StatusPill(
                            text = if (hasDubbed) "DUBBED: SAVED" else "DUBBED: PENDING",
                            accentColor = if (hasDubbed) StatusReady else TextMuted
                        )
                        if (hasSavedSubtitles) {
                            StatusPill(
                                text = "SUBTITLES: SAVED",
                                accentColor = GlowCyan
                            )
                        }
                        if (savedProgress != null && savedProgress.positionMs >= 3_000L) {
                            StatusPill(
                                text = "RESUME ${formatDurationMillis(savedProgress.positionMs)}",
                                accentColor = ElectricViolet
                            )
                        }
                    }
                }
            }

            if (isDownloadingDubbed && !downloadProgressLabel.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = StatusReady,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = downloadProgressLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusReady
                    )
                }
            }

            // Working Episode Actions
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onUploadVideo,
                    enabled = !isUploadingVideo,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("episode_upload_button_${episode.id}")
                ) {
                    if (isUploadingVideo) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = GlowCyan, modifier = Modifier.size(16.dp))
                    } else {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (hasOriginal) "Replace Video" else "Upload Video", color = GlowCyan)
                }

                OutlinedButton(
                    onClick = onPreviewOriginalVideo,
                    enabled = hasOriginal,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (hasOriginal) GlowCyan.copy(alpha = 0.5f) else NavyBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("episode_preview_button_${episode.id}")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = if (hasOriginal) GlowCyan else TextMuted, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Preview", color = if (hasOriginal) TextPrimary else TextMuted)
                }

                Button(
                    onClick = onStartDubbing,
                    enabled = hasOriginal,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("episode_start_dubbing_button_${episode.id}")
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Start Dubbing")
                }

                OutlinedButton(
                    onClick = onPlayDubbedVideo,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (hasDubbed) StatusReady.copy(alpha = 0.7f) else NavyBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("episode_play_dubbed_button_${episode.id}")
                ) {
                    Icon(
                        Icons.Rounded.PlayCircleOutline,
                        contentDescription = null,
                        tint = if (hasDubbed) StatusReady else TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Play Dubbed", color = if (hasDubbed) StatusReady else TextSecondary)
                }

                OutlinedButton(
                    onClick = onDownloadDubbedVideo,
                    enabled = !isDownloadingDubbed,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (hasDubbed) NeonViolet.copy(alpha = 0.75f) else NavyBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("episode_download_dubbed_button_${episode.id}")
                ) {
                    Icon(
                        Icons.Rounded.Download,
                        contentDescription = null,
                        tint = if (hasDubbed) NeonViolet else TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Download Dubbed", color = if (hasDubbed) TextPrimary else TextSecondary)
                }

                OutlinedButton(
                    onClick = onEditSubtitles,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (hasSavedSubtitles) GlowCyan.copy(alpha = 0.8f) else ElectricCyan.copy(alpha = 0.5f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("episode_subtitles_button_${episode.id}")
                ) {
                    Icon(
                        Icons.Rounded.ClosedCaption,
                        contentDescription = null,
                        tint = if (hasSavedSubtitles) GlowCyan else ElectricCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (hasSavedSubtitles) "Edit Subtitles" else "Subtitles",
                        color = if (hasSavedSubtitles) GlowCyan else TextPrimary
                    )
                }
            }
        }
    }
}
