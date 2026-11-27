package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import coil.compose.AsyncImage
import com.example.R
import com.example.backend.BackendConnectionState
import com.example.backend.BackendValidationLimits
import com.example.backend.upload.UploadTaskStatus
import com.example.backend.upload.UploadTransferEngine
import com.example.data.local.ProcessingJobEntity
import com.example.data.local.UploadSessionEntity
import com.example.data.model.DubbingStatus
import com.example.data.model.StudioCatalog
import com.example.ui.components.EmptyStudioState
import com.example.ui.components.PremiumStudioCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioSectionHeader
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
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UploadManagerScreen(
    uploadSessions: List<UploadSessionEntity>,
    processingJobs: List<ProcessingJobEntity>,
    chunkSizeMb: Int,
    wifiOnly: Boolean,
    isSyncingQueue: Boolean,
    backendConnectionState: BackendConnectionState,
    onBack: () -> Unit,
    onAddVideoToUploadQueue: (Uri) -> Unit,
    onPauseUpload: (String) -> Unit,
    onResumeUpload: (String) -> Unit,
    onRetryUpload: (String) -> Unit,
    onCancelUpload: (String) -> Unit,
    onRemoveUploadRecord: (String) -> Unit,
    onRefreshProcessingQueue: () -> Unit,
    onRetryProcessingJob: (String) -> Unit,
    onCancelProcessingJob: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var confirmCancelSession by remember { mutableStateOf<UploadSessionEntity?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAddVideoToUploadQueue(uri)
    }

    val safDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onAddVideoToUploadQueue(uri)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("upload_manager_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header with Back + Add Video Actions
        item(key = "upload_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("upload_manager_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = TextPrimary
                        )
                    }
                    Column {
                        Text(
                            text = "Upload Manager",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Resumable chunks • Up to 6h (21,600s) • Real byte telemetry",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { safDocumentLauncher.launch(arrayOf("video/*")) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NavyBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("upload_browse_files_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = "Browse device video files",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("upload_add_video_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VideoCall,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Queue Video")
                    }
                }
            }
        }

        // Protocol & Storage Configuration Overview
        item(key = "upload_protocol_overview") {
            val isConnected = backendConnectionState is BackendConnectionState.Connected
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
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = null,
                            tint = if (isConnected) StatusReady else GlowCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Resumable Chunk Engine",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    StatusPill(
                        text = if (isConnected) "BACKEND CONNECTED" else "BACKEND OFFLINE",
                        accentColor = if (isConnected) StatusReady else StatusWarning
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(
                        text = "MAX ${BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS}s (6H)",
                        accentColor = GlowCyan
                    )
                    StatusPill(
                        text = "CHUNK ${chunkSizeMb} MB",
                        accentColor = ElectricViolet
                    )
                    StatusPill(
                        text = "SHA-256 VERIFIED",
                        accentColor = StatusReady
                    )
                    StatusPill(
                        text = if (wifiOnly) "WI-FI ONLY" else "ANY NETWORK",
                        accentColor = TextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (isConnected) {
                        "Streams fixed-size byte ranges with SHA-256 checksums without loading videos into RAM. Interrupted sessions resume from the last confirmed chunk."
                    } else {
                        "Upload queue sessions persist locally in Room across app restarts. Connect DUBBING_BACKEND_BASE_URL to stream chunks to cloud storage—no progress is simulated."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Upload Sessions Section
        item(key = "upload_sessions_header") {
            StudioSectionHeader(
                title = "Resumable Uploads (${uploadSessions.size})",
                subtitle = "Actual transferred bytes, speed, ETA, and chunk confirmation state"
            )
        }

        if (uploadSessions.isEmpty()) {
            item(key = "upload_sessions_empty") {
                EmptyStudioState(
                    icon = Icons.Rounded.CloudUpload,
                    title = "No Queued Video Uploads",
                    description = "Select any local video up to 6 hours (21,600s) to prepare a memory-safe resumable chunk upload session. No mock uploads are created.",
                    actionLabel = "Select Video to Upload",
                    onAction = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    actionTestTag = "upload_empty_select_button"
                )
            }
        } else {
            items(uploadSessions, key = { it.sessionId }) { session ->
                UploadSessionCard(
                    session = session,
                    onPause = { onPauseUpload(session.sessionId) },
                    onResume = { onResumeUpload(session.sessionId) },
                    onRetry = { onRetryUpload(session.sessionId) },
                    onCancel = { confirmCancelSession = session },
                    onRemove = { onRemoveUploadRecord(session.sessionId) }
                )
            }
        }

        // Backend Processing Queue Section
        item(key = "processing_jobs_header") {
            StudioSectionHeader(
                title = "Processing Queue (${processingJobs.size})",
                subtitle = "Persistent server dubbing jobs tracked across app restarts",
                trailing = {
                    OutlinedButton(
                        onClick = onRefreshProcessingQueue,
                        enabled = !isSyncingQueue,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("upload_refresh_jobs_button")
                    ) {
                        if (isSyncingQueue) {
                            CircularProgressIndicator(
                                color = GlowCyan,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = null,
                                tint = GlowCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sync Jobs", color = GlowCyan)
                    }
                }
            )
        }

        if (processingJobs.isEmpty()) {
            item(key = "processing_jobs_empty") {
                PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No Active Processing Jobs",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Completed uploads submitted to the backend dubbing pipeline appear here with persistent job IDs, real pipeline stages, and retry controls.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(processingJobs, key = { it.jobId }) { job ->
                ProcessingJobCard(
                    job = job,
                    onRetry = { onRetryProcessingJob(job.jobId) },
                    onCancel = { onCancelProcessingJob(job.jobId) }
                )
            }
        }
    }

    confirmCancelSession?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmCancelSession = null },
            containerColor = NavyCardElevated,
            title = {
                Text("Cancel Upload Session?", color = TextPrimary)
            },
            text = {
                Text(
                    text = "Abort uploading \"${target.fileName}\" and clean up temporary uploaded chunks? Your original local video file will not be deleted.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelUpload(target.sessionId)
                        confirmCancelSession = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDisconnected),
                    modifier = Modifier.testTag("upload_confirm_cancel_button")
                ) {
                    Text("Abort Upload", color = TextPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmCancelSession = null }) {
                    Text("Keep Session", color = TextSecondary)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UploadSessionCard(
    session: UploadSessionEntity,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit
) {
    val status = runCatching { UploadTaskStatus.valueOf(session.status) }
        .getOrDefault(UploadTaskStatus.QUEUED)
    val confirmedChunks = remember(session.uploadedChunkIndicesCsv) {
        UploadTransferEngine.parseChunkIndicesCsv(session.uploadedChunkIndicesCsv)
    }
    val pct = if (session.fileSizeBytes > 0L) {
        ((session.bytesUploaded * 100L) / session.fileSizeBytes).toInt().coerceIn(0, 100)
    } else {
        0
    }
    val remainingBytes = (session.fileSizeBytes - session.bytesUploaded).coerceAtLeast(0L)
    val etaSeconds = if (session.bytesPerSecond > 0L && remainingBytes > 0L && status.isActiveTransfer) {
        (remainingBytes / session.bytesPerSecond).coerceAtLeast(1L)
    } else {
        null
    }

    val statusColor = when (status) {
        UploadTaskStatus.COMPLETED -> StatusReady
        UploadTaskStatus.UPLOADING, UploadTaskStatus.RESUMING, UploadTaskStatus.PROCESSING -> GlowCyan
        UploadTaskStatus.PAUSED, UploadTaskStatus.QUEUED, UploadTaskStatus.PREPARING -> StatusWarning
        UploadTaskStatus.FAILED, UploadTaskStatus.NETWORK_INTERRUPTED, UploadTaskStatus.CANCELLED -> StatusDisconnected
    }

    PremiumStudioCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("upload_session_card_${session.sessionId}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .width(92.dp)
                    .height(66.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianBlack),
                contentAlignment = Alignment.Center
            ) {
                val thumbFile = session.thumbnailPath?.let { File(it) }?.takeIf { it.exists() }
                if (thumbFile != null) {
                    AsyncImage(
                        model = thumbFile,
                        contentDescription = stringResource(R.string.cd_video_thumbnail),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = ElectricViolet,
                        modifier = Modifier.size(26.dp)
                    )
                }
                if (session.durationSeconds > 0L) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = ObsidianBlack.copy(alpha = 0.82f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                    ) {
                        Text(
                            text = formatDurationSeconds(session.durationSeconds),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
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
                        text = session.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    StatusPill(text = status.label.uppercase(), accentColor = statusColor)
                }

                Text(
                    text = "${formatFileSize(session.bytesUploaded)} / ${formatFileSize(session.fileSizeBytes)} • $pct% • Chunks ${confirmedChunks.size}/${session.totalChunks}",
                    style = MaterialTheme.typography.labelMedium,
                    color = GlowCyan
                )

                Text(
                    text = "Speed: ${UploadTransferEngine.formatSpeed(session.bytesPerSecond)} • ETA: ${UploadTransferEngine.formatEta(etaSeconds)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LinearProgressIndicator(
            progress = { pct / 100f },
            color = statusColor,
            trackColor = NavyBorder,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
        )

        if (!session.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = StatusDisconnected,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = session.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusDisconnected
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (status.canPause) {
                OutlinedButton(
                    onClick = onPause,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("upload_pause_button_${session.sessionId}")
                ) {
                    Icon(Icons.Rounded.Pause, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pause", color = StatusWarning)
                }
            }

            if (status.canResume) {
                Button(
                    onClick = onResume,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("upload_resume_button_${session.sessionId}")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Resume")
                }
            }

            if (status.canRetry) {
                OutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("upload_retry_button_${session.sessionId}")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Retry", color = GlowCyan)
                }
            }

            if (status != UploadTaskStatus.COMPLETED && status != UploadTaskStatus.CANCELLED) {
                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StatusDisconnected.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("upload_cancel_button_${session.sessionId}")
                ) {
                    Icon(Icons.Rounded.Cancel, contentDescription = null, tint = StatusDisconnected, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Cancel", color = StatusDisconnected)
                }
            } else {
                OutlinedButton(
                    onClick = onRemove,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, NavyBorder),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("upload_remove_button_${session.sessionId}")
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear", color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun ProcessingJobCard(
    job: ProcessingJobEntity,
    onRetry: () -> Unit,
    onCancel: () -> Unit
) {
    val stageEnum = runCatching { DubbingStatus.valueOf(job.stage) }
        .getOrDefault(DubbingStatus.PENDING_BACKEND)
    val stageColor = when (stageEnum) {
        DubbingStatus.COMPLETED -> StatusReady
        DubbingStatus.FAILED, DubbingStatus.CANCELLED -> StatusDisconnected
        DubbingStatus.PENDING_BACKEND -> StatusWarning
        else -> GlowCyan
    }
    val srcName = StudioCatalog.findLanguageByCode(job.sourceLanguageCode).name
    val tgtName = StudioCatalog.findLanguageByCode(job.targetLanguageCode).name

    PremiumStudioCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("processing_job_card_${job.jobId}")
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
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Job #${job.jobId.take(12)} • $srcName → $tgtName",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            StatusPill(text = stageEnum.label.uppercase(), accentColor = stageColor)
        }

        Spacer(modifier = Modifier.height(8.dp))

        LinearProgressIndicator(
            progress = { (job.progressPercent.coerceIn(0, 100)) / 100f },
            color = stageColor,
            trackColor = NavyBorder,
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(50))
        )

        if (!job.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = job.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = StatusDisconnected
            )
        }

        if (job.canRetry || (stageEnum != DubbingStatus.COMPLETED && stageEnum != DubbingStatus.CANCELLED)) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (job.canRetry) {
                    OutlinedButton(
                        onClick = onRetry,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("processing_job_retry_${job.jobId}")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Retry Job", color = GlowCyan)
                    }
                }
                if (stageEnum != DubbingStatus.COMPLETED && stageEnum != DubbingStatus.CANCELLED) {
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StatusDisconnected.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("processing_job_cancel_${job.jobId}")
                    ) {
                        Icon(Icons.Rounded.Cancel, contentDescription = null, tint = StatusDisconnected, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cancel", color = StatusDisconnected)
                    }
                }
            }
        }
    }
}
