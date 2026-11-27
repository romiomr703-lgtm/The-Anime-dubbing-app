package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.backend.BackendConnectionState
import com.example.data.local.EpisodeEntity
import com.example.data.local.SeasonEntity
import com.example.data.local.SeasonWithEpisodes
import com.example.data.local.SeriesEntity
import com.example.data.model.StudioCatalog
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.PremiumStudioCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioVideoPlayer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyCardElevated
import com.example.ui.theme.StatusDisconnected
import com.example.ui.theme.StatusReady
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.SeriesWorkspaceState

@Composable
fun SeriesStorageOverviewCard(
    seriesCount: Int,
    totalEpisodes: Int,
    dubbedEpisodes: Int,
    seriesState: SeriesWorkspaceState,
    backendConnectionState: BackendConnectionState,
    onSyncCloudSeries: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isConnected = backendConnectionState is BackendConnectionState.Connected
    PremiumStudioCard(
        highlighted = isConnected,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    Icon(
                        imageVector = if (isConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = if (isConnected) StatusReady else StatusWarning,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = if (isConnected) "Persistent Cloud + SQLite Series DB" else "Persistent On-Device SQLite Series DB",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "$seriesCount series • $totalEpisodes episode(s) • $dubbedEpisodes dubbed",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                OutlinedButton(
                    onClick = onSyncCloudSeries,
                    enabled = !seriesState.isSyncingCloud,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("series_sync_cloud_button")
                ) {
                    if (seriesState.isSyncingCloud) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = GlowCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = "Sync series from backend",
                            tint = GlowCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sync", color = GlowCyan)
                }
            }

            seriesState.storageErrorBanner?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusDisconnected.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, StatusDisconnected.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = StatusDisconnected,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissError,
                            modifier = Modifier.testTag("series_dismiss_error_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss error",
                                tint = TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreateOrEditSeriesDialog(
    existingSeries: SeriesEntity? = null,
    onDismiss: () -> Unit,
    onConfirm: (title: String, description: String, posterUri: String?, sourceLang: String, targetLang: String) -> Unit
) {
    val context = LocalContext.current
    val isEditing = existingSeries != null
    var title by remember(existingSeries) { mutableStateOf(existingSeries?.title ?: "") }
    var description by remember(existingSeries) { mutableStateOf(existingSeries?.description ?: "") }
    var posterUri by remember(existingSeries) { mutableStateOf(existingSeries?.posterUri) }
    var sourceLang by remember(existingSeries) { mutableStateOf(existingSeries?.defaultSourceLanguage ?: "ja") }
    var targetLang by remember(existingSeries) { mutableStateOf(existingSeries?.defaultTargetLanguage ?: "en") }
    var showSrcPicker by remember { mutableStateOf(false) }
    var showTgtPicker by remember { mutableStateOf(false) }

    val posterPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            posterUri = uri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCardElevated,
        title = {
            Text(
                text = if (isEditing) "Rename & Edit Series" else "Create New Series",
                color = TextPrimary
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Series Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("series_dialog_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Series Description / Synopsis") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("series_dialog_description_input")
                )
                if (!isEditing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showSrcPicker = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                "Orig: ${StudioCatalog.findLanguageByCode(sourceLang).code.uppercase()}",
                                color = GlowCyan
                            )
                        }
                        OutlinedButton(
                            onClick = { showTgtPicker = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                "Dub: ${StudioCatalog.findLanguageByCode(targetLang).code.uppercase()}",
                                color = ElectricViolet
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        posterPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("series_dialog_poster_button")
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, tint = GlowCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (!posterUri.isNullOrBlank()) "Poster / Thumbnail Selected ✓" else "Add Series Poster / Thumbnail",
                        color = TextPrimary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, description, posterUri, sourceLang, targetLang) },
                enabled = title.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("series_dialog_confirm_button")
            ) {
                Text(stringResource(if (isEditing) R.string.action_save else R.string.action_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = TextSecondary)
            }
        }
    )

    if (showSrcPicker) {
        LanguagePickerDialog(
            title = "Default Original Language",
            selectedCode = sourceLang,
            includeAutoDetect = true,
            onSelect = { sourceLang = it.code },
            onDismiss = { showSrcPicker = false }
        )
    }

    if (showTgtPicker) {
        LanguagePickerDialog(
            title = "Default Dubbed Language",
            selectedCode = targetLang,
            includeAutoDetect = false,
            onSelect = { targetLang = it.code },
            onDismiss = { showTgtPicker = false }
        )
    }
}

@Composable
fun AddOrRenameSeasonDialog(
    existingSeason: SeasonEntity? = null,
    suggestedSeasonNumber: Int = 1,
    onDismiss: () -> Unit,
    onConfirm: (seasonNumber: Int, title: String) -> Unit
) {
    val isRenaming = existingSeason != null
    var seasonNumText by remember(existingSeason, suggestedSeasonNumber) {
        mutableStateOf((existingSeason?.seasonNumber ?: suggestedSeasonNumber).toString())
    }
    var seasonTitle by remember(existingSeason, suggestedSeasonNumber) {
        mutableStateOf(existingSeason?.title ?: "Season $suggestedSeasonNumber")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCardElevated,
        title = { Text(if (isRenaming) "Rename Season" else "Add Season", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!isRenaming) {
                    OutlinedTextField(
                        value = seasonNumText,
                        onValueChange = { seasonNumText = it.filter(Char::isDigit) },
                        label = { Text("Season Number") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("season_dialog_number_input")
                    )
                }
                OutlinedTextField(
                    value = seasonTitle,
                    onValueChange = { seasonTitle = it },
                    label = { Text("Season Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("season_dialog_title_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val num = seasonNumText.toIntOrNull() ?: suggestedSeasonNumber
                    onConfirm(num, seasonTitle)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("season_dialog_confirm_button")
            ) {
                Text(stringResource(if (isRenaming) R.string.action_save else R.string.action_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = TextSecondary)
            }
        }
    )
}

@Composable
fun AddOrEditEpisodeDialog(
    seasons: List<SeasonWithEpisodes>,
    initialSeasonId: Long,
    defaultSourceLang: String,
    defaultTargetLang: String,
    existingEpisode: EpisodeEntity? = null,
    nextEpisodeNumber: Int = 1,
    onDismiss: () -> Unit,
    onConfirm: (
        seasonId: Long,
        episodeNumber: Int,
        title: String,
        description: String,
        sourceLang: String,
        targetLang: String,
        videoUri: Uri?
    ) -> Unit
) {
    val isEditing = existingEpisode != null
    var selectedSeasonId by remember(existingEpisode, initialSeasonId) {
        mutableStateOf(existingEpisode?.seasonId ?: initialSeasonId)
    }
    var seasonMenuExpanded by remember { mutableStateOf(false) }
    var epNumText by remember(existingEpisode, nextEpisodeNumber) {
        mutableStateOf((existingEpisode?.episodeNumber ?: nextEpisodeNumber).toString())
    }
    var epTitle by remember(existingEpisode) { mutableStateOf(existingEpisode?.title ?: "") }
    var epDescription by remember(existingEpisode) { mutableStateOf(existingEpisode?.description ?: "") }
    var sourceLang by remember(existingEpisode, defaultSourceLang) {
        mutableStateOf(existingEpisode?.sourceLanguageCode ?: defaultSourceLang)
    }
    var targetLang by remember(existingEpisode, defaultTargetLang) {
        mutableStateOf(existingEpisode?.targetLanguageCode ?: defaultTargetLang)
    }
    var pickedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var showSrcPicker by remember { mutableStateOf(false) }
    var showTgtPicker by remember { mutableStateOf(false) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) pickedVideoUri = uri }

    val safVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) pickedVideoUri = uri }

    val currentSeasonLabel = seasons.firstOrNull { it.season.id == selectedSeasonId }?.season
        ?.let { "Season ${it.seasonNumber} • ${it.title}" }
        ?: "Select Season"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCardElevated,
        title = { Text(if (isEditing) "Edit Episode Details" else "Add Episode", color = TextPrimary) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (isEditing && seasons.size > 1) {
                    Surface(
                        onClick = { seasonMenuExpanded = true },
                        shape = RoundedCornerShape(12.dp),
                        color = NavyCard,
                        border = BorderStroke(1.dp, NavyBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("episode_dialog_season_selector")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text("Assigned Season", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text(currentSeasonLabel, style = MaterialTheme.typography.bodyMedium, color = GlowCyan)
                        }
                        DropdownMenu(
                            expanded = seasonMenuExpanded,
                            onDismissRequest = { seasonMenuExpanded = false }
                        ) {
                            seasons.forEach { block ->
                                DropdownMenuItem(
                                    text = { Text("Season ${block.season.seasonNumber} • ${block.season.title}") },
                                    onClick = {
                                        selectedSeasonId = block.season.id
                                        seasonMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = epNumText,
                    onValueChange = { epNumText = it.filter(Char::isDigit) },
                    label = { Text("Episode Number") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("episode_dialog_number_input")
                )
                OutlinedTextField(
                    value = epTitle,
                    onValueChange = { epTitle = it },
                    label = { Text("Episode Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("episode_dialog_title_input")
                )
                OutlinedTextField(
                    value = epDescription,
                    onValueChange = { epDescription = it },
                    label = { Text("Episode Description") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("episode_dialog_description_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showSrcPicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            "Orig: ${StudioCatalog.findLanguageByCode(sourceLang).code.uppercase()}",
                            color = GlowCyan
                        )
                    }
                    OutlinedButton(
                        onClick = { showTgtPicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            "Dub: ${StudioCatalog.findLanguageByCode(targetLang).code.uppercase()}",
                            color = ElectricViolet
                        )
                    }
                }

                if (!isEditing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = {
                                videoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = NavyCard,
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("episode_dialog_video_picker_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.VideoCall, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (pickedVideoUri != null) "Video Selected ✓" else "Upload Video",
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { safVideoPicker.launch(arrayOf("video/*")) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("episode_dialog_video_files_button")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = "Browse video files", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val num = epNumText.toIntOrNull()?.coerceAtLeast(1) ?: nextEpisodeNumber
                    onConfirm(
                        selectedSeasonId,
                        num,
                        epTitle.ifBlank { "Episode $num" },
                        epDescription,
                        sourceLang,
                        targetLang,
                        pickedVideoUri
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("episode_dialog_confirm_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = TextSecondary)
            }
        }
    )

    if (showSrcPicker) {
        LanguagePickerDialog(
            title = "Episode Original Language",
            selectedCode = sourceLang,
            includeAutoDetect = true,
            onSelect = { sourceLang = it.code },
            onDismiss = { showSrcPicker = false }
        )
    }

    if (showTgtPicker) {
        LanguagePickerDialog(
            title = "Episode Dubbed Language",
            selectedCode = targetLang,
            includeAutoDetect = false,
            onSelect = { targetLang = it.code },
            onDismiss = { showTgtPicker = false }
        )
    }
}

@Composable
fun SeriesConfirmDeleteDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCardElevated,
        title = { Text(title, color = TextPrimary) },
        text = { Text(message, color = TextSecondary) },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(containerColor = StatusDisconnected),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("series_confirm_delete_button")
            ) {
                Text(stringResource(R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = TextSecondary)
            }
        }
    )
}

@Composable
fun EpisodePlayerDialog(
    episode: EpisodeEntity,
    videoUriString: String,
    isDubbedPlayback: Boolean,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = NavyCardElevated,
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
                        StatusPill(
                            text = if (isDubbedPlayback) "DUBBED VIDEO RECORD" else "ORIGINAL VIDEO RECORD",
                            accentColor = if (isDubbedPlayback) StatusReady else ElectricCyan
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "EP ${episode.episodeNumber} — ${episode.title}",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close player", tint = TextSecondary)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                StudioVideoPlayer(
                    videoUriString = videoUriString,
                    videoTitle = "EP ${episode.episodeNumber} — ${episode.title}",
                    autoPlay = true,
                    audioBadgeLabel = if (isDubbedPlayback) "DUBBED MASTER AUDIO" else "ORIGINAL EPISODE AUDIO",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
