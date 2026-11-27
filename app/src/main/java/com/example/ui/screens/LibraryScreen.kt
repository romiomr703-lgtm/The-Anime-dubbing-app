package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material.icons.rounded.VideoLibrary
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.backend.BackendConnectionState
import com.example.data.library.LibraryGroupBy
import com.example.data.library.LibraryOrganizationEngine
import com.example.data.library.LibraryPersistenceValidator
import com.example.data.library.LibrarySortOption
import com.example.data.library.LibraryStatusFilter
import com.example.data.local.LibraryVideoEntity
import com.example.data.model.DubbingStatus
import com.example.data.model.StudioCatalog
import com.example.ui.components.EmptyStudioState
import com.example.ui.components.PremiumStudioCard
import androidx.compose.material3.LinearProgressIndicator
import com.example.data.local.PlaybackProgressEntity
import com.example.data.player.StreamingPlayerEngine
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioSectionHeader
import com.example.ui.components.StudioVideoPlayer
import com.example.ui.components.formatCreationDate
import com.example.ui.components.formatDurationMillis
import com.example.ui.components.formatDurationSeconds
import com.example.ui.components.formatFileSize
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCardElevated
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusDisconnected
import com.example.ui.theme.StatusReady
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.LibraryWorkspaceState
import java.io.File

