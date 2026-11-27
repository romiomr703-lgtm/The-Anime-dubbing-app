package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.backend.BackendConnectionState
import com.example.data.local.CharacterVoiceProfileEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.PlaybackProgressEntity
import com.example.data.local.SeasonEntity
import com.example.data.local.SeasonWithEpisodes
import com.example.data.local.SeriesEntity
import com.example.data.local.SeriesWithSeasons
import com.example.data.model.StudioCatalog
import com.example.data.series.SeriesOrganizationEngine
import com.example.data.series.SeriesStats
import com.example.data.series.SeriesValidationEngine
import com.example.ui.components.EmptyStudioState
import com.example.ui.components.PremiumStudioCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusDisconnected
import com.example.ui.theme.StatusReady
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.SeriesWorkspaceState

private data class ActiveEpisodePlayback(
    val episode: EpisodeEntity,
    val videoSource: String,
    val isDubbed: Boolean
)

@Composable
fun SeriesScreen(
    seriesList: List<SeriesWithSeasons>,
    seriesState: SeriesWorkspaceState,
    backendConnectionState: BackendConnectionState,
    onSearchQueryChange: (String) -> Unit,
    onSyncCloudSeries: () -> Unit,
    onDismissStorageError: () -> Unit,
    onCreateSeries: (title: String, description: String, posterUri: String?, sourceLang: String, targetLang: String) -> Unit,
    onRenameSeries: (series: SeriesEntity, newTitle: String, newDescription: String, newPosterUri: String?) -> Unit,
    onDeleteSeries: (SeriesEntity) -> Unit,
    onAddSeason: (series: SeriesEntity, seasonNumber: Int, title: String) -> Unit,
    onRenameSeason: (season: SeasonEntity, newTitle: String) -> Unit,
    onDeleteSeason: (SeasonEntity) -> Unit,
    onAddEpisode: (
        season: SeasonEntity,
        episodeNumber: Int,
        title: String,
        description: String,
        sourceLang: String,
        targetLang: String,
        videoUri: Uri?
    ) -> Unit,
    onUpdateEpisodeDetails: (
        episode: EpisodeEntity,
        newSeasonId: Long,
        episodeNumber: Int,
        title: String,
        description: String,
        sourceLang: String,
        targetLang: String
    ) -> Unit,
    onUploadOriginalVideoForEpisode: (episode: EpisodeEntity, videoUri: Uri) -> Unit,
    onStartDubbingEpisode: (EpisodeEntity, SeriesEntity) -> Unit,
    onPlayDubbedNotReady: (EpisodeEntity) -> Unit,
    onDownloadDubbedEpisode: (EpisodeEntity) -> Unit,
    onDeleteEpisode: (EpisodeEntity) -> Unit,
    episodeIdsWithSubtitles: Set<Long> = emptySet(),
    onOpenEpisodeSubtitles: (EpisodeEntity, SeriesEntity) -> Unit = { _, _ -> },
    playbackProgressByKey: Map<String, PlaybackProgressEntity> = emptyMap(),
    onOpenEpisodeInPlayer: ((EpisodeEntity, SeriesEntity, Boolean) -> Unit)? = null,
    voiceProfiles: List<CharacterVoiceProfileEntity> = emptyList(),
    onOpenVoicesForSeries: ((Long) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedSeriesId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showCreateSeriesDialog by remember { mutableStateOf(false) }
    var editingSeries by remember { mutableStateOf<SeriesEntity?>(null) }
    var deletingSeries by remember { mutableStateOf<SeriesEntity?>(null) }

    val selectedSeries = remember(seriesList, selectedSeriesId) {
        seriesList.firstOrNull { it.series.id == selectedSeriesId }
    }

    val filteredSeries = remember(seriesList, seriesState.searchQuery) {
        SeriesOrganizationEngine.filterSeries(seriesList, seriesState.searchQuery)
    }

    val totalEpisodes = remember(seriesList) {
        seriesList.sumOf { s -> s.seasons.sumOf { it.episodes.size } }
    }
    val totalDubbed = remember(seriesList) {
        seriesList.sumOf { SeriesOrganizationEngine.seriesStats(it).completedDubbedCount }
    }

    if (selectedSeries != null) {
        BackHandler { selectedSeriesId = null }
        SeriesDetailView(
            seriesWithSeasons = selectedSeries,
            seriesState = seriesState,
            onBack = { selectedSeriesId = null },
            onEditSeries = { editingSeries = selectedSeries.series },
            onRequestDeleteSeries = { deletingSeries = selectedSeries.series },
            onAddSeason = { number, title -> onAddSeason(selectedSeries.series, number, title) },
            onRenameSeason = onRenameSeason,
            onDeleteSeason = onDeleteSeason,
            onAddEpisode = onAddEpisode,
            onUpdateEpisodeDetails = onUpdateEpisodeDetails,
            onUploadOriginalVideoForEpisode = onUploadOriginalVideoForEpisode,
            onStartDubbingEpisode = { ep -> onStartDubbingEpisode(ep, selectedSeries.series) },
            onPlayDubbedNotReady = onPlayDubbedNotReady,
            onDownloadDubbedEpisode = onDownloadDubbedEpisode,
            onDeleteEpisode = onDeleteEpisode,
            episodeIdsWithSubtitles = episodeIdsWithSubtitles,
            onOpenEpisodeSubtitles = { ep -> onOpenEpisodeSubtitles(ep, selectedSeries.series) },
            playbackProgressByKey = playbackProgressByKey,
            onOpenEpisodeInPlayer = onOpenEpisodeInPlayer?.let { cb ->
                { ep, dubbed -> cb(ep, selectedSeries.series, dubbed) }
            },
            seriesVoiceProfiles = voiceProfiles.filter { it.seriesId == selectedSeries.series.id },
            onOpenVoicesForSeries = onOpenVoicesForSeries?.let { cb -> { cb(selectedSeries.series.id) } },
            modifier = modifier
        )
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                StudioSectionHeader(
                    title = "Series Manager",
                    subtitle = "Series → Season → Episode → Original → Dubbed",
                    trailing = {
                        Button(
                            onClick = { showCreateSeriesDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("series_create_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create Series")
                        }
                    }
                )
            }

            item {
                SeriesStorageOverviewCard(
                    seriesCount = seriesList.size,
                    totalEpisodes = totalEpisodes,
                    dubbedEpisodes = totalDubbed,
                    seriesState = seriesState,
                    backendConnectionState = backendConnectionState,
                    onSyncCloudSeries = onSyncCloudSeries,
                    onDismissError = onDismissStorageError
                )
            }

            item {
                OutlinedTextField(
                    value = seriesState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search series, seasons, episodes, or languages...") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = "Search series", tint = GlowCyan)
                    },
                    trailingIcon = {
                        if (seriesState.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("series_search_clear_button")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = TextSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("series_search_input")
                )
            }

            if (seriesList.isEmpty()) {
                item {
                    EmptyStudioState(
                        icon = Icons.Rounded.MovieFilter,
                        title = "No Series Created Yet",
                        description = "Create an Anime or TV Series with poster artwork, Season 1 / Season 2 organization, and per-episode Original & Dubbed video tracking.",
                        actionLabel = "Create First Series",
                        onAction = { showCreateSeriesDialog = true },
                        actionTestTag = "series_empty_create_button"
                    )
                }
            } else if (filteredSeries.isEmpty()) {
                item {
                    EmptyStudioState(
                        icon = Icons.Rounded.Search,
                        title = "No Matching Series",
                        description = "No series, seasons, or episodes matched \"${seriesState.searchQuery}\". Clear the search filter to view all series.",
                        actionLabel = "Clear Search",
                        onAction = { onSearchQueryChange("") },
                        actionTestTag = "series_search_empty_clear_button"
                    )
                }
            } else {
                items(filteredSeries, key = { it.series.id }) { item ->
                    val stats = remember(item) { SeriesOrganizationEngine.seriesStats(item) }
                    val assignedVoicesCount = remember(voiceProfiles, item.series.id) {
                        voiceProfiles.count { it.seriesId == item.series.id }
                    }
                    SeriesOverviewCard(
                        item = item,
                        stats = stats,
                        assignedVoicesCount = assignedVoicesCount,
                        onClick = { selectedSeriesId = item.series.id },
                        onRenameClick = { editingSeries = item.series },
                        onDeleteClick = { deletingSeries = item.series }
                    )
                }
            }
        }
    }

    if (showCreateSeriesDialog) {
        CreateOrEditSeriesDialog(
            onDismiss = { showCreateSeriesDialog = false },
            onConfirm = { title, desc, poster, src, tgt ->
                onCreateSeries(title, desc, poster, src, tgt)
                showCreateSeriesDialog = false
            }
        )
    }

    editingSeries?.let { target ->
        CreateOrEditSeriesDialog(
            existingSeries = target,
            onDismiss = { editingSeries = null },
            onConfirm = { newTitle, newDesc, newPoster, _, _ ->
                onRenameSeries(target, newTitle, newDesc, newPoster)
                editingSeries = null
            }
        )
    }

    deletingSeries?.let { target ->
        SeriesConfirmDeleteDialog(
            title = "Delete Series?",
            message = "Permanently delete \"${target.title}\" along with all of its seasons and episode records? This cannot be undone.",
            onDismiss = { deletingSeries = null },
            onConfirmDelete = {
                if (selectedSeriesId == target.id) selectedSeriesId = null
                onDeleteSeries(target)
                deletingSeries = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeriesOverviewCard(
    item: SeriesWithSeasons,
    stats: SeriesStats,
    assignedVoicesCount: Int = 0,
    onClick: () -> Unit,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val srcLang = StudioCatalog.findLanguageByCode(item.series.defaultSourceLanguage).name
    val tgtLang = StudioCatalog.findLanguageByCode(item.series.defaultTargetLanguage).name

    PremiumStudioCard(
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("series_card_${item.series.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .width(80.dp)
                    .height(110.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianBlack)
            ) {
                if (!item.series.posterUri.isNullOrBlank()) {
                    AsyncImage(
                        model = Uri.parse(item.series.posterUri),
                        contentDescription = stringResource(R.string.cd_series_poster),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_series_poster_default_1795348584974),
                        contentDescription = stringResource(R.string.cd_series_poster),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.series.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onRenameClick,
                            modifier = Modifier.testTag("series_rename_button_${item.series.id}")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Rename series", tint = GlowCyan, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = onDeleteClick,
                            modifier = Modifier.testTag("series_delete_button_${item.series.id}")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete series", tint = StatusDisconnected, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (item.series.description.isNotBlank()) {
                    Text(
                        text = item.series.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "$srcLang → $tgtLang",
                    style = MaterialTheme.typography.bodySmall,
                    color = GlowCyan
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(text = "${stats.seasonCount} SEASONS", accentColor = ElectricViolet)
                    StatusPill(text = "${stats.episodeCount} EPISODES", accentColor = ElectricCyan)
                    StatusPill(text = "${stats.completedDubbedCount} DUBBED", accentColor = StatusReady)
                    if (assignedVoicesCount > 0) {
                        StatusPill(text = "$assignedVoicesCount VOICES", accentColor = GlowCyan)
                    }
                }
            }
        }
    }
}

@Composable
private fun SeriesDetailView(
    seriesWithSeasons: SeriesWithSeasons,
    seriesState: SeriesWorkspaceState,
    onBack: () -> Unit,
    onEditSeries: () -> Unit,
    onRequestDeleteSeries: () -> Unit,
    onAddSeason: (seasonNumber: Int, title: String) -> Unit,
    onRenameSeason: (season: SeasonEntity, newTitle: String) -> Unit,
    onDeleteSeason: (SeasonEntity) -> Unit,
    onAddEpisode: (
        season: SeasonEntity,
        episodeNumber: Int,
        title: String,
        description: String,
        sourceLang: String,
        targetLang: String,
        videoUri: Uri?
    ) -> Unit,
    onUpdateEpisodeDetails: (
        episode: EpisodeEntity,
        newSeasonId: Long,
        episodeNumber: Int,
        title: String,
        description: String,
        sourceLang: String,
        targetLang: String
    ) -> Unit,
    onUploadOriginalVideoForEpisode: (episode: EpisodeEntity, videoUri: Uri) -> Unit,
    onStartDubbingEpisode: (EpisodeEntity) -> Unit,
    onPlayDubbedNotReady: (EpisodeEntity) -> Unit,
    onDownloadDubbedEpisode: (EpisodeEntity) -> Unit,
    onDeleteEpisode: (EpisodeEntity) -> Unit,
    episodeIdsWithSubtitles: Set<Long>,
    onOpenEpisodeSubtitles: (EpisodeEntity) -> Unit,
    playbackProgressByKey: Map<String, PlaybackProgressEntity> = emptyMap(),
    onOpenEpisodeInPlayer: ((EpisodeEntity, Boolean) -> Unit)? = null,
    seriesVoiceProfiles: List<CharacterVoiceProfileEntity> = emptyList(),
    onOpenVoicesForSeries: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val series = seriesWithSeasons.series
    val sortedSeasons = remember(seriesWithSeasons) {
        SeriesOrganizationEngine.sortedSeasons(seriesWithSeasons)
    }
    val stats = remember(seriesWithSeasons) {
        SeriesOrganizationEngine.seriesStats(seriesWithSeasons)
    }

    var showAddSeasonDialog by remember { mutableStateOf(false) }
    var renamingSeason by remember { mutableStateOf<SeasonEntity?>(null) }
    var deletingSeason by remember { mutableStateOf<SeasonEntity?>(null) }
    var addEpisodeTargetSeason by remember { mutableStateOf<SeasonWithEpisodes?>(null) }
    var editingEpisode by remember { mutableStateOf<EpisodeEntity?>(null) }
    var deletingEpisode by remember { mutableStateOf<EpisodeEntity?>(null) }
    var activePlayback by remember { mutableStateOf<ActiveEpisodePlayback?>(null) }
    var uploadTargetEpisode by remember { mutableStateOf<EpisodeEntity?>(null) }

    val episodeVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = uploadTargetEpisode
        uploadTargetEpisode = null
        if (uri != null && target != null) {
            onUploadOriginalVideoForEpisode(target, uri)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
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
                        modifier = Modifier.testTag("series_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = TextPrimary
                        )
                    }
                    Text(
                        text = series.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEditSeries,
                        modifier = Modifier.testTag("series_detail_rename_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Rename series", tint = GlowCyan)
                    }
                    IconButton(
                        onClick = onRequestDeleteSeries,
                        modifier = Modifier.testTag("series_detail_delete_button")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete series", tint = StatusDisconnected)
                    }
                }
            }
        }

        // Series Header Banner
        item {
            PremiumStudioCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(86.dp)
                            .height(116.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianBlack)
                    ) {
                        if (!series.posterUri.isNullOrBlank()) {
                            AsyncImage(
                                model = Uri.parse(series.posterUri),
                                contentDescription = stringResource(R.string.cd_series_poster),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_series_poster_default_1795348584974),
                                contentDescription = stringResource(R.string.cd_series_poster),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(
                            text = "${stats.seasonCount} SEASONS • ${stats.episodeCount} EPISODES • ${stats.completedDubbedCount} DUBBED",
                            accentColor = GlowCyan
                        )
                        if (series.description.isNotBlank()) {
                            Text(
                                text = series.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (seriesVoiceProfiles.isNotEmpty()) {
                            Text(
                                text = "Voice Cast (${seriesVoiceProfiles.size}): ${seriesVoiceProfiles.take(3).joinToString(", ") { it.characterName }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = GlowCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showAddSeasonDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("series_add_season_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Season")
                            }
                            if (onOpenVoicesForSeries != null) {
                                OutlinedButton(
                                    onClick = onOpenVoicesForSeries,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("series_manage_voices_button")
                                ) {
                                    Text("Voice Cast", color = GlowCyan)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (sortedSeasons.isEmpty()) {
            item {
                EmptyStudioState(
                    icon = Icons.Rounded.MovieFilter,
                    title = "No Seasons Yet",
                    description = "Add Season 1 to start organizing episode original videos and dubbed master records.",
                    actionLabel = "Add Season 1",
                    onAction = { showAddSeasonDialog = true },
                    actionTestTag = "series_empty_add_season_button"
                )
            }
        }

        items(sortedSeasons, key = { it.season.id }) { seasonBlock ->
            PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Season ${seasonBlock.season.seasonNumber} • ${seasonBlock.season.title}",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${seasonBlock.episodes.size} episode(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { addEpisodeTargetSeason = seasonBlock },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("season_add_episode_button_${seasonBlock.season.id}")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Episode", color = GlowCyan)
                        }
                        IconButton(
                            onClick = { renamingSeason = seasonBlock.season },
                            modifier = Modifier.testTag("season_rename_button_${seasonBlock.season.id}")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Rename season", tint = GlowCyan, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { deletingSeason = seasonBlock.season },
                            modifier = Modifier.testTag("season_delete_button_${seasonBlock.season.id}")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete season", tint = StatusDisconnected, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (seasonBlock.episodes.isEmpty()) {
                    Text(
                        text = "No episodes in this season yet. Tap Add Episode to attach an original video.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        seasonBlock.episodes.forEach { ep ->
                            EpisodeItemCard(
                                episode = ep,
                                isUploadingVideo = seriesState.uploadingEpisodeId == ep.id,
                                isDownloadingDubbed = seriesState.downloadingEpisodeId == ep.id,
                                downloadProgressLabel = if (seriesState.downloadingEpisodeId == ep.id) {
                                    seriesState.downloadProgressLabel
                                } else {
                                    null
                                },
                                onUploadVideo = {
                                    uploadTargetEpisode = ep
                                    episodeVideoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                onPreviewOriginalVideo = {
                                    if (onOpenEpisodeInPlayer != null && SeriesValidationEngine.hasPlayableOriginalVideo(ep)) {
                                        onOpenEpisodeInPlayer(ep, false)
                                    } else {
                                        SeriesValidationEngine.resolvePlayableOriginalSource(ep)?.let { src ->
                                            activePlayback = ActiveEpisodePlayback(ep, src, isDubbed = false)
                                        }
                                    }
                                },
                                onStartDubbing = { onStartDubbingEpisode(ep) },
                                onPlayDubbedVideo = {
                                    val dubbedSource = SeriesValidationEngine.resolvePlayableDubbedSource(ep)
                                    if (dubbedSource != null) {
                                        if (onOpenEpisodeInPlayer != null) {
                                            onOpenEpisodeInPlayer(ep, true)
                                        } else {
                                            activePlayback = ActiveEpisodePlayback(ep, dubbedSource, isDubbed = true)
                                        }
                                    } else {
                                        onPlayDubbedNotReady(ep)
                                    }
                                },
                                onDownloadDubbedVideo = { onDownloadDubbedEpisode(ep) },
                                onEditEpisode = { editingEpisode = ep },
                                onDeleteEpisode = { deletingEpisode = ep },
                                hasSavedSubtitles = ep.id in episodeIdsWithSubtitles,
                                onEditSubtitles = { onOpenEpisodeSubtitles(ep) },
                                savedProgress = playbackProgressByKey["episode:${ep.id}"]
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddSeasonDialog) {
        val nextNum = (sortedSeasons.maxOfOrNull { it.season.seasonNumber } ?: 0) + 1
        AddOrRenameSeasonDialog(
            suggestedSeasonNumber = nextNum,
            onDismiss = { showAddSeasonDialog = false },
            onConfirm = { num, title ->
                onAddSeason(num, title)
                showAddSeasonDialog = false
            }
        )
    }

    renamingSeason?.let { target ->
        AddOrRenameSeasonDialog(
            existingSeason = target,
            onDismiss = { renamingSeason = null },
            onConfirm = { _, newTitle ->
                onRenameSeason(target, newTitle)
                renamingSeason = null
            }
        )
    }

    deletingSeason?.let { target ->
        SeriesConfirmDeleteDialog(
            title = "Delete Season?",
            message = "Delete Season ${target.seasonNumber} (\"${target.title}\") and all episodes organized inside it?",
            onDismiss = { deletingSeason = null },
            onConfirmDelete = {
                onDeleteSeason(target)
                deletingSeason = null
            }
        )
    }

    addEpisodeTargetSeason?.let { targetSeason ->
        AddOrEditEpisodeDialog(
            seasons = sortedSeasons,
            initialSeasonId = targetSeason.season.id,
            defaultSourceLang = series.defaultSourceLanguage,
            defaultTargetLang = series.defaultTargetLanguage,
            nextEpisodeNumber = (targetSeason.episodes.maxOfOrNull { it.episodeNumber } ?: 0) + 1,
            onDismiss = { addEpisodeTargetSeason = null },
            onConfirm = { _, epNum, epTitle, epDesc, src, tgt, videoUri ->
                onAddEpisode(targetSeason.season, epNum, epTitle, epDesc, src, tgt, videoUri)
                addEpisodeTargetSeason = null
            }
        )
    }

    editingEpisode?.let { targetEp ->
        AddOrEditEpisodeDialog(
            seasons = sortedSeasons,
            initialSeasonId = targetEp.seasonId,
            defaultSourceLang = series.defaultSourceLanguage,
            defaultTargetLang = series.defaultTargetLanguage,
            existingEpisode = targetEp,
            onDismiss = { editingEpisode = null },
            onConfirm = { newSeasonId, epNum, epTitle, epDesc, src, tgt, _ ->
                onUpdateEpisodeDetails(targetEp, newSeasonId, epNum, epTitle, epDesc, src, tgt)
                editingEpisode = null
            }
        )
    }

    deletingEpisode?.let { targetEp ->
        SeriesConfirmDeleteDialog(
            title = "Delete Episode?",
            message = "Permanently delete EP ${targetEp.episodeNumber} — \"${targetEp.title}\" and its video references?",
            onDismiss = { deletingEpisode = null },
            onConfirmDelete = {
                onDeleteEpisode(targetEp)
                deletingEpisode = null
            }
        )
    }

    activePlayback?.let { playback ->
        EpisodePlayerDialog(
            episode = playback.episode,
            videoUriString = playback.videoSource,
            isDubbedPlayback = playback.isDubbed,
            onDismiss = { activePlayback = null }
        )
    }
}
