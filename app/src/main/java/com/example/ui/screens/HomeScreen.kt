package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.backend.BackendCapability
import com.example.backend.BackendConnectionState
import com.example.backend.upload.UploadTaskStatus
import com.example.data.local.LibraryVideoEntity
import com.example.data.local.PlaybackProgressEntity
import com.example.data.local.ProcessingJobEntity
import com.example.data.local.UploadSessionEntity
import com.example.data.model.DubbingStatus
import com.example.data.model.StudioCatalog
import com.example.data.player.StreamingPlayerEngine
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.PremiumStudioCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioBrandHeader
import com.example.ui.components.StudioSectionHeader
import com.example.ui.components.formatDurationSeconds
import com.example.ui.components.formatFileSize
import com.example.ui.navigation.StudioRoutes
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyCardElevated
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusDisconnected
import com.example.ui.theme.StatusReady
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StudioGradients
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File

private data class StudioShortcutItem(
    val route: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val icon: ImageVector,
    val accent: Color,
    val testTag: String
)

@Composable
fun HomeScreen(
    libraryVideos: List<LibraryVideoEntity>,
    seriesCount: Int,
    voiceProfileCount: Int,
    uploadSessions: List<UploadSessionEntity>,
    processingJobs: List<ProcessingJobEntity>,
    playbackProgressByKey: Map<String, PlaybackProgressEntity>,
    maxDurationSeconds: Long,
    backendConnectionState: BackendConnectionState,
    capabilities: List<BackendCapability>,
    onNavigate: (String) -> Unit,
    onPlayRecentVideo: (LibraryVideoEntity) -> Unit,
    onBackendStatusClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeUploads = remember(uploadSessions) {
        uploadSessions.filter {
            val st = runCatching { UploadTaskStatus.valueOf(it.status) }.getOrDefault(UploadTaskStatus.QUEUED)
            st != UploadTaskStatus.COMPLETED && st != UploadTaskStatus.CANCELLED
        }
    }

    val activeJobs = remember(processingJobs) {
        processingJobs.filter {
            it.stage != DubbingStatus.COMPLETED.name && it.stage != DubbingStatus.CANCELLED.name
        }
    }

    val recentVideos = remember(libraryVideos) {
        libraryVideos.sortedByDescending { it.createdAt }.take(8)
    }

    val shortcuts = listOf(
        StudioShortcutItem(
            route = StudioRoutes.LIBRARY,
            title = "My Library",
            subtitle = "Stream, play, rename & download saved videos.",
            badge = "${libraryVideos.size} VIDEOS",
            icon = Icons.Rounded.VideoLibrary,
            accent = ElectricCyan,
            testTag = "home_card_library"
        ),
        StudioShortcutItem(
            route = StudioRoutes.SERIES,
            title = "Anime & Series",
            subtitle = "Seasons, episodes & series voice cast continuity.",
            badge = "$seriesCount SERIES",
            icon = Icons.Rounded.MovieFilter,
            accent = NeonViolet,
            testTag = "home_card_series"
        ),
        StudioShortcutItem(
            route = StudioRoutes.VOICES,
            title = "Character Voices",
            subtitle = "Reusable TTS voice IDs, pitch, speed & style.",
            badge = "$voiceProfileCount PROFILES",
            icon = Icons.Rounded.RecordVoiceOver,
            accent = GlowCyan,
            testTag = "home_card_voices"
        ),
        StudioShortcutItem(
            route = StudioRoutes.SUBTITLES,
            title = "Subtitle Studio",
            subtitle = "Original & translated cues, styling & SRT/VTT.",
            badge = "SRT • VTT",
            icon = Icons.Rounded.ClosedCaption,
            accent = ElectricViolet,
            testTag = "home_card_subtitles"
        ),
        StudioShortcutItem(
            route = StudioRoutes.UPLOADS,
            title = "Upload Manager",
            subtitle = "Resumable 6-hour chunk uploads & job queue.",
            badge = "${activeUploads.size} ACTIVE",
            icon = Icons.Rounded.CloudUpload,
            accent = StatusReady,
            testTag = "home_card_uploads"
        ),
        StudioShortcutItem(
            route = StudioRoutes.SYNC_PREVIEW,
            title = "Audio Sync & Mix",
            subtitle = "Dialogue timing, BGM/SFX mix & FFmpeg render.",
            badge = "SYNC ENGINE",
            icon = Icons.Rounded.Sync,
            accent = ElectricCyan,
            testTag = "home_card_sync"
        )
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("home_dashboard_screen"),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        StudioBrandHeader(
            onBackendStatusClick = onBackendStatusClick,
            backendConnectionState = backendConnectionState
        )

        // Hero Studio Showcase Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .border(1.2.dp, StudioGradients.cardBorderAccent, RoundedCornerShape(24.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero_1795348585098),
                contentDescription = stringResource(R.string.cd_studio_hero),
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(StudioGradients.heroScrim)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(text = "ANY-TO-ANY DUBBING", accentColor = GlowCyan)
                    StatusPill(text = "UP TO ${formatDurationSeconds(maxDurationSeconds)}", accentColor = NeonViolet)
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.brand_full_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Cinematic AI dubbing suite for films, anime seasons, character voice continuity, subtitles, and 6-hour resumable uploads.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }

                // Live studio counters from real Room persistence
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudioMetricTile(
                        label = "LIBRARY",
                        value = libraryVideos.size.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    StudioMetricTile(
                        label = "SERIES",
                        value = seriesCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    StudioMetricTile(
                        label = "VOICES",
                        value = voiceProfileCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    StudioMetricTile(
                        label = "QUEUE",
                        value = (activeUploads.size + activeJobs.size).toString(),
                        modifier = Modifier.weight(1f)
                    )
                }

                GradientPrimaryButton(
                    text = "New Dubbing",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = { onNavigate(StudioRoutes.DUBBING) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_hero_start_dubbing_button")
                )
            }
        }

        // Continue Processing Section (Real active/paused uploads & processing jobs)
        if (activeUploads.isNotEmpty() || activeJobs.isNotEmpty()) {
            StudioSectionHeader(
                title = "Continue Processing",
                subtitle = "Resume interrupted uploads and inspect live backend jobs",
                trailing = {
                    OutlinedButton(
                        onClick = { onNavigate(StudioRoutes.UPLOADS) },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("home_continue_open_uploads")
                    ) {
                        Text("Open Queue", color = GlowCyan, style = MaterialTheme.typography.labelMedium)
                    }
                }
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                activeUploads.take(3).forEach { session ->
                    val pct = if (session.fileSizeBytes > 0L) {
                        ((session.bytesUploaded * 100L) / session.fileSizeBytes).toInt().coerceIn(0, 100)
                    } else {
                        0
                    }
                    val st = runCatching { UploadTaskStatus.valueOf(session.status) }
                        .getOrDefault(UploadTaskStatus.QUEUED)
                    val accent = when (st) {
                        UploadTaskStatus.UPLOADING, UploadTaskStatus.RESUMING -> GlowCyan
                        UploadTaskStatus.PAUSED, UploadTaskStatus.QUEUED -> StatusWarning
                        else -> StatusDisconnected
                    }

                    PremiumStudioCard(
                        onClick = { onNavigate(StudioRoutes.UPLOADS) },
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_active_upload_${session.sessionId}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.fileName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatFileSize(session.bytesUploaded)} / ${formatFileSize(session.fileSizeBytes)} • $pct%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            StatusPill(text = st.label.uppercase(), accentColor = accent)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { pct / 100f },
                            color = accent,
                            trackColor = NavyBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }

                activeJobs.take(3).forEach { job ->
                    val stageEnum = runCatching { DubbingStatus.valueOf(job.stage) }
                        .getOrDefault(DubbingStatus.PENDING_BACKEND)
                    PremiumStudioCard(
                        onClick = { onNavigate(StudioRoutes.UPLOADS) },
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_active_job_${job.jobId}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = job.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Job #${job.jobId.take(10)} • ${job.progressPercent}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            StatusPill(text = stageEnum.label.uppercase(), accentColor = GlowCyan)
                        }
                    }
                }
            }
        }

        // Recent Videos Section (Real saved videos only — zero fake samples)
        StudioSectionHeader(
            title = "Recent Videos",
            subtitle = if (recentVideos.isEmpty()) {
                "Your imported and completed dubbed videos will appear here"
            } else {
                "Tap any saved video to launch the streaming player"
            },
            trailing = {
                if (recentVideos.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { onNavigate(StudioRoutes.LIBRARY) },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NavyBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("home_recent_see_all_button")
                    ) {
                        Text("All Videos", color = TextPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        )

        if (recentVideos.isEmpty()) {
            PremiumStudioCard(
                onClick = { onNavigate(StudioRoutes.DUBBING) },
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_recent_empty_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ElectricViolet.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = GlowCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "No Saved Videos Yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Tap New Dubbing to import a video from your device and start building your library.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(recentVideos, key = { it.id }) { video ->
                    RecentVideoTile(
                        video = video,
                        savedProgress = playbackProgressByKey["library:${video.id}"],
                        onClick = { onPlayRecentVideo(video) }
                    )
                }
            }
        }

        // Studio Shortcuts Grid (Responsive 2 cols mobile / 3 cols tablet)
        StudioSectionHeader(
            title = "Studio Workspace",
            subtitle = "Direct access to Library, Series, Voices, Subtitles, and Upload Manager"
        )

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columns = if (maxWidth >= 680.dp) 3 else 2
            val rows = shortcuts.chunked(columns)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowItems.forEach { item ->
                            StudioModuleCard(
                                item = item,
                                onClick = { onNavigate(item.route) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowItems.size < columns) {
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Processing Jobs & Backend Pipeline Summary Card
        val (connText, connColor) = when (backendConnectionState) {
            is BackendConnectionState.Connected -> "CONNECTED" to StatusReady
            is BackendConnectionState.Disconnected -> "DISCONNECTED" to StatusDisconnected
            BackendConnectionState.NotConfigured -> "NOT CONNECTED" to StatusWarning
        }

        PremiumStudioCard(
            highlighted = false,
            onClick = onBackendStatusClick,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_backend_architecture_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ElectricCyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudQueue,
                            contentDescription = null,
                            tint = GlowCyan
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Pipeline & Processing Status",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "${capabilities.size} backend services • ${processingJobs.size} tracked job(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                StatusPill(text = connText, accentColor = connColor)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun RecentVideoTile(
    video: LibraryVideoEntity,
    savedProgress: PlaybackProgressEntity?,
    onClick: () -> Unit
) {
    val srcLang = if (video.autoDetectSource) "Auto" else StudioCatalog.findLanguageByCode(video.sourceLanguageCode).name
    val tgtLang = StudioCatalog.findLanguageByCode(video.targetLanguageCode).name
    val status = runCatching { DubbingStatus.valueOf(video.dubbingStatus) }
        .getOrDefault(DubbingStatus.LOCAL_IMPORTED)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = NavyCard,
        border = BorderStroke(1.dp, NavyBorder.copy(alpha = 0.7f)),
        modifier = Modifier
            .width(214.dp)
            .testTag("home_recent_video_${video.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(114.dp)
                    .background(ObsidianBlack),
                contentAlignment = Alignment.Center
            ) {
                val thumbFile = video.thumbnailPath?.let { File(it) }?.takeIf { it.exists() }
                val remoteThumb = video.thumbnailUrl?.takeIf { it.isNotBlank() }
                when {
                    thumbFile != null -> AsyncImage(
                        model = thumbFile,
                        contentDescription = stringResource(R.string.cd_video_thumbnail),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    remoteThumb != null -> AsyncImage(
                        model = remoteThumb,
                        contentDescription = stringResource(R.string.cd_video_thumbnail),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = ElectricViolet,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(ObsidianBlack.copy(alpha = 0.68f))
                        .border(1.dp, GlowCyan.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.player_play),
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = ObsidianBlack.copy(alpha = 0.82f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = formatDurationSeconds(video.durationSeconds),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                if (savedProgress != null && savedProgress.positionMs > 0L) {
                    val fraction = StreamingPlayerEngine.calculateProgressFraction(
                        positionMs = savedProgress.positionMs,
                        durationMs = savedProgress.durationMs.takeIf { it > 0L } ?: (video.durationSeconds * 1000L)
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
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$srcLang → $tgtLang • ${status.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = GlowCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StudioMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = NavyCard.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, NavyBorder.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = GlowCyan,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StudioModuleCard(
    item: StudioShortcutItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    PremiumStudioCard(
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
            .height(164.dp)
            .testTag(item.testTag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    item.accent.copy(alpha = 0.28f),
                                    item.accent.copy(alpha = 0.08f)
                                )
                            )
                        )
                        .border(1.dp, item.accent.copy(alpha = 0.45f), RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = item.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(NavyCardElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Open ${item.title}",
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = item.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