@Composable
fun LibraryScreen(
    videos: List<LibraryVideoEntity>,
    libraryState: LibraryWorkspaceState,
    backendConnectionState: BackendConnectionState,
    onAddVideoForDubbing: (Uri) -> Unit,
    onSyncCloudLibrary: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onStatusFilterChange: (LibraryStatusFilter) -> Unit,
    onLanguageFilterChange: (String?) -> Unit,
    onSortOptionChange: (LibrarySortOption) -> Unit,
    onGroupByChange: (LibraryGroupBy) -> Unit,
    onDismissStorageError: () -> Unit,
    onOpenInDubbing: (LibraryVideoEntity) -> Unit,
    onRenameVideo: (LibraryVideoEntity, String) -> Unit,
    onRequestDownload: (LibraryVideoEntity) -> Unit,
    onDeleteVideo: (LibraryVideoEntity) -> Unit,
    playbackProgressByKey: Map<String, PlaybackProgressEntity> = emptyMap(),
    onOpenInStreamingPlayer: ((LibraryVideoEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var playingVideo by remember { mutableStateOf<LibraryVideoEntity?>(null) }
    var renamingVideo by remember { mutableStateOf<LibraryVideoEntity?>(null) }
    var pendingDeleteVideo by remember { mutableStateOf<LibraryVideoEntity?>(null) }
    var isGridView by remember { mutableStateOf(false) }

    // Part 1 Native Android Photo Picker + SAF fallback flow
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAddVideoForDubbing(uri)
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onAddVideoForDubbing(uri)
        }
    }

    val openAddVideoPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
        )
    }

    val openSafFallbackPicker = {
        documentPickerLauncher.launch(arrayOf("video/*"))
    }

    val completedCount = remember(videos) {
        videos.count { LibraryPersistenceValidator.isVerifiedCompleted(it) }
    }

    val availableLanguageCodes = remember(videos) {
        LibraryOrganizationEngine.availableTargetLanguageCodes(videos)
    }

    val sections = remember(
        videos,
        libraryState.searchQuery,
        libraryState.statusFilter,
        libraryState.languageFilterCode,
        libraryState.sortOption,
        libraryState.groupBy
    ) {
        LibraryOrganizationEngine.organize(
            videos = videos,
            searchQuery = libraryState.searchQuery,
            statusFilter = libraryState.statusFilter,
            languageFilterCode = libraryState.languageFilterCode,
            sortOption = libraryState.sortOption,
            groupBy = libraryState.groupBy
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "library_header") {
            StudioSectionHeader(
                title = "My Library",
                subtitle = "Completed dubbed videos & permanent storage (no demo data)",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { isGridView = !isGridView },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isGridView) ElectricCyan.copy(alpha = 0.65f) else NavyBorder
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("library_view_mode_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isGridView) {
                                    Icons.AutoMirrored.Rounded.ViewList
                                } else {
                                    Icons.Rounded.GridView
                                },
                                contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
                                tint = if (isGridView) GlowCyan else TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = openSafFallbackPicker,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, NavyBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("library_browse_files_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = "Browse device video files",
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Button(
                            onClick = openAddVideoPicker,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("library_add_video_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VideoCall,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.dubbing_add_video), color = TextPrimary)
                        }
                    }
                }
            )
        }

        item(key = "storage_overview") {
            PermanentStorageOverviewCard(
                totalCount = videos.size,
                completedCount = completedCount,
                backendConnectionState = backendConnectionState,
                isSyncingCloud = libraryState.isSyncingCloud,
                storageErrorBanner = libraryState.storageErrorBanner,
                onSyncCloudLibrary = onSyncCloudLibrary,
                onDismissStorageError = onDismissStorageError
            )
        }

        item(key = "filter_organization_panel") {
            LibraryFilterAndOrganizationPanel(
                searchQuery = libraryState.searchQuery,
                statusFilter = libraryState.statusFilter,
                languageFilterCode = libraryState.languageFilterCode,
                availableLanguageCodes = availableLanguageCodes,
                sortOption = libraryState.sortOption,
                groupBy = libraryState.groupBy,
                onSearchQueryChange = onSearchQueryChange,
                onStatusFilterChange = onStatusFilterChange,
                onLanguageFilterChange = onLanguageFilterChange,
                onSortOptionChange = onSortOptionChange,
                onGroupByChange = onGroupByChange
            )
        }

        if (videos.isEmpty()) {
            item(key = "library_empty_all") {
                EmptyStudioState(
                    icon = Icons.Rounded.VideoLibrary,
                    title = "No Saved Videos Yet",
                    description = "Completed dubbed videos saved to permanent storage and videos you add via Android Photo Picker appear here. No fake or demo videos are created.",
                    actionLabel = stringResource(R.string.dubbing_add_video),
                    onAction = openAddVideoPicker,
                    actionTestTag = "library_empty_add_video_button"
                )
            }
        } else if (sections.isEmpty()) {
            item(key = "library_empty_filtered") {
                EmptyStudioState(
                    icon = Icons.Rounded.VideoLibrary,
                    title = if (libraryState.statusFilter == LibraryStatusFilter.COMPLETED) {
                        "No Completed Dubbed Videos Yet"
                    } else {
                        "No Matching Videos"
                    },
                    description = if (libraryState.statusFilter == LibraryStatusFilter.COMPLETED) {
                        "A video only appears under Completed once dubbing finishes and the rendered MP4 is confirmed saved in permanent storage."
                    } else {
                        "Try clearing your search query or switching status and language filters."
                    },
                    actionLabel = "Reset Filters",
                    onAction = {
                        onSearchQueryChange("")
                        onStatusFilterChange(LibraryStatusFilter.ALL)
                        onLanguageFilterChange(null)
                    },
                    actionTestTag = "library_reset_filters_button"
                )
            }
        } else {
            sections.forEach { section ->
                item(key = "section_${section.key}") {
                    LibrarySectionHeaderRow(
                        header = section.header,
                        subtitle = section.subtitle
                    )
                }
                if (isGridView) {
                    val rows = section.videos.chunked(2)
                    items(rows.size, key = { idx -> "grid_${section.key}_$idx" }) { rowIdx ->
                        val pair = rows[rowIdx]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { video ->
                                LibraryVideoGridCard(
                                    video = video,
                                    savedProgress = playbackProgressByKey["library:${video.id}"],
                                    isDownloading = libraryState.downloadingVideoId == video.id,
                                    onPlay = {
                                        if (onOpenInStreamingPlayer != null) {
                                            onOpenInStreamingPlayer(video)
                                        } else {
                                            playingVideo = video
                                        }
                                    },
                                    onDownload = { onRequestDownload(video) },
                                    onRename = { renamingVideo = video },
                                    onDelete = { pendingDeleteVideo = video },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(section.videos, key = { it.id }) { video ->
                        LibraryVideoCard(
                            video = video,
                            savedProgress = playbackProgressByKey["library:${video.id}"],
                            isDownloading = libraryState.downloadingVideoId == video.id,
                            downloadProgressLabel = if (libraryState.downloadingVideoId == video.id) {
                                libraryState.downloadProgressLabel
                            } else {
                                null
                            },
                            onPlay = {
                                if (onOpenInStreamingPlayer != null) {
                                    onOpenInStreamingPlayer(video)
                                } else {
                                    playingVideo = video
                                }
                            },
                            onDownload = { onRequestDownload(video) },
                            onRename = { renamingVideo = video },
                            onDelete = { pendingDeleteVideo = video },
                            onOpenInDubbing = { onOpenInDubbing(video) }
                        )
                    }
                }
            }
        }
    }

    // Video Player Modal (Play/Pause, Seek, Volume, Fullscreen, Duration, Error Handling + Retry)
    playingVideo?.let { video ->
        val playableSource = video.remoteStorageUrl?.takeIf { it.isNotBlank() }
            ?: video.localExportedMp4Uri?.takeIf { it.isNotBlank() }
            ?: video.localUri
        val isCompletedMaster = LibraryPersistenceValidator.isVerifiedCompleted(video)

        Dialog(
            onDismissRequest = { playingVideo = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = NavyCardElevated,
                border = BorderStroke(1.dp, NavyBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = video.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatDurationSeconds(video.durationSeconds)} • ${formatCreationDate(video.createdAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        IconButton(
                            onClick = { playingVideo = null },
                            modifier = Modifier.testTag("library_player_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_close),
                                tint = TextSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    StudioVideoPlayer(
                        videoUriString = playableSource,
                        videoTitle = video.title,
                        autoPlay = true,
                        audioBadgeLabel = if (isCompletedMaster) "DUBBED MASTER AUDIO" else null,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    // Rename Video Dialog
    renamingVideo?.let { video ->
        RenameLibraryVideoDialog(
            video = video,
            onConfirmRename = { cleanTitle ->
                onRenameVideo(video, cleanTitle)
                renamingVideo = null
            },
            onDismiss = { renamingVideo = null }
        )
    }

    // Manual Delete Confirmation Dialog (Never deletes automatically)
    pendingDeleteVideo?.let { video ->
        LibraryDeleteConfirmationDialog(
            video = video,
            onConfirmDelete = {
                onDeleteVideo(video)
                pendingDeleteVideo = null
            },
            onDismiss = { pendingDeleteVideo = null }
        )
    }
}

@Composable
private fun LibraryVideoCard(
    video: LibraryVideoEntity,
    savedProgress: PlaybackProgressEntity? = null,
    isDownloading: Boolean,
    downloadProgressLabel: String?,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onOpenInDubbing: () -> Unit
) {
    val sourceLang = if (video.autoDetectSource) {
        "Auto"
    } else {
        StudioCatalog.findLanguageByCode(video.sourceLanguageCode).name
    }
    val targetLang = StudioCatalog.findLanguageByCode(video.targetLanguageCode).name
    val status = runCatching { DubbingStatus.valueOf(video.dubbingStatus) }
        .getOrDefault(DubbingStatus.LOCAL_IMPORTED)
    val isVerifiedCompleted = LibraryPersistenceValidator.isVerifiedCompleted(video)

    val statusColor = when (status) {
        DubbingStatus.COMPLETED -> if (isVerifiedCompleted) StatusReady else StatusWarning
        DubbingStatus.FAILED -> StatusDisconnected
        DubbingStatus.PENDING_BACKEND -> StatusWarning
        DubbingStatus.LOCAL_IMPORTED -> ElectricViolet
        else -> ElectricCyan
    }

    PremiumStudioCard(
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("library_video_card_${video.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Video Thumbnail (local file OR remote thumbnailUrl) + Duration Overlay
            Box(
                modifier = Modifier
                    .width(126.dp)
                    .height(86.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianBlack),
                contentAlignment = Alignment.Center
            ) {
                val thumbFile = video.thumbnailPath?.let { File(it) }?.takeIf { it.exists() }
                val remoteThumb = video.thumbnailUrl?.takeIf { it.isNotBlank() }
                when {
                    thumbFile != null -> {
                        AsyncImage(
                            model = thumbFile,
                            contentDescription = stringResource(R.string.cd_video_thumbnail),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    remoteThumb != null -> {
                        AsyncImage(
                            model = remoteThumb,
                            contentDescription = stringResource(R.string.cd_video_thumbnail),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = ElectricViolet,
                            modifier = Modifier.size(30.dp)
                        )
                    }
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
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = "$sourceLang → $targetLang",
                    style = MaterialTheme.typography.bodySmall,
                    color = GlowCyan
                )

                Text(
                    text = formatCreationDate(video.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        text = status.label.uppercase(),
                        accentColor = statusColor
                    )
                    if (video.fileSizeBytes > 0L) {
                        StatusPill(
                            text = formatFileSize(video.fileSizeBytes),
                            accentColor = TextSecondary
                        )
                    }
                    if (savedProgress != null && savedProgress.positionMs >= 3_000L) {
                        StatusPill(
                            text = "RESUME ${formatDurationMillis(savedProgress.positionMs)}",
                            accentColor = GlowCyan
                        )
                    }
                }
            }
        }

        // Storage persistence tag + error callout if saving/sync failed
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isVerifiedCompleted) {
                    "Stored Permanently • ${video.storageProvider}"
                } else {
                    "Storage: ${video.storageProvider} • Not dubbed master yet"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (isVerifiedCompleted) StatusReady else TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isDownloading && !downloadProgressLabel.isNullOrBlank()) {
                Text(
                    text = downloadProgressLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = GlowCyan
                )
            }
        }

        if (!video.lastErrorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = StatusDisconnected,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = video.lastErrorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusDisconnected,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Primary Action Row: Play Video, Download MP4
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onPlay,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("library_play_button_${video.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Play Video", maxLines = 1)
            }

            OutlinedButton(
                onClick = onDownload,
                enabled = !isDownloading,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("library_download_button_${video.id}")
            ) {
                if (isDownloading) {
                    CircularProgressIndicator(
                        color = GlowCyan,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = GlowCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text("Download MP4", color = GlowCyan, maxLines = 1)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Secondary Action Row: Rename Video, Open in Dubbing, Delete Video
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onRename,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, NavyBorder),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("library_rename_button_${video.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Rename", color = TextPrimary, style = MaterialTheme.typography.labelMedium)
            }

            OutlinedButton(
                onClick = onOpenInDubbing,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.45f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("library_dub_button_${video.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = GlowCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Dub Studio", color = GlowCyan, style = MaterialTheme.typography.labelMedium)
            }

            OutlinedButton(
                onClick = onDelete,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, StatusDisconnected.copy(alpha = 0.5f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("library_delete_button_${video.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete video",
                    tint = StatusDisconnected,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun LibraryVideoGridCard(
    video: LibraryVideoEntity,
    savedProgress: PlaybackProgressEntity?,
    isDownloading: Boolean,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sourceLang = if (video.autoDetectSource) {
        "Auto"
    } else {
        StudioCatalog.findLanguageByCode(video.sourceLanguageCode).code.uppercase()
    }
    val targetLang = StudioCatalog.findLanguageByCode(video.targetLanguageCode).code.uppercase()
    val status = runCatching { DubbingStatus.valueOf(video.dubbingStatus) }
        .getOrDefault(DubbingStatus.LOCAL_IMPORTED)
    val isVerifiedCompleted = LibraryPersistenceValidator.isVerifiedCompleted(video)
    val statusColor = when (status) {
        DubbingStatus.COMPLETED -> if (isVerifiedCompleted) StatusReady else StatusWarning
        DubbingStatus.FAILED -> StatusDisconnected
        DubbingStatus.PENDING_BACKEND -> StatusWarning
        DubbingStatus.LOCAL_IMPORTED -> ElectricViolet
        else -> ElectricCyan
    }

    PremiumStudioCard(
        onClick = onPlay,
        contentPadding = PaddingValues(10.dp),
        modifier = modifier.testTag("library_grid_card_${video.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .clip(RoundedCornerShape(12.dp))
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
                    modifier = Modifier.size(28.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = ObsidianBlack.copy(alpha = 0.82f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
            ) {
                Text(
                    text = formatDurationSeconds(video.durationSeconds),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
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

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = video.title,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "$sourceLang → $targetLang",
            style = MaterialTheme.typography.labelSmall,
            color = GlowCyan
        )

        Spacer(modifier = Modifier.height(6.dp))

        StatusPill(text = status.label.uppercase(), accentColor = statusColor)

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPlay,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("library_grid_play_${video.id}")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play video", tint = GlowCyan)
            }
            IconButton(
                onClick = onDownload,
                enabled = !isDownloading,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("library_grid_download_${video.id}")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = "Download MP4", tint = ElectricCyan)
            }
            IconButton(
                onClick = onRename,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("library_grid_rename_${video.id}")
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = "Rename video", tint = TextPrimary)
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("library_grid_delete_${video.id}")
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete video", tint = StatusDisconnected)
            }
        }
    }
}
