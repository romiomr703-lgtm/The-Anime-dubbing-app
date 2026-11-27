package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.backend.BackendCapability
import com.example.backend.BackendConnectionState
import com.example.backend.BackendResult
import com.example.backend.BackendValidationLimits
import com.example.backend.CreateDubbingJobRequest
import com.example.backend.SpeakerDiarizationRequest
import com.example.backend.SpeakerVoiceAssignmentDto
import com.example.backend.upload.UploadError
import com.example.backend.upload.UploadPreparationState
import com.example.backend.validation.DubbingValidationEngine
import com.example.backend.validation.DubbingValidationInput
import com.example.backend.validation.DubbingValidationResult
import com.example.data.library.LibraryGroupBy
import com.example.data.library.LibrarySortOption
import com.example.data.library.LibraryStatusFilter
import com.example.data.local.CharacterVoiceProfileEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.EpisodeSpeakerAssignmentEntity
import com.example.data.local.EpisodeSubtitleTrackEntity
import com.example.data.local.EpisodeVoiceMatchingEntity
import com.example.data.local.LibraryVideoEntity
import com.example.data.local.PlaybackProgressEntity
import com.example.data.local.ProcessingJobEntity
import com.example.data.local.SeasonEntity
import com.example.data.local.SeriesEntity
import com.example.data.local.SeriesWithSeasons
import com.example.data.local.UploadSessionEntity
import com.example.data.player.EmbeddedAudioTrackOption
import com.example.data.player.PlayerAudioVersion
import com.example.data.player.StreamingPlayerEngine
import com.example.data.player.StreamingRangeSupport
import com.example.data.repository.EnqueueUploadResult
import com.example.data.series.SeriesValidationEngine
import com.example.data.subtitles.EditableSubtitleCue
import com.example.data.subtitles.SubtitleAlignment
import com.example.data.subtitles.SubtitleAppearanceSettings
import com.example.data.subtitles.SubtitleDisplayMode
import com.example.data.subtitles.SubtitleEngine
import com.example.data.subtitles.SubtitleFontStyle
import com.example.data.subtitles.SubtitlePosition
import com.example.data.subtitles.SubtitleRenderMode
import com.example.data.subtitles.SubtitleTrackType
import com.example.data.subtitles.SubtitleValidationResult
import com.example.data.sync.AudioMixSettings
import com.example.data.sync.AudioSynchronizationEngine
import com.example.data.sync.DialogueSyncSegment
import com.example.data.sync.LipSyncSettings
import com.example.data.sync.ManualTimingAdjustmentResult
import com.example.data.sync.SegmentSyncStatus
import com.example.data.sync.SyncFittingConfig
import com.example.data.repository.AudioSyncRepository
import com.example.data.voices.CharacterVoiceValidationEngine
import com.example.data.voices.EpisodeSpeakerRow
import com.example.data.voices.EpisodeVoiceMatchingEngine
import com.example.data.voices.EpisodeVoiceMatchingValidationInput
import com.example.data.voices.EpisodeVoiceMatchingValidationResult
import com.example.data.voices.ReferenceEpisodeOption
import com.example.data.voices.SeriesVoiceCastEngine
import com.example.data.voices.SpeakerDiarizationState
import com.example.data.voices.VoiceAvailabilityStatus
import com.example.data.media.AudioExtractionResult
import com.example.data.media.DeviceTtsState
import com.example.data.media.ExtractedVideoMetadata
import com.example.data.media.VideoInspectionResult
import com.example.data.model.DubbingStatus
import com.example.data.model.LanguageDetectionState
import com.example.data.model.PipelineProviderStatus
import com.example.data.model.ProviderConnectionStatus
import com.example.data.model.StudioCatalog
import com.example.data.model.SubtitleCue
import com.example.data.model.SubtitleFormat
import com.example.data.model.SubtitlePreference
import com.example.data.model.TtsVoiceDescriptor
import com.example.data.model.VoiceGender
import com.example.data.model.VoiceStyle
import com.example.data.preferences.AppSettings
import com.example.data.repository.LibraryOperationResult
import com.example.data.repository.UniversalProviderCatalog
import com.example.ui.components.formatDurationSeconds
import com.example.ui.components.formatFileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class DubbingWorkspaceState(
    val importedVideo: ExtractedVideoMetadata? = null,
    val linkedLibraryId: Long? = null,
    val linkedSeriesId: Long? = null,
    val linkedSeriesTitle: String? = null,
    val linkedEpisodeId: Long? = null,
    val speakerAssignments: Map<String, Long> = emptyMap(),
    val isInspectingVideo: Boolean = false,
    val durationErrorMessage: String? = null,
    val validationErrorMessage: String? = null,
    val sourceLanguageCode: String = "ja",
    val autoDetectSource: Boolean = true,
    val detectedLanguageState: LanguageDetectionState = LanguageDetectionState.Idle,
    val targetLanguageCode: String = "en",
    val voiceGenderFilter: VoiceGender? = null,
    val voiceGender: VoiceGender = VoiceGender.MALE,
    val selectedVoiceId: String = "",
    val appliedCharacterProfileId: Long? = null,
    val appliedCharacterName: String? = null,
    val pitch: Float = 1.0f,
    val speed: Float = 1.0f,
    val voiceStyle: VoiceStyle = VoiceStyle.NEUTRAL,
    val originalAudioVolume: Float = 0.25f,
    val dubbedAudioVolume: Float = 1.0f,
    val subtitlePreference: SubtitlePreference = SubtitlePreference.TARGET_ONLY,
    val preserveOriginalBgm: Boolean = true,
    val preferencesSavedTimestampMs: Long? = null,
    val uploadState: UploadPreparationState = UploadPreparationState.Idle
)

data class SubtitleWorkspaceState(
    val linkedEpisodeId: Long? = null,
    val linkedSeriesId: Long? = null,
    val linkedSeriesTitle: String? = null,
    val linkedEpisodeLabel: String? = null,
    val previewVideoUri: String? = null,
    val previewVideoTitle: String? = null,
    val sourceLanguageCode: String = "en",
    val autoDetectLanguage: Boolean = true,
    val detectedLanguageCode: String? = null,
    val targetLanguageCode: String = "hi",
    val displayMode: SubtitleDisplayMode = SubtitleDisplayMode.BOTH_LANGUAGES,
    val renderMode: SubtitleRenderMode = SubtitleRenderMode.SOFT_SUBTITLES,
    val selectedFormat: SubtitleFormat = SubtitleFormat.SRT,
    val appearance: SubtitleAppearanceSettings = SubtitleAppearanceSettings(),
    val loadedFileName: String? = null,
    val transcriptId: String? = null,
    val cues: List<EditableSubtitleCue> = emptyList(),
    val hasUnsavedChanges: Boolean = false,
    val isGeneratingStt: Boolean = false,
    val isTranslating: Boolean = false,
    val isSaving: Boolean = false,
    val sttError: String? = null,
    val translationError: String? = null,
    val parseError: String? = null,
    val statusMessage: String? = null
)

data class LibraryWorkspaceState(
    val searchQuery: String = "",
    val statusFilter: LibraryStatusFilter = LibraryStatusFilter.ALL,
    val languageFilterCode: String? = null,
    val sortOption: LibrarySortOption = LibrarySortOption.NEWEST_FIRST,
    val groupBy: LibraryGroupBy = LibraryGroupBy.DATE,
    val isSyncingCloud: Boolean = false,
    val storageErrorBanner: String? = null,
    val lastSyncedEpochMs: Long? = null,
    val downloadingVideoId: Long? = null,
    val downloadProgressLabel: String? = null
)

data class SeriesWorkspaceState(
    val searchQuery: String = "",
    val isSyncingCloud: Boolean = false,
    val storageErrorBanner: String? = null,
    val lastSyncedEpochMs: Long? = null,
    val uploadingEpisodeId: Long? = null,
    val downloadingEpisodeId: Long? = null,
    val downloadProgressLabel: String? = null
)

data class VoiceProfilesWorkspaceState(
    val searchQuery: String = "",
    val selectedSeriesFilterId: Long? = null,
    val isSyncingCloud: Boolean = false,
    val storageErrorBanner: String? = null,
    val lastSyncedEpochMs: Long? = null
)

data class EpisodeVoiceMatchingState(
    val enabled: Boolean = false,
    val referenceEpisodeId: Long? = null,
    val diarizationState: SpeakerDiarizationState = SpeakerDiarizationState.Idle,
    val speakerRows: List<EpisodeSpeakerRow> = emptyList(),
    val assignmentsConfirmed: Boolean = false,
    val useReferenceAudio: Boolean = false,
    val referenceAudioRightsConfirmed: Boolean = false,
    val selectedReferenceAudioUri: String? = null,
    val validationError: String? = null,
    val statusMessage: String? = null
)

data class BackendAlertInfo(
    val title: String,
    val message: String,
    val capability: BackendCapability? = null,
    val pipelinePreview: List<String> = emptyList()
)

