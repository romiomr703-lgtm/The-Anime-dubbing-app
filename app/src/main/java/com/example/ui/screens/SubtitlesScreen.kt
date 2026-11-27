package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.EpisodeEntity
import com.example.data.local.SeriesEntity
import com.example.data.local.SeriesWithSeasons
import com.example.data.model.ProviderConnectionStatus
import com.example.data.model.StudioCatalog
import com.example.data.model.SubtitleFormat
import com.example.data.repository.UniversalProviderCatalog
import com.example.data.subtitles.EditableSubtitleCue
import com.example.data.subtitles.SubtitleAppearanceSettings
import com.example.data.subtitles.SubtitleDisplayMode
import com.example.data.subtitles.SubtitleRenderMode
import com.example.data.subtitles.SubtitleTrackType
import com.example.ui.components.EmptyStudioState
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.PremiumStudioCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioSectionHeader
import com.example.ui.components.StudioVideoPlayer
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
import com.example.ui.viewmodel.SubtitleWorkspaceState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubtitlesScreen(
    state: SubtitleWorkspaceState,
    providerCatalog: UniversalProviderCatalog,
    seriesList: List<SeriesWithSeasons>,
    episodeIdsWithSubtitles: Set<Long>,
    hasDubbingVideo: Boolean,
    onSelectEpisode: (EpisodeEntity, SeriesEntity) -> Unit,
    onLinkDubbingVideo: () -> Unit,
    onSourceLanguageChange: (String) -> Unit,
    onAutoDetectChange: (Boolean) -> Unit,
    onTargetLanguageChange: (String) -> Unit,
    onDisplayModeChange: (SubtitleDisplayMode) -> Unit,
    onRenderModeChange: (SubtitleRenderMode) -> Unit,
    onUpdateAppearance: ((SubtitleAppearanceSettings) -> SubtitleAppearanceSettings) -> Unit,
    onGenerateSubtitlesStt: () -> Unit,
    onTranslateSubtitles: () -> Unit,
    onAddCue: (startMs: Long, endMs: Long, originalText: String, translatedText: String) -> String?,
    onUpdateCue: (localId: String, startMs: Long, endMs: Long, originalText: String, translatedText: String) -> String?,
    onDeleteCue: (localId: String) -> Unit,
    onSaveSubtitles: () -> Unit,
    onImportSubtitleFile: (Uri, SubtitleTrackType) -> Unit,
    onExportSubtitleFile: (Uri, SubtitleFormat) -> Unit,
    modifier: Modifier = Modifier
) {
    var showEpisodePicker by remember { mutableStateOf(false) }
    var showSourceLangPicker by remember { mutableStateOf(false) }
    var showTargetLangPicker by remember { mutableStateOf(false) }
    var showAddCueDialog by remember { mutableStateOf(false) }
    var editingCue by remember { mutableStateOf<EditableSubtitleCue?>(null) }
    var pendingEpisodeSwitch by remember { mutableStateOf<Pair<EpisodeEntity, SeriesEntity>?>(null) }
    var pendingImportTrackType by remember { mutableStateOf(SubtitleTrackType.ORIGINAL) }

    val subtitleFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportSubtitleFile(uri, pendingImportTrackType)
        }
    }

    val srtExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { uri ->
        if (uri != null) onExportSubtitleFile(uri, SubtitleFormat.SRT)
    }

    val vttExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/vtt")
    ) { uri ->
        if (uri != null) onExportSubtitleFile(uri, SubtitleFormat.VTT)
    }

    val srcLangName = StudioCatalog.findLanguageByCode(state.sourceLanguageCode).name
    val tgtLangName = StudioCatalog.findLanguageByCode(state.targetLanguageCode).name
    val providerStatus = providerCatalog.providerStatus
    val safeFileSlug = (state.linkedEpisodeLabel ?: state.loadedFileName ?: "subtitles")
        .replace(Regex("[^A-Za-z0-9_-]"), "_")
        .take(40)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            StudioSectionHeader(
                title = "AI Subtitles Studio",
                subtitle = "Generate STT subtitles, translate, edit timestamps, style live preview & export SRT/VTT",
                trailing = {
                    OutlinedButton(
                        onClick = {
                            pendingImportTrackType = SubtitleTrackType.ORIGINAL
                            subtitleFilePicker.launch(arrayOf("text/*", "application/x-subrip", "application/octet-stream"))
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("subtitles_import_button")
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import", color = GlowCyan)
                    }
                }
            )
        }

        // 1. Episode / Video Source Binding Card
        item {
            PremiumStudioCard(
                highlighted = state.linkedEpisodeId != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.linkedEpisodeLabel != null) {
                                "${state.linkedSeriesTitle?.let { "$it • " }.orEmpty()}${state.linkedEpisodeLabel}"
                            } else {
                                "Standalone Subtitle Track"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (state.linkedEpisodeId != null) {
                                "Original & translated subtitle tracks save separately for this episode."
                            } else {
                                "Select an episode from Series Manager or link your current Dubbing video."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    if (state.hasUnsavedChanges) {
                        StatusPill(text = "UNSAVED", accentColor = StatusWarning)
                    } else if (state.cues.isNotEmpty()) {
                        StatusPill(text = "SAVED", accentColor = StatusReady)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showEpisodePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("subtitles_select_episode_button")
                    ) {
                        Icon(Icons.Rounded.MovieFilter, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (state.linkedEpisodeId == null) "Select Episode" else "Switch Episode", color = GlowCyan)
                    }

                    if (hasDubbingVideo) {
                        OutlinedButton(
                            onClick = onLinkDubbingVideo,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, NavyBorder),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("subtitles_link_dubbing_video_button")
                        ) {
                            Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Use Current Dubbing Video", color = TextPrimary)
                        }
                    }
                }
            }
        }

        // 2. Live Synchronized Video + Subtitle Preview Player
        if (!state.previewVideoUri.isNullOrBlank()) {
            item {
                StudioVideoPlayer(
                    videoUriString = state.previewVideoUri,
                    videoTitle = state.previewVideoTitle ?: "Subtitle Preview",
                    audioBadgeLabel = "LIVE SUBTITLE SYNC • ${state.displayMode.shortLabel.uppercase()}",
                    subtitleCues = state.cues,
                    subtitleDisplayMode = state.displayMode,
                    subtitleAppearance = state.appearance,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 3. Automatic Subtitle Generation (STT) & Translation Card
        item {
            PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AI Speech Recognition & Translation",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(
                        text = "STT: ${providerStatus.sttProviderName.uppercase()}",
                        accentColor = if (providerStatus.speechRecognition == ProviderConnectionStatus.CONNECTED_CLOUD) StatusReady else StatusWarning
                    )
                    StatusPill(
                        text = "TRANSLATE: ${providerStatus.translationProviderName.uppercase()}",
                        accentColor = if (providerStatus.translation == ProviderConnectionStatus.CONNECTED_CLOUD) StatusReady else StatusWarning
                    )
                    if (!state.detectedLanguageCode.isNullOrBlank()) {
                        StatusPill(
                            text = "DETECTED: ${StudioCatalog.findLanguageByCode(state.detectedLanguageCode).name.uppercase()}",
                            accentColor = ElectricCyan
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Auto Detect Spoken Language", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Switch(
                        checked = state.autoDetectLanguage,
                        onCheckedChange = onAutoDetectChange,
                        colors = SwitchDefaults.colors(checkedTrackColor = ElectricViolet),
                        modifier = Modifier.testTag("subtitles_auto_detect_switch")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showSourceLangPicker = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NavyBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("subtitles_source_lang_button")
                    ) {
                        Text(
                            text = "Source: ${if (state.autoDetectLanguage) "Auto" else srcLangName}",
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { showTargetLangPicker = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("subtitles_target_lang_button")
                    ) {
                        Text(
                            text = "Target: $tgtLangName",
                            color = GlowCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                GradientPrimaryButton(
                    text = if (state.isGeneratingStt) "Generating Subtitles..." else "Generate Subtitles from Speech (STT)",
                    icon = Icons.Rounded.AutoAwesome,
                    enabled = !state.isGeneratingStt,
                    onClick = onGenerateSubtitlesStt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subtitles_auto_generate_button")
                )

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onTranslateSubtitles,
                    enabled = !state.isTranslating && state.cues.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("subtitles_translate_button")
                ) {
                    if (state.isTranslating) {
                        CircularProgressIndicator(color = TextPrimary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Translating to $tgtLangName...")
                    } else {
                        Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Translate Subtitles ($srcLangName → $tgtLangName)")
                    }
                }

                AnimatedVisibility(visible = state.sttError != null) {
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        ErrorBanner(message = state.sttError.orEmpty())
                    }
                }

                AnimatedVisibility(visible = state.translationError != null) {
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        ErrorBanner(message = state.translationError.orEmpty())
                    }
                }
            }
        }

        // 4. Subtitle Language Display Options (Original / Translated / Both / None)
        item {
            PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Subtitle Languages",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Choose whether to display & export $srcLangName (Original), $tgtLangName (Translated), Both, or No Subtitles.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SubtitleDisplayMode.entries.forEach { mode ->
                        val chipText = when (mode) {
                            SubtitleDisplayMode.ORIGINAL_ONLY -> "Original ($srcLangName)"
                            SubtitleDisplayMode.TRANSLATED_ONLY -> "Translated ($tgtLangName)"
                            SubtitleDisplayMode.BOTH_LANGUAGES -> "Both Languages"
                            SubtitleDisplayMode.NO_SUBTITLES -> "No Subtitles"
                        }
                        FilterChip(
                            selected = state.displayMode == mode,
                            onClick = { onDisplayModeChange(mode) },
                            label = { Text(chipText) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCyan.copy(alpha = 0.25f),
                                selectedLabelColor = TextPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("subtitle_display_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Validation / Status banners
        if (state.parseError != null) {
            item { ErrorBanner(message = state.parseError) }
        }
        if (state.statusMessage != null && state.parseError == null) {
            item {
                Text(
                    text = state.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = GlowCyan,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        // 5. Interactive Subtitle Editor Header & Actions
        item {
            PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Interactive Subtitle Editor",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    StatusPill(text = "${state.cues.size} CUES", accentColor = GlowCyan)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showAddCueDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("subtitles_add_cue_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Subtitle", color = GlowCyan)
                    }

                    Button(
                        onClick = onSaveSubtitles,
                        enabled = !state.isSaving,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.hasUnsavedChanges) StatusReady.copy(alpha = 0.28f) else ElectricViolet.copy(alpha = 0.6f),
                            contentColor = TextPrimary
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (state.hasUnsavedChanges) StatusReady else ElectricViolet
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("subtitles_save_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (state.isSaving) "Saving..." else "Save Subtitles")
                    }
                }
            }
        }

        // Editable Cue List
        if (state.cues.isEmpty()) {
            item {
                EmptyStudioState(
                    icon = Icons.Rounded.ClosedCaption,
                    title = "No Subtitle Cues Yet",
                    description = "Generate subtitles with a connected STT provider, import an .SRT / .VTT file, or tap Add Subtitle to create cues manually.",
                    actionLabel = "Add First Subtitle Cue",
                    onAction = { showAddCueDialog = true },
                    actionTestTag = "subtitles_empty_add_button"
                )
            }
        } else {
            items(state.cues, key = { it.localId }) { cue ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NavyCardElevated,
                    border = BorderStroke(1.dp, NavyBorder.copy(alpha = 0.8f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subtitle_cue_card_${cue.index}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#${cue.index}  •  ${cue.startTimeFormatted} → ${cue.endTimeFormatted}",
                                style = MaterialTheme.typography.labelMedium,
                                color = GlowCyan,
                                modifier = Modifier.weight(1f)
                            )
                            Row {
                                IconButton(
                                    onClick = { editingCue = cue },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("edit_subtitle_cue_${cue.index}")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit subtitle cue", tint = GlowCyan, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onDeleteCue(cue.localId) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("delete_subtitle_cue_${cue.index}")
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete subtitle cue", tint = StatusDisconnected, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        if (cue.originalText.isNotBlank()) {
                            Text(
                                text = "$srcLangName: ${cue.originalText}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                        if (cue.translatedText.isNotBlank()) {
                            Text(
                                text = "$tgtLangName: ${cue.translatedText}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NeonViolet,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // 6. Subtitle Appearance & Live Preview Card
        item {
            SubtitleAppearanceCard(
                appearance = state.appearance,
                displayMode = state.displayMode,
                sampleCue = state.cues.firstOrNull(),
                sourceLanguageName = srcLangName,
                targetLanguageName = tgtLangName,
                onUpdateAppearance = onUpdateAppearance
            )
        }

        // 7. Export Options (SRT, VTT & Video Render Soft/Embedded)
        item {
            PremiumStudioCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Export & Video Render Options",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { srtExporter.launch("${safeFileSlug}_${state.displayMode.shortLabel.lowercase()}.srt") },
                        enabled = state.cues.isNotEmpty() && state.displayMode != SubtitleDisplayMode.NO_SUBTITLES,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("export_srt_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download .SRT", color = GlowCyan)
                    }

                    OutlinedButton(
                        onClick = { vttExporter.launch("${safeFileSlug}_${state.displayMode.shortLabel.lowercase()}.vtt") },
                        enabled = state.cues.isNotEmpty() && state.displayMode != SubtitleDisplayMode.NO_SUBTITLES,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("export_vtt_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = NeonViolet, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download .VTT", color = TextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Video Render Subtitle Mode", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    val renderSupported = providerStatus.supportsSoftSubtitles || providerStatus.supportsEmbeddedSubtitles
                    StatusPill(
                        text = if (renderSupported) "BACKEND READY" else "RENDER BACKEND NEEDED",
                        accentColor = if (renderSupported) StatusReady else TextMuted
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SubtitleRenderMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.renderMode == mode,
                            onClick = { onRenderModeChange(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricViolet.copy(alpha = 0.25f),
                                selectedLabelColor = TextPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("subtitle_render_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }
    }

    // Dialogs
    if (showEpisodePicker) {
        EpisodeSubtitlePickerDialog(
            seriesList = seriesList,
            selectedEpisodeId = state.linkedEpisodeId,
            episodeIdsWithSubtitles = episodeIdsWithSubtitles,
            onSelectEpisode = { ep, series ->
                if (state.hasUnsavedChanges) {
                    pendingEpisodeSwitch = ep to series
                } else {
                    onSelectEpisode(ep, series)
                }
            },
            onDismiss = { showEpisodePicker = false }
        )
    }

    pendingEpisodeSwitch?.let { (ep, series) ->
        UnsavedSubtitleChangesDialog(
            actionLabel = "switching to EP ${ep.episodeNumber}",
            onSaveAndProceed = {
                onSaveSubtitles()
                onSelectEpisode(ep, series)
                pendingEpisodeSwitch = null
            },
            onDiscardAndProceed = {
                onSelectEpisode(ep, series)
                pendingEpisodeSwitch = null
            },
            onCancel = { pendingEpisodeSwitch = null }
        )
    }

    if (showAddCueDialog) {
        val nextStartMs = state.cues.lastOrNull()?.endMs ?: 0L
        SubtitleCueEditorDialog(
            existingCue = null,
            defaultStartMs = nextStartMs,
            sourceLanguageName = srcLangName,
            targetLanguageName = tgtLangName,
            onDismiss = { showAddCueDialog = false },
            onSave = onAddCue
        )
    }

    editingCue?.let { cue ->
        SubtitleCueEditorDialog(
            existingCue = cue,
            defaultStartMs = cue.startMs,
            sourceLanguageName = srcLangName,
            targetLanguageName = tgtLangName,
            onDismiss = { editingCue = null },
            onSave = { startMs, endMs, orig, trans ->
                onUpdateCue(cue.localId, startMs, endMs, orig, trans)
            }
        )
    }

    if (showSourceLangPicker) {
        LanguagePickerDialog(
            title = "Subtitle Source Language",
            selectedCode = if (state.autoDetectLanguage) "auto" else state.sourceLanguageCode,
            includeAutoDetect = true,
            options = providerCatalog.availableSourceLanguages,
            onSelect = { onSourceLanguageChange(it.code) },
            onDismiss = { showSourceLangPicker = false }
        )
    }

    if (showTargetLangPicker) {
        LanguagePickerDialog(
            title = "Subtitle Translation Language",
            selectedCode = state.targetLanguageCode,
            includeAutoDetect = false,
            options = providerCatalog.availableSourceLanguages,
            onSelect = { onTargetLanguageChange(it.code) },
            onDismiss = { showTargetLangPicker = false }
        )
    }
}
