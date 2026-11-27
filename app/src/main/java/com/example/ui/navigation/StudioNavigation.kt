package com.example.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MovieFilter
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.BackendNotConnectedDialog
import com.example.ui.screens.DubbingScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.SeriesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StreamingPlayerScreen
import com.example.ui.screens.SubtitlesScreen
import com.example.ui.screens.SyncPreviewScreen
import com.example.ui.screens.UploadManagerScreen
import com.example.ui.screens.VoiceProfilesScreen
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.NavyCard
import com.example.ui.theme.StudioGradients
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.viewmodel.StudioViewModel

object StudioRoutes {
    const val HOME = "home"
    const val DUBBING = "dubbing"
    const val LIBRARY = "library"
    const val SERIES = "series"
    const val VOICES = "voices"
    const val SUBTITLES = "subtitles"
    const val UPLOADS = "uploads"
    const val SYNC_PREVIEW = "sync_preview"
    const val PLAYER = "player"
    const val SETTINGS = "settings"
}

private data class StudioNavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

// Part 12 Section 3: Clean 5-item Mobile Bottom Navigation (Home, Dubbing, Library, Series, Settings)
private val primaryMobileDestinations = listOf(
    StudioNavDestination(
        route = StudioRoutes.HOME,
        label = "Home",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    StudioNavDestination(
        route = StudioRoutes.DUBBING,
        label = "Dubbing",
        selectedIcon = Icons.Filled.GraphicEq,
        unselectedIcon = Icons.Outlined.GraphicEq,
        testTag = "nav_dubbing"
    ),
    StudioNavDestination(
        route = StudioRoutes.LIBRARY,
        label = "Library",
        selectedIcon = Icons.Filled.VideoLibrary,
        unselectedIcon = Icons.Outlined.VideoLibrary,
        testTag = "nav_library"
    ),
    StudioNavDestination(
        route = StudioRoutes.SERIES,
        label = "Series",
        selectedIcon = Icons.Filled.MovieFilter,
        unselectedIcon = Icons.Outlined.MovieFilter,
        testTag = "nav_series"
    ),
    StudioNavDestination(
        route = StudioRoutes.SETTINGS,
        label = "Settings",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

private val allRailDestinations = listOf(
    primaryMobileDestinations[0],
    primaryMobileDestinations[1],
    primaryMobileDestinations[2],
    primaryMobileDestinations[3],
    StudioNavDestination(
        route = StudioRoutes.VOICES,
        label = "Voices",
        selectedIcon = Icons.Filled.RecordVoiceOver,
        unselectedIcon = Icons.Outlined.RecordVoiceOver,
        testTag = "nav_voices"
    ),
    StudioNavDestination(
        route = StudioRoutes.SUBTITLES,
        label = "Subtitles",
        selectedIcon = Icons.Filled.ClosedCaption,
        unselectedIcon = Icons.Outlined.ClosedCaption,
        testTag = "nav_subtitles"
    ),
    StudioNavDestination(
        route = StudioRoutes.UPLOADS,
        label = "Uploads",
        selectedIcon = Icons.Filled.CloudUpload,
        unselectedIcon = Icons.Outlined.CloudUpload,
        testTag = "nav_uploads"
    ),
    StudioNavDestination(
        route = StudioRoutes.SYNC_PREVIEW,
        label = "Sync & Mix",
        selectedIcon = Icons.Filled.Sync,
        unselectedIcon = Icons.Outlined.Sync,
        testTag = "nav_sync_preview"
    ),
    primaryMobileDestinations[4]
)

@Composable
fun AiDubStudioApp(
    viewModel: StudioViewModel
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: StudioRoutes.HOME
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val libraryVideos by viewModel.libraryVideos.collectAsStateWithLifecycle()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val backendConnectionState by viewModel.backendConnectionState.collectAsStateWithLifecycle()
    val seriesList by viewModel.seriesList.collectAsStateWithLifecycle()
    val seriesState by viewModel.seriesState.collectAsStateWithLifecycle()
    val voiceProfiles by viewModel.voiceProfiles.collectAsStateWithLifecycle()
    val voiceProfilesState by viewModel.voiceProfilesState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val dubbingState by viewModel.dubbingState.collectAsStateWithLifecycle()
    val episodeVoiceMatchingState by viewModel.episodeVoiceMatchingState.collectAsStateWithLifecycle()
    val providerCatalog by viewModel.providerCatalog.collectAsStateWithLifecycle()
    val subtitleState by viewModel.subtitleState.collectAsStateWithLifecycle()
    val episodeIdsWithSubtitles by viewModel.episodeIdsWithSubtitles.collectAsStateWithLifecycle()
    val audioSyncState by viewModel.audioSyncState.collectAsStateWithLifecycle()
    val playbackProgressByKey by viewModel.playbackProgressByKey.collectAsStateWithLifecycle()
    val streamingPlayerState by viewModel.streamingPlayerState.collectAsStateWithLifecycle()
    val uploadSessions by viewModel.uploadSessions.collectAsStateWithLifecycle()
    val processingJobs by viewModel.processingJobs.collectAsStateWithLifecycle()
    val isSyncingProcessingQueue by viewModel.isSyncingProcessingQueue.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    val backendAlert by viewModel.backendAlert.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    val navigateToRoute: (String) -> Unit = { route ->
        if (route == StudioRoutes.SYNC_PREVIEW) {
            viewModel.openAudioSyncWorkspaceForCurrentProject()
        }
        if (route != currentRoute) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioGradients.appBackground)
    ) {
        val useNavigationRail = maxWidth >= 720.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = DeepNavy,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        primaryMobileDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToRoute(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = GlowCyan,
                                    selectedTextColor = GlowCyan,
                                    indicatorColor = ElectricViolet.copy(alpha = 0.25f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = DeepNavy,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.weight(0.15f))
                        allRailDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToRoute(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = GlowCyan,
                                    selectedTextColor = GlowCyan,
                                    indicatorColor = ElectricViolet.copy(alpha = 0.25f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = StudioRoutes.HOME,
                        enterTransition = { fadeIn(animationSpec = tween(220)) },
                        exitTransition = { fadeOut(animationSpec = tween(180)) },
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 1040.dp)
                    ) {
                        composable(StudioRoutes.HOME) {
                            HomeScreen(
                                libraryVideos = libraryVideos,
                                seriesCount = seriesList.size,
                                voiceProfileCount = voiceProfiles.size,
                                uploadSessions = uploadSessions,
                                processingJobs = processingJobs,
                                playbackProgressByKey = playbackProgressByKey,
                                maxDurationSeconds = settings.maxVideoDurationSeconds,
                                backendConnectionState = backendConnectionState,
                                capabilities = viewModel.backendCapabilities,
                                onNavigate = navigateToRoute,
                                onPlayRecentVideo = { video ->
                                    viewModel.openLibraryVideoInPlayer(video)
                                    navController.navigate(StudioRoutes.PLAYER) {
                                        launchSingleTop = true
                                    }
                                },
                                onBackendStatusClick = viewModel::showBackendArchitectureStatus
                            )
                        }

                        composable(StudioRoutes.DUBBING) {
                            DubbingScreen(
                                state = dubbingState,
                                episodeVoiceMatchingState = episodeVoiceMatchingState,
                                providerCatalog = providerCatalog,
                                seriesList = seriesList,
                                voiceProfiles = voiceProfiles,
                                maxDurationSeconds = settings.maxVideoDurationSeconds,
                                onImportVideo = viewModel::importVideoForDubbing,
                                onRefreshProviders = viewModel::refreshConnectedProviders,
                                onDetectSourceLanguage = viewModel::detectSourceLanguageFromVideo,
                                onAutoDetectChange = viewModel::setAutoDetectSource,
                                onSourceLanguageChange = viewModel::setSourceLanguage,
                                onTargetLanguageChange = viewModel::setTargetLanguage,
                                onSwapLanguages = viewModel::swapSourceAndTargetLanguages,
                                onVoiceGenderFilterChange = viewModel::setVoiceGenderFilter,
                                onVoiceSelected = viewModel::setSelectedVoiceId,
                                onPreviewVoice = viewModel::previewDubbingVoice,
                                onApplyCharacterProfile = viewModel::applyCharacterProfileToDubbing,
                                onToggleEpisodeVoiceMatching = viewModel::toggleUsePreviousEpisodeVoiceProfiles,
                                onSelectReferenceEpisode = viewModel::selectReferenceEpisode,
                                onDetectEpisodeSpeakers = viewModel::detectEpisodeSpeakers,
                                onAddManualSpeaker = viewModel::addManualSpeakerSlot,
                                onRemoveEpisodeSpeaker = viewModel::removeEpisodeSpeakerSlot,
                                onAssignCharacterToEpisodeSpeaker = viewModel::assignCharacterToEpisodeSpeaker,
                                onCreateCharacterProfileFromDubbing = viewModel::saveCharacterProfile,
                                onPreviewCharacterVoice = viewModel::previewCharacterVoice,
                                onToggleReferenceAudio = viewModel::toggleReferenceAudioOption,
                                onSelectReferenceAudioSample = viewModel::selectReferenceAudioSample,
                                onReferenceAudioRightsChanged = viewModel::setReferenceAudioRightsConfirmed,
                                onConfirmEpisodeVoiceAssignments = viewModel::confirmEpisodeVoiceAssignments,
                                onPitchChange = viewModel::setVoicePitch,
                                onSpeedChange = viewModel::setVoiceSpeed,
                                onStyleChange = viewModel::setVoiceStyle,
                                onOriginalAudioVolumeChange = viewModel::setOriginalAudioVolume,
                                onDubbedAudioVolumeChange = viewModel::setDubbedAudioVolume,
                                onSubtitlePreferenceChange = viewModel::setSubtitlePreference,
                                onPreserveBgmChange = viewModel::setPreserveOriginalBgm,
                                onSaveDubbingPreferences = viewModel::saveDubbingPreferences,
                                onPrepareResumableUpload = viewModel::prepareAndStartResumableUpload,
                                onStartDubbing = viewModel::startDubbing,
                                onOpenSyncPreview = { navigateToRoute(StudioRoutes.SYNC_PREVIEW) },
                                onOpenSubtitleStudio = {
                                    if (dubbingState.importedVideo != null) {
                                        viewModel.linkCurrentDubbingVideoToSubtitles()
                                    }
                                    navigateToRoute(StudioRoutes.SUBTITLES)
                                },
                                onOpenUploadManager = { navigateToRoute(StudioRoutes.UPLOADS) }
                            )
                        }

                        composable(StudioRoutes.LIBRARY) {
                            LibraryScreen(
                                videos = libraryVideos,
                                libraryState = libraryState,
                                backendConnectionState = backendConnectionState,
                                onAddVideoForDubbing = { uri ->
                                    viewModel.importVideoForDubbing(uri)
                                    navigateToRoute(StudioRoutes.DUBBING)
                                },
                                onSyncCloudLibrary = viewModel::syncCloudLibrary,
                                onSearchQueryChange = viewModel::setLibrarySearchQuery,
                                onStatusFilterChange = viewModel::setLibraryStatusFilter,
                                onLanguageFilterChange = viewModel::setLibraryLanguageFilter,
                                onSortOptionChange = viewModel::setLibrarySortOption,
                                onGroupByChange = viewModel::setLibraryGroupBy,
                                onDismissStorageError = viewModel::clearLibraryStorageError,
                                onOpenInDubbing = { video ->
                                    viewModel.openLibraryVideoInDubbing(video)
                                    navigateToRoute(StudioRoutes.DUBBING)
                                },
                                onRenameVideo = viewModel::renameLibraryVideo,
                                onRequestDownload = viewModel::requestVideoDownload,
                                onDeleteVideo = viewModel::deleteLibraryVideo,
                                playbackProgressByKey = playbackProgressByKey,
                                onOpenInStreamingPlayer = { video ->
                                    viewModel.openLibraryVideoInPlayer(video)
                                    navController.navigate(StudioRoutes.PLAYER) {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        composable(StudioRoutes.SERIES) {
                            SeriesScreen(
                                seriesList = seriesList,
                                seriesState = seriesState,
                                backendConnectionState = backendConnectionState,
                                onSearchQueryChange = viewModel::setSeriesSearchQuery,
                                onSyncCloudSeries = viewModel::syncCloudSeries,
                                onDismissStorageError = viewModel::clearSeriesStorageError,
                                onCreateSeries = viewModel::createSeries,
                                onRenameSeries = viewModel::renameSeries,
                                onDeleteSeries = viewModel::deleteSeries,
                                onAddSeason = viewModel::addSeason,
                                onRenameSeason = viewModel::renameSeason,
                                onDeleteSeason = viewModel::deleteSeason,
                                onAddEpisode = viewModel::addEpisode,
                                onUpdateEpisodeDetails = viewModel::updateEpisodeDetails,
                                onUploadOriginalVideoForEpisode = viewModel::uploadOriginalVideoForEpisode,
                                onStartDubbingEpisode = { ep, series ->
                                    if (viewModel.openEpisodeInDubbing(ep, series)) {
                                        navigateToRoute(StudioRoutes.DUBBING)
                                    }
                                },
                                onPlayDubbedNotReady = viewModel::notifyDubbedVideoNotReady,
                                onDownloadDubbedEpisode = viewModel::downloadDubbedEpisode,
                                onDeleteEpisode = viewModel::deleteEpisode,
                                episodeIdsWithSubtitles = episodeIdsWithSubtitles,
                                onOpenEpisodeSubtitles = { ep, series ->
                                    viewModel.openEpisodeSubtitles(ep, series)
                                    navigateToRoute(StudioRoutes.SUBTITLES)
                                },
                                playbackProgressByKey = playbackProgressByKey,
                                onOpenEpisodeInPlayer = { ep, series, startWithDubbed ->
                                    viewModel.openEpisodeInPlayer(ep, series, startWithDubbed)
                                    navController.navigate(StudioRoutes.PLAYER) {
                                        launchSingleTop = true
                                    }
                                },
                                voiceProfiles = voiceProfiles,
                                onOpenVoicesForSeries = { seriesId ->
                                    viewModel.setVoiceProfilesSeriesFilter(seriesId)
                                    navigateToRoute(StudioRoutes.VOICES)
                                }
                            )
                        }

                        composable(StudioRoutes.VOICES) {
                            VoiceProfilesScreen(
                                profiles = voiceProfiles,
                                seriesList = seriesList,
                                providerCatalog = providerCatalog,
                                workspaceState = voiceProfilesState,
                                backendConnectionState = backendConnectionState,
                                onSearchQueryChange = viewModel::setVoiceProfilesSearchQuery,
                                onSeriesFilterChange = viewModel::setVoiceProfilesSeriesFilter,
                                onSyncCloudProfiles = viewModel::syncCloudVoiceProfiles,
                                onRefreshProviders = viewModel::refreshConnectedProviders,
                                onDismissError = viewModel::clearVoiceProfilesError,
                                onSaveProfile = viewModel::saveCharacterProfile,
                                onAssignSpeaker = viewModel::assignSpeakerToCharacterProfile,
                                onDeleteProfile = viewModel::deleteCharacterProfile,
                                onApplyToDubbing = { profile ->
                                    viewModel.applyCharacterProfileToDubbing(profile)
                                    navigateToRoute(StudioRoutes.DUBBING)
                                },
                                onPreviewVoice = viewModel::previewCharacterVoice
                            )
                        }

                        composable(StudioRoutes.SUBTITLES) {
                            SubtitlesScreen(
                                state = subtitleState,
                                providerCatalog = providerCatalog,
                                seriesList = seriesList,
                                episodeIdsWithSubtitles = episodeIdsWithSubtitles,
                                hasDubbingVideo = dubbingState.importedVideo != null,
                                onSelectEpisode = viewModel::openEpisodeSubtitles,
                                onLinkDubbingVideo = viewModel::linkCurrentDubbingVideoToSubtitles,
                                onSourceLanguageChange = viewModel::setSubtitleSourceLanguage,
                                onAutoDetectChange = viewModel::setSubtitleAutoDetect,
                                onTargetLanguageChange = viewModel::setSubtitleTargetLanguage,
                                onDisplayModeChange = viewModel::setSubtitleDisplayMode,
                                onRenderModeChange = viewModel::setSubtitleRenderMode,
                                onUpdateAppearance = viewModel::updateSubtitleAppearance,
                                onGenerateSubtitlesStt = viewModel::generateSubtitlesFromSpeech,
                                onTranslateSubtitles = viewModel::translateSubtitlesToTarget,
                                onAddCue = viewModel::addSubtitleCue,
                                onUpdateCue = viewModel::updateSubtitleCue,
                                onDeleteCue = viewModel::deleteSubtitleCue,
                                onSaveSubtitles = viewModel::saveEpisodeSubtitles,
                                onImportSubtitleFile = { uri, trackType ->
                                    viewModel.loadLocalSubtitleFile(context, uri, trackType)
                                },
                                onExportSubtitleFile = { uri, format ->
                                    viewModel.exportSubtitlesToUri(context, uri, format)
                                }
                            )
                        }

                        composable(StudioRoutes.SYNC_PREVIEW) {
                            SyncPreviewScreen(
                                state = audioSyncState,
                                providerCatalog = providerCatalog,
                                voiceProfiles = voiceProfiles,
                                hasSubtitleCuesToImport = subtitleState.cues.isNotEmpty(),
                                onNavigateBack = { navigateToRoute(StudioRoutes.DUBBING) },
                                onPreviewModeChange = viewModel::setSyncPreviewMode,
                                onPreviewSeekConsumed = viewModel::clearSyncPreviewSeekRequest,
                                onPreviewSegment = viewModel::previewDialogueSyncSegment,
                                onImportSubtitleCues = viewModel::importSubtitleCuesIntoAudioSync,
                                onAddSegment = viewModel::addManualDialogueSyncSegment,
                                onDeleteSegment = viewModel::deleteDialogueSyncSegment,
                                onRunAutoFitting = viewModel::runAutomaticAudioFitting,
                                onApplyManualTiming = viewModel::applyManualSegmentTiming,
                                onUpdateMixSettings = viewModel::updateAudioMixSettings,
                                onUpdateFittingConfig = viewModel::updateSyncFittingConfig,
                                onUpdateLipSyncSettings = viewModel::updateLipSyncSettings,
                                onSaveSyncMetadata = viewModel::saveAudioSyncMetadata,
                                onRunBackendAudioSync = viewModel::runBackendAudioSynchronization,
                                onAnalyzeLipSync = viewModel::analyzeLipSyncSceneBoundaries,
                                onRenderFfmpegMp4 = viewModel::renderSynchronizedVideoWithFfmpeg,
                                onRetryJob = viewModel::retryActiveSyncOrRenderJob,
                                onCancelJob = viewModel::cancelActiveSyncOrRenderJob
                            )
                        }

                        composable(StudioRoutes.PLAYER) {
                            val linkedEpId = streamingPlayerState.episodeId
                            val linkedEpisodeAndSeries = remember(linkedEpId, seriesList) {
                                if (linkedEpId == null) {
                                    null
                                } else {
                                    seriesList.firstNotNullOfOrNull { s ->
                                        s.seasons.firstNotNullOfOrNull { sea ->
                                            sea.episodes.firstOrNull { it.id == linkedEpId }?.let { ep -> ep to s.series }
                                        }
                                    }
                                }
                            }
                            StreamingPlayerScreen(
                                state = streamingPlayerState,
                                onBack = {
                                    if (!navController.popBackStack()) {
                                        navigateToRoute(StudioRoutes.LIBRARY)
                                    }
                                },
                                onSwitchAudioVersion = viewModel::switchPlayerAudioVersion,
                                onToggleCompareAb = viewModel::toggleCompareAbVersion,
                                onPlaybackSpeedChanged = viewModel::setPlayerPlaybackSpeed,
                                onEmbeddedAudioTracksDiscovered = viewModel::onEmbeddedAudioTracksDiscovered,
                                onSelectEmbeddedAudioTrack = viewModel::selectPlayerEmbeddedAudioTrack,
                                onPlaybackProgress = viewModel::onPlayerProgressUpdated,
                                onSubtitleDisplayModeChange = viewModel::setPlayerSubtitleDisplayMode,
                                onUpdateSubtitleAppearance = viewModel::updatePlayerSubtitleAppearance,
                                onRetryStreamResolution = viewModel::retryPlayerStreamResolution,
                                onDownloadMp4 = viewModel::downloadActivePlayerVideo,
                                onOpenSubtitlesStudio = linkedEpisodeAndSeries?.let { (ep, ser) ->
                                    {
                                        viewModel.openEpisodeSubtitles(ep, ser)
                                        navigateToRoute(StudioRoutes.SUBTITLES)
                                    }
                                }
                            )
                        }

                        composable(StudioRoutes.UPLOADS) {
                            UploadManagerScreen(
                                uploadSessions = uploadSessions,
                                processingJobs = processingJobs,
                                chunkSizeMb = settings.resumableChunkSizeMb,
                                wifiOnly = settings.wifiOnlyUpload,
                                isSyncingQueue = isSyncingProcessingQueue,
                                backendConnectionState = backendConnectionState,
                                onBack = {
                                    if (!navController.popBackStack()) {
                                        navigateToRoute(StudioRoutes.HOME)
                                    }
                                },
                                onAddVideoToUploadQueue = viewModel::enqueueVideoToUploadManager,
                                onPauseUpload = viewModel::pauseUploadSession,
                                onResumeUpload = viewModel::startOrResumeUploadSession,
                                onRetryUpload = viewModel::startOrResumeUploadSession,
                                onCancelUpload = viewModel::cancelUploadSession,
                                onRemoveUploadRecord = viewModel::removeUploadSessionRecord,
                                onRefreshProcessingQueue = viewModel::refreshProcessingQueue,
                                onRetryProcessingJob = viewModel::retryQueuedProcessingJob,
                                onCancelProcessingJob = viewModel::cancelQueuedProcessingJob
                            )
                        }

                        composable(StudioRoutes.SETTINGS) {
                            SettingsScreen(
                                settings = settings,
                                providerCatalog = providerCatalog,
                                cacheSizeBytes = cacheSizeBytes,
                                capabilities = viewModel.backendCapabilities,
                                onMaxDurationChange = viewModel::updateMaxDurationSeconds,
                                onChunkSizeChange = viewModel::updateChunkSizeMb,
                                onWifiOnlyChange = viewModel::updateWifiOnlyUpload,
                                onAutoRetryChange = viewModel::updateAutoRetryChunks,
                                onDefaultSourceLangChange = viewModel::updateDefaultSourceLanguage,
                                onDefaultTargetLangChange = viewModel::updateDefaultTargetLanguage,
                                onSampleRateChange = viewModel::updateAudioSampleRate,
                                onBitrateChange = viewModel::updateAudioBitrate,
                                onPreserveBgmChange = viewModel::updatePreserveBgmSetting,
                                onCacheLimitChange = viewModel::updateLocalCacheLimitGb,
                                onKeepOriginalChange = viewModel::updateKeepOriginalVideoCopy,
                                onClearCache = viewModel::clearLocalThumbnailCache
                            )
                        }
                    }
                }
            }
        }
    }

    backendAlert?.let { alert ->
        BackendNotConnectedDialog(
            alert = alert,
            onDismiss = viewModel::dismissBackendAlert
        )
    }
}