class StudioViewModel(
    private val container: AppContainer
) : ViewModel() {

    val libraryVideos: StateFlow<List<LibraryVideoEntity>> =
        container.libraryRepository.allVideos.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val seriesList: StateFlow<List<SeriesWithSeasons>> =
        container.seriesRepository.allSeries.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val voiceProfiles: StateFlow<List<CharacterVoiceProfileEntity>> =
        container.voiceProfileRepository.allProfiles.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val episodeIdsWithSubtitles: StateFlow<Set<Long>> =
        container.subtitleRepository.episodeIdsWithSubtitles.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet()
        )

    val settings: StateFlow<AppSettings> =
        container.settingsRepository.settings.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppSettings()
        )

    val deviceTtsState: StateFlow<DeviceTtsState> =
        container.deviceTtsVoiceProvider.state

    val providerCatalog: StateFlow<UniversalProviderCatalog> =
        container.providerCatalogRepository.catalogFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UniversalProviderCatalog()
        )

    val providerStatus: StateFlow<PipelineProviderStatus> =
        providerCatalog.map { it.providerStatus }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PipelineProviderStatus()
        )

    val backendConnectionState: StateFlow<BackendConnectionState> =
        container.backendGateway.connectionState

    val backendCapabilities: List<BackendCapability> =
        container.backendGateway.capabilities

    private val _dubbingState = MutableStateFlow(DubbingWorkspaceState())
    val dubbingState: StateFlow<DubbingWorkspaceState> = _dubbingState.asStateFlow()

    private val _libraryState = MutableStateFlow(LibraryWorkspaceState())
    val libraryState: StateFlow<LibraryWorkspaceState> = _libraryState.asStateFlow()

    private val _seriesState = MutableStateFlow(SeriesWorkspaceState())
    val seriesState: StateFlow<SeriesWorkspaceState> = _seriesState.asStateFlow()

    private val _voiceProfilesState = MutableStateFlow(VoiceProfilesWorkspaceState())
    val voiceProfilesState: StateFlow<VoiceProfilesWorkspaceState> = _voiceProfilesState.asStateFlow()

    private val _episodeVoiceMatchingState = MutableStateFlow(EpisodeVoiceMatchingState())
    val episodeVoiceMatchingState: StateFlow<EpisodeVoiceMatchingState> = _episodeVoiceMatchingState.asStateFlow()

    private val _subtitleState = MutableStateFlow(SubtitleWorkspaceState())
    val subtitleState: StateFlow<SubtitleWorkspaceState> = _subtitleState.asStateFlow()

    val playbackProgressByKey: StateFlow<Map<String, PlaybackProgressEntity>> =
        container.streamingPlaybackRepository.allProgressByKey.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap()
        )

    val uploadSessions: StateFlow<List<UploadSessionEntity>> =
        container.uploadQueueRepository.allUploadSessions.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val processingJobs: StateFlow<List<ProcessingJobEntity>> =
        container.uploadQueueRepository.allProcessingJobs.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _isSyncingProcessingQueue = MutableStateFlow(false)
    val isSyncingProcessingQueue: StateFlow<Boolean> = _isSyncingProcessingQueue.asStateFlow()

    private val _audioSyncState = MutableStateFlow(AudioSyncWorkspaceState())
    val audioSyncState: StateFlow<AudioSyncWorkspaceState> = _audioSyncState.asStateFlow()

    private val _streamingPlayerState = MutableStateFlow(StreamingPlayerWorkspaceState())
    val streamingPlayerState: StateFlow<StreamingPlayerWorkspaceState> = _streamingPlayerState.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _backendAlert = MutableStateFlow<BackendAlertInfo?>(null)
    val backendAlert: StateFlow<BackendAlertInfo?> = _backendAlert.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        refreshCacheSize()
        hydrateSavedDubbingPreferences()
        observeUniversalProviderCatalog()
        refreshConnectedProviders()
    }

    private fun hydrateSavedDubbingPreferences() {
        viewModelScope.launch {
            val saved = container.settingsRepository.settings.first()
            val savedGender = runCatching { VoiceGender.valueOf(saved.selectedVoiceGender) }
                .getOrDefault(VoiceGender.MALE)
            val savedStyle = runCatching { VoiceStyle.valueOf(saved.voiceStyle) }
                .getOrDefault(VoiceStyle.NEUTRAL)
            val savedSubtitlePref = runCatching { SubtitlePreference.valueOf(saved.subtitlePreference) }
                .getOrDefault(SubtitlePreference.TARGET_ONLY)

            _dubbingState.update { current ->
                current.copy(
                    autoDetectSource = saved.defaultSourceLanguage == "auto",
                    sourceLanguageCode = if (saved.defaultSourceLanguage == "auto") {
                        current.sourceLanguageCode
                    } else {
                        saved.defaultSourceLanguage
                    },
                    targetLanguageCode = saved.defaultTargetLanguage,
                    voiceGender = savedGender,
                    selectedVoiceId = saved.selectedVoiceId,
                    pitch = saved.voicePitch,
                    speed = saved.voiceSpeed,
                    voiceStyle = savedStyle,
                    originalAudioVolume = saved.originalAudioVolume,
                    dubbedAudioVolume = saved.dubbedAudioVolume,
                    subtitlePreference = savedSubtitlePref,
                    preserveOriginalBgm = saved.preserveOriginalBgm
                )
            }
            alignSelectionWithConnectedCatalog(providerCatalog.value)
        }
    }

    private fun observeUniversalProviderCatalog() {
        viewModelScope.launch {
            providerCatalog.collect { catalog ->
                alignSelectionWithConnectedCatalog(catalog)
            }
        }
    }

    fun refreshConnectedProviders() {
        viewModelScope.launch {
            container.providerCatalogRepository.refreshProviders()
        }
    }

    private fun alignSelectionWithConnectedCatalog(catalog: UniversalProviderCatalog) {
        if (catalog.availableTargetLanguages.isEmpty() || catalog.availableVoices.isEmpty()) return
        _dubbingState.update { current ->
            val validTarget = catalog.availableTargetLanguages.firstOrNull {
                it.code.equals(current.targetLanguageCode, ignoreCase = true)
            }?.code ?: catalog.availableTargetLanguages.first().code

            val voicesForTarget = catalog.availableVoices.filter {
                it.languageCode.equals(validTarget, ignoreCase = true)
            }

            val currentVoiceValid = voicesForTarget.any { it.id == current.selectedVoiceId }
            val resolvedVoice: TtsVoiceDescriptor? = if (currentVoiceValid) {
                voicesForTarget.firstOrNull { it.id == current.selectedVoiceId }
            } else {
                val filteredByGender = current.voiceGenderFilter?.let { filterGender ->
                    voicesForTarget.filter { it.gender == filterGender }
                }.orEmpty()
                filteredByGender.firstOrNull() ?: voicesForTarget.firstOrNull()
            }

            val hasGenderFilterVoices = current.voiceGenderFilter == null ||
                voicesForTarget.any { it.gender == current.voiceGenderFilter }

            current.copy(
                targetLanguageCode = validTarget,
                voiceGenderFilter = if (hasGenderFilterVoices) current.voiceGenderFilter else null,
                voiceGender = resolvedVoice?.gender ?: current.voiceGender,
                selectedVoiceId = resolvedVoice?.id.orEmpty()
            )
        }
    }

    fun dismissBackendAlert() {
        _backendAlert.value = null
    }

    fun showBackendArchitectureStatus() {
        val status = providerStatus.value
        val conn = backendConnectionState.value
        val endpointDesc = when (conn) {
            is BackendConnectionState.Connected -> "Connected endpoint: ${conn.endpointLabel}"
            is BackendConnectionState.Disconnected -> "Backend disconnected: ${conn.reason}"
            BackendConnectionState.NotConfigured -> "No cloud backend URL configured (DUBBING_BACKEND_BASE_URL is empty)."
        }
        _backendAlert.value = BackendAlertInfo(
            title = "Universal Dubbing Pipeline Status (Part 2)",
            message = "$endpointDesc On-device Audio Extraction (MediaExtractor) and Android System TTS voice discovery/preview are active. Required cloud providers (STT, Translation, Cloud TTS/Rendering) must be connected on your backend server — no simulated translation or dubbing is generated.",
            capability = null,
            pipelinePreview = listOf(
                "1. Audio Extraction: ${status.audioExtraction.label}",
                "2. Speech Recognition (STT): ${status.speechRecognition.label}",
                "3. Translation Provider: ${status.translation.label}",
                "4. Text-to-Speech (TTS): ${status.textToSpeech.label} (${status.ttsProviderName})"
            ) + backendCapabilities.map { "${it.stageTag}: ${it.displayName}" }
        )
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    // --- Video Dubbing Workspace ---

    fun importVideoForDubbing(uri: Uri) {
        viewModelScope.launch {
            _dubbingState.update {
                it.copy(
                    isInspectingVideo = true,
                    durationErrorMessage = null,
                    validationErrorMessage = null,
                    detectedLanguageState = LanguageDetectionState.Idle,
                    uploadState = UploadPreparationState.Idle
                )
            }
            when (val inspected = container.libraryRepository.inspectVideoDetailed(uri)) {
                is VideoInspectionResult.Error -> {
                    _dubbingState.update {
                        it.copy(
                            isInspectingVideo = false,
                            durationErrorMessage = inspected.message,
                            uploadState = UploadPreparationState.Failed(
                                error = UploadError.InvalidMedia(inspected.message)
                            )
                        )
                    }
                    return@launch
                }

                is VideoInspectionResult.Success -> {
                    val metadata = inspected.metadata
                    val durationError = BackendValidationLimits.validateDurationSeconds(metadata.durationSeconds)
                    if (durationError != null) {
                        _dubbingState.update {
                            it.copy(
                                isInspectingVideo = false,
                                durationErrorMessage = durationError,
                                uploadState = UploadPreparationState.Failed(
                                    error = UploadError.DurationLimitExceeded(metadata.durationSeconds)
                                )
                            )
                        }
                        return@launch
                    }

                    val current = _dubbingState.value
                    val saved = container.libraryRepository.saveOrUpdateImportedVideo(
                        metadata = metadata,
                        sourceLanguageCode = if (current.autoDetectSource) "auto" else current.sourceLanguageCode,
                        autoDetectSource = current.autoDetectSource,
                        targetLanguageCode = current.targetLanguageCode,
                        voiceGender = current.voiceGender.name,
                        selectedVoiceId = current.selectedVoiceId,
                        status = DubbingStatus.LOCAL_IMPORTED
                    )

                    val planState = buildPlanState(metadata)

                    _dubbingState.update {
                        it.copy(
                            importedVideo = metadata,
                            linkedLibraryId = saved.id,
                            isInspectingVideo = false,
                            durationErrorMessage = null,
                            validationErrorMessage = null,
                            detectedLanguageState = LanguageDetectionState.Idle,
                            uploadState = planState
                        )
                    }
                    refreshCacheSize()
                    _snackbarMessage.value = "Video imported & prepared for resumable upload"

                    if (_dubbingState.value.autoDetectSource) {
                        detectSourceLanguageFromVideo()
                    }
                }
            }
        }
    }

    private fun buildPlanState(metadata: ExtractedVideoMetadata): UploadPreparationState {
        val chunkMb = settings.value.resumableChunkSizeMb
        return container.resumableUploadManager.buildUploadPlan(metadata, chunkMb).fold(
            onSuccess = { UploadPreparationState.PlanReady(it) },
            onFailure = { ex ->
                UploadPreparationState.Failed(
                    error = UploadError.InvalidMedia(ex.message ?: "Unable to build upload plan.")
                )
            }
        )
    }

    fun prepareAndStartResumableUpload() {
        val video = _dubbingState.value.importedVideo
        if (video == null) {
            _snackbarMessage.value = "Select a video first to prepare upload."
            return
        }
        viewModelScope.launch {
            val currentSettings = settings.value
            val finalState = container.resumableUploadManager.executeResumableUpload(
                metadata = video,
                chunkSizeMb = currentSettings.resumableChunkSizeMb,
                wifiOnly = currentSettings.wifiOnlyUpload,
                onProgress = { progressState ->
                    _dubbingState.update { it.copy(uploadState = progressState) }
                }
            )
            _dubbingState.update { it.copy(uploadState = finalState) }

            if (finalState is UploadPreparationState.Failed) {
                when (val err = finalState.error) {
                    is UploadError.BackendNotConnected -> {
                        val plan = finalState.plan
                        _backendAlert.value = BackendAlertInfo(
                            title = err.title,
                            message = err.message,
                            capability = BackendCapability.RESUMABLE_CHUNK_UPLOAD,
                            pipelinePreview = if (plan != null) {
                                listOf(
                                    "File: ${plan.fileName} (${formatFileSize(plan.fileSizeBytes)})",
                                    "Duration: ${formatDurationSeconds(plan.durationSeconds)} / ${formatDurationSeconds(plan.maxDurationLimitSeconds)} (21,600s max)",
                                    "Resumable Plan: ${plan.totalChunks} chunk(s) × ${plan.chunkSizeBytes / (1024 * 1024)} MB",
                                    "MIME Type: ${plan.mimeType}",
                                    "Status: Ready — awaiting Stage 2–3 Upload Server (no fake upload simulated)"
                                )
                            } else {
                                emptyList()
                            }
                        )
                    }

                    else -> {
                        _snackbarMessage.value = err.message
                    }
                }
            }
        }
    }

    fun importVideoToLibraryOnly(uri: Uri) {
        viewModelScope.launch {
            when (val inspected = container.libraryRepository.inspectVideoDetailed(uri)) {
                is VideoInspectionResult.Error -> {
                    _snackbarMessage.value = inspected.message
                    return@launch
                }

                is VideoInspectionResult.Success -> {
                    val metadata = inspected.metadata
                    val durationError = BackendValidationLimits.validateDurationSeconds(metadata.durationSeconds)
                    if (durationError != null) {
                        _snackbarMessage.value = durationError
                        return@launch
                    }
                    val currentSettings = settings.value
                    container.libraryRepository.saveOrUpdateImportedVideo(
                        metadata = metadata,
                        sourceLanguageCode = currentSettings.defaultSourceLanguage,
                        autoDetectSource = currentSettings.defaultSourceLanguage == "auto",
                        targetLanguageCode = currentSettings.defaultTargetLanguage,
                        voiceGender = VoiceGender.MALE.name,
                        selectedVoiceId = "tts_male_protagonist_v1",
                        status = DubbingStatus.LOCAL_IMPORTED
                    )
                    refreshCacheSize()
                    _snackbarMessage.value = "Imported \"${metadata.title}\" into My Library"
                }
            }
        }
    }

    fun openLibraryVideoInDubbing(video: LibraryVideoEntity) {
        val gender = runCatching { VoiceGender.valueOf(video.voiceGender) }
            .getOrDefault(VoiceGender.MALE)
        val metadata = ExtractedVideoMetadata(
            uri = video.localUri,
            title = video.title,
            durationSeconds = video.durationSeconds,
            width = video.width,
            height = video.height,
            fileSizeBytes = video.fileSizeBytes,
            thumbnailPath = video.thumbnailPath
        )
        _dubbingState.update {
            it.copy(
                importedVideo = metadata,
                linkedLibraryId = video.id,
                linkedSeriesId = null,
                linkedSeriesTitle = null,
                linkedEpisodeId = null,
                sourceLanguageCode = if (video.sourceLanguageCode == "auto") "ja" else video.sourceLanguageCode,
                autoDetectSource = video.autoDetectSource,
                targetLanguageCode = video.targetLanguageCode,
                voiceGender = gender,
                selectedVoiceId = video.selectedVoiceId,
                durationErrorMessage = null,
                validationErrorMessage = null,
                detectedLanguageState = LanguageDetectionState.Idle,
                uploadState = buildPlanState(metadata)
            )
        }
        _episodeVoiceMatchingState.value = EpisodeVoiceMatchingState()
        alignSelectionWithConnectedCatalog(providerCatalog.value)
    }

    fun openEpisodeInDubbing(episode: EpisodeEntity, series: SeriesEntity? = null): Boolean {
        val playableSource = SeriesValidationEngine.resolvePlayableOriginalSource(episode)
        if (playableSource == null) {
            _snackbarMessage.value =
                "Upload an original video for EP ${episode.episodeNumber} before starting dubbing."
            return false
        }
        val metadata = ExtractedVideoMetadata(
            uri = playableSource,
            title = "EP ${episode.episodeNumber} — ${episode.title}",
            durationSeconds = episode.durationSeconds,
            width = 0,
            height = 0,
            fileSizeBytes = episode.fileSizeBytes,
            thumbnailPath = episode.thumbnailPath
        )
        val sourceLang = episode.sourceLanguageCode
        val targetLang = episode.targetLanguageCode
        val seriesCast = if (series != null) {
            SeriesVoiceCastEngine.profilesForSeries(voiceProfiles.value, series.id)
        } else {
            emptyList()
        }
        val defaultSpeakers = if (series != null) {
            SeriesVoiceCastEngine.defaultSpeakerAssignmentsForSeries(voiceProfiles.value, series.id)
                .mapValues { it.value.id }
        } else {
            emptyMap()
        }
        val primaryCharacter = seriesCast.firstOrNull {
            it.assignedSpeakerLabel.equals("Speaker 1", ignoreCase = true)
        } ?: seriesCast.firstOrNull()

        val catalog = providerCatalog.value
        val availability = primaryCharacter?.let {
            CharacterVoiceValidationEngine.resolveVoiceAvailability(it, catalog)
        }

        _dubbingState.update { current ->
            when {
                primaryCharacter != null && availability is VoiceAvailabilityStatus.Available -> {
                    val gender = runCatching { VoiceGender.valueOf(primaryCharacter.gender) }
                        .getOrDefault(current.voiceGender)
                    val style = runCatching { VoiceStyle.valueOf(primaryCharacter.voiceStyle) }
                        .getOrDefault(VoiceStyle.NEUTRAL)
                    current.copy(
                        importedVideo = metadata,
                        linkedLibraryId = null,
                        linkedSeriesId = series?.id,
                        linkedSeriesTitle = series?.title,
                        linkedEpisodeId = episode.id,
                        speakerAssignments = defaultSpeakers,
                        sourceLanguageCode = if (sourceLang == "auto") "ja" else sourceLang,
                        autoDetectSource = sourceLang == "auto",
                        targetLanguageCode = primaryCharacter.languageCode,
                        voiceGender = gender,
                        selectedVoiceId = primaryCharacter.ttsVoiceId,
                        pitch = primaryCharacter.pitch,
                        speed = primaryCharacter.speed,
                        voiceStyle = style,
                        appliedCharacterProfileId = primaryCharacter.id,
                        appliedCharacterName = primaryCharacter.characterName,
                        durationErrorMessage = null,
                        validationErrorMessage = null,
                        detectedLanguageState = LanguageDetectionState.Idle,
                        uploadState = buildPlanState(metadata)
                    )
                }

                primaryCharacter != null && availability is VoiceAvailabilityStatus.Unavailable -> {
                    // STRICT RULE: Never silently replace a saved character's voice ID!
                    current.copy(
                        importedVideo = metadata,
                        linkedLibraryId = null,
                        linkedSeriesId = series?.id,
                        linkedSeriesTitle = series?.title,
                        linkedEpisodeId = episode.id,
                        speakerAssignments = defaultSpeakers,
                        sourceLanguageCode = if (sourceLang == "auto") "ja" else sourceLang,
                        autoDetectSource = sourceLang == "auto",
                        targetLanguageCode = primaryCharacter.languageCode,
                        selectedVoiceId = primaryCharacter.ttsVoiceId,
                        pitch = primaryCharacter.pitch,
                        speed = primaryCharacter.speed,
                        appliedCharacterProfileId = primaryCharacter.id,
                        appliedCharacterName = primaryCharacter.characterName,
                        durationErrorMessage = null,
                        validationErrorMessage = availability.reason,
                        detectedLanguageState = LanguageDetectionState.Idle,
                        uploadState = buildPlanState(metadata)
                    )
                }

                else -> {
                    current.copy(
                        importedVideo = metadata,
                        linkedLibraryId = null,
                        linkedSeriesId = series?.id,
                        linkedSeriesTitle = series?.title,
                        linkedEpisodeId = episode.id,
                        speakerAssignments = defaultSpeakers,
                        sourceLanguageCode = if (sourceLang == "auto") "ja" else sourceLang,
                        autoDetectSource = sourceLang == "auto",
                        targetLanguageCode = targetLang,
                        appliedCharacterProfileId = null,
                        appliedCharacterName = null,
                        durationErrorMessage = null,
                        validationErrorMessage = null,
                        detectedLanguageState = LanguageDetectionState.Idle,
                        uploadState = buildPlanState(metadata)
                    )
                }
            }
        }
        if (primaryCharacter == null) {
            alignSelectionWithConnectedCatalog(catalog)
        } else if (availability is VoiceAvailabilityStatus.Available) {
            _snackbarMessage.value =
                "Reusing saved series voice \"${primaryCharacter.characterName}\" (${primaryCharacter.voiceName.ifBlank { primaryCharacter.ttsVoiceId }})"
        }
        hydrateEpisodeVoiceMatching(episode.id)
        return true
    }

    // --- Part 6: Episode Voice Matching ("Use Previous Episode Voice Profiles") ---

    private fun hydrateEpisodeVoiceMatching(episodeId: Long) {
        _episodeVoiceMatchingState.value = EpisodeVoiceMatchingState()
        viewModelScope.launch {
            val (matching, assignments) = container.episodeVoiceMatchingRepository.loadForEpisode(episodeId)
            if (matching != null || assignments.isNotEmpty()) {
                val restoredRows = assignments.map { row ->
                    EpisodeSpeakerRow(
                        speakerId = row.speakerId,
                        speakerLabel = row.speakerLabel,
                        isFromDiarization = row.isFromDiarization,
                        segmentCount = row.segmentCount,
                        speakingSeconds = row.speakingSeconds,
                        assignedProfileId = row.characterProfileId
                    )
                }
                _episodeVoiceMatchingState.value = EpisodeVoiceMatchingState(
                    enabled = matching?.enabled == true,
                    referenceEpisodeId = matching?.referenceEpisodeId,
                    diarizationState = if (restoredRows.any { it.isFromDiarization }) {
                        SpeakerDiarizationState.Detected(
                            providerName = "Saved Diarization",
                            speakerCount = restoredRows.count { it.isFromDiarization }
                        )
                    } else {
                        SpeakerDiarizationState.Idle
                    },
                    speakerRows = restoredRows,
                    assignmentsConfirmed = matching?.assignmentsConfirmed == true,
                    useReferenceAudio = matching?.useReferenceAudio == true,
                    referenceAudioRightsConfirmed = matching?.referenceAudioRightsConfirmed == true,
                    selectedReferenceAudioUri = matching?.referenceAudioSourceUri,
                    statusMessage = if (matching?.assignmentsConfirmed == true) {
                        "Restored ${restoredRows.size} confirmed voice assignment(s) from saved episode record."
                    } else {
                        null
                    }
                )
            }
        }
    }

    private fun findSelectedReferenceOption(
        referenceEpisodeId: Long? = _episodeVoiceMatchingState.value.referenceEpisodeId
    ): ReferenceEpisodeOption? {
        if (referenceEpisodeId == null) return null
        val dub = _dubbingState.value
        val options = EpisodeVoiceMatchingEngine.eligibleReferenceEpisodes(
            allSeries = seriesList.value,
            currentEpisodeId = dub.linkedEpisodeId,
            currentSeriesId = dub.linkedSeriesId,
            allProfiles = voiceProfiles.value
        )
        return options.firstOrNull { it.episodeId == referenceEpisodeId }
    }

    private fun persistEpisodeVoiceMatchingState(
        state: EpisodeVoiceMatchingState,
        confirmedDtos: List<SpeakerVoiceAssignmentDto> = emptyList()
    ) {
        val currentEpisodeId = _dubbingState.value.linkedEpisodeId ?: return
        val refOption = findSelectedReferenceOption(state.referenceEpisodeId)
        val profilesById = voiceProfiles.value.associateBy { it.id }
        val targetLang = _dubbingState.value.targetLanguageCode
        val now = System.currentTimeMillis()

        val matchingEntity = EpisodeVoiceMatchingEntity(
            currentEpisodeId = currentEpisodeId,
            seriesId = _dubbingState.value.linkedSeriesId ?: refOption?.seriesId,
            referenceEpisodeId = state.referenceEpisodeId,
            referenceEpisodeTitle = refOption?.displayLabel.orEmpty(),
            enabled = state.enabled,
            targetLanguageCode = targetLang,
            useReferenceAudio = state.useReferenceAudio,
            referenceAudioSourceUri = state.selectedReferenceAudioUri,
            referenceAudioRightsConfirmed = state.referenceAudioRightsConfirmed,
            assignmentsConfirmed = state.assignmentsConfirmed,
            updatedAt = now
        )
        val assignmentEntities = state.speakerRows.map { row ->
            val profile = row.assignedProfileId?.let { profilesById[it] }
            EpisodeSpeakerAssignmentEntity(
                currentEpisodeId = currentEpisodeId,
                referenceEpisodeId = state.referenceEpisodeId,
                speakerId = row.speakerId,
                speakerLabel = row.speakerLabel,
                isFromDiarization = row.isFromDiarization,
                segmentCount = row.segmentCount,
                speakingSeconds = row.speakingSeconds,
                characterProfileId = profile?.id,
                characterName = profile?.characterName.orEmpty(),
                providerName = profile?.providerName.orEmpty(),
                voiceId = profile?.ttsVoiceId.orEmpty(),
                voiceName = profile?.voiceName.orEmpty(),
                targetLanguageCode = profile?.languageCode ?: targetLang,
                pitch = profile?.pitch ?: 1.0f,
                speed = profile?.speed ?: 1.0f,
                voiceStyle = if (profile?.supportsStyle == true) profile.voiceStyle else null,
                updatedAt = now
            )
        }

        val currentRemoteEpId = seriesList.value
            .flatMap { it.seasons }
            .flatMap { it.episodes }
            .firstOrNull { it.id == currentEpisodeId }
            ?.remoteEpisodeId

        viewModelScope.launch {
            container.episodeVoiceMatchingRepository.persistMatchingAndAssignments(
                matching = matchingEntity,
                assignments = assignmentEntities,
                remoteEpisodeId = currentRemoteEpId,
                remoteReferenceEpisodeId = refOption?.remoteEpisodeId,
                confirmedDtos = confirmedDtos
            )
        }
    }

    fun toggleUsePreviousEpisodeVoiceProfiles(enabled: Boolean) {
        val updated = _episodeVoiceMatchingState.value.copy(
            enabled = enabled,
            assignmentsConfirmed = if (enabled) _episodeVoiceMatchingState.value.assignmentsConfirmed else false,
            validationError = null,
            statusMessage = null
        )
        _episodeVoiceMatchingState.value = updated
        persistEpisodeVoiceMatchingState(updated)
    }

    fun selectReferenceEpisode(option: ReferenceEpisodeOption) {
        val catalog = providerCatalog.value
        val targetLangSupported = catalog.availableTargetLanguages.any {
            it.code.equals(option.dubbedLanguageCode, ignoreCase = true)
        }
        if (targetLangSupported && !_dubbingState.value.targetLanguageCode.equals(option.dubbedLanguageCode, ignoreCase = true)) {
            setTargetLanguage(option.dubbedLanguageCode)
        }
        val updated = _episodeVoiceMatchingState.value.copy(
            enabled = true,
            referenceEpisodeId = option.episodeId,
            assignmentsConfirmed = false,
            selectedReferenceAudioUri = option.dubbedAudioSourceUri ?: _episodeVoiceMatchingState.value.selectedReferenceAudioUri,
            validationError = null,
            statusMessage = "Reference set to ${option.displayLabel} (${option.originalLanguageCode.uppercase()} → ${option.dubbedLanguageCode.uppercase()})"
        )
        _episodeVoiceMatchingState.value = updated
        persistEpisodeVoiceMatchingState(updated)
    }

    fun detectEpisodeSpeakers() {
        val video = _dubbingState.value.importedVideo
        if (video == null) {
            _episodeVoiceMatchingState.update {
                it.copy(
                    diarizationState = SpeakerDiarizationState.Error(
                        "Import or open the current episode video first to analyze its audio stream for speaker diarization."
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _episodeVoiceMatchingState.update {
                it.copy(
                    diarizationState = SpeakerDiarizationState.Detecting,
                    validationError = null,
                    statusMessage = null
                )
            }

            when (val audioResult = container.audioTrackExtractor.inspectAudioTrack(video.uri)) {
                is AudioExtractionResult.NoAudioTrack -> {
                    _episodeVoiceMatchingState.update {
                        it.copy(diarizationState = SpeakerDiarizationState.Error(audioResult.message))
                    }
                }

                is AudioExtractionResult.Error -> {
                    _episodeVoiceMatchingState.update {
                        it.copy(diarizationState = SpeakerDiarizationState.Error(audioResult.message))
                    }
                }

                is AudioExtractionResult.Success -> {
                    val info = audioResult.audioTrackInfo
                    val assetId = _dubbingState.value.linkedEpisodeId?.let { "local_episode_$it" }
                        ?: _dubbingState.value.linkedLibraryId?.let { "local_$it" }
                        ?: "local_preview"
                    val expectedLang = if (_dubbingState.value.autoDetectSource) {
                        "auto"
                    } else {
                        _dubbingState.value.sourceLanguageCode
                    }
                    val req = SpeakerDiarizationRequest(
                        assetId = assetId,
                        audioMimeType = info.mimeType,
                        sampleRateHz = info.sampleRateHz,
                        channelCount = info.channelCount,
                        durationSeconds = info.durationSeconds,
                        expectedLanguageCode = expectedLang
                    )

                    when (val result = container.episodeVoiceMatchingRepository.detectSpeakers(req)) {
                        is BackendResult.Success -> {
                            val detected = result.data.speakers
                            if (detected.isEmpty()) {
                                _episodeVoiceMatchingState.update {
                                    it.copy(
                                        diarizationState = SpeakerDiarizationState.Error(
                                            "Diarization completed via ${result.data.providerName}, but no distinct speech speakers were found. You can still add speaker slots manually."
                                        )
                                    )
                                }
                            } else {
                                // Never assume speaker order matches previous episode — start unassigned so user confirms explicitly!
                                val existingAssignments = _episodeVoiceMatchingState.value.speakerRows
                                    .associate { it.speakerId to it.assignedProfileId }
                                val diarizedRows = detected.map { sp ->
                                    EpisodeSpeakerRow(
                                        speakerId = sp.speakerId,
                                        speakerLabel = sp.displayLabel,
                                        isFromDiarization = true,
                                        segmentCount = sp.segmentCount,
                                        speakingSeconds = sp.speakingSeconds,
                                        assignedProfileId = existingAssignments[sp.speakerId]
                                    )
                                }
                                val manualRows = _episodeVoiceMatchingState.value.speakerRows.filterNot { it.isFromDiarization }
                                val updated = _episodeVoiceMatchingState.value.copy(
                                    diarizationState = SpeakerDiarizationState.Detected(
                                        providerName = result.data.providerName,
                                        speakerCount = detected.size
                                    ),
                                    speakerRows = diarizedRows + manualRows,
                                    assignmentsConfirmed = false,
                                    validationError = null,
                                    statusMessage = "Detected ${detected.size} speaker(s) via ${result.data.providerName}. Assign each speaker to its matching character."
                                )
                                _episodeVoiceMatchingState.value = updated
                                persistEpisodeVoiceMatchingState(updated)
                            }
                        }

                        is BackendResult.NotConnected -> {
                            // STRICT RULE: Never generate fake speakers! Show honest unavailability message.
                            _episodeVoiceMatchingState.update {
                                it.copy(
                                    diarizationState = SpeakerDiarizationState.Unavailable(
                                        "${result.detail} Audio track verified (${info.mimeType}, ${info.sampleRateHz} Hz). You can add speaker slots manually below and assign saved character profiles."
                                    )
                                )
                            }
                        }

                        is BackendResult.ValidationError -> {
                            _episodeVoiceMatchingState.update {
                                it.copy(diarizationState = SpeakerDiarizationState.Error(result.message))
                            }
                        }

                        is BackendResult.Failure -> {
                            _episodeVoiceMatchingState.update {
                                it.copy(diarizationState = SpeakerDiarizationState.Error(result.message))
                            }
                        }
                    }
                }
            }
        }
    }

    fun addManualSpeakerSlot(rawLabel: String) {
        val currentRows = _episodeVoiceMatchingState.value.speakerRows
        val cleanLabel = rawLabel.trim().ifBlank { "Speaker ${currentRows.size + 1}" }
        val uniqueId = "manual_${System.currentTimeMillis()}_${currentRows.size + 1}"
        val newRow = EpisodeSpeakerRow(
            speakerId = uniqueId,
            speakerLabel = cleanLabel,
            isFromDiarization = false,
            assignedProfileId = null
        )
        val updated = _episodeVoiceMatchingState.value.copy(
            speakerRows = currentRows + newRow,
            assignmentsConfirmed = false,
            validationError = null
        )
        _episodeVoiceMatchingState.value = updated
        persistEpisodeVoiceMatchingState(updated)
    }

    fun removeEpisodeSpeakerSlot(speakerId: String) {
        val updated = _episodeVoiceMatchingState.value.copy(
            speakerRows = _episodeVoiceMatchingState.value.speakerRows.filterNot { it.speakerId == speakerId },
            assignmentsConfirmed = false,
            validationError = null
        )
        _episodeVoiceMatchingState.value = updated
        persistEpisodeVoiceMatchingState(updated)
    }

    fun assignCharacterToEpisodeSpeaker(speakerId: String, profile: CharacterVoiceProfileEntity?) {
        val updatedRows = _episodeVoiceMatchingState.value.speakerRows.map { row ->
            if (row.speakerId == speakerId) {
                row.copy(assignedProfileId = profile?.id)
            } else {
                row
            }
        }
        val updated = _episodeVoiceMatchingState.value.copy(
            speakerRows = updatedRows,
            assignmentsConfirmed = false,
            validationError = null,
            statusMessage = if (profile != null) {
                "Assigned ${updatedRows.firstOrNull { it.speakerId == speakerId }?.speakerLabel ?: "Speaker"} → ${profile.characterName} (${profile.voiceName.ifBlank { profile.ttsVoiceId }})"
            } else {
                "Cleared character assignment."
            }
        )
        _episodeVoiceMatchingState.value = updated
        persistEpisodeVoiceMatchingState(updated)
    }

    fun toggleReferenceAudioOption(enabled: Boolean) {
        if (!enabled) {
            val updated = _episodeVoiceMatchingState.value.copy(
                useReferenceAudio = false,
                validationError = null
            )
            _episodeVoiceMatchingState.value = updated
            persistEpisodeVoiceMatchingState(updated)
            return
        }
        val supportsRefAudio = providerCatalog.value.providerStatus.referenceAudioVoice ==
            ProviderConnectionStatus.CONNECTED_CLOUD
        if (!supportsRefAudio) {
            val msg = "Reference-audio voice generation is not supported by the currently connected TTS provider. Standard TTS cannot clone a voice from an audio clip — reusing saved Part 5 TTS Voice IDs instead."
            _episodeVoiceMatchingState.update {
                it.copy(useReferenceAudio = false, validationError = msg)
            }
            _snackbarMessage.value = "Reference-audio voice generation unavailable on connected provider."
            return
        }
        val refOption = findSelectedReferenceOption()
        val updated = _episodeVoiceMatchingState.value.copy(
            useReferenceAudio = true,
            selectedReferenceAudioUri = _episodeVoiceMatchingState.value.selectedReferenceAudioUri
                ?: refOption?.dubbedAudioSourceUri,
            assignmentsConfirmed = false,
            validationError = null
        )
        _episodeVoiceMatchingState.value = updated
        persistEpisodeVoiceMatchingState(updated)
    }

    fun selectReferenceAudioSample(uriString: String?) {
        val updated = _episodeVoiceMatchingState.value.copy(
            selectedReferenceAudioUri = uriString,
            assignmentsConfirmed = false,
            validationError = null
        )
        _episodeVoiceMatchingState.value = updated
        persistEpisodeVoiceMatchingState(updated)
    }

    fun setReferenceAudioRightsConfirmed(confirmed: Boolean) {
        val updated = _episodeVoiceMatchingState.value.copy(
            referenceAudioRightsConfirmed = confirmed,
            assignmentsConfirmed = false,
            validationError = null
        )
        _episodeVoiceMatchingState.value = updated
        persistEpisodeVoiceMatchingState(updated)
    }

    fun confirmEpisodeVoiceAssignments() {
        val evm = _episodeVoiceMatchingState.value
        val refOption = findSelectedReferenceOption(evm.referenceEpisodeId)
        val validation = EpisodeVoiceMatchingEngine.validate(
            EpisodeVoiceMatchingValidationInput(
                enabled = true,
                referenceEpisode = refOption,
                availableProfiles = voiceProfiles.value,
                speakerRows = evm.speakerRows,
                targetLanguageCode = _dubbingState.value.targetLanguageCode,
                assignmentsConfirmed = false,
                requireConfirmation = false,
                useReferenceAudio = evm.useReferenceAudio,
                referenceAudioSourceUri = evm.selectedReferenceAudioUri,
                referenceAudioRightsConfirmed = evm.referenceAudioRightsConfirmed,
                providerCatalog = providerCatalog.value
            )
        )
        when (validation) {
            is EpisodeVoiceMatchingValidationResult.Invalid -> {
                _episodeVoiceMatchingState.update {
                    it.copy(
                        assignmentsConfirmed = false,
                        validationError = validation.message
                    )
                }
                _snackbarMessage.value = validation.message
            }

            is EpisodeVoiceMatchingValidationResult.Valid -> {
                val confirmedState = evm.copy(
                    enabled = true,
                    assignmentsConfirmed = true,
                    validationError = null,
                    statusMessage = "Confirmed ${validation.resolvedAssignments.size} speaker-to-character voice assignment(s) from ${refOption?.displayLabel.orEmpty()}."
                )
                _episodeVoiceMatchingState.value = confirmedState
                persistEpisodeVoiceMatchingState(confirmedState, validation.resolvedAssignments)

                // Align workspace primary voice & speaker map with the first confirmed character so Part 2 & Part 5 stay consistent
                val firstProfileId = confirmedState.speakerRows.firstOrNull()?.assignedProfileId
                val firstProfile = voiceProfiles.value.firstOrNull { it.id == firstProfileId }
                val speakerMap = confirmedState.speakerRows.mapNotNull { row ->
                    row.assignedProfileId?.let { pid -> row.speakerLabel to pid }
                }.toMap()
                if (firstProfile != null) {
                    val gender = runCatching { VoiceGender.valueOf(firstProfile.gender) }
                        .getOrDefault(_dubbingState.value.voiceGender)
                    val style = runCatching { VoiceStyle.valueOf(firstProfile.voiceStyle) }
                        .getOrDefault(VoiceStyle.NEUTRAL)
                    _dubbingState.update { current ->
                        current.copy(
                            targetLanguageCode = firstProfile.languageCode,
                            voiceGender = gender,
                            selectedVoiceId = firstProfile.ttsVoiceId,
                            pitch = firstProfile.pitch,
                            speed = firstProfile.speed,
                            voiceStyle = style,
                            appliedCharacterProfileId = firstProfile.id,
                            appliedCharacterName = firstProfile.characterName,
                            speakerAssignments = speakerMap,
                            validationErrorMessage = null
                        )
                    }
                }
                _snackbarMessage.value =
                    "Voice assignments confirmed (${validation.resolvedAssignments.size} speaker(s) locked)"
            }

            EpisodeVoiceMatchingValidationResult.Disabled -> Unit
        }
    }

    fun detectSourceLanguageFromVideo() {
        val video = _dubbingState.value.importedVideo
        if (video == null) {
            _dubbingState.update {
                it.copy(
                    detectedLanguageState = LanguageDetectionState.Error(
                        "Import a video first to inspect its audio stream and detect the spoken language."
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _dubbingState.update {
                it.copy(
                    detectedLanguageState = LanguageDetectionState.AnalyzingAudio,
                    validationErrorMessage = null
                )
            }

            when (val audioResult = container.audioTrackExtractor.inspectAudioTrack(video.uri)) {
                is AudioExtractionResult.NoAudioTrack -> {
                    _dubbingState.update {
                        it.copy(
                            detectedLanguageState = LanguageDetectionState.Error(audioResult.message)
                        )
                    }
                }

                is AudioExtractionResult.Error -> {
                    _dubbingState.update {
                        it.copy(
                            detectedLanguageState = LanguageDetectionState.Error(audioResult.message)
                        )
                    }
                }

                is AudioExtractionResult.Success -> {
                    val trackInfo = audioResult.audioTrackInfo
                    val assetId = _dubbingState.value.linkedLibraryId?.let { "local_$it" } ?: "local_preview"
                    when (val sttResult = container.libraryRepository.detectSpokenLanguage(assetId, trackInfo)) {
                        is BackendResult.Success -> {
                            val detectedCode = sttResult.data.detectedLanguageCode
                            val detectedLang = StudioCatalog.findLanguageByCode(detectedCode)
                            val confidencePct = (sttResult.data.confidence * 100f).toInt().coerceIn(0, 100)
                            _dubbingState.update {
                                it.copy(
                                    sourceLanguageCode = detectedCode,
                                    detectedLanguageState = LanguageDetectionState.Detected(
                                        languageCode = detectedCode,
                                        languageName = detectedLang.name,
                                        confidencePercent = confidencePct,
                                        audioTrackInfo = trackInfo
                                    )
                                )
                            }
                        }

                        is BackendResult.NotConnected -> {
                            _dubbingState.update {
                                it.copy(
                                    detectedLanguageState = LanguageDetectionState.ConfigurationRequired(
                                        audioTrackInfo = trackInfo,
                                        message = sttResult.detail
                                    )
                                )
                            }
                        }

                        is BackendResult.ValidationError -> {
                            _dubbingState.update {
                                it.copy(
                                    detectedLanguageState = LanguageDetectionState.Error(sttResult.message)
                                )
                            }
                        }

                        is BackendResult.Failure -> {
                            _dubbingState.update {
                                it.copy(
                                    detectedLanguageState = LanguageDetectionState.Error(sttResult.message)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun setAutoDetectSource(enabled: Boolean) {
        _dubbingState.update {
            it.copy(
                autoDetectSource = enabled,
                validationErrorMessage = null
            )
        }
        if (enabled && _dubbingState.value.importedVideo != null) {
            detectSourceLanguageFromVideo()
        }
    }

    fun setSourceLanguage(code: String) {
        val isAuto = code == "auto"
        _dubbingState.update {
            it.copy(
                sourceLanguageCode = if (isAuto) it.sourceLanguageCode else code,
                autoDetectSource = isAuto,
                validationErrorMessage = null
            )
        }
        if (isAuto && _dubbingState.value.importedVideo != null) {
            detectSourceLanguageFromVideo()
        }
    }

    fun setTargetLanguage(code: String) {
        val catalog = providerCatalog.value
        val supported = catalog.availableTargetLanguages.any { it.code.equals(code, ignoreCase = true) }
        if (!supported) {
            val langName = StudioCatalog.findLanguageByCode(code).name
            _dubbingState.update {
                it.copy(
                    validationErrorMessage = "Target language \"$langName\" is not available from any connected TTS provider."
                )
            }
            return
        }

        val voicesForLang = catalog.availableVoices.filter {
            it.languageCode.equals(code, ignoreCase = true)
        }
        val currentFilter = _dubbingState.value.voiceGenderFilter
        val resolvedFilter = if (currentFilter != null && voicesForLang.any { it.gender == currentFilter }) {
            currentFilter
        } else {
            null
        }
        val matchingVoices = if (resolvedFilter != null) {
            voicesForLang.filter { it.gender == resolvedFilter }
        } else {
            voicesForLang
        }
        val nextVoice = matchingVoices.firstOrNull() ?: voicesForLang.firstOrNull()

        container.deviceTtsVoiceProvider.stopPreview()
        _dubbingState.update {
            it.copy(
                targetLanguageCode = code,
                voiceGenderFilter = resolvedFilter,
                voiceGender = nextVoice?.gender ?: it.voiceGender,
                selectedVoiceId = nextVoice?.id.orEmpty(),
                appliedCharacterProfileId = null,
                appliedCharacterName = null,
                validationErrorMessage = null
            )
        }
    }

    fun swapSourceAndTargetLanguages() {
        val state = _dubbingState.value
        val catalog = providerCatalog.value
        val effectiveSource = if (state.autoDetectSource) {
            (state.detectedLanguageState as? LanguageDetectionState.Detected)?.languageCode
                ?: state.sourceLanguageCode
        } else {
            state.sourceLanguageCode
        }
        if (effectiveSource.isBlank() || effectiveSource == "auto") {
            _snackbarMessage.value = "Select a manual source language before swapping."
            return
        }
        val canBeTarget = catalog.availableTargetLanguages.any {
            it.code.equals(effectiveSource, ignoreCase = true)
        }
        if (!canBeTarget) {
            val srcName = StudioCatalog.findLanguageByCode(effectiveSource).name
            _dubbingState.update {
                it.copy(
                    validationErrorMessage = "Cannot swap: \"$srcName\" has no connected TTS target voice."
                )
            }
            return
        }
        val previousTarget = state.targetLanguageCode
        _dubbingState.update {
            it.copy(
                autoDetectSource = false,
                sourceLanguageCode = previousTarget,
                validationErrorMessage = null
            )
        }
        setTargetLanguage(effectiveSource)
    }

    fun setVoiceGenderFilter(gender: VoiceGender?) {
        val targetCode = _dubbingState.value.targetLanguageCode
        val voicesForLang = providerCatalog.value.availableVoices.filter {
            it.languageCode.equals(targetCode, ignoreCase = true)
        }
        val filtered = if (gender != null) {
            voicesForLang.filter { it.gender == gender }
        } else {
            voicesForLang
        }
        if (gender != null && filtered.isEmpty()) {
            _snackbarMessage.value = "No ${gender.label} voices are available for the selected target language."
            return
        }

        val keepCurrent = filtered.any { it.id == _dubbingState.value.selectedVoiceId }
        val resolvedVoice = if (keepCurrent) {
            filtered.firstOrNull { it.id == _dubbingState.value.selectedVoiceId }
        } else {
            filtered.firstOrNull()
        }

        _dubbingState.update {
            it.copy(
                voiceGenderFilter = gender,
                voiceGender = gender ?: resolvedVoice?.gender ?: it.voiceGender,
                selectedVoiceId = resolvedVoice?.id.orEmpty(),
                appliedCharacterProfileId = null,
                appliedCharacterName = null,
                validationErrorMessage = null
            )
        }
    }

    fun setSelectedVoiceId(voiceId: String) {
        val voice = providerCatalog.value.availableVoices.firstOrNull { it.id == voiceId }
        _dubbingState.update {
            it.copy(
                selectedVoiceId = voiceId,
                voiceGender = voice?.gender ?: it.voiceGender,
                appliedCharacterProfileId = null,
                appliedCharacterName = null,
                validationErrorMessage = null
            )
        }
    }

    fun previewDubbingVoice(voiceId: String) {
        val tts = deviceTtsState.value
        if (tts.isPreviewPlaying && tts.previewingVoiceId == voiceId) {
            container.deviceTtsVoiceProvider.stopPreview()
            return
        }
        val state = _dubbingState.value
        val isOnDeviceVoice = tts.availableVoices.any { it.id == voiceId }
        if (isOnDeviceVoice) {
            val result = container.deviceTtsVoiceProvider.previewVoice(
                voiceId = voiceId,
                languageCode = state.targetLanguageCode,
                pitch = state.pitch,
                speed = state.speed
            )
            result.onFailure { ex ->
                _snackbarMessage.value = ex.message ?: "Unable to preview selected voice."
            }
        } else {
            previewCharacterVoice(voiceId, state.targetLanguageCode)
        }
    }

    fun stopVoicePreview() {
        container.deviceTtsVoiceProvider.stopPreview()
    }

    fun setVoicePitch(pitch: Float) {
        _dubbingState.update { it.copy(pitch = pitch.coerceIn(0.5f, 2.0f)) }
    }

    fun setVoiceSpeed(speed: Float) {
        _dubbingState.update { it.copy(speed = speed.coerceIn(0.5f, 2.0f)) }
    }

    fun setVoiceStyle(style: VoiceStyle) {
        _dubbingState.update { it.copy(voiceStyle = style) }
    }

    fun setOriginalAudioVolume(volume: Float) {
        _dubbingState.update {
            it.copy(
                originalAudioVolume = volume.coerceIn(0f, 1f),
                validationErrorMessage = null
            )
        }
    }

    fun setDubbedAudioVolume(volume: Float) {
        _dubbingState.update {
            it.copy(
                dubbedAudioVolume = volume.coerceIn(0f, 1f),
                validationErrorMessage = null
            )
        }
    }

    fun setSubtitlePreference(preference: SubtitlePreference) {
        _dubbingState.update { it.copy(subtitlePreference = preference) }
    }

    fun setPreserveOriginalBgm(enabled: Boolean) {
        _dubbingState.update { it.copy(preserveOriginalBgm = enabled) }
    }

    fun saveDubbingPreferences() {
        val state = _dubbingState.value
        viewModelScope.launch {
            container.settingsRepository.saveDubbingPreferences(
                sourceLanguageCode = if (state.autoDetectSource) "auto" else state.sourceLanguageCode,
                targetLanguageCode = state.targetLanguageCode,
                selectedVoiceId = state.selectedVoiceId,
                selectedVoiceGender = state.voiceGender.name,
                voicePitch = state.pitch,
                voiceSpeed = state.speed,
                voiceStyle = state.voiceStyle.name,
                originalAudioVolume = state.originalAudioVolume,
                dubbedAudioVolume = state.dubbedAudioVolume,
                subtitlePreference = state.subtitlePreference.name
            )
            container.settingsRepository.setPreserveOriginalBgm(state.preserveOriginalBgm)
            _dubbingState.update { it.copy(preferencesSavedTimestampMs = System.currentTimeMillis()) }
            _snackbarMessage.value = "Dubbing preferences saved"
        }
    }

    fun applyCharacterProfileToDubbing(profile: CharacterVoiceProfileEntity) {
        val gender = runCatching { VoiceGender.valueOf(profile.gender) }
            .getOrDefault(_dubbingState.value.voiceGender)
        val style = runCatching { VoiceStyle.valueOf(profile.voiceStyle) }
            .getOrDefault(VoiceStyle.NEUTRAL)
        val availability = CharacterVoiceValidationEngine.resolveVoiceAvailability(
            profile = profile,
            catalog = providerCatalog.value
        )

        when (availability) {
            is VoiceAvailabilityStatus.Available -> {
                _dubbingState.update {
                    val updatedSpeakers = if (profile.assignedSpeakerLabel.isNotBlank()) {
                        it.speakerAssignments + (profile.assignedSpeakerLabel to profile.id)
                    } else {
                        it.speakerAssignments
                    }
                    it.copy(
                        targetLanguageCode = profile.languageCode,
                        voiceGender = gender,
                        selectedVoiceId = profile.ttsVoiceId,
                        pitch = profile.pitch,
                        speed = profile.speed,
                        voiceStyle = style,
                        appliedCharacterProfileId = profile.id,
                        appliedCharacterName = profile.characterName,
                        speakerAssignments = updatedSpeakers,
                        validationErrorMessage = null
                    )
                }
                _snackbarMessage.value =
                    "Applied \"${profile.characterName}\" (${availability.descriptor.displayName})"
            }

            is VoiceAvailabilityStatus.Unavailable -> {
                // STRICT RULE: Never replace a saved character's voice silently!
                _dubbingState.update {
                    it.copy(
                        targetLanguageCode = profile.languageCode,
                        voiceGender = gender,
                        selectedVoiceId = profile.ttsVoiceId,
                        pitch = profile.pitch,
                        speed = profile.speed,
                        voiceStyle = style,
                        appliedCharacterProfileId = profile.id,
                        appliedCharacterName = profile.characterName,
                        validationErrorMessage = availability.reason
                    )
                }
                _backendAlert.value = BackendAlertInfo(
                    title = "Saved Character Voice Unavailable",
                    message = availability.reason,
                    capability = BackendCapability.TEXT_TO_SPEECH
                )
            }
        }
    }

    fun assignSpeakerInDubbing(speakerLabel: String, profile: CharacterVoiceProfileEntity?) {
        val cleanSpeaker = speakerLabel.trim()
        if (cleanSpeaker.isBlank()) return
        _dubbingState.update { current ->
            val updated = current.speakerAssignments.toMutableMap()
            if (profile == null) {
                updated.remove(cleanSpeaker)
            } else {
                updated[cleanSpeaker] = profile.id
            }
            current.copy(speakerAssignments = updated)
        }
        if (profile != null) {
            _snackbarMessage.value = "Assigned $cleanSpeaker → ${profile.characterName} (${profile.voiceName.ifBlank { profile.ttsVoiceId }})"
        }
    }

    fun startDubbing() {
        val state = _dubbingState.value
        val evm = _episodeVoiceMatchingState.value
        val video = state.importedVideo
        val catalog = providerCatalog.value
        val status = catalog.providerStatus

        // Part 6 strict pre-flight validation when "Use Previous Episode Voice Profiles" is enabled
        val referenceOption = if (evm.enabled) findSelectedReferenceOption(evm.referenceEpisodeId) else null
        val part6ResolvedAssignments: List<SpeakerVoiceAssignmentDto>? = if (evm.enabled) {
            when (
                val matchValidation = EpisodeVoiceMatchingEngine.validate(
                    EpisodeVoiceMatchingValidationInput(
                        enabled = true,
                        referenceEpisode = referenceOption,
                        availableProfiles = voiceProfiles.value,
                        speakerRows = evm.speakerRows,
                        targetLanguageCode = state.targetLanguageCode,
                        assignmentsConfirmed = evm.assignmentsConfirmed,
                        requireConfirmation = true,
                        useReferenceAudio = evm.useReferenceAudio,
                        referenceAudioSourceUri = evm.selectedReferenceAudioUri,
                        referenceAudioRightsConfirmed = evm.referenceAudioRightsConfirmed,
                        providerCatalog = catalog
                    )
                )
            ) {
                is EpisodeVoiceMatchingValidationResult.Invalid -> {
                    _episodeVoiceMatchingState.update { it.copy(validationError = matchValidation.message) }
                    _dubbingState.update { it.copy(validationErrorMessage = matchValidation.message) }
                    _snackbarMessage.value = matchValidation.message
                    return
                }

                is EpisodeVoiceMatchingValidationResult.Valid -> {
                    _episodeVoiceMatchingState.update { it.copy(validationError = null) }
                    matchValidation.resolvedAssignments
                }

                EpisodeVoiceMatchingValidationResult.Disabled -> null
            }
        } else {
            null
        }

        val voicesForTarget = catalog.availableVoices.filter {
            it.languageCode.equals(state.targetLanguageCode, ignoreCase = true)
        }
        val detectedCode = (state.detectedLanguageState as? LanguageDetectionState.Detected)?.languageCode

        val validationResult = DubbingValidationEngine.validate(
            DubbingValidationInput(
                hasVideo = video != null,
                videoDurationSeconds = video?.durationSeconds ?: 0L,
                hasAudioTrack = video?.hasAudioTrack == true,
                autoDetectSource = state.autoDetectSource,
                sourceLanguageCode = state.sourceLanguageCode,
                detectedSourceLanguageCode = detectedCode,
                targetLanguageCode = state.targetLanguageCode,
                selectedVoiceId = state.selectedVoiceId,
                availableTargetLanguages = catalog.availableTargetLanguages,
                availableVoicesForTarget = voicesForTarget,
                originalAudioVolume = state.originalAudioVolume,
                dubbedAudioVolume = state.dubbedAudioVolume,
                providerStatus = status
            )
        )

        when (validationResult) {
            is DubbingValidationResult.InvalidConfiguration -> {
                _dubbingState.update {
                    it.copy(
                        validationErrorMessage = validationResult.message,
                        durationErrorMessage = if (validationResult.field == "duration") {
                            validationResult.message
                        } else {
                            it.durationErrorMessage
                        }
                    )
                }
                _snackbarMessage.value = validationResult.message
                return
            }

            is DubbingValidationResult.ProviderConfigurationMissing -> {
                _dubbingState.update { it.copy(validationErrorMessage = null) }
                val safeVideo = video ?: return
                val currentSettings = settings.value
                val sourceLabel = when {
                    detectedCode != null -> "${StudioCatalog.findLanguageByCode(detectedCode).name} (Detected)"
                    state.autoDetectSource -> "Auto Detect (Awaiting STT)"
                    else -> StudioCatalog.findLanguageByCode(state.sourceLanguageCode).name
                }
                val targetLabel = StudioCatalog.findLanguageByCode(state.targetLanguageCode).name
                val voiceDisplay = voicesForTarget.firstOrNull { it.id == state.selectedVoiceId }?.displayName
                    ?: state.selectedVoiceId

                viewModelScope.launch {
                    container.libraryRepository.saveOrUpdateImportedVideo(
                        metadata = safeVideo,
                        sourceLanguageCode = if (state.autoDetectSource) "auto" else state.sourceLanguageCode,
                        autoDetectSource = state.autoDetectSource,
                        targetLanguageCode = state.targetLanguageCode,
                        voiceGender = state.voiceGender.name,
                        selectedVoiceId = state.selectedVoiceId,
                        status = DubbingStatus.PENDING_BACKEND
                    )
                }

                val previewSteps = mutableListOf(
                    "1. Audio Extraction: ${status.audioExtraction.label}",
                    "2. Speech Recognition ($sourceLabel): ${status.speechRecognition.label}",
                    "3. Translation (→ $targetLabel): ${status.translation.label}",
                    "4. Text-to-Speech ($voiceDisplay, Pitch ${String.format(Locale.US, "%.2fx", state.pitch)}, Speed ${String.format(Locale.US, "%.2fx", state.speed)}): ${status.textToSpeech.label}",
                    "5. Mix Levels: Original ${(state.originalAudioVolume * 100).toInt()}% • Dubbed ${(state.dubbedAudioVolume * 100).toInt()}% • Subtitles: ${state.subtitlePreference.label}",
                    "6. Upload Config: ${currentSettings.resumableChunkSizeMb} MB resumable chunks (≤ 21,600s validated)"
                )
                if (evm.enabled && referenceOption != null && part6ResolvedAssignments != null) {
                    previewSteps.add(
                        "7. Episode Voice Matching (Reference: ${referenceOption.displayLabel}): ${part6ResolvedAssignments.size} speaker(s) locked → " +
                            part6ResolvedAssignments.joinToString("; ") { "${it.speakerLabel}=${it.characterName} [${it.voiceId}]" }
                    )
                }

                _backendAlert.value = BackendAlertInfo(
                    title = "Backend Provider Configuration Required",
                    message = validationResult.summary,
                    capability = BackendCapability.SPEECH_TO_TEXT,
                    pipelinePreview = previewSteps
                )
                return
            }

            DubbingValidationResult.ValidForPipelineSubmission -> {
                _dubbingState.update { it.copy(validationErrorMessage = null) }
            }
        }

        val safeVideo = video ?: return
        val currentSettings = settings.value
        viewModelScope.launch {
            val saved = container.libraryRepository.saveOrUpdateImportedVideo(
                metadata = safeVideo,
                sourceLanguageCode = if (state.autoDetectSource) "auto" else state.sourceLanguageCode,
                autoDetectSource = state.autoDetectSource,
                targetLanguageCode = state.targetLanguageCode,
                voiceGender = state.voiceGender.name,
                selectedVoiceId = state.selectedVoiceId,
                status = DubbingStatus.PENDING_BACKEND
            )

            val assignedSpeakerDtos = part6ResolvedAssignments ?: state.speakerAssignments.mapNotNull { (speakerLabel, profileId) ->
                val profile = voiceProfiles.value.firstOrNull { it.id == profileId } ?: return@mapNotNull null
                SpeakerVoiceAssignmentDto(
                    speakerLabel = speakerLabel,
                    characterProfileId = profile.remoteProfileId ?: "local_profile_${profile.id}",
                    characterName = profile.characterName,
                    providerName = profile.providerName.ifBlank { "Connected TTS" },
                    voiceId = profile.ttsVoiceId,
                    voiceName = profile.voiceName.ifBlank { profile.ttsVoiceId },
                    targetLanguageCode = profile.languageCode,
                    pitch = profile.pitch,
                    speed = profile.speed,
                    voiceStyle = if (profile.supportsStyle) profile.voiceStyle else null
                )
            }

            val request = CreateDubbingJobRequest(
                assetId = saved.remoteAssetId ?: "local_${saved.id}",
                durationSeconds = safeVideo.durationSeconds,
                sourceLanguageCode = if (state.autoDetectSource) "auto" else state.sourceLanguageCode,
                autoDetectSourceLanguage = state.autoDetectSource,
                targetLanguageCode = state.targetLanguageCode,
                voiceGender = state.voiceGender.name,
                ttsVoiceId = state.selectedVoiceId,
                pitch = state.pitch,
                speed = state.speed,
                voiceStyle = state.voiceStyle.name,
                originalAudioVolume = state.originalAudioVolume,
                dubbedAudioVolume = state.dubbedAudioVolume,
                subtitlePreference = state.subtitlePreference.name,
                preserveOriginalBgm = state.preserveOriginalBgm,
                sampleRateHz = currentSettings.audioSampleRateHz,
                bitrateKbps = currentSettings.audioBitrateKbps,
                seriesId = state.linkedSeriesId?.let { "local_series_$it" },
                episodeId = state.linkedEpisodeId?.let { "local_episode_$it" },
                characterProfileId = state.appliedCharacterProfileId?.let { "local_profile_$it" },
                speakerAssignments = assignedSpeakerDtos,
                referenceEpisodeId = if (evm.enabled) {
                    referenceOption?.remoteEpisodeId ?: referenceOption?.episodeId?.let { "local_episode_$it" }
                } else {
                    null
                },
                usePreviousEpisodeVoiceProfiles = evm.enabled,
                useReferenceAudio = evm.enabled && evm.useReferenceAudio,
                referenceAudioAssetId = if (evm.enabled && evm.useReferenceAudio) {
                    evm.selectedReferenceAudioUri
                } else {
                    null
                }
            )

            when (val result = container.libraryRepository.submitDubbingJob(request)) {
                is BackendResult.NotConnected -> {
                    _backendAlert.value = BackendAlertInfo(
                        title = result.title,
                        message = result.detail,
                        capability = result.capability
                    )
                }

                is BackendResult.ValidationError -> {
                    _dubbingState.update { it.copy(validationErrorMessage = result.message) }
                    _snackbarMessage.value = result.message
                }

                is BackendResult.Failure -> {
                    _snackbarMessage.value = result.message
                }

                is BackendResult.Success -> {
                    val now = System.currentTimeMillis()
                    container.uploadQueueRepository.recordProcessingJob(
                        com.example.data.local.ProcessingJobEntity(
                            jobId = result.data.jobId,
                            libraryVideoId = saved.id,
                            episodeId = state.linkedEpisodeId,
                            title = safeVideo.title,
                            thumbnailPath = safeVideo.thumbnailPath,
                            sourceLanguageCode = if (state.autoDetectSource) "auto" else state.sourceLanguageCode,
                            targetLanguageCode = state.targetLanguageCode,
                            durationSeconds = safeVideo.durationSeconds,
                            stage = result.data.currentStage.ifBlank { result.data.status },
                            progressPercent = result.data.progressPercent.coerceIn(0, 100),
                            errorMessage = result.data.errorMessage,
                            canRetry = false,
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                    _snackbarMessage.value = "Dubbing job submitted & tracked in Processing Queue: ${result.data.jobId}"
                }
            }
        }
    }

    // --- Library Actions (Part 3: Permanent Storage, Search/Sort/Group, Rename, MP4 Download, Manual Delete) ---

    fun setLibrarySearchQuery(query: String) {
        _libraryState.update { it.copy(searchQuery = query) }
    }

    fun setLibraryStatusFilter(filter: LibraryStatusFilter) {
        _libraryState.update { it.copy(statusFilter = filter) }
    }

    fun setLibraryLanguageFilter(languageCode: String?) {
        _libraryState.update { it.copy(languageFilterCode = languageCode) }
    }

    fun setLibrarySortOption(option: LibrarySortOption) {
        _libraryState.update { it.copy(sortOption = option) }
    }

    fun setLibraryGroupBy(groupBy: LibraryGroupBy) {
        _libraryState.update { it.copy(groupBy = groupBy) }
    }

    fun clearLibraryStorageError() {
        _libraryState.update { it.copy(storageErrorBanner = null) }
    }

    fun syncCloudLibrary() {
        viewModelScope.launch {
            _libraryState.update { it.copy(isSyncingCloud = true, storageErrorBanner = null) }
            when (val result = container.libraryRepository.syncCompletedVideosFromBackend()) {
                is LibraryOperationResult.Success -> {
                    _libraryState.update {
                        it.copy(
                            isSyncingCloud = false,
                            storageErrorBanner = null,
                            lastSyncedEpochMs = System.currentTimeMillis()
                        )
                    }
                    _snackbarMessage.value = if (result.data == 0) {
                        "Cloud library synced — no completed cloud videos yet"
                    } else {
                        "Synced ${result.data} permanent video(s) from cloud library"
                    }
                }

                is LibraryOperationResult.StorageUnavailable -> {
                    _libraryState.update {
                        it.copy(
                            isSyncingCloud = false,
                            storageErrorBanner = "${result.title}: ${result.detail}"
                        )
                    }
                    _backendAlert.value = BackendAlertInfo(
                        title = result.title,
                        message = result.detail,
                        capability = BackendCapability.PERMANENT_STORAGE,
                        pipelinePreview = listOf(
                            "Local Metadata DB: Connected (Room SQLite — persists across app restarts)",
                            "Cloud Library Listing API: GET v1/storage/assets (Not Connected)",
                            "Cloud Permanent Save API: POST v1/storage/assets (Not Connected)",
                            "Cloud Rename API: PATCH v1/storage/assets/{assetId} (Not Connected)",
                            "Cloud Signed Download API: GET v1/storage/assets/{assetId}/download (Not Connected)",
                            "Cloud Manual Delete API: DELETE v1/storage/assets/{assetId} (Not Connected)"
                        )
                    )
                }

                is LibraryOperationResult.Error -> {
                    _libraryState.update {
                        it.copy(
                            isSyncingCloud = false,
                            storageErrorBanner = result.message
                        )
                    }
                    _snackbarMessage.value = result.message
                }
            }
        }
    }

    fun renameLibraryVideo(video: LibraryVideoEntity, newTitle: String) {
        viewModelScope.launch {
            when (val result = container.libraryRepository.renameVideo(video, newTitle)) {
                is LibraryOperationResult.Success -> {
                    if (_dubbingState.value.linkedLibraryId == video.id) {
                        _dubbingState.update { current ->
                            current.copy(
                                importedVideo = current.importedVideo?.copy(title = result.data)
                            )
                        }
                    }
                    _libraryState.update { it.copy(storageErrorBanner = null) }
                    _snackbarMessage.value = "Renamed video to \"${result.data}\""
                }

                is LibraryOperationResult.StorageUnavailable -> {
                    _libraryState.update {
                        it.copy(storageErrorBanner = "${result.title}: ${result.detail}")
                    }
                    _backendAlert.value = BackendAlertInfo(
                        title = result.title,
                        message = result.detail,
                        capability = BackendCapability.PERMANENT_STORAGE
                    )
                }

                is LibraryOperationResult.Error -> {
                    _snackbarMessage.value = result.message
                }
            }
        }
    }

    fun requestVideoDownload(video: LibraryVideoEntity) {
        if (_libraryState.value.downloadingVideoId != null) {
            _snackbarMessage.value = "Another MP4 download is currently in progress."
            return
        }
        viewModelScope.launch {
            _libraryState.update {
                it.copy(
                    downloadingVideoId = video.id,
                    downloadProgressLabel = "Preparing download...",
                    storageErrorBanner = null
                )
            }
            val result = container.libraryRepository.downloadVideoMp4(
                video = video,
                onProgress = { bytes, total ->
                    val label = if (total > 0L) {
                        val pct = ((bytes * 100L) / total).coerceIn(0L, 100L)
                        "Downloading MP4 ($pct%)"
                    } else {
                        "Saving MP4 (${formatFileSize(bytes)})"
                    }
                    _libraryState.update { it.copy(downloadProgressLabel = label) }
                }
            )
            _libraryState.update {
                it.copy(downloadingVideoId = null, downloadProgressLabel = null)
            }
            when (result) {
                is LibraryOperationResult.Success -> {
                    _snackbarMessage.value = "Saved MP4 to Downloads/AI Dub Studio/${result.data.fileName}"
                }

                is LibraryOperationResult.StorageUnavailable -> {
                    _libraryState.update {
                        it.copy(storageErrorBanner = "${result.title}: ${result.detail}")
                    }
                    _backendAlert.value = BackendAlertInfo(
                        title = result.title,
                        message = result.detail,
                        capability = BackendCapability.DOWNLOAD
                    )
                }

                is LibraryOperationResult.Error -> {
                    _libraryState.update { it.copy(storageErrorBanner = result.message) }
                    _snackbarMessage.value = result.message
                }
            }
        }
    }

    fun deleteLibraryVideo(video: LibraryVideoEntity) {
        viewModelScope.launch {
            when (val result = container.libraryRepository.deleteVideo(video)) {
                is LibraryOperationResult.Success -> {
                    if (_dubbingState.value.linkedLibraryId == video.id) {
                        _dubbingState.update { it.copy(importedVideo = null, linkedLibraryId = null) }
                    }
                    refreshCacheSize()
                    _snackbarMessage.value = "Permanently deleted \"${video.title}\" from My Library"
                }

                is LibraryOperationResult.StorageUnavailable -> {
                    _libraryState.update {
                        it.copy(storageErrorBanner = "${result.title}: ${result.detail}")
                    }
                    _backendAlert.value = BackendAlertInfo(
                        title = result.title,
                        message = result.detail,
                        capability = BackendCapability.PERMANENT_STORAGE
                    )
                }

                is LibraryOperationResult.Error -> {
                    _libraryState.update { it.copy(storageErrorBanner = result.message) }
                    _snackbarMessage.value = result.message
                }
            }
        }
    }

    // --- Anime / Series Manager Actions (Part 4) ---

    fun setSeriesSearchQuery(query: String) {
        _seriesState.update { it.copy(searchQuery = query) }
    }

    fun clearSeriesStorageError() {
        _seriesState.update { it.copy(storageErrorBanner = null) }
    }

    fun syncCloudSeries() {
        if (_seriesState.value.isSyncingCloud) return
        viewModelScope.launch {
            _seriesState.update { it.copy(isSyncingCloud = true, storageErrorBanner = null) }
            when (val result = container.seriesRepository.syncSeriesFromBackend()) {
                is LibraryOperationResult.Success -> {
                    _seriesState.update {
                        it.copy(
                            isSyncingCloud = false,
                            lastSyncedEpochMs = System.currentTimeMillis()
                        )
                    }
                    _snackbarMessage.value = "Synced ${result.data} persistent series record(s) from backend"
                }

                is LibraryOperationResult.StorageUnavailable -> {
                    _seriesState.update {
                        it.copy(
                            isSyncingCloud = false,
                            storageErrorBanner = "${result.title}: ${result.detail}"
                        )
                    }
                }

                is LibraryOperationResult.Error -> {
                    _seriesState.update {
                        it.copy(
                            isSyncingCloud = false,
                            storageErrorBanner = result.message
                        )
                    }
                }
            }
        }
    }

    fun createSeries(
        title: String,
        description: String,
        posterUri: String?,
        defaultSourceLanguage: String,
        defaultTargetLanguage: String
    ) {
        viewModelScope.launch {
            container.seriesRepository.createSeries(
                title = title,
                description = description,
                posterUri = posterUri,
                defaultSourceLanguage = defaultSourceLanguage,
                defaultTargetLanguage = defaultTargetLanguage
            ).fold(
                onSuccess = {
                    _snackbarMessage.value = "Created series \"${title.trim()}\" with Season 1"
                },
                onFailure = { ex ->
                    _snackbarMessage.value = ex.message ?: "Unable to create series."
                }
            )
        }
    }

    fun renameSeries(
        series: SeriesEntity,
        newTitle: String,
        newDescription: String,
        newPosterUri: String?
    ) {
        viewModelScope.launch {
            when (val result = container.seriesRepository.renameSeries(
                series = series,
                newTitle = newTitle,
                newDescription = newDescription,
                newPosterUri = newPosterUri
            )) {
                is LibraryOperationResult.Success -> {
                    _snackbarMessage.value = "Updated series \"${result.data}\""
                }

                is LibraryOperationResult.StorageUnavailable -> {
                    _seriesState.update { it.copy(storageErrorBanner = "${result.title}: ${result.detail}") }
                    _backendAlert.value = BackendAlertInfo(
                        title = result.title,
                        message = result.detail,
                        capability = BackendCapability.PERMANENT_STORAGE
                    )
                }

                is LibraryOperationResult.Error -> {
                    _snackbarMessage.value = result.message
                }
            }
        }
    }

    fun deleteSeries(series: SeriesEntity) {
        viewModelScope.launch {
            when (val result = container.seriesRepository.deleteSeries(series)) {
                is LibraryOperationResult.Success -> {
                    refreshCacheSize()
                    _snackbarMessage.value = "Deleted series \"${series.title}\""
                }

                is LibraryOperationResult.StorageUnavailable -> {
                    _seriesState.update { it.copy(storageErrorBanner = "${result.title}: ${result.detail}") }
                    _backendAlert.value = BackendAlertInfo(
                        title = result.title,
                        message = result.detail,
                        capability = BackendCapability.PERMANENT_STORAGE
                    )
                }

                is LibraryOperationResult.Error -> {
                    _snackbarMessage.value = result.message
                }
            }
        }
    }

    fun addSeason(series: SeriesEntity, seasonNumber: Int, title: String) {
        viewModelScope.launch {
            container.seriesRepository.addSeason(series, seasonNumber, title).fold(
                onSuccess = {
                    _snackbarMessage.value = "Added Season $seasonNumber to \"${series.title}\""
                },
                onFailure = { ex ->
                    _snackbarMessage.value = ex.message ?: "Unable to add season."
                }
            )
        }
    }

    fun renameSeason(season: SeasonEntity, newTitle: String) {
        viewModelScope.launch {
            when (val result = container.seriesRepository.renameSeason(season, newTitle)) {
                is LibraryOperationResult.Success -> {
                    _snackbarMessage.value = "Renamed season to \"${result.data}\""
                }

                is LibraryOperationResult.StorageUnavailable -> {
                    _seriesState.update { it.copy(storageErrorBanner = "${result.title}: ${result.detail}") }
                    _backendAlert.value = BackendAlertInfo(
                        title = result.title,
                        message = result.detail,
                        capability = BackendCapability.PERMANENT_STORAGE
                    )
                }

                is LibraryOperationResult.Error -> {
                    _snackbarMessage.value = result.message
                }
            }
        }
    }

    fun deleteSeason(season: SeasonEntity) {
        viewModelScope.launch {
            when (val result = container.seriesRepository.deleteSeason(season)) {
                is LibraryOperationResult.Success -> {
                    refreshCacheSize()
                    _snackbarMessage.value = "Deleted Season ${season.seasonNumber} (${season.title})"
                }

                is LibraryOperationResult.StorageUnavailable -> {
                    _seriesState.update { it.copy(storageErrorBanner = "${result.title}: ${result.detail}") }
                    _backendAlert.value = BackendAlertInfo(
                        title = result.title,
                        message = result.detail,
                        capability = BackendCapability.PERMANENT_STORAGE
                    )
                }

                is LibraryOperationResult.Error -> {
                    _snackbarMessage.value = result.message
                }
            }
        }
    }

    fun addEpisode(
        season: SeasonEntity,
        episodeNumber: Int,
        title: String,
        description: String,
        sourceLanguageCode: String,
        targetLanguageCode: String,
        videoUri: Uri?
    ) {
        viewModelScope.launch {
            val result = container.seriesRepository.addEpisode(
                season = season,
                episodeNumber = episodeNumber,
                title = title,
                description = description,
                sourceLanguageCode = sourceLanguageCode,
                targetLanguageCode = targetLanguageCode,
                videoUri = videoUri
            )
            result.fold(
                onSuccess = {
                    refreshCacheSize()
                    _snackbarMessage.value = "Added EP $episodeNumber to Season ${season.seasonNumber}"
                },
                onFailure = { ex ->
                    _seriesState.update { it.copy(storageErrorBanner = ex.message) }
                    _snackbarMessage.value = ex.message ?: "Could not add episode."
                }
            )
        }
    }

    fun updateEpisodeDetails(
        episode: EpisodeEntity,
        newSeasonId: Long,
        episodeNumber: Int,
        title: String,
        description: String,
        sourceLanguageCode: String,
        targetLanguageCode: String
    ) {
        viewModelScope.launch {
            when (val result = container.seriesRepository.updateEpisodeDetails(
                episode = episode,
                newSeasonId = newSeasonId,
                episodeNumber = episodeNumber,
                title = title,
                description = description,
                sourceLanguageCode = sourceLanguageCode,
                targetLanguageCode = targetLanguageCode
            )) {
                is LibraryOperationResult.Success -> {
                    _snackbarMessage.value = "Saved EP ${result.data.episodeNumber} — \"${result.data.title}\""
                }

                is LibraryOperationResult.StorageUnavailable -> {
                    _seriesState.update { it.copy(storageErrorBanner = "${result.title}: ${result.detail}") }
                    _backendAlert.value = BackendAlertInfo(
                        title = result.title,
                        message = result.detail,
                        capability = BackendCapability.PERMANENT_STORAGE
                    )
                }

                is LibraryOperationResult.Error -> {
                    _snackbarMessage.value = result.message
                }
            }
        }
    }

    fun uploadOriginalVideoForEpisode(episode: EpisodeEntity, videoUri: Uri) {
        viewModelScope.launch {
            _seriesState.update { it.copy(uploadingEpisodeId = episode.id, storageErrorBanner = null) }
            container.seriesRepository.attachOriginalVideoToEpisode(episode, videoUri).fold(
                onSuccess = { updated ->
                    refreshCacheSize()
                    _seriesState.update { it.copy(uploadingEpisodeId = null) }
                    _snackbarMessage.value =
                        "Attached original video to EP ${updated.episodeNumber} (${formatDurationSeconds(updated.durationSeconds)})"
                },
                onFailure = { ex ->
                    _seriesState.update {
                        it.copy(
                            uploadingEpisodeId = null,
                            storageErrorBanner = ex.message
                        )
                    }
                    _snackbarMessage.value = ex.message ?: "Unable to attach episode video."
                }
            )
        }
    }

    fun downloadDubbedEpisode(episode: EpisodeEntity) {
        if (_seriesState.value.downloadingEpisodeId != null) return
        viewModelScope.launch {
            _seriesState.update {
                it.copy(
                    downloadingEpisodeId = episode.id,
                    downloadProgressLabel = "Preparing dubbed MP4...",
                    storageErrorBanner = null
                )
            }
            val result = container.seriesRepository.downloadDubbedEpisode(
                episode = episode,
                onProgress = { downloaded, total ->
                    val label = if (total > 0L) {
                        val pct = ((downloaded * 100L) / total).coerceIn(0L, 100L)
                        "Downloading $pct% (${formatFileSize(downloaded)})"
                    } else {
                        "Downloading ${formatFileSize(downloaded)}"
                    }
                    _seriesState.update { it.copy(downloadProgressLabel = label) }
                }
            )
            _seriesState.update { it.copy(downloadingEpisodeId = null, downloadProgressLabel = null) }
            when (result) {
                is LibraryOperationResult.Success -> {
                    _snackbarMessage.value =
                        "Saved dubbed MP4 to Downloads: ${result.data.fileName} (${formatFileSize(result.data.bytesWritten)})"
                }

                is LibraryOperationResult.StorageUnavailable -> {
                    _seriesState.update { it.copy(storageErrorBanner = "${result.title}: ${result.detail}") }
                    _backendAlert.value = BackendAlertInfo(
                        title = result.title,
                        message = result.detail,
                        capability = BackendCapability.PERMANENT_STORAGE
                    )
                }

                is LibraryOperationResult.Error -> {
                    _seriesState.update { it.copy(storageErrorBanner = result.message) }
                    _snackbarMessage.value = result.message
                }
            }
        }
    }

    fun notifyDubbedVideoNotReady(episode: EpisodeEntity) {
        _backendAlert.value = BackendAlertInfo(
            title = "Dubbed Episode Video Not Available Yet",
            message = "EP ${episode.episodeNumber} — \"${episode.title}\" currently only has its Original Video record. Connect the backend dubbing pipeline and run Start Dubbing to generate a permanently stored Dubbed Video.",
            capability = BackendCapability.PERMANENT_STORAGE
        )
    }

    fun deleteEpisode(episode: EpisodeEntity) {
        viewModelScope.launch {
            when (val result = container.seriesRepository.deleteEpisode(episode)) {
                is LibraryOperationResult.Success -> {
                    refreshCacheSize()
                    _snackbarMessage.value = "Deleted EP ${episode.episodeNumber} — \"${episode.title}\""
                }

                is LibraryOperationResult.StorageUnavailable -> {
                    _seriesState.update { it.copy(storageErrorBanner = "${result.title}: ${result.detail}") }
                    _backendAlert.value = BackendAlertInfo(
                        title = result.title,
                        message = result.detail,
                        capability = BackendCapability.PERMANENT_STORAGE
                    )
                }

                is LibraryOperationResult.Error -> {
                    _snackbarMessage.value = result.message
                }
            }
        }
    }

    // --- Character Voice Profiles Actions (Part 5) ---

    fun setVoiceProfilesSearchQuery(query: String) {
        _voiceProfilesState.update { it.copy(searchQuery = query) }
    }

    fun setVoiceProfilesSeriesFilter(seriesId: Long?) {
        _voiceProfilesState.update { it.copy(selectedSeriesFilterId = seriesId) }
    }

    fun clearVoiceProfilesError() {
        _voiceProfilesState.update { it.copy(storageErrorBanner = null) }
    }

    fun syncCloudVoiceProfiles() {
        if (_voiceProfilesState.value.isSyncingCloud) return
        viewModelScope.launch {
            _voiceProfilesState.update { it.copy(isSyncingCloud = true, storageErrorBanner = null) }
            when (val result = container.voiceProfileRepository.syncProfilesFromBackend()) {
                is LibraryOperationResult.Success -> {
                    _voiceProfilesState.update {
                        it.copy(
                            isSyncingCloud = false,
                            lastSyncedEpochMs = System.currentTimeMillis()
                        )
                    }
                    _snackbarMessage.value = "Synced ${result.data} character voice profile(s) from backend"
                }

                is LibraryOperationResult.StorageUnavailable -> {
                    _voiceProfilesState.update {
                        it.copy(
                            isSyncingCloud = false,
                            storageErrorBanner = "${result.title}: ${result.detail}"
                        )
                    }
                }

                is LibraryOperationResult.Error -> {
                    _voiceProfilesState.update {
                        it.copy(
                            isSyncingCloud = false,
                            storageErrorBanner = result.message
                        )
                    }
                }
            }
        }
    }

    fun saveCharacterProfile(
        id: Long = 0L,
        remoteProfileId: String? = null,
        characterName: String,
        seriesId: Long?,
        seriesTag: String,
        avatarUri: String?,
        providerName: String,
        ttsVoiceId: String,
        voiceName: String,
        gender: String,
        languageCode: String,
        pitch: Float,
        speed: Float,
        voiceStyle: VoiceStyle,
        supportsPitch: Boolean,
        supportsSpeed: Boolean,
        supportsStyle: Boolean,
        assignedSpeakerLabel: String,
        notes: String
    ) {
        viewModelScope.launch {
            when (val result = container.voiceProfileRepository.saveOrUpdateProfile(
                existingId = id,
                existingRemoteProfileId = remoteProfileId,
                characterName = characterName,
                seriesId = seriesId,
                seriesTag = seriesTag,
                avatarUri = avatarUri,
                providerName = providerName,
                ttsVoiceId = ttsVoiceId,
                voiceName = voiceName,
                gender = gender,
                languageCode = languageCode,
                pitch = pitch,
                speed = speed,
                voiceStyle = voiceStyle.name,
                supportsPitch = supportsPitch,
                supportsSpeed = supportsSpeed,
                supportsStyle = supportsStyle,
                assignedSpeakerLabel = assignedSpeakerLabel,
                notes = notes
            )) {
                is LibraryOperationResult.Success -> {
                    val saved = result.data
                    val action = if (id == 0L) "Saved" else "Updated"
                    _snackbarMessage.value =
                        "$action character \"${saved.characterName}\" (${saved.voiceName.ifBlank { saved.ttsVoiceId }})"
                }

                is LibraryOperationResult.StorageUnavailable -> {
                    _voiceProfilesState.update { it.copy(storageErrorBanner = "${result.title}: ${result.detail}") }
                    _backendAlert.value = BackendAlertInfo(
                        title = result.title,
                        message = result.detail,
                        capability = BackendCapability.PERMANENT_STORAGE
                    )
                }

                is LibraryOperationResult.Error -> {
                    _voiceProfilesState.update { it.copy(storageErrorBanner = result.message) }
                    _snackbarMessage.value = result.message
                }
            }
        }
    }

    fun assignSpeakerToCharacterProfile(profile: CharacterVoiceProfileEntity, speakerLabel: String) {
        viewModelScope.launch {
            when (val result = container.voiceProfileRepository.assignSpeakerToProfile(profile, speakerLabel)) {
                is LibraryOperationResult.Success -> {
                    val updated = result.data
                    _snackbarMessage.value = if (updated.assignedSpeakerLabel.isNotBlank()) {
                        "Assigned \"${updated.characterName}\" to ${updated.assignedSpeakerLabel}"
                    } else {
                        "Cleared speaker assignment for \"${updated.characterName}\""
                    }
                    // Also keep active dubbing speaker map in sync if editing a profile for the current series
                    if (_dubbingState.value.linkedSeriesId != null &&
                        _dubbingState.value.linkedSeriesId == updated.seriesId &&
                        updated.assignedSpeakerLabel.isNotBlank()
                    ) {
                        assignSpeakerInDubbing(updated.assignedSpeakerLabel, updated)
                    }
                }

                is LibraryOperationResult.StorageUnavailable -> {
                    _voiceProfilesState.update { it.copy(storageErrorBanner = "${result.title}: ${result.detail}") }
                    _backendAlert.value = BackendAlertInfo(
                        title = result.title,
                        message = result.detail,
                        capability = BackendCapability.PERMANENT_STORAGE
                    )
                }

                is LibraryOperationResult.Error -> {
                    _snackbarMessage.value = result.message
                }
            }
        }
    }

    fun deleteCharacterProfile(profile: CharacterVoiceProfileEntity) {
        viewModelScope.launch {
            when (val result = container.voiceProfileRepository.deleteProfile(profile)) {
                is LibraryOperationResult.Success -> {
                    _dubbingState.update { state ->
                        val cleanedSpeakers = state.speakerAssignments.filterValues { it != profile.id }
                        if (state.appliedCharacterProfileId == profile.id) {
                            state.copy(
                                appliedCharacterProfileId = null,
                                appliedCharacterName = null,
                                speakerAssignments = cleanedSpeakers
                            )
                        } else {
                            state.copy(speakerAssignments = cleanedSpeakers)
                        }
                    }
                    _episodeVoiceMatchingState.update { evm ->
                        val hasDeleted = evm.speakerRows.any { it.assignedProfileId == profile.id }
                        if (hasDeleted) {
                            evm.copy(
                                speakerRows = evm.speakerRows.map { row ->
                                    if (row.assignedProfileId == profile.id) row.copy(assignedProfileId = null) else row
                                },
                                assignmentsConfirmed = false
                            )
                        } else {
                            evm
                        }
                    }
                    _snackbarMessage.value = "Deleted voice profile \"${profile.characterName}\""
                }

                is LibraryOperationResult.StorageUnavailable -> {
                    _voiceProfilesState.update { it.copy(storageErrorBanner = "${result.title}: ${result.detail}") }
                    _backendAlert.value = BackendAlertInfo(
                        title = result.title,
                        message = result.detail,
                        capability = BackendCapability.PERMANENT_STORAGE
                    )
                }

                is LibraryOperationResult.Error -> {
                    _snackbarMessage.value = result.message
                }
            }
        }
    }

    fun previewCharacterVoice(
        voiceId: String,
        languageCode: String,
        pitch: Float = 1.0f,
        speed: Float = 1.0f
    ) {
        if (voiceId.isBlank()) {
            _snackbarMessage.value = "Select a connected TTS voice before previewing."
            return
        }
        val localVoice = deviceTtsState.value.availableVoices.firstOrNull { it.id == voiceId }
        if (localVoice != null && localVoice.supportsPreview) {
            container.deviceTtsVoiceProvider.previewVoice(
                voiceId = voiceId,
                languageCode = languageCode,
                pitch = pitch.coerceIn(0.5f, 2.0f),
                speed = speed.coerceIn(0.5f, 2.0f)
            ).onFailure { ex ->
                _snackbarMessage.value = ex.message ?: "Unable to preview voice."
            }
            return
        }
        viewModelScope.launch {
            when (val result = container.voiceProfileRepository.previewVoice(voiceId, languageCode)) {
                is BackendResult.NotConnected -> {
                    _backendAlert.value = BackendAlertInfo(
                        title = "TTS Voice Preview Unavailable",
                        message = "Voice ID \"$voiceId\" is not installed on-device and no Cloud TTS backend provider is currently connected. No simulated voice preview was played.",
                        capability = result.capability
                    )
                }

                is BackendResult.Success -> _snackbarMessage.value = "Preview ready"
                is BackendResult.ValidationError -> _snackbarMessage.value = result.message
                is BackendResult.Failure -> _snackbarMessage.value = result.message
            }
        }
    }

    // --- Subtitles Studio Actions (Part 7) ---

    fun openEpisodeSubtitles(episode: EpisodeEntity, series: SeriesEntity?) {
        val playableVideo = SeriesValidationEngine.resolvePlayableDubbedSource(episode)
            ?: SeriesValidationEngine.resolvePlayableOriginalSource(episode)
        viewModelScope.launch {
            val (savedTrack, savedCues) = container.subtitleRepository.loadEpisodeSubtitles(episode.id)
            val restoredDisplayMode = savedTrack?.displayMode?.let { raw ->
                runCatching { SubtitleDisplayMode.valueOf(raw) }.getOrNull()
            } ?: SubtitleDisplayMode.BOTH_LANGUAGES
            val restoredRenderMode = savedTrack?.renderMode?.let { raw ->
                runCatching { SubtitleRenderMode.valueOf(raw) }.getOrNull()
            } ?: SubtitleRenderMode.SOFT_SUBTITLES
            val restoredAppearance = if (savedTrack != null) {
                SubtitleAppearanceSettings(
                    fontSizeSp = savedTrack.fontSizeSp.coerceIn(12f, 32f),
                    fontStyle = runCatching { SubtitleFontStyle.valueOf(savedTrack.fontStyle) }
                        .getOrDefault(SubtitleFontStyle.BOLD_CINEMA),
                    textColorArgb = savedTrack.textColorArgb,
                    backgroundOpacity = savedTrack.backgroundOpacity.coerceIn(0f, 1f),
                    position = runCatching { SubtitlePosition.valueOf(savedTrack.position) }
                        .getOrDefault(SubtitlePosition.BOTTOM),
                    alignment = runCatching { SubtitleAlignment.valueOf(savedTrack.alignment) }
                        .getOrDefault(SubtitleAlignment.CENTER)
                )
            } else {
                _subtitleState.value.appearance
            }

            _subtitleState.value = SubtitleWorkspaceState(
                linkedEpisodeId = episode.id,
                linkedSeriesId = series?.id ?: savedTrack?.seriesId,
                linkedSeriesTitle = series?.title,
                linkedEpisodeLabel = "EP ${episode.episodeNumber} — ${episode.title}",
                previewVideoUri = playableVideo,
                previewVideoTitle = "EP ${episode.episodeNumber} — ${episode.title}",
                sourceLanguageCode = savedTrack?.sourceLanguageCode
                    ?: if (episode.sourceLanguageCode == "auto") "en" else episode.sourceLanguageCode,
                autoDetectLanguage = episode.sourceLanguageCode == "auto",
                detectedLanguageCode = savedTrack?.detectedLanguageCode,
                targetLanguageCode = savedTrack?.targetLanguageCode ?: episode.targetLanguageCode,
                displayMode = restoredDisplayMode,
                renderMode = restoredRenderMode,
                selectedFormat = _subtitleState.value.selectedFormat,
                appearance = restoredAppearance,
                cues = savedCues,
                hasUnsavedChanges = false,
                statusMessage = if (savedCues.isNotEmpty()) {
                    "Loaded ${savedCues.size} saved subtitle cue(s) for EP ${episode.episodeNumber}."
                } else {
                    "Editing subtitles for EP ${episode.episodeNumber} — ${episode.title}."
                }
            )
        }
    }

    fun linkCurrentDubbingVideoToSubtitles() {
        val dubVideo = _dubbingState.value.importedVideo
        if (dubVideo == null) {
            _snackbarMessage.value = "Import a video in AI Dubbing or select an episode from Series Manager first."
            return
        }
        val dub = _dubbingState.value
        _subtitleState.update {
            it.copy(
                linkedEpisodeId = dub.linkedEpisodeId,
                linkedSeriesId = dub.linkedSeriesId,
                linkedSeriesTitle = dub.linkedSeriesTitle,
                linkedEpisodeLabel = dubVideo.title,
                previewVideoUri = dubVideo.uri,
                previewVideoTitle = dubVideo.title,
                sourceLanguageCode = dub.sourceLanguageCode,
                autoDetectLanguage = dub.autoDetectSource,
                targetLanguageCode = dub.targetLanguageCode,
                sttError = null,
                translationError = null,
                statusMessage = "Linked video \"${dubVideo.title}\" for subtitle preview & generation."
            )
        }
    }

    fun setSubtitleFormat(format: SubtitleFormat) {
        _subtitleState.update { it.copy(selectedFormat = format) }
    }

    fun setSubtitleSourceLanguage(code: String) {
        val isAuto = code == "auto"
        _subtitleState.update {
            it.copy(
                sourceLanguageCode = if (isAuto) it.sourceLanguageCode else code,
                autoDetectLanguage = isAuto,
                sttError = null,
                hasUnsavedChanges = it.cues.isNotEmpty() || it.hasUnsavedChanges
            )
        }
    }

    fun setSubtitleAutoDetect(enabled: Boolean) {
        _subtitleState.update {
            it.copy(autoDetectLanguage = enabled, sttError = null)
        }
    }

    fun setSubtitleTargetLanguage(code: String) {
        _subtitleState.update {
            it.copy(
                targetLanguageCode = code,
                translationError = null,
                hasUnsavedChanges = it.cues.isNotEmpty() || it.hasUnsavedChanges
            )
        }
    }

    fun setSubtitleDisplayMode(mode: SubtitleDisplayMode) {
        _subtitleState.update {
            it.copy(
                displayMode = mode,
                hasUnsavedChanges = it.cues.isNotEmpty() || it.hasUnsavedChanges
            )
        }
    }

    fun setSubtitleRenderMode(mode: SubtitleRenderMode) {
        val status = providerCatalog.value.providerStatus
        val supported = when (mode) {
            SubtitleRenderMode.SOFT_SUBTITLES -> status.supportsSoftSubtitles
            SubtitleRenderMode.EMBEDDED_BURN_IN -> status.supportsEmbeddedSubtitles
        }
        _subtitleState.update {
            it.copy(
                renderMode = mode,
                hasUnsavedChanges = it.cues.isNotEmpty() || it.hasUnsavedChanges,
                statusMessage = if (!supported) {
                    "${mode.label} preference saved. Connect a cloud video rendering backend that supports ${mode.label.lowercase()} to apply during render."
                } else {
                    "Render subtitle mode set to ${mode.label}."
                }
            )
        }
    }

    fun updateSubtitleAppearance(transform: (SubtitleAppearanceSettings) -> SubtitleAppearanceSettings) {
        _subtitleState.update {
            it.copy(
                appearance = transform(it.appearance),
                hasUnsavedChanges = it.cues.isNotEmpty() || it.hasUnsavedChanges
            )
        }
    }

    fun addSubtitleCue(
        startMs: Long,
        endMs: Long,
        originalText: String,
        translatedText: String
    ): String? {
        val check = SubtitleEngine.validateCue(startMs, endMs, originalText, translatedText)
        if (check is SubtitleValidationResult.Invalid) {
            return check.message
        }
        _subtitleState.update { current ->
            val newCue = EditableSubtitleCue(
                index = current.cues.size + 1,
                startMs = startMs,
                endMs = endMs,
                originalText = originalText.trim(),
                translatedText = translatedText.trim()
            )
            current.copy(
                cues = SubtitleEngine.sortAndReindex(current.cues + newCue),
                hasUnsavedChanges = true,
                parseError = null,
                statusMessage = "Added subtitle cue (${SubtitleEngine.formatSrtTimestamp(startMs)} → ${SubtitleEngine.formatSrtTimestamp(endMs)}). Remember to save changes."
            )
        }
        return null
    }

    fun updateSubtitleCue(
        localId: String,
        startMs: Long,
        endMs: Long,
        originalText: String,
        translatedText: String
    ): String? {
        val check = SubtitleEngine.validateCue(startMs, endMs, originalText, translatedText)
        if (check is SubtitleValidationResult.Invalid) {
            return check.message
        }
        _subtitleState.update { current ->
            val updatedList = current.cues.map { cue ->
                if (cue.localId == localId) {
                    cue.copy(
                        startMs = startMs,
                        endMs = endMs,
                        originalText = originalText.trim(),
                        translatedText = translatedText.trim()
                    )
                } else {
                    cue
                }
            }
            current.copy(
                cues = SubtitleEngine.sortAndReindex(updatedList),
                hasUnsavedChanges = true,
                parseError = null,
                statusMessage = "Updated subtitle cue. Tap Save Subtitles to persist."
            )
        }
        return null
    }

    fun deleteSubtitleCue(localId: String) {
        _subtitleState.update { current ->
            val filtered = current.cues.filterNot { it.localId == localId }
            current.copy(
                cues = SubtitleEngine.sortAndReindex(filtered),
                hasUnsavedChanges = true,
                statusMessage = "Deleted subtitle cue. Tap Save Subtitles to persist."
            )
        }
    }

    fun saveEpisodeSubtitles() {
        val state = _subtitleState.value
        val validation = SubtitleEngine.validateTrack(state.cues)
        if (validation is SubtitleValidationResult.Invalid) {
            _subtitleState.update { it.copy(parseError = validation.message) }
            _snackbarMessage.value = validation.message
            return
        }
        val episodeKey = state.linkedEpisodeId ?: 0L
        val remoteEpId = state.linkedEpisodeId?.let { epId ->
            seriesList.value
                .flatMap { it.seasons }
                .flatMap { it.episodes }
                .firstOrNull { it.id == epId }
                ?.remoteEpisodeId
        }
        val trackEntity = EpisodeSubtitleTrackEntity(
            episodeId = episodeKey,
            seriesId = state.linkedSeriesId,
            sourceLanguageCode = state.sourceLanguageCode,
            targetLanguageCode = state.targetLanguageCode,
            detectedLanguageCode = state.detectedLanguageCode,
            displayMode = state.displayMode.name,
            renderMode = state.renderMode.name,
            fontSizeSp = state.appearance.fontSizeSp,
            fontStyle = state.appearance.fontStyle.name,
            textColorArgb = state.appearance.textColorArgb,
            backgroundOpacity = state.appearance.backgroundOpacity,
            position = state.appearance.position.name,
            alignment = state.appearance.alignment.name
        )

        viewModelScope.launch {
            _subtitleState.update { it.copy(isSaving = true, parseError = null) }
            val result = container.subtitleRepository.saveEpisodeSubtitles(
                track = trackEntity,
                cues = state.cues,
                remoteEpisodeId = remoteEpId
            )
            when (result) {
                is BackendResult.Success -> {
                    _subtitleState.update {
                        it.copy(
                            isSaving = false,
                            hasUnsavedChanges = false,
                            statusMessage = "Saved ${it.cues.size} subtitle cue(s) & appearance settings."
                        )
                    }
                    _snackbarMessage.value = "Saved ${state.cues.size} subtitle cue(s)"
                }

                is BackendResult.NotConnected -> {
                    // Local Room save already succeeded; clearly report cloud sync status
                    _subtitleState.update {
                        it.copy(
                            isSaving = false,
                            hasUnsavedChanges = false,
                            statusMessage = "Saved ${it.cues.size} cue(s) locally. Cloud sync pending backend connection."
                        )
                    }
                    _snackbarMessage.value = "Subtitles saved locally (cloud sync pending backend)"
                }

                is BackendResult.ValidationError -> {
                    _subtitleState.update { it.copy(isSaving = false, parseError = result.message) }
                    _snackbarMessage.value = result.message
                }

                is BackendResult.Failure -> {
                    _subtitleState.update { it.copy(isSaving = false, parseError = result.message) }
                    _snackbarMessage.value = result.message
                }
            }
        }
    }

    fun generateSubtitlesFromSpeech() {
        val state = _subtitleState.value
        val videoUri = state.previewVideoUri ?: _dubbingState.value.importedVideo?.uri
        if (videoUri.isNullOrBlank()) {
            val msg = "Select an episode with a video or import a video in AI Dubbing before generating subtitles from speech."
            _subtitleState.update { it.copy(sttError = msg) }
            _snackbarMessage.value = msg
            return
        }
        viewModelScope.launch {
            _subtitleState.update {
                it.copy(
                    isGeneratingStt = true,
                    sttError = null,
                    statusMessage = null
                )
            }
            when (val audioCheck = container.audioTrackExtractor.inspectAudioTrack(videoUri)) {
                is AudioExtractionResult.NoAudioTrack -> {
                    _subtitleState.update {
                        it.copy(isGeneratingStt = false, sttError = audioCheck.message)
                    }
                    return@launch
                }

                is AudioExtractionResult.Error -> {
                    _subtitleState.update {
                        it.copy(isGeneratingStt = false, sttError = audioCheck.message)
                    }
                    return@launch
                }

                is AudioExtractionResult.Success -> {
                    val info = audioCheck.audioTrackInfo
                    val assetId = state.linkedEpisodeId?.let { "local_episode_$it" }
                        ?: _dubbingState.value.linkedLibraryId?.let { "local_$it" }
                        ?: "local_subtitle_source"
                    val result = container.subtitleRepository.requestSpeechToTextSubtitles(
                        assetId = assetId,
                        sourceLanguageCode = if (state.autoDetectLanguage) "auto" else state.sourceLanguageCode,
                        autoDetect = state.autoDetectLanguage
                    )
                    when (result) {
                        is BackendResult.Success -> {
                            val response = result.data
                            if (response.segments.isEmpty()) {
                                _subtitleState.update {
                                    it.copy(
                                        isGeneratingStt = false,
                                        sttError = "Speech recognition completed (${response.providerName.ifBlank { "STT" }}), but returned no timestamped subtitle segments."
                                    )
                                }
                            } else {
                                val generatedCues = SubtitleEngine.sortAndReindex(
                                    response.segments.mapIndexed { idx, seg ->
                                        EditableSubtitleCue(
                                            index = idx + 1,
                                            startMs = seg.startMs,
                                            endMs = seg.endMs,
                                            originalText = seg.text.trim(),
                                            translatedText = ""
                                        )
                                    }
                                )
                                _subtitleState.update {
                                    it.copy(
                                        isGeneratingStt = false,
                                        transcriptId = response.transcriptId,
                                        detectedLanguageCode = response.detectedLanguageCode,
                                        sourceLanguageCode = response.detectedLanguageCode.ifBlank { it.sourceLanguageCode },
                                        cues = generatedCues,
                                        hasUnsavedChanges = true,
                                        sttError = null,
                                        statusMessage = "Generated ${generatedCues.size} timestamped subtitle cue(s) via ${response.providerName.ifBlank { "STT Provider" }} (${StudioCatalog.findLanguageByCode(response.detectedLanguageCode).name})."
                                    )
                                }
                            }
                        }

                        is BackendResult.NotConnected -> {
                            // STRICT RULE: Never generate fake transcription or fake timestamps!
                            val honestMsg =
                                "Speech Recognition Provider Unavailable: ${result.detail} Audio verified on-device (${info.mimeType}, ${info.sampleRateHz} Hz). No fake transcript or fake timestamps were generated — you can load a local .SRT/.VTT file or add cues manually below."
                            _subtitleState.update {
                                it.copy(isGeneratingStt = false, sttError = honestMsg)
                            }
                        }

                        is BackendResult.ValidationError -> {
                            _subtitleState.update {
                                it.copy(isGeneratingStt = false, sttError = result.message)
                            }
                        }

                        is BackendResult.Failure -> {
                            _subtitleState.update {
                                it.copy(isGeneratingStt = false, sttError = "Speech recognition failed: ${result.message}")
                            }
                        }
                    }
                }
            }
        }
    }

    fun translateSubtitlesToTarget() {
        val state = _subtitleState.value
        if (state.cues.none { it.originalText.isNotBlank() }) {
            val msg = "Add, import, or generate original-language subtitle cues before translating."
            _subtitleState.update { it.copy(translationError = msg) }
            _snackbarMessage.value = msg
            return
        }
        viewModelScope.launch {
            _subtitleState.update {
                it.copy(
                    isTranslating = true,
                    translationError = null,
                    statusMessage = null
                )
            }
            val result = container.subtitleRepository.requestTranslateSubtitles(
                transcriptId = state.transcriptId ?: "local_transcript_${state.linkedEpisodeId ?: 0L}",
                sourceLanguageCode = state.sourceLanguageCode,
                targetLanguageCode = state.targetLanguageCode,
                cues = state.cues
            )
            when (result) {
                is BackendResult.Success -> {
                    val translatedSegments = result.data.segments.associateBy { it.index }
                    val merged = state.cues.map { cue ->
                        val translated = translatedSegments[cue.index]?.text?.trim()
                        if (!translated.isNullOrBlank()) {
                            cue.copy(translatedText = translated)
                        } else {
                            cue
                        }
                    }
                    _subtitleState.update {
                        it.copy(
                            isTranslating = false,
                            cues = merged,
                            hasUnsavedChanges = true,
                            translationError = null,
                            statusMessage = "Translated ${result.data.segments.size} cue(s) to ${StudioCatalog.findLanguageByCode(state.targetLanguageCode).name} via ${result.data.providerName.ifBlank { "Translation Provider" }}."
                        )
                    }
                }

                is BackendResult.NotConnected -> {
                    val honestMsg =
                        "Translation Provider Unavailable: ${result.detail} No fake translation was generated — you can enter or edit translations manually in the Subtitle Editor."
                    _subtitleState.update {
                        it.copy(isTranslating = false, translationError = honestMsg)
                    }
                }

                is BackendResult.ValidationError -> {
                    _subtitleState.update {
                        it.copy(isTranslating = false, translationError = result.message)
                    }
                }

                is BackendResult.Failure -> {
                    _subtitleState.update {
                        it.copy(isTranslating = false, translationError = "Subtitle translation failed: ${result.message}")
                    }
                }
            }
        }
    }

    fun loadLocalSubtitleFile(
        context: Context,
        uri: Uri,
        trackType: SubtitleTrackType = SubtitleTrackType.ORIGINAL
    ) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    var name = "Imported Subtitles"
                    context.contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) name = cursor.getString(idx) ?: name
                        }
                    }

                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader()
                        ?.use { it.readText() }.orEmpty()
                    val parsed = SubtitleEngine.parseSrtOrVtt(text, trackType)
                    parsed.fold(
                        onSuccess = { cues -> Triple(name, cues, null as String?) },
                        onFailure = { ex -> Triple(null, emptyList(), ex.message ?: "Invalid subtitle file.") }
                    )
                } catch (e: Exception) {
                    Triple(null, emptyList(), e.localizedMessage ?: "Unable to read subtitle file.")
                }
            }

            if (result.third != null) {
                _subtitleState.update { it.copy(parseError = result.third) }
                _snackbarMessage.value = result.third
                return@launch
            }

            _subtitleState.update { current ->
                val mergedCues = if (trackType == SubtitleTrackType.TRANSLATED && current.cues.isNotEmpty()) {
                    // Merge imported translated cues onto existing cues by index while preserving original timing/text
                    val transByIdx = result.second.associateBy { it.index }
                    current.cues.map { existing ->
                        val imported = transByIdx[existing.index]
                        if (imported != null) existing.copy(translatedText = imported.translatedText) else existing
                    }
                } else {
                    result.second
                }
                current.copy(
                    loadedFileName = result.first,
                    cues = mergedCues,
                    hasUnsavedChanges = true,
                    parseError = null,
                    statusMessage = "Imported ${result.second.size} ${trackType.label.lowercase()} subtitle cue(s) from ${result.first}."
                )
            }
            _snackbarMessage.value = "Loaded ${result.second.size} subtitle cue(s)"
        }
    }

    fun exportSubtitlesToUri(context: Context, uri: Uri, format: SubtitleFormat) {
        val state = _subtitleState.value
        val exportResult = when (format) {
            SubtitleFormat.SRT -> SubtitleEngine.exportToSrt(state.cues, state.displayMode)
            SubtitleFormat.VTT -> SubtitleEngine.exportToVtt(state.cues, state.displayMode)
            SubtitleFormat.ASS -> SubtitleEngine.exportToSrt(state.cues, state.displayMode)
        }
        val content = exportResult.getOrElse { ex ->
            _subtitleState.update { it.copy(parseError = ex.message) }
            _snackbarMessage.value = ex.message ?: "Unable to export subtitles."
            return
        }
        viewModelScope.launch {
            val writeResult = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(content.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    } ?: error("Unable to open output stream for selected file.")
                }
            }
            writeResult.fold(
                onSuccess = {
                    _subtitleState.update {
                        it.copy(
                            parseError = null,
                            statusMessage = "Exported ${format.label} (${state.displayMode.label}) successfully."
                        )
                    }
                    _snackbarMessage.value = "Downloaded ${format.label} subtitle file"
                },
                onFailure = { ex ->
                    val err = ex.localizedMessage ?: "Failed to save exported subtitle file."
                    _subtitleState.update { it.copy(parseError = err) }
                    _snackbarMessage.value = err
                }
            )
        }
    }

    // --- Part 9: Advanced Audio Synchronization, Mixing, Lip-Sync & FFmpeg Rendering ---

    fun openAudioSyncWorkspaceForCurrentProject() {
        val dub = _dubbingState.value
        val sub = _subtitleState.value
        val video = dub.importedVideo
        val episodeId = dub.linkedEpisodeId ?: sub.linkedEpisodeId
        val libraryId = dub.linkedLibraryId
        val projectKey = when {
            episodeId != null -> "episode_$episodeId"
            libraryId != null -> "library_$libraryId"
            video != null -> "video_${video.uri.hashCode()}"
            !sub.previewVideoUri.isNullOrBlank() -> "sub_${sub.previewVideoUri.hashCode()}"
            else -> "studio_default"
        }

        val matchingEpisode = episodeId?.let { id ->
            seriesList.value.asSequence()
                .flatMap { it.seasons.asSequence() }
                .flatMap { it.episodes.asSequence() }
                .firstOrNull { it.id == id }
        }
        val matchingLibrary = libraryId?.let { id ->
            libraryVideos.value.firstOrNull { it.id == id }
        }

        val originalUri = video?.uri
            ?: matchingEpisode?.let { SeriesValidationEngine.resolvePlayableOriginalSource(it) }
            ?: matchingLibrary?.localUri
            ?: sub.previewVideoUri
        val dubbedUri = matchingEpisode?.let { SeriesValidationEngine.resolvePlayableDubbedSource(it) }
            ?: matchingLibrary?.let { lib ->
                lib.localExportedMp4Uri?.takeIf { it.isNotBlank() }
                    ?: lib.remoteStorageUrl?.takeIf { it.isNotBlank() && lib.dubbingStatus == DubbingStatus.COMPLETED.name }
            }
        val title = video?.title
            ?: matchingEpisode?.let { "EP ${it.episodeNumber} — ${it.title}" }
            ?: matchingLibrary?.title
            ?: sub.previewVideoTitle
            ?: "Current Studio Project"
        val durationMs = (
            (video?.durationSeconds ?: matchingEpisode?.durationSeconds ?: matchingLibrary?.durationSeconds ?: 0L) * 1_000L
            ).coerceIn(0L, AudioSynchronizationEngine.MAX_TIMELINE_MS)

        viewModelScope.launch {
            val (savedSession, savedSegments) = container.audioSyncRepository.loadSession(projectKey)
            val initialSegments = when {
                savedSegments.isNotEmpty() -> savedSegments
                sub.cues.isNotEmpty() -> {
                    val primarySpeaker = _episodeVoiceMatchingState.value.speakerRows.firstOrNull()
                    val profile = primarySpeaker?.assignedProfileId?.let { pid ->
                        voiceProfiles.value.firstOrNull { it.id == pid }
                    } ?: dub.appliedCharacterProfileId?.let { pid ->
                        voiceProfiles.value.firstOrNull { it.id == pid }
                    }
                    AudioSynchronizationEngine.segmentsFromSubtitleCues(
                        cues = sub.cues,
                        defaultSpeakerId = primarySpeaker?.speakerId ?: "speaker_1",
                        defaultSpeakerLabel = primarySpeaker?.speakerLabel ?: "Speaker 1",
                        defaultCharacterId = profile?.id,
                        defaultCharacterName = profile?.characterName ?: dub.appliedCharacterName.orEmpty()
                    )
                }
                else -> emptyList()
            }

            val mix = if (savedSession != null) {
                AudioMixSettings(
                    originalDialogueVolume = savedSession.originalDialogueVolume,
                    dubbedVoiceVolume = savedSession.dubbedVoiceVolume,
                    backgroundMusicVolume = savedSession.backgroundMusicVolume,
                    soundEffectsVolume = savedSession.soundEffectsVolume,
                    preserveBackgroundAudio = savedSession.preserveBackgroundAudio,
                    suppressOriginalDialogueWhenDubbing = savedSession.suppressOriginalDialogueWhenDubbing,
                    speakerVolumes = AudioSyncRepository.decodeSpeakerVolumes(savedSession.speakerVolumesJson)
                )
            } else {
                AudioMixSettings(
                    originalDialogueVolume = if (dub.dubbedAudioVolume > 0f) 0f else dub.originalAudioVolume,
                    dubbedVoiceVolume = dub.dubbedAudioVolume,
                    preserveBackgroundAudio = dub.preserveOriginalBgm,
                    suppressOriginalDialogueWhenDubbing = true
                )
            }
            val fitting = if (savedSession != null) {
                SyncFittingConfig(
                    minSafeSpeed = savedSession.minSafeSpeed.coerceIn(0.6f, 1.0f),
                    maxSafeSpeed = savedSession.maxSafeSpeed.coerceIn(1.0f, 1.6f)
                )
            } else {
                SyncFittingConfig()
            }
            val lipSync = if (savedSession != null) {
                LipSyncSettings(
                    enabled = savedSession.lipSyncEnabled,
                    sceneBoundarySensitivity = savedSession.lipSyncSceneSensitivity,
                    preserveOriginalVideoWhenUnavailable = savedSession.preserveOriginalVideoWhenLipSyncUnavailable
                )
            } else {
                LipSyncSettings()
            }

            val computed = AudioSynchronizationEngine.synchronize(
                rawSegments = initialSegments,
                mixSettings = mix,
                config = fitting,
                videoDurationMs = if (durationMs > 0L) durationMs else AudioSynchronizationEngine.MAX_TIMELINE_MS
            )

            _audioSyncState.value = AudioSyncWorkspaceState(
                projectKey = projectKey,
                linkedEpisodeId = episodeId,
                linkedLibraryVideoId = libraryId,
                videoTitle = title,
                originalVideoUri = originalUri ?: savedSession?.originalVideoUri?.takeIf { it.isNotBlank() },
                dubbedVideoUri = dubbedUri ?: savedSession?.dubbedVideoUri?.takeIf { it.isNotBlank() },
                videoDurationMs = if (durationMs > 0L) durationMs else (savedSession?.videoDurationMs ?: 0L),
                previewMode = SyncPreviewAudioMode.ORIGINAL,
                segments = computed.segments,
                mixSettings = mix,
                fittingConfig = fitting,
                lipSyncSettings = lipSync,
                alignedCount = computed.alignedCount,
                speedAdjustedCount = computed.speedAdjustedCount,
                pauseExtendedCount = computed.pauseExtendedCount,
                splitSegmentCount = computed.splitSegmentCount,
                flaggedSegmentCount = computed.flaggedSegmentCount,
                pendingAudioCount = computed.pendingAudioCount,
                overlapCount = computed.overlapCount,
                ffmpegFilterGraph = computed.ffmpegFilterGraphSpec,
                remoteSyncSessionId = savedSession?.remoteSyncSessionId,
                activeRenderJobId = savedSession?.remoteRenderJobId,
                lastSyncStageOrDefault = savedSession?.lastSyncStage,
                syncErrorMessage = computed.validationError ?: savedSession?.lastErrorMessage,
                hasUnsavedChanges = false
            )
        }
    }

    private fun AudioSyncWorkspaceState(
        projectKey: String,
        linkedEpisodeId: Long?,
        linkedLibraryVideoId: Long?,
        videoTitle: String,
        originalVideoUri: String?,
        dubbedVideoUri: String?,
        videoDurationMs: Long,
        previewMode: SyncPreviewAudioMode,
        segments: List<DialogueSyncSegment>,
        mixSettings: AudioMixSettings,
        fittingConfig: SyncFittingConfig,
        lipSyncSettings: LipSyncSettings,
        alignedCount: Int,
        speedAdjustedCount: Int,
        pauseExtendedCount: Int,
        splitSegmentCount: Int,
        flaggedSegmentCount: Int,
        pendingAudioCount: Int,
        overlapCount: Int,
        ffmpegFilterGraph: String,
        remoteSyncSessionId: String?,
        activeRenderJobId: String?,
        lastSyncStageOrDefault: String?,
        syncErrorMessage: String?,
        hasUnsavedChanges: Boolean
    ): AudioSyncWorkspaceState {
        val parsedStage = lastSyncStageOrDefault?.let {
            runCatching { DubbingStatus.valueOf(it) }.getOrNull()
        } ?: DubbingStatus.LOCAL_IMPORTED
        return AudioSyncWorkspaceState(
            projectKey = projectKey,
            linkedEpisodeId = linkedEpisodeId,
            linkedLibraryVideoId = linkedLibraryVideoId,
            videoTitle = videoTitle,
            originalVideoUri = originalVideoUri,
            dubbedVideoUri = dubbedVideoUri,
            videoDurationMs = videoDurationMs,
            previewMode = previewMode,
            segments = segments,
            mixSettings = mixSettings,
            fittingConfig = fittingConfig,
            lipSyncSettings = lipSyncSettings,
            alignedCount = alignedCount,
            speedAdjustedCount = speedAdjustedCount,
            pauseExtendedCount = pauseExtendedCount,
            splitSegmentCount = splitSegmentCount,
            flaggedSegmentCount = flaggedSegmentCount,
            pendingAudioCount = pendingAudioCount,
            overlapCount = overlapCount,
            ffmpegFilterGraph = ffmpegFilterGraph,
            remoteSyncSessionId = remoteSyncSessionId,
            activeRenderJobId = activeRenderJobId,
            currentJobStage = parsedStage,
            syncErrorMessage = syncErrorMessage,
            hasUnsavedChanges = hasUnsavedChanges
        )
    }

    fun setSyncPreviewMode(mode: SyncPreviewAudioMode) {
        _audioSyncState.update { it.copy(previewMode = mode) }
    }

    fun clearSyncPreviewSeekRequest() {
        _audioSyncState.update { it.copy(previewSeekRequestMs = null) }
    }

    fun previewDialogueSyncSegment(segment: DialogueSyncSegment) {
        _audioSyncState.update {
            it.copy(
                selectedSegmentId = segment.segmentId,
                previewSeekRequestMs = segment.adjustedStartMs
            )
        }
        val textToSpeak = segment.translatedText.ifBlank { segment.originalText }.trim()
        if (textToSpeak.isBlank()) return
        val profile = segment.characterId?.let { id ->
            voiceProfiles.value.firstOrNull { it.id == id }
        }
        val voiceId = profile?.ttsVoiceId?.takeIf { it.isNotBlank() }
            ?: _dubbingState.value.selectedVoiceId
        val targetLang = profile?.languageCode?.takeIf { it.isNotBlank() }
            ?: _dubbingState.value.targetLanguageCode
        val pitch = profile?.pitch ?: _dubbingState.value.pitch
        val speed = (segment.appliedSpeedFactor * (profile?.speed ?: _dubbingState.value.speed))
            .coerceIn(0.5f, 2.0f)

        val isOnDeviceVoice = deviceTtsState.value.availableVoices.any { it.id == voiceId }
        if (isOnDeviceVoice) {
            container.deviceTtsVoiceProvider.previewVoice(
                voiceId = voiceId,
                languageCode = targetLang,
                pitch = pitch,
                speed = speed
            ).onFailure { ex ->
                _snackbarMessage.value = ex.message ?: "Unable to play TTS segment preview."
            }
        } else {
            _snackbarMessage.value =
                "Seeked video to segment #${segment.index} (${com.example.data.subtitles.SubtitleEngine.formatSrtTimestamp(segment.adjustedStartMs)}). Connect Cloud TTS or choose an on-device voice for spoken preview."
        }
    }

    fun importSubtitleCuesIntoAudioSync() {
        val sub = _subtitleState.value
        if (sub.cues.isEmpty()) {
            _snackbarMessage.value = "No subtitle cues loaded yet. Generate or add cues in Subtitles Studio first."
            return
        }
        val primarySpeaker = _episodeVoiceMatchingState.value.speakerRows.firstOrNull()
        val profile = primarySpeaker?.assignedProfileId?.let { pid ->
            voiceProfiles.value.firstOrNull { it.id == pid }
        } ?: _dubbingState.value.appliedCharacterProfileId?.let { pid ->
            voiceProfiles.value.firstOrNull { it.id == pid }
        }
        val imported = AudioSynchronizationEngine.segmentsFromSubtitleCues(
            cues = sub.cues,
            defaultSpeakerId = primarySpeaker?.speakerId ?: "speaker_1",
            defaultSpeakerLabel = primarySpeaker?.speakerLabel ?: "Speaker 1",
            defaultCharacterId = profile?.id,
            defaultCharacterName = profile?.characterName ?: _dubbingState.value.appliedCharacterName.orEmpty()
        )
        recomputeSyncState(imported, markUnsaved = true)
        _snackbarMessage.value = "Loaded ${imported.size} dialogue segment(s) from Subtitles Studio"
    }

    fun addManualDialogueSyncSegment(
        originalStartMs: Long,
        originalEndMs: Long,
        generatedAudioDurationMs: Long,
        speakerLabel: String,
        characterId: Long?,
        originalText: String,
        translatedText: String
    ): String? {
        val current = _audioSyncState.value
        if (originalStartMs < 0L || originalEndMs <= originalStartMs) {
            return "End timestamp must be strictly after start timestamp."
        }
        if (originalEndMs > AudioSynchronizationEngine.MAX_TIMELINE_MS) {
            return "Timestamp exceeds maximum 21,600 seconds (6 hours)."
        }
        if (originalText.isBlank() && translatedText.isBlank()) {
            return "Enter original or translated dialogue text."
        }
        val profile = characterId?.let { pid -> voiceProfiles.value.firstOrNull { it.id == pid } }
        val cleanSpeaker = speakerLabel.trim().ifBlank { "Speaker 1" }
        val speakerId = cleanSpeaker.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")
        val newSeg = DialogueSyncSegment(
            index = current.segments.size + 1,
            originalStartMs = originalStartMs,
            originalEndMs = originalEndMs,
            generatedAudioDurationMs = generatedAudioDurationMs.coerceAtLeast(0L),
            adjustedStartMs = originalStartMs,
            adjustedEndMs = originalEndMs,
            speakerId = speakerId,
            speakerLabel = cleanSpeaker,
            characterId = profile?.id,
            characterName = profile?.characterName.orEmpty(),
            originalText = originalText.trim(),
            translatedText = translatedText.trim()
        )
        recomputeSyncState(current.segments + newSeg, markUnsaved = true)
        return null
    }

    fun deleteDialogueSyncSegment(segmentId: String) {
        val updated = _audioSyncState.value.segments.filterNot { it.segmentId == segmentId }
        recomputeSyncState(updated, markUnsaved = true)
    }

    fun runAutomaticAudioFitting() {
        val current = _audioSyncState.value
        recomputeSyncState(current.segments, markUnsaved = true)
        val updated = _audioSyncState.value
        _snackbarMessage.value = when {
            updated.syncErrorMessage != null -> updated.syncErrorMessage
            updated.flaggedSegmentCount > 0 ->
                "Fitted ${updated.segments.size} segment(s) with 0 overlaps • ${updated.flaggedSegmentCount} flagged for manual review"
            else ->
                "Fitted ${updated.segments.size} segment(s) cleanly with 0 overlaps"
        }
    }

    fun applyManualSegmentTiming(
        segmentId: String,
        newAdjustedStartMs: Long,
        newAdjustedEndMs: Long,
        newGeneratedDurationMs: Long,
        newSpeedFactor: Float
    ): String? {
        val current = _audioSyncState.value
        return when (
            val res = AudioSynchronizationEngine.applyManualTimingAdjustment(
                segments = current.segments,
                segmentId = segmentId,
                newAdjustedStartMs = newAdjustedStartMs,
                newAdjustedEndMs = newAdjustedEndMs,
                newGeneratedDurationMs = newGeneratedDurationMs,
                newSpeedFactor = newSpeedFactor,
                config = current.fittingConfig
            )
        ) {
            is ManualTimingAdjustmentResult.Invalid -> res.message
            is ManualTimingAdjustmentResult.Valid -> {
                val segs = res.updatedSegments
                val filterGraph = AudioSynchronizationEngine.buildFfmpegAudioSyncFilterGraph(
                    segs,
                    current.mixSettings
                )
                _audioSyncState.update {
                    it.copy(
                        segments = segs,
                        alignedCount = segs.count { s -> s.syncStatus == SegmentSyncStatus.ALIGNED },
                        speedAdjustedCount = segs.count { s -> s.syncStatus == SegmentSyncStatus.SPEED_ADJUSTED },
                        pauseExtendedCount = segs.count { s -> s.syncStatus == SegmentSyncStatus.PAUSE_EXTENDED },
                        splitSegmentCount = segs.count { s -> s.isSplitChild },
                        flaggedSegmentCount = segs.count { s -> s.syncStatus == SegmentSyncStatus.FLAGGED_CANNOT_FIT },
                        pendingAudioCount = segs.count { s -> s.syncStatus == SegmentSyncStatus.PENDING_TTS_DURATION },
                        overlapCount = AudioSynchronizationEngine.countOverlaps(segs),
                        ffmpegFilterGraph = filterGraph,
                        hasUnsavedChanges = true,
                        syncErrorMessage = null
                    )
                }
                null
            }
        }
    }

    fun updateAudioMixSettings(transform: (AudioMixSettings) -> AudioMixSettings) {
        val current = _audioSyncState.value
        val nextMix = transform(current.mixSettings)
        val filterGraph = AudioSynchronizationEngine.buildFfmpegAudioSyncFilterGraph(
            current.segments,
            nextMix
        )
        _audioSyncState.update {
            it.copy(
                mixSettings = nextMix,
                ffmpegFilterGraph = filterGraph,
                hasUnsavedChanges = true
            )
        }
    }

    fun updateSyncFittingConfig(transform: (SyncFittingConfig) -> SyncFittingConfig) {
        val current = _audioSyncState.value
        val nextConfig = transform(current.fittingConfig)
        _audioSyncState.update { it.copy(fittingConfig = nextConfig) }
        recomputeSyncState(current.segments, markUnsaved = true)
    }

    fun updateLipSyncSettings(transform: (LipSyncSettings) -> LipSyncSettings) {
        _audioSyncState.update { current ->
            val next = transform(current.lipSyncSettings)
            val statusMsg = if (next.enabled && providerCatalog.value.providerStatus.lipSync != ProviderConnectionStatus.CONNECTED_CLOUD) {
                "Lip-sync enabled, but no cloud lip-sync provider is connected. Original video frames will be preserved untouched until a compatible lip-sync provider is configured."
            } else {
                null
            }
            current.copy(
                lipSyncSettings = next,
                lipSyncStatusMessage = statusMsg,
                hasUnsavedChanges = true
            )
        }
    }

    private fun recomputeSyncState(
        segments: List<DialogueSyncSegment>,
        markUnsaved: Boolean
    ) {
        val current = _audioSyncState.value
        val durationLimit = if (current.videoDurationMs > 0L) {
            current.videoDurationMs
        } else {
            AudioSynchronizationEngine.MAX_TIMELINE_MS
        }
        val computed = AudioSynchronizationEngine.synchronize(
            rawSegments = segments,
            mixSettings = current.mixSettings,
            config = current.fittingConfig,
            videoDurationMs = durationLimit
        )
        _audioSyncState.update {
            it.copy(
                segments = computed.segments,
                alignedCount = computed.alignedCount,
                speedAdjustedCount = computed.speedAdjustedCount,
                pauseExtendedCount = computed.pauseExtendedCount,
                splitSegmentCount = computed.splitSegmentCount,
                flaggedSegmentCount = computed.flaggedSegmentCount,
                pendingAudioCount = computed.pendingAudioCount,
                overlapCount = computed.overlapCount,
                ffmpegFilterGraph = computed.ffmpegFilterGraphSpec,
                syncErrorMessage = computed.validationError,
                hasUnsavedChanges = markUnsaved
            )
        }
    }

    fun saveAudioSyncMetadata() {
        val state = _audioSyncState.value
        val projectKey = state.projectKey.ifBlank { "studio_default" }
        _audioSyncState.update { it.copy(isSavingMetadata = true, savedStatusMessage = null) }
        viewModelScope.launch {
            val outcome = container.audioSyncRepository.saveSessionAndSyncCloud(
                projectKey = projectKey,
                episodeId = state.linkedEpisodeId,
                libraryVideoId = state.linkedLibraryVideoId,
                videoTitle = state.videoTitle,
                originalVideoUri = state.originalVideoUri.orEmpty(),
                dubbedVideoUri = state.dubbedVideoUri,
                videoDurationMs = state.videoDurationMs,
                mixSettings = state.mixSettings,
                fittingConfig = state.fittingConfig,
                lipSyncSettings = state.lipSyncSettings,
                segments = state.segments,
                ffmpegFilterGraph = state.ffmpegFilterGraph,
                lastSyncStage = state.currentJobStage.name,
                lastErrorMessage = state.syncErrorMessage,
                existingRemoteSyncSessionId = state.remoteSyncSessionId,
                existingRemoteRenderJobId = state.activeRenderJobId
            )
            _audioSyncState.update {
                it.copy(
                    isSavingMetadata = false,
                    hasUnsavedChanges = false,
                    remoteSyncSessionId = outcome.remoteSyncSessionId ?: it.remoteSyncSessionId,
                    savedStatusMessage = if (outcome.remoteSynced) {
                        "Synchronization & mix metadata saved locally and synced to backend."
                    } else {
                        outcome.remoteSyncMessage ?: "Synchronization metadata saved locally."
                    }
                )
            }
            _snackbarMessage.value = if (outcome.remoteSynced) {
                "Sync metadata saved & synced"
            } else {
                "Sync metadata saved persistently on device"
            }
        }
    }

    fun runBackendAudioSynchronization() {
        val state = _audioSyncState.value
        if (state.originalVideoUri.isNullOrBlank()) {
            _audioSyncState.update {
                it.copy(syncErrorMessage = "Import or select a video before running backend audio synchronization.")
            }
            return
        }
        val durationSec = (state.videoDurationMs / 1_000L).coerceAtLeast(1L)
        if (durationSec > BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS) {
            _audioSyncState.update {
                it.copy(syncErrorMessage = "Video exceeds maximum 21,600 seconds (6 hours) limit.")
            }
            return
        }
        _audioSyncState.update {
            it.copy(
                isSyncingBackend = true,
                currentJobStage = DubbingStatus.SYNCING,
                syncErrorMessage = null
            )
        }
        viewModelScope.launch {
            val result = container.audioSyncRepository.requestBackendAudioSync(
                assetId = state.projectKey.ifBlank { "studio_asset" },
                synthesizedTrackId = state.remoteSyncSessionId ?: "tts_track_pending",
                videoDurationSeconds = durationSec,
                mixSettings = state.mixSettings,
                fittingConfig = state.fittingConfig,
                lipSyncSettings = state.lipSyncSettings,
                segments = state.segments,
                ffmpegFilterGraph = state.ffmpegFilterGraph
            )
            when (result) {
                is BackendResult.Success -> {
                    val serverSegments = result.data.adjustedSegments.map { dto ->
                        DialogueSyncSegment(
                            segmentId = dto.segmentId,
                            index = dto.index,
                            originalStartMs = dto.originalStartMs,
                            originalEndMs = dto.originalEndMs,
                            generatedAudioDurationMs = dto.generatedAudioDurationMs,
                            adjustedStartMs = dto.adjustedStartMs,
                            adjustedEndMs = dto.adjustedEndMs,
                            appliedSpeedFactor = dto.appliedSpeedFactor,
                            speakerId = dto.speakerId,
                            speakerLabel = dto.speakerLabel,
                            characterId = dto.characterId?.toLongOrNull(),
                            characterName = dto.characterName,
                            originalText = dto.originalText,
                            translatedText = dto.translatedText,
                            syncStatus = runCatching { SegmentSyncStatus.valueOf(dto.syncStatus) }
                                .getOrDefault(SegmentSyncStatus.ALIGNED),
                            flagReason = dto.flagReason,
                            isSplitChild = dto.isSplitChild,
                            sceneBoundaryMs = dto.sceneBoundaryMs
                        )
                    }
                    _audioSyncState.update {
                        it.copy(
                            isSyncingBackend = false,
                            segments = if (serverSegments.isNotEmpty()) serverSegments else it.segments,
                            remoteSyncSessionId = result.data.syncedAudioTrackId,
                            ffmpegFilterGraph = result.data.ffmpegFilterGraph.ifBlank { it.ffmpegFilterGraph },
                            lipSyncStatusMessage = result.data.lipSyncStatusMessage ?: it.lipSyncStatusMessage,
                            syncErrorMessage = null,
                            savedStatusMessage = "Backend audio sync completed (track ${result.data.syncedAudioTrackId}, offset ${result.data.offsetCorrectionMs}ms)."
                        )
                    }
                    saveAudioSyncMetadata()
                }

                is BackendResult.NotConnected -> {
                    _audioSyncState.update {
                        it.copy(
                            isSyncingBackend = false,
                            currentJobStage = DubbingStatus.PENDING_BACKEND,
                            syncErrorMessage = "${result.title}: ${result.detail}"
                        )
                    }
                }

                is BackendResult.ValidationError -> {
                    _audioSyncState.update {
                        it.copy(
                            isSyncingBackend = false,
                            currentJobStage = DubbingStatus.FAILED,
                            syncErrorMessage = result.message
                        )
                    }
                }

                is BackendResult.Failure -> {
                    _audioSyncState.update {
                        it.copy(
                            isSyncingBackend = false,
                            currentJobStage = DubbingStatus.FAILED,
                            syncErrorMessage = "Audio Synchronization stage failed: ${result.message}"
                        )
                    }
                }
            }
        }
    }

    fun analyzeLipSyncSceneBoundaries() {
        val state = _audioSyncState.value
        val durationSec = (state.videoDurationMs / 1_000L).coerceAtLeast(1L)
        _audioSyncState.update { it.copy(isAnalyzingLipSync = true, lipSyncStatusMessage = null) }
        viewModelScope.launch {
            when (
                val res = container.audioSyncRepository.requestLipSyncAnalysis(
                    assetId = state.projectKey.ifBlank { "studio_asset" },
                    videoDurationSeconds = durationSec,
                    lipSyncSettings = state.lipSyncSettings,
                    segments = state.segments
                )
            ) {
                is BackendResult.Success -> {
                    val boundaries = res.data.sceneBoundaryTimestampsMs.sorted()
                    val annotated = state.segments.map { seg ->
                        val nextBoundary = boundaries.firstOrNull { it > seg.originalStartMs }
                        seg.copy(sceneBoundaryMs = nextBoundary)
                    }
                    recomputeSyncState(annotated, markUnsaved = true)
                    _audioSyncState.update {
                        it.copy(
                            isAnalyzingLipSync = false,
                            lipSyncStatusMessage = if (res.data.lipSyncSupported) {
                                "${res.data.providerName}: detected ${boundaries.size} scene boundaries."
                            } else {
                                res.data.message.ifBlank {
                                    "Lip-sync provider reported unsupported for this video; original video frames will be preserved."
                                }
                            }
                        )
                    }
                }

                is BackendResult.NotConnected -> {
                    _audioSyncState.update {
                        it.copy(
                            isAnalyzingLipSync = false,
                            lipSyncStatusMessage = "${res.title}: ${res.detail}"
                        )
                    }
                }

                is BackendResult.ValidationError -> {
                    _audioSyncState.update {
                        it.copy(isAnalyzingLipSync = false, lipSyncStatusMessage = res.message)
                    }
                }

                is BackendResult.Failure -> {
                    _audioSyncState.update {
                        it.copy(
                            isAnalyzingLipSync = false,
                            lipSyncStatusMessage = "Lip-sync analysis failed: ${res.message}. Original video preserved."
                        )
                    }
                }
            }
        }
    }

    fun renderSynchronizedVideoWithFfmpeg() {
        val state = _audioSyncState.value
        if (state.originalVideoUri.isNullOrBlank()) {
            _audioSyncState.update {
                it.copy(syncErrorMessage = "Select a video before starting FFmpeg final rendering.")
            }
            return
        }
        val currentSettings = settings.value
        val subState = _subtitleState.value
        _audioSyncState.update {
            it.copy(
                isRenderingFfmpeg = true,
                currentJobStage = DubbingStatus.RENDERING,
                syncErrorMessage = null,
                renderStatusMessage = "Submitting FFmpeg MP4 render job to backend..."
            )
        }
        viewModelScope.launch {
            val result = container.audioSyncRepository.requestFfmpegFinalRender(
                assetId = state.projectKey.ifBlank { "studio_asset" },
                syncedAudioTrackId = state.remoteSyncSessionId ?: "pending_synced_audio",
                sampleRateHz = currentSettings.audioSampleRateHz,
                bitrateKbps = currentSettings.audioBitrateKbps,
                subtitleTrackId = subState.transcriptId,
                subtitleRenderMode = subState.renderMode.name,
                syncSessionId = state.remoteSyncSessionId,
                mixSettings = state.mixSettings,
                lipSyncSettings = state.lipSyncSettings,
                ffmpegFilterGraph = state.ffmpegFilterGraph
            )
            when (result) {
                is BackendResult.Success -> {
                    val renderResp = result.data
                    val outputUrl = renderResp.outputStorageUrl ?: renderResp.outputDownloadUrl
                    _audioSyncState.update {
                        it.copy(
                            isRenderingFfmpeg = false,
                            activeRenderJobId = renderResp.renderJobId,
                            dubbedVideoUri = outputUrl ?: it.dubbedVideoUri,
                            currentJobStage = if (!outputUrl.isNullOrBlank()) {
                                DubbingStatus.COMPLETED
                            } else {
                                DubbingStatus.RENDERING
                            },
                            renderStatusMessage = "FFmpeg render job ${renderResp.renderJobId} (${renderResp.status}). Output asset: ${renderResp.outputAssetId}"
                        )
                    }
                    val renderNow = System.currentTimeMillis()
                    val dub = _dubbingState.value
                    container.uploadQueueRepository.recordProcessingJob(
                        com.example.data.local.ProcessingJobEntity(
                            jobId = renderResp.renderJobId,
                            libraryVideoId = state.linkedLibraryVideoId,
                            episodeId = state.linkedEpisodeId,
                            title = state.videoTitle.ifBlank { dub.importedVideo?.title ?: "FFmpeg Render Job" },
                            thumbnailPath = dub.importedVideo?.thumbnailPath,
                            sourceLanguageCode = if (dub.autoDetectSource) "auto" else dub.sourceLanguageCode,
                            targetLanguageCode = dub.targetLanguageCode,
                            durationSeconds = (state.videoDurationMs / 1000L).coerceAtLeast(0L),
                            stage = if (!outputUrl.isNullOrBlank()) "COMPLETED" else renderResp.status.ifBlank { "RENDERING" },
                            progressPercent = if (!outputUrl.isNullOrBlank()) 100 else 65,
                            errorMessage = null,
                            canRetry = false,
                            createdAt = renderNow,
                            updatedAt = renderNow
                        )
                    )
                    if (!outputUrl.isNullOrBlank()) {
                        val videoMeta = dub.importedVideo
                        if (videoMeta != null) {
                            container.libraryRepository.saveOrUpdateImportedVideo(
                                metadata = videoMeta,
                                sourceLanguageCode = if (dub.autoDetectSource) "auto" else dub.sourceLanguageCode,
                                autoDetectSource = dub.autoDetectSource,
                                targetLanguageCode = dub.targetLanguageCode,
                                voiceGender = dub.voiceGender.name,
                                selectedVoiceId = dub.selectedVoiceId,
                                status = DubbingStatus.COMPLETED
                            )
                        }
                    }
                    saveAudioSyncMetadata()
                }

                is BackendResult.NotConnected -> {
                    _audioSyncState.update {
                        it.copy(
                            isRenderingFfmpeg = false,
                            currentJobStage = DubbingStatus.PENDING_BACKEND,
                            syncErrorMessage = "${result.title}: ${result.detail}",
                            renderStatusMessage = "FFmpeg rendering backend not connected. No fake MP4 was generated."
                        )
                    }
                }

                is BackendResult.ValidationError -> {
                    _audioSyncState.update {
                        it.copy(
                            isRenderingFfmpeg = false,
                            currentJobStage = DubbingStatus.FAILED,
                            syncErrorMessage = result.message
                        )
                    }
                }

                is BackendResult.Failure -> {
                    _audioSyncState.update {
                        it.copy(
                            isRenderingFfmpeg = false,
                            currentJobStage = DubbingStatus.FAILED,
                            syncErrorMessage = "FFmpeg Video Rendering failed: ${result.message}"
                        )
                    }
                }
            }
        }
    }

    fun retryActiveSyncOrRenderJob() {
        val jobId = _audioSyncState.value.activeRenderJobId
        if (jobId.isNullOrBlank()) {
            renderSynchronizedVideoWithFfmpeg()
            return
        }
        viewModelScope.launch {
            when (val res = container.audioSyncRepository.retryJob(jobId, resumeFromLastCompletedStage = true)) {
                is BackendResult.Success -> {
                    _audioSyncState.update {
                        it.copy(
                            backendJobProgressPercent = res.data.progressPercent,
                            renderStatusMessage = "Resumed job ${res.data.jobId}: ${res.data.currentStage} (${res.data.progressPercent}%)",
                            syncErrorMessage = res.data.errorMessage
                        )
                    }
                }

                is BackendResult.NotConnected -> {
                    _audioSyncState.update { it.copy(syncErrorMessage = "${res.title}: ${res.detail}") }
                }

                is BackendResult.ValidationError -> {
                    _audioSyncState.update { it.copy(syncErrorMessage = res.message) }
                }

                is BackendResult.Failure -> {
                    _audioSyncState.update { it.copy(syncErrorMessage = "Retry failed: ${res.message}") }
                }
            }
        }
    }

    fun cancelActiveSyncOrRenderJob() {
        val jobId = _audioSyncState.value.activeRenderJobId
        if (jobId.isNullOrBlank()) {
            _snackbarMessage.value = "No active remote render job to cancel."
            return
        }
        viewModelScope.launch {
            when (val res = container.audioSyncRepository.cancelJob(jobId)) {
                is BackendResult.Success -> {
                    _audioSyncState.update {
                        it.copy(
                            isRenderingFfmpeg = false,
                            currentJobStage = DubbingStatus.CANCELLED,
                            renderStatusMessage = "Cancelled job ${res.data.jobId}. Completed outputs preserved."
                        )
                    }
                }

                is BackendResult.NotConnected -> {
                    _audioSyncState.update { it.copy(syncErrorMessage = "${res.title}: ${res.detail}") }
                }

                is BackendResult.ValidationError -> {
                    _audioSyncState.update { it.copy(syncErrorMessage = res.message) }
                }

                is BackendResult.Failure -> {
                    _audioSyncState.update { it.copy(syncErrorMessage = "Cancel failed: ${res.message}") }
                }
            }
        }
    }

    // --- Part 10: Advanced Streaming Video Player Actions ---

    fun openLibraryVideoInPlayer(video: LibraryVideoEntity) {
        val mediaKey = "library:${video.id}"
        val isVerifiedDubbed = com.example.data.library.LibraryPersistenceValidator.isVerifiedCompleted(video)
        val dubbedUri = if (isVerifiedDubbed) {
            video.remoteStorageUrl?.takeIf { it.isNotBlank() }
                ?: video.localExportedMp4Uri?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        val originalUri = video.localUri.takeIf { it.isNotBlank() }
            ?: video.remoteStorageUrl?.takeIf { it.isNotBlank() && !isVerifiedDubbed }
        val statusEnum = runCatching { DubbingStatus.valueOf(video.dubbingStatus) }
            .getOrDefault(DubbingStatus.LOCAL_IMPORTED)
        val initialVersion = if (isVerifiedDubbed && (!dubbedUri.isNullOrBlank() || !video.remoteAssetId.isNullOrBlank())) {
            PlayerAudioVersion.DUBBED
        } else {
            PlayerAudioVersion.ORIGINAL
        }

        _streamingPlayerState.value = StreamingPlayerWorkspaceState(
            mediaKey = mediaKey,
            libraryVideoId = video.id,
            title = video.title,
            subtitleLabel = "${StudioCatalog.findLanguageByCode(video.sourceLanguageCode).name} → ${StudioCatalog.findLanguageByCode(video.targetLanguageCode).name}",
            sourceLanguageCode = video.sourceLanguageCode,
            targetLanguageCode = video.targetLanguageCode,
            processingStatusLabel = statusEnum.label,
            durationSeconds = video.durationSeconds,
            originalSourceUri = originalUri,
            dubbedSourceUri = dubbedUri,
            originalRemoteAssetId = if (!isVerifiedDubbed) video.remoteAssetId else null,
            dubbedRemoteAssetId = if (isVerifiedDubbed) video.remoteAssetId else null,
            activeVersion = initialVersion,
            isResolvingStream = true
        )

        viewModelScope.launch {
            val saved = container.streamingPlaybackRepository.getSavedProgress(mediaKey)
            val savedMode = saved?.subtitleDisplayMode?.let { raw ->
                runCatching { SubtitleDisplayMode.valueOf(raw) }.getOrNull()
            } ?: SubtitleDisplayMode.NO_SUBTITLES
            val savedSpeed = saved?.playbackSpeed?.let { StreamingPlayerEngine.normalizeSpeed(it) } ?: 1.0f

            // If subtitles currently exist in workspace for this same URI, surface them without faking data
            val matchingCues = if (
                _subtitleState.value.cues.isNotEmpty() &&
                (_subtitleState.value.previewVideoUri == originalUri || _subtitleState.value.previewVideoUri == dubbedUri)
            ) {
                _subtitleState.value.cues
            } else {
                emptyList()
            }

            _streamingPlayerState.update {
                it.copy(
                    resumePositionMs = saved?.positionMs ?: 0L,
                    currentPositionMs = saved?.positionMs ?: 0L,
                    playbackSpeed = savedSpeed,
                    subtitleCues = matchingCues,
                    subtitleDisplayMode = if (matchingCues.isNotEmpty()) {
                        savedMode.takeIf { m -> m != SubtitleDisplayMode.NO_SUBTITLES } ?: SubtitleDisplayMode.BOTH_LANGUAGES
                    } else {
                        SubtitleDisplayMode.NO_SUBTITLES
                    },
                    subtitleAppearance = _subtitleState.value.appearance
                )
            }
            resolveActivePlayerStream()
        }
    }

    fun openEpisodeInPlayer(
        episode: EpisodeEntity,
        series: SeriesEntity?,
        startWithDubbed: Boolean
    ) {
        val mediaKey = "episode:${episode.id}"
        val originalSource = SeriesValidationEngine.resolvePlayableOriginalSource(episode)
        val dubbedSource = SeriesValidationEngine.resolvePlayableDubbedSource(episode)
        val hasDubbed = !dubbedSource.isNullOrBlank() || !episode.dubbedRemoteAssetId.isNullOrBlank()
        val initialVersion = if (startWithDubbed && hasDubbed) {
            PlayerAudioVersion.DUBBED
        } else {
            PlayerAudioVersion.ORIGINAL
        }
        val statusEnum = runCatching { DubbingStatus.valueOf(episode.dubbingStatus) }
            .getOrDefault(DubbingStatus.LOCAL_IMPORTED)
        val seriesPrefix = series?.title?.takeIf { it.isNotBlank() }?.let { "$it • " }.orEmpty()

        _streamingPlayerState.value = StreamingPlayerWorkspaceState(
            mediaKey = mediaKey,
            episodeId = episode.id,
            seriesId = series?.id,
            title = "EP ${episode.episodeNumber} — ${episode.title}",
            subtitleLabel = "$seriesPrefix${StudioCatalog.findLanguageByCode(episode.sourceLanguageCode).name} → ${StudioCatalog.findLanguageByCode(episode.targetLanguageCode).name}",
            sourceLanguageCode = episode.sourceLanguageCode,
            targetLanguageCode = episode.targetLanguageCode,
            processingStatusLabel = statusEnum.label,
            durationSeconds = episode.durationSeconds,
            originalSourceUri = originalSource,
            dubbedSourceUri = dubbedSource,
            originalRemoteAssetId = episode.originalRemoteAssetId,
            dubbedRemoteAssetId = episode.dubbedRemoteAssetId,
            activeVersion = initialVersion,
            isResolvingStream = true
        )

        viewModelScope.launch {
            val saved = container.streamingPlaybackRepository.getSavedProgress(mediaKey)
            val (savedTrack, savedCues) = container.subtitleRepository.loadEpisodeSubtitles(episode.id)
            val restoredAppearance = if (savedTrack != null) {
                SubtitleAppearanceSettings(
                    fontSizeSp = savedTrack.fontSizeSp.coerceIn(12f, 32f),
                    fontStyle = runCatching { SubtitleFontStyle.valueOf(savedTrack.fontStyle) }
                        .getOrDefault(SubtitleFontStyle.BOLD_CINEMA),
                    textColorArgb = savedTrack.textColorArgb,
                    backgroundOpacity = savedTrack.backgroundOpacity.coerceIn(0f, 1f),
                    position = runCatching { SubtitlePosition.valueOf(savedTrack.position) }
                        .getOrDefault(SubtitlePosition.BOTTOM),
                    alignment = runCatching { SubtitleAlignment.valueOf(savedTrack.alignment) }
                        .getOrDefault(SubtitleAlignment.CENTER)
                )
            } else {
                _subtitleState.value.appearance
            }
            val restoredSubMode = saved?.subtitleDisplayMode?.let { raw ->
                runCatching { SubtitleDisplayMode.valueOf(raw) }.getOrNull()
            } ?: savedTrack?.displayMode?.let { raw ->
                runCatching { SubtitleDisplayMode.valueOf(raw) }.getOrNull()
            } ?: if (savedCues.isNotEmpty()) SubtitleDisplayMode.BOTH_LANGUAGES else SubtitleDisplayMode.NO_SUBTITLES

            _streamingPlayerState.update {
                it.copy(
                    resumePositionMs = saved?.positionMs ?: 0L,
                    currentPositionMs = saved?.positionMs ?: 0L,
                    playbackSpeed = saved?.playbackSpeed?.let { s -> StreamingPlayerEngine.normalizeSpeed(s) } ?: 1.0f,
                    subtitleCues = savedCues,
                    subtitleDisplayMode = if (savedCues.isNotEmpty()) restoredSubMode else SubtitleDisplayMode.NO_SUBTITLES,
                    subtitleAppearance = restoredAppearance
                )
            }
            resolveActivePlayerStream()
        }
    }

    fun switchPlayerAudioVersion(version: PlayerAudioVersion) {
        val current = _streamingPlayerState.value
        if (version == PlayerAudioVersion.DUBBED && !current.hasDubbedVideo) {
            _snackbarMessage.value = "Dubbed video is not rendered yet. Run Start Dubbing on the connected backend first."
            return
        }
        if (version == PlayerAudioVersion.COMPARE_AB && (!current.hasOriginalVideo || !current.hasDubbedVideo)) {
            _snackbarMessage.value = "Compare A/B requires both Original and completed Dubbed videos."
            return
        }
        val preservePos = current.currentPositionMs
        _streamingPlayerState.update {
            it.copy(
                activeVersion = version,
                compareShowingDubbed = if (version == PlayerAudioVersion.COMPARE_AB) !it.compareShowingDubbed else false,
                resumePositionMs = preservePos,
                embeddedAudioTracks = emptyList(),
                selectedEmbeddedAudioTrackIndex = null,
                isResolvingStream = true
            )
        }
        viewModelScope.launch {
            resolveActivePlayerStream()
        }
    }

    fun toggleCompareAbVersion(showDubbed: Boolean) {
        val current = _streamingPlayerState.value
        if (showDubbed && !current.hasDubbedVideo) {
            _snackbarMessage.value = "Dubbed version is not available yet."
            return
        }
        if (!showDubbed && !current.hasOriginalVideo) {
            _snackbarMessage.value = "Original version is not available."
            return
        }
        val preservePos = current.currentPositionMs
        _streamingPlayerState.update {
            it.copy(
                activeVersion = PlayerAudioVersion.COMPARE_AB,
                compareShowingDubbed = showDubbed,
                resumePositionMs = preservePos,
                isResolvingStream = true
            )
        }
        viewModelScope.launch {
            resolveActivePlayerStream()
        }
    }

    fun retryPlayerStreamResolution() {
        _streamingPlayerState.update { it.copy(isResolvingStream = true) }
        viewModelScope.launch {
            resolveActivePlayerStream()
        }
    }

    private suspend fun resolveActivePlayerStream() {
        val st = _streamingPlayerState.value
        val useDubbed = st.isCurrentlyPlayingDubbed
        val directUri = if (useDubbed) st.dubbedSourceUri else st.originalSourceUri
        val assetId = if (useDubbed) st.dubbedRemoteAssetId else st.originalRemoteAssetId

        val resolved = container.streamingPlaybackRepository.resolveStreamAccess(
            directSourceUri = directUri,
            remoteAssetId = assetId
        )
        _streamingPlayerState.update {
            it.copy(
                resolvedStreamUrl = resolved.streamUrl,
                authHeaders = resolved.authHeaders,
                rangeSupport = resolved.rangeSupport,
                remoteAudioTracks = resolved.remoteAudioTracks,
                remoteSubtitleTracks = resolved.remoteSubtitleTracks,
                streamStatusNotice = resolved.statusNotice,
                isResolvingStream = false
            )
        }
    }

    fun setPlayerPlaybackSpeed(speed: Float) {
        val normalized = StreamingPlayerEngine.normalizeSpeed(speed)
        _streamingPlayerState.update { it.copy(playbackSpeed = normalized) }
    }

    fun onEmbeddedAudioTracksDiscovered(tracks: List<EmbeddedAudioTrackOption>) {
        _streamingPlayerState.update { current ->
            val selected = current.selectedEmbeddedAudioTrackIndex?.takeIf { idx ->
                tracks.any { it.trackIndex == idx }
            } ?: tracks.firstOrNull()?.trackIndex
            current.copy(
                embeddedAudioTracks = tracks,
                selectedEmbeddedAudioTrackIndex = selected
            )
        }
    }

    fun selectPlayerEmbeddedAudioTrack(trackIndex: Int) {
        _streamingPlayerState.update { it.copy(selectedEmbeddedAudioTrackIndex = trackIndex) }
    }

    fun onPlayerProgressUpdated(positionMs: Long, durationMs: Long) {
        val st = _streamingPlayerState.value
        if (st.mediaKey.isBlank()) return
        val effectiveDurationSec = if (durationMs > 0L) durationMs / 1000L else st.durationSeconds
        _streamingPlayerState.update {
            it.copy(
                currentPositionMs = positionMs,
                durationSeconds = effectiveDurationSec
            )
        }
        viewModelScope.launch {
            container.streamingPlaybackRepository.saveRealPlaybackProgress(
                mediaKey = st.mediaKey,
                libraryVideoId = st.libraryVideoId,
                episodeId = st.episodeId,
                remoteAssetId = if (st.isCurrentlyPlayingDubbed) st.dubbedRemoteAssetId else st.originalRemoteAssetId,
                positionMs = positionMs,
                durationMs = durationMs,
                audioVersion = st.activeVersion.name,
                playbackSpeed = st.playbackSpeed,
                subtitleDisplayMode = st.subtitleDisplayMode.name
            )
        }
    }

    fun setPlayerSubtitleDisplayMode(mode: SubtitleDisplayMode) {
        _streamingPlayerState.update { it.copy(subtitleDisplayMode = mode) }
    }

    fun updatePlayerSubtitleAppearance(transform: (SubtitleAppearanceSettings) -> SubtitleAppearanceSettings) {
        _streamingPlayerState.update { it.copy(subtitleAppearance = transform(it.subtitleAppearance)) }
    }

    fun downloadActivePlayerVideo() {
        val st = _streamingPlayerState.value
        val libId = st.libraryVideoId
        if (libId != null) {
            val video = libraryVideos.value.firstOrNull { it.id == libId }
            if (video != null) {
                requestVideoDownload(video)
                return
            }
        }
        val epId = st.episodeId
        if (epId != null) {
            val episode = seriesList.value
                .flatMap { it.seasons }
                .flatMap { it.episodes }
                .firstOrNull { it.id == epId }
            if (episode != null) {
                downloadDubbedEpisode(episode)
                return
            }
        }
        _snackbarMessage.value = "No downloadable completed video record is linked to this player session."
    }

    // --- Part 11: Large Video Upload Manager & Resumable Processing Queue Actions ---

    fun enqueueVideoToUploadManager(uri: Uri) {
        viewModelScope.launch {
            val currentSettings = settings.value
            when (val res = container.uploadQueueRepository.enqueueVideo(uri, currentSettings.resumableChunkSizeMb)) {
                is EnqueueUploadResult.Created -> {
                    _snackbarMessage.value =
                        "Queued \"${res.session.fileName}\" (${res.session.totalChunks} chunks). Starting resumable upload..."
                    startOrResumeUploadSession(res.session.sessionId)
                }

                is EnqueueUploadResult.DuplicateActive -> {
                    _snackbarMessage.value =
                        "\"${res.existing.fileName}\" is already in the upload queue (Session ${res.existing.sessionId})."
                }

                is EnqueueUploadResult.Rejected -> {
                    _snackbarMessage.value = res.reason
                }
            }
        }
    }

    fun startOrResumeUploadSession(sessionId: String) {
        viewModelScope.launch {
            val currentSettings = settings.value
            val updated = container.uploadQueueRepository.runOrResumeSession(
                sessionId = sessionId,
                wifiOnly = currentSettings.wifiOnlyUpload,
                autoRetryChunks = currentSettings.autoRetryFailedChunks
            )
            if (updated != null && !updated.errorMessage.isNullOrBlank()) {
                _snackbarMessage.value = updated.errorMessage
            } else if (updated != null && updated.status == "COMPLETED") {
                _snackbarMessage.value = "Upload verified & completed: ${updated.fileName}"
            }
        }
    }

    fun pauseUploadSession(sessionId: String) {
        viewModelScope.launch {
            container.uploadQueueRepository.requestPause(sessionId)
            _snackbarMessage.value = "Upload paused. Confirmed chunks preserved."
        }
    }

    fun cancelUploadSession(sessionId: String) {
        viewModelScope.launch {
            val detail = container.uploadQueueRepository.cancelAndAbort(sessionId)
            _snackbarMessage.value = detail
        }
    }

    fun removeUploadSessionRecord(sessionId: String) {
        viewModelScope.launch {
            container.uploadQueueRepository.removeSessionRecord(sessionId)
            _snackbarMessage.value = "Removed upload record from queue."
        }
    }

    fun refreshProcessingQueue() {
        if (_isSyncingProcessingQueue.value) return
        viewModelScope.launch {
            _isSyncingProcessingQueue.value = true
            when (val res = container.uploadQueueRepository.syncProcessingJobsFromBackend()) {
                is BackendResult.Success -> {
                    _snackbarMessage.value = "Synced ${res.data} processing job(s) from backend."
                }
                is BackendResult.NotConnected -> {
                    _snackbarMessage.value = "${res.title}: Local queue records remain preserved."
                }
                is BackendResult.ValidationError -> {
                    _snackbarMessage.value = res.message
                }
                is BackendResult.Failure -> {
                    _snackbarMessage.value = "Queue sync failed: ${res.message}"
                }
            }
            _isSyncingProcessingQueue.value = false
        }
    }

    fun retryQueuedProcessingJob(jobId: String) {
        viewModelScope.launch {
            when (val res = container.uploadQueueRepository.retryProcessingJob(jobId)) {
                is BackendResult.Success -> _snackbarMessage.value = "Retrying job $jobId from last completed stage."
                is BackendResult.NotConnected -> _backendAlert.value = BackendAlertInfo(
                    title = res.title,
                    message = res.detail,
                    capability = res.capability
                )
                is BackendResult.ValidationError -> _snackbarMessage.value = res.message
                is BackendResult.Failure -> _snackbarMessage.value = "Retry failed: ${res.message}"
            }
        }
    }

    fun cancelQueuedProcessingJob(jobId: String) {
        viewModelScope.launch {
            when (val res = container.uploadQueueRepository.cancelProcessingJob(jobId)) {
                is BackendResult.Success -> _snackbarMessage.value = "Cancelled job $jobId."
                is BackendResult.NotConnected -> _backendAlert.value = BackendAlertInfo(
                    title = res.title,
                    message = res.detail,
                    capability = res.capability
                )
                is BackendResult.ValidationError -> _snackbarMessage.value = res.message
                is BackendResult.Failure -> _snackbarMessage.value = "Cancel failed: ${res.message}"
            }
        }
    }

    // --- Settings Actions ---

    fun updateMaxDurationSeconds(seconds: Long) {
        viewModelScope.launch { container.settingsRepository.setMaxVideoDurationSeconds(seconds) }
    }

    fun updateChunkSizeMb(chunkMb: Int) {
        viewModelScope.launch {
            container.settingsRepository.setChunkSizeMb(chunkMb)
            val currentVideo = _dubbingState.value.importedVideo
            if (currentVideo != null) {
                val updatedPlan = container.resumableUploadManager.buildUploadPlan(currentVideo, chunkMb).fold(
                    onSuccess = { UploadPreparationState.PlanReady(it) },
                    onFailure = { ex ->
                        UploadPreparationState.Failed(
                            error = UploadError.InvalidMedia(ex.message ?: "Invalid chunk plan")
                        )
                    }
                )
                _dubbingState.update { it.copy(uploadState = updatedPlan) }
            }
        }
    }

    fun updateWifiOnlyUpload(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setWifiOnlyUpload(enabled) }
    }

    fun updateAutoRetryChunks(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setAutoRetryChunks(enabled) }
    }

    fun updateDefaultSourceLanguage(code: String) {
        viewModelScope.launch { container.settingsRepository.setDefaultSourceLanguage(code) }
    }

    fun updateDefaultTargetLanguage(code: String) {
        viewModelScope.launch { container.settingsRepository.setDefaultTargetLanguage(code) }
    }

    fun updateAudioSampleRate(rateHz: Int) {
        viewModelScope.launch { container.settingsRepository.setAudioSampleRate(rateHz) }
    }

    fun updateAudioBitrate(kbps: Int) {
        viewModelScope.launch { container.settingsRepository.setAudioBitrate(kbps) }
    }

    fun updatePreserveBgmSetting(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setPreserveOriginalBgm(enabled) }
    }

    fun updateLocalCacheLimitGb(gb: Int) {
        viewModelScope.launch { container.settingsRepository.setLocalCacheLimitGb(gb) }
    }

    fun updateKeepOriginalVideoCopy(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setKeepOriginalVideoCopy(enabled) }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            _cacheSizeBytes.value = container.settingsRepository.getCacheSizeBytes()
        }
    }

    fun clearLocalThumbnailCache() {
        viewModelScope.launch {
            val freed = container.settingsRepository.clearCache()
            refreshCacheSize()
            _snackbarMessage.value = "Cleared ${formatFileSize(freed)} of cached video thumbnails"
        }
    }

    override fun onCleared() {
        container.deviceTtsVoiceProvider.stopPreview()
        super.onCleared()
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StudioViewModel(container) as T
        }
    }
}
