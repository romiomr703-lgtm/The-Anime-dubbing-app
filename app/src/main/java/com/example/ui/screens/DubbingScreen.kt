package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import coil.compose.AsyncImage
import com.example.R
import com.example.backend.upload.UploadPreparationState
import com.example.data.local.CharacterVoiceProfileEntity
import com.example.data.local.SeriesWithSeasons
import com.example.data.model.StudioCatalog
import com.example.data.model.SubtitlePreference
import com.example.data.model.VoiceGender
import com.example.data.model.VoiceStyle
import com.example.data.repository.UniversalProviderCatalog
import com.example.data.voices.ReferenceEpisodeOption
import com.example.ui.components.BackendNoticeBanner
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.PremiumStudioCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioSectionHeader
import com.example.ui.components.StudioVideoPlayer
import com.example.ui.components.formatDurationSeconds
import com.example.ui.components.formatFileSize
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyCardElevated
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusReady
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DubbingWorkspaceState
import com.example.ui.viewmodel.EpisodeVoiceMatchingState
import java.io.File
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DubbingScreen(
    state: DubbingWorkspaceState,
    episodeVoiceMatchingState: EpisodeVoiceMatchingState,
    providerCatalog: UniversalProviderCatalog,
    seriesList: List<SeriesWithSeasons>,
    voiceProfiles: List<CharacterVoiceProfileEntity>,
    maxDurationSeconds: Long,
    onImportVideo: (Uri) -> Unit,
    onRefreshProviders: () -> Unit,
    onDetectSourceLanguage: () -> Unit,
    onAutoDetectChange: (Boolean) -> Unit,
    onSourceLanguageChange: (String) -> Unit,
    onTargetLanguageChange: (String) -> Unit,
    onSwapLanguages: () -> Unit,
    onVoiceGenderFilterChange: (VoiceGender?) -> Unit,
    onVoiceSelected: (String) -> Unit,
    onPreviewVoice: (String) -> Unit,
    onApplyCharacterProfile: (CharacterVoiceProfileEntity) -> Unit,
    onToggleEpisodeVoiceMatching: (Boolean) -> Unit,
    onSelectReferenceEpisode: (ReferenceEpisodeOption) -> Unit,
    onDetectEpisodeSpeakers: () -> Unit,
    onAddManualSpeaker: (String) -> Unit,
    onRemoveEpisodeSpeaker: (String) -> Unit,
    onAssignCharacterToEpisodeSpeaker: (speakerId: String, profile: CharacterVoiceProfileEntity?) -> Unit,
    onCreateCharacterProfileFromDubbing: (
        id: Long,
        remoteProfileId: String?,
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
    ) -> Unit,
    onPreviewCharacterVoice: (voiceId: String, languageCode: String, pitch: Float, speed: Float) -> Unit,
    onToggleReferenceAudio: (Boolean) -> Unit,
    onSelectReferenceAudioSample: (String?) -> Unit,
    onReferenceAudioRightsChanged: (Boolean) -> Unit,
    onConfirmEpisodeVoiceAssignments: () -> Unit,
    onPitchChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onStyleChange: (VoiceStyle) -> Unit,
    onOriginalAudioVolumeChange: (Float) -> Unit,
    onDubbedAudioVolumeChange: (Float) -> Unit,
    onSubtitlePreferenceChange: (SubtitlePreference) -> Unit,
    onPreserveBgmChange: (Boolean) -> Unit,
    onSaveDubbingPreferences: () -> Unit,
    onPrepareResumableUpload: () -> Unit,
    onStartDubbing: () -> Unit,
    onOpenSyncPreview: () -> Unit = {},
    onOpenSubtitleStudio: () -> Unit = {},
    onOpenUploadManager: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showSourcePicker by remember { mutableStateOf(false) }
    var showTargetPicker by remember { mutableStateOf(false) }

    // 1. Native Android Photo Picker for Gallery / Photos (zero storage permission required)
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportVideo(uri)
        }
    }

    // 2. Storage Access Framework picker for device video files & persistable content URIs
    val videoFileBrowserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportVideo(uri)
        }
    }

    val launchVideoPicker = {
        videoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
        )
    }

    val launchFileBrowser = {
        videoFileBrowserLauncher.launch(
            arrayOf(
                "video/mp4",
                "video/x-matroska",
                "video/webm",
                "video/quicktime",
                "video/3gpp",
                "video/*"
            )
        )
    }

    val sourceLanguage = remember(state.sourceLanguageCode, providerCatalog.availableSourceLanguages) {
        providerCatalog.availableSourceLanguages.firstOrNull {
            it.code.equals(state.sourceLanguageCode, ignoreCase = true)
        } ?: StudioCatalog.findLanguageByCode(state.sourceLanguageCode)
    }
    val availableTargetLanguages = providerCatalog.availableTargetLanguages
    val targetLanguageOption = remember(state.targetLanguageCode, availableTargetLanguages) {
        availableTargetLanguages.firstOrNull {
            it.code.equals(state.targetLanguageCode, ignoreCase = true)
        }
    }
    val voicesForTarget = remember(state.targetLanguageCode, providerCatalog.availableVoices) {
        providerCatalog.availableVoices.filter {
            it.languageCode.equals(state.targetLanguageCode, ignoreCase = true)
        }
    }
    val activeVoice = remember(state.selectedVoiceId, voicesForTarget) {
        voicesForTarget.firstOrNull { it.id == state.selectedVoiceId }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        StudioSectionHeader(
            title = "AI Video Dubbing",
            subtitle = "Universal any-to-any dubbing • Max ${formatDurationSeconds(maxDurationSeconds)} (${maxDurationSeconds}s)",
            trailing = {
                OutlinedButton(
                    onClick = launchVideoPicker,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("dubbing_add_video_top_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VideoCall,
                        contentDescription = null,
                        tint = GlowCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (state.importedVideo == null) {
                            stringResource(R.string.dubbing_add_video)
                        } else {
                            stringResource(R.string.dubbing_change_video)
                        },
                        color = GlowCyan
                    )
                }
            }
        )

        PipelineReadinessStrip(
            providerStatus = providerCatalog.providerStatus,
            isRefreshing = providerCatalog.isRefreshing,
            onRefreshProviders = onRefreshProviders
        )

        AnimatedVisibility(visible = state.durationErrorMessage != null) {
            ErrorBanner(message = state.durationErrorMessage.orEmpty())
        }

        AnimatedVisibility(
            visible = state.validationErrorMessage != null &&
                state.validationErrorMessage != state.durationErrorMessage
        ) {
            ErrorBanner(message = state.validationErrorMessage.orEmpty())
        }

        // Video Import / Preview Player Section (Preserved from Part 1)
        if (state.isInspectingVideo) {
            PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        color = ElectricCyan,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Inspecting video metadata & extracting thumbnail...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        } else if (state.importedVideo == null) {
            PremiumStudioCard(
                highlighted = true,
                contentPadding = PaddingValues(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(ElectricViolet.copy(alpha = 0.18f), RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VideoCall,
                            contentDescription = null,
                            tint = GlowCyan,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Text(
                        text = "Import Source Video",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "Select a video from your device to preview original audio, validate duration (up to 6 hours), and configure AI dubbing parameters.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    GradientPrimaryButton(
                        text = stringResource(R.string.dubbing_add_video) + " (Gallery / Photos)",
                        icon = Icons.Rounded.VideoCall,
                        onClick = launchVideoPicker,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dubbing_add_video_button")
                    )
                    OutlinedButton(
                        onClick = launchFileBrowser,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NavyBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("dubbing_browse_files_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = GlowCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Browse Device Video Files", color = TextPrimary)
                    }
                }
            }
        } else {
            val video = state.importedVideo
            StudioVideoPlayer(
                videoUriString = video.uri,
                videoTitle = video.title,
                modifier = Modifier.fillMaxWidth()
            )

            // Selected Video Metadata Card (Thumbnail + Name + File Size + Duration + Audio Track)
            PremiumStudioCard(
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dubbing_selected_video_metadata_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(104.dp)
                            .height(74.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianBlack),
                        contentAlignment = Alignment.Center
                    ) {
                        val thumbFile = video.thumbnailPath?.let { File(it) }
                        if (thumbFile != null && thumbFile.exists()) {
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
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill(
                                text = "DURATION ${formatDurationSeconds(video.durationSeconds)}",
                                accentColor = GlowCyan
                            )
                            StatusPill(
                                text = formatFileSize(video.fileSizeBytes),
                                accentColor = ElectricViolet
                            )
                            if (video.width > 0 && video.height > 0) {
                                StatusPill(
                                    text = "${video.width}×${video.height}",
                                    accentColor = TextSecondary
                                )
                            }
                            StatusPill(
                                text = if (video.hasAudioTrack) "AUDIO TRACK OK" else "NO AUDIO TRACK",
                                accentColor = if (video.hasAudioTrack) StatusReady else StatusWarning
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = launchVideoPicker,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("dubbing_replace_gallery_button")
                    ) {
                        Text("Gallery", color = GlowCyan)
                    }
                    OutlinedButton(
                        onClick = launchFileBrowser,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NavyBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("dubbing_replace_files_button")
                    ) {
                        Text("Browse Files", color = TextPrimary)
                    }
                }
            }

            // Large-Video Resumable Chunk Upload Preparation Card (Preserved from Part 1 + linked to Part 11 Upload Manager)
            ResumableUploadPreparationCard(
                uploadState = state.uploadState,
                onUploadClick = onPrepareResumableUpload,
                onOpenUploadManager = onOpenUploadManager
            )
        }

        // Source & Target Language Card (Part 2)
        PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = GlowCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Source & Target Languages",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
                StatusPill(
                    text = "${availableTargetLanguages.size} SUPPORTED",
                    accentColor = if (availableTargetLanguages.isNotEmpty()) GlowCyan else StatusWarning
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Auto Detect Language Toggle
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = NavyCardElevated,
                border = BorderStroke(1.dp, NavyBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dubbing_auto_detect),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "Analyze video audio track and auto-detect spoken language via STT",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = state.autoDetectSource,
                        onCheckedChange = onAutoDetectChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TextPrimary,
                            checkedTrackColor = ElectricViolet
                        ),
                        modifier = Modifier.testTag("dubbing_auto_detect_switch")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LanguageSelectorTile(
                    label = "SOURCE LANGUAGE",
                    value = if (state.autoDetectSource) "Auto Detect" else sourceLanguage.name,
                    subValue = if (state.autoDetectSource) "Tap to choose manually" else sourceLanguage.nativeName,
                    enabled = true,
                    onClick = { showSourcePicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dubbing_source_language_button")
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NavyCardElevated,
                    border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.55f))
                ) {
                    IconButton(
                        onClick = onSwapLanguages,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("dubbing_swap_languages_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "Swap source and target languages",
                            tint = GlowCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                LanguageSelectorTile(
                    label = "TARGET LANGUAGE",
                    value = targetLanguageOption?.name ?: "No Supported TTS",
                    subValue = targetLanguageOption?.let { "${it.nativeName} • Connected" }
                        ?: "Connect TTS provider",
                    enabled = true,
                    onClick = { showTargetPicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dubbing_target_language_button")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            DetectedLanguageStatusPanel(
                detectedState = state.detectedLanguageState,
                hasVideo = state.importedVideo != null,
                onDetectClick = onDetectSourceLanguage
            )
        }

        // Part 6: Episode Voice Matching ("Use Previous Episode Voice Profiles")
        EpisodeVoiceMatchingCard(
            state = episodeVoiceMatchingState,
            currentEpisodeId = state.linkedEpisodeId,
            currentSeriesId = state.linkedSeriesId,
            targetLanguageCode = state.targetLanguageCode,
            seriesList = seriesList,
            voiceProfiles = voiceProfiles,
            providerCatalog = providerCatalog,
            hasVideoLoaded = state.importedVideo != null,
            onToggleEnabled = onToggleEpisodeVoiceMatching,
            onSelectReferenceEpisode = onSelectReferenceEpisode,
            onDetectSpeakers = onDetectEpisodeSpeakers,
            onAddManualSpeaker = onAddManualSpeaker,
            onRemoveSpeaker = onRemoveEpisodeSpeaker,
            onAssignCharacterToSpeaker = onAssignCharacterToEpisodeSpeaker,
            onCreateCharacterProfile = onCreateCharacterProfileFromDubbing,
            onPreviewCharacterVoice = onPreviewCharacterVoice,
            onToggleReferenceAudio = onToggleReferenceAudio,
            onSelectReferenceAudioSample = onSelectReferenceAudioSample,
            onReferenceAudioRightsChanged = onReferenceAudioRightsChanged,
            onConfirmAssignments = onConfirmEpisodeVoiceAssignments
        )

        // Character Voice Profile Quick Apply & Series Cast Reuse (Part 5)
        if (voiceProfiles.isNotEmpty()) {
            val seriesProfiles = remember(voiceProfiles, state.linkedSeriesId) {
                val sid = state.linkedSeriesId
                if (sid != null) {
                    val linked = voiceProfiles.filter { it.seriesId == sid }
                    val others = voiceProfiles.filter { it.seriesId != sid }
                    linked + others
                } else {
                    voiceProfiles
                }
            }
            PremiumStudioCard(
                highlighted = state.linkedSeriesId != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = null,
                            tint = NeonViolet,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (!state.linkedSeriesTitle.isNullOrBlank()) {
                                "Series Cast • ${state.linkedSeriesTitle}"
                            } else {
                                "Saved Character Voice Profiles"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (state.speakerAssignments.isNotEmpty()) {
                        StatusPill(
                            text = "${state.speakerAssignments.size} SPEAKER(S) MAPPED",
                            accentColor = ElectricCyan
                        )
                    }
                }
                if (state.linkedSeriesId != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Reusing locked character Voice IDs across all episodes of this series.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(seriesProfiles, key = { it.id }) { profile ->
                        val selected = state.appliedCharacterProfileId == profile.id
                        val speakerSuffix = profile.assignedSpeakerLabel
                            .takeIf { it.isNotBlank() }
                            ?.let { " • $it" }
                            .orEmpty()
                        FilterChip(
                            selected = selected,
                            onClick = { onApplyCharacterProfile(profile) },
                            label = {
                                Text(
                                    "${profile.characterName}$speakerSuffix (${profile.languageCode.uppercase()})"
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricViolet.copy(alpha = 0.25f),
                                selectedLabelColor = TextPrimary
                            ),
                            modifier = Modifier.testTag("apply_profile_chip_${profile.id}")
                        )
                    }
                }
            }
        }

        // Connected TTS Voice Selection & Live Preview Card (Part 2)
        ConnectedVoiceSelectionCard(
            targetLanguageName = targetLanguageOption?.name ?: StudioCatalog.findLanguageByCode(state.targetLanguageCode).name,
            catalog = providerCatalog,
            voicesForTarget = voicesForTarget,
            selectedGenderFilter = state.voiceGenderFilter,
            selectedVoiceId = state.selectedVoiceId,
            onGenderFilterChange = onVoiceGenderFilterChange,
            onVoiceSelected = onVoiceSelected,
            onPreviewVoice = onPreviewVoice
        )

        // Voice & Audio Speed Tuning Card (Pitch, Audio/Voice Speed, Style where supported)
        PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = GlowCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Audio Speed, Pitch & Voice Style",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            val supportsPitch = activeVoice?.supportsPitch ?: true
            val supportsSpeed = activeVoice?.supportsSpeed ?: true
            val supportsStyle = activeVoice?.supportsStyle ?: false

            // Audio / Voice Speed Slider + Quick Presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Audio & Voice Speed", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(
                    text = String.format(Locale.US, "%.2fx", state.speed),
                    style = MaterialTheme.typography.labelMedium,
                    color = GlowCyan
                )
            }
            Slider(
                value = state.speed,
                onValueChange = onSpeedChange,
                enabled = supportsSpeed,
                valueRange = 0.5f..2.0f,
                colors = SliderDefaults.colors(
                    thumbColor = GlowCyan,
                    activeTrackColor = ElectricCyan,
                    inactiveTrackColor = NavyBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dubbing_speed_slider")
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0.75f to "0.75x", 1.0f to "1.0x Normal", 1.25f to "1.25x", 1.5f to "1.5x").forEach { (preset, label) ->
                    val isPresetSelected = kotlin.math.abs(state.speed - preset) < 0.03f
                    FilterChip(
                        selected = isPresetSelected,
                        onClick = { onSpeedChange(preset) },
                        enabled = supportsSpeed,
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                            selectedLabelColor = TextPrimary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dubbing_speed_preset_${label.replace(".", "_").replace(" ", "_")}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Pitch Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Voice Pitch", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(
                    text = String.format(Locale.US, "%.2fx", state.pitch),
                    style = MaterialTheme.typography.labelMedium,
                    color = GlowCyan
                )
            }
            Slider(
                value = state.pitch,
                onValueChange = onPitchChange,
                enabled = supportsPitch,
                valueRange = 0.5f..2.0f,
                colors = SliderDefaults.colors(
                    thumbColor = GlowCyan,
                    activeTrackColor = ElectricViolet,
                    inactiveTrackColor = NavyBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dubbing_pitch_slider")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Voice Style", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                if (!supportsStyle) {
                    StatusPill(text = "CLOUD TTS FEATURE", accentColor = TextMuted)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            if (!supportsStyle) {
                Text(
                    text = "Expressive voice styles are applied by connected Cloud Neural TTS providers (saved with your preferences).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VoiceStyle.entries.forEach { style ->
                    val selected = state.voiceStyle == style
                    FilterChip(
                        selected = selected,
                        onClick = { onStyleChange(style) },
                        label = { Text(style.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricViolet.copy(alpha = 0.25f),
                            selectedLabelColor = TextPrimary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dubbing_style_${style.name.lowercase()}")
                    )
                }
            }
        }

        // Dubbing Audio Mix, Subtitle Preference & Save Preferences Card (Part 2)
        DubbingSettingsCard(
            originalAudioVolume = state.originalAudioVolume,
            dubbedAudioVolume = state.dubbedAudioVolume,
            subtitlePreference = state.subtitlePreference,
            preserveOriginalBgm = state.preserveOriginalBgm,
            preferencesSaved = state.preferencesSavedTimestampMs != null,
            onOriginalAudioVolumeChange = onOriginalAudioVolumeChange,
            onDubbedAudioVolumeChange = onDubbedAudioVolumeChange,
            onSubtitlePreferenceChange = onSubtitlePreferenceChange,
            onPreserveBgmChange = onPreserveBgmChange,
            onSavePreferences = onSaveDubbingPreferences
        )

        BackendNoticeBanner(
            title = "Real Pipeline Ready • Cloud API Credentials Required",
            message = "Audio extraction and Android System TTS preview run locally on-device. Connect Speech Recognition (STT), Translation, and Cloud TTS endpoints to run end-to-end video dubbing without simulated results."
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onOpenSubtitleStudio,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.7f)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("dubbing_open_subtitles_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ClosedCaption,
                    contentDescription = null,
                    tint = NeonViolet,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Subtitles",
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onOpenSyncPreview,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("dubbing_open_sync_preview_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = GlowCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Sync & Render",
                    color = GlowCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        val targetLanguageDisplayName = targetLanguageOption?.name
            ?: StudioCatalog.findLanguageByCode(state.targetLanguageCode).name
        GradientPrimaryButton(
            text = "Start $targetLanguageDisplayName Dubbing",
            icon = Icons.Rounded.AutoAwesome,
            onClick = onStartDubbing,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dubbing_start_button")
        )

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showSourcePicker) {
        LanguagePickerDialog(
            title = "Select Source Language",
            selectedCode = if (state.autoDetectSource) "auto" else state.sourceLanguageCode,
            includeAutoDetect = true,
            options = providerCatalog.availableSourceLanguages,
            onSelect = { onSourceLanguageChange(it.code) },
            onDismiss = { showSourcePicker = false }
        )
    }

    if (showTargetPicker) {
        LanguagePickerDialog(
            title = "Select Target Language (Connected Providers)",
            selectedCode = state.targetLanguageCode,
            includeAutoDetect = false,
            options = availableTargetLanguages,
            emptyMessage = "No target dubbing languages are available because no TTS voices are installed on this device and no Cloud TTS provider is connected.",
            onSelect = { onTargetLanguageChange(it.code) },
            onDismiss = { showTargetPicker = false }
        )
    }
}

@Composable
private fun LanguageSelectorTile(
    label: String,
    value: String,
    subValue: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = if (enabled) NavyCardElevated else NavyCard.copy(alpha = 0.6f),
        border = BorderStroke(
            1.dp,
            if (enabled) ElectricCyan.copy(alpha = 0.45f) else NavyBorder.copy(alpha = 0.5f)
        ),
        modifier = modifier.heightIn(min = 76.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) GlowCyan else TextMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (enabled) TextPrimary else TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = subValue,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = if (enabled) TextSecondary else TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ResumableUploadPreparationCard(
    uploadState: UploadPreparationState,
    onUploadClick: () -> Unit,
    onOpenUploadManager: () -> Unit
) {
    val activePlan = when (uploadState) {
        is UploadPreparationState.PlanReady -> uploadState.plan
        is UploadPreparationState.PreparingSession -> uploadState.plan
        is UploadPreparationState.Uploading -> uploadState.plan
        is UploadPreparationState.Completed -> uploadState.plan
        is UploadPreparationState.Failed -> uploadState.plan
        UploadPreparationState.Idle -> null
    }

    PremiumStudioCard(
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dubbing_resumable_upload_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CloudUpload,
                    contentDescription = null,
                    tint = GlowCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Large-Video Upload Preparation",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            StatusPill(text = "CHUNKED READY", accentColor = ElectricViolet)
        }

        if (activePlan != null) {
            Spacer(modifier = Modifier.height(8.dp))
            val chunkMb = (activePlan.chunkSizeBytes / (1024L * 1024L)).coerceAtLeast(1L)
            Text(
                text = "${activePlan.totalChunks} resumable chunk(s) × ${chunkMb} MB • ${activePlan.mimeType} • Duration validated ≤ ${activePlan.maxDurationLimitSeconds}s (6h)",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        if (uploadState is UploadPreparationState.Failed) {
            Spacer(modifier = Modifier.height(10.dp))
            ErrorBanner(message = "${uploadState.error.title}: ${uploadState.error.message}")
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onUploadClick,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.65f)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("dubbing_test_resumable_upload_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudUpload,
                    contentDescription = null,
                    tint = GlowCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Start Upload",
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onOpenUploadManager,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("dubbing_open_upload_manager_button")
            ) {
                Text(
                    text = "Upload Manager",
                    color = GlowCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

