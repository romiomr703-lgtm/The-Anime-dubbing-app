package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.local.CharacterVoiceProfileEntity
import com.example.data.local.SeriesWithSeasons
import com.example.data.model.ProviderConnectionStatus
import com.example.data.model.StudioCatalog
import com.example.data.model.VoiceStyle
import com.example.data.repository.UniversalProviderCatalog
import com.example.data.voices.CharacterVoiceValidationEngine
import com.example.data.voices.EpisodeSpeakerRow
import com.example.data.voices.EpisodeVoiceMatchingEngine
import com.example.data.voices.ReferenceEpisodeOption
import com.example.data.voices.SpeakerDiarizationState
import com.example.data.voices.VoiceAvailabilityStatus
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PremiumStudioCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyCardElevated
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.StatusDisconnected
import com.example.ui.theme.StatusReady
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.EpisodeVoiceMatchingState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EpisodeVoiceMatchingCard(
    state: EpisodeVoiceMatchingState,
    currentEpisodeId: Long?,
    currentSeriesId: Long?,
    targetLanguageCode: String,
    seriesList: List<SeriesWithSeasons>,
    voiceProfiles: List<CharacterVoiceProfileEntity>,
    providerCatalog: UniversalProviderCatalog,
    hasVideoLoaded: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectReferenceEpisode: (ReferenceEpisodeOption) -> Unit,
    onDetectSpeakers: () -> Unit,
    onAddManualSpeaker: (String) -> Unit,
    onRemoveSpeaker: (String) -> Unit,
    onAssignCharacterToSpeaker: (speakerId: String, profile: CharacterVoiceProfileEntity?) -> Unit,
    onCreateCharacterProfile: (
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
    onConfirmAssignments: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showReferenceDialog by remember { mutableStateOf(false) }
    var showAddSpeakerDialog by remember { mutableStateOf(false) }
    var assigningSpeakerRow by remember { mutableStateOf<EpisodeSpeakerRow?>(null) }
    var showCreateCharacterDialog by remember { mutableStateOf(false) }

    val referenceAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onSelectReferenceAudioSample(uri.toString())
        }
    }

    val referenceOptions = remember(seriesList, currentEpisodeId, currentSeriesId, voiceProfiles) {
        EpisodeVoiceMatchingEngine.eligibleReferenceEpisodes(
            allSeries = seriesList,
            currentEpisodeId = currentEpisodeId,
            currentSeriesId = currentSeriesId,
            allProfiles = voiceProfiles
        )
    }
    val selectedReference = remember(referenceOptions, state.referenceEpisodeId) {
        referenceOptions.firstOrNull { it.episodeId == state.referenceEpisodeId }
    }
    val candidateProfiles = remember(selectedReference, voiceProfiles, targetLanguageCode) {
        EpisodeVoiceMatchingEngine.candidateProfilesForReference(
            referenceEpisode = selectedReference,
            allProfiles = voiceProfiles,
            targetLanguageCode = targetLanguageCode
        )
    }
    val profilesById = remember(voiceProfiles) { voiceProfiles.associateBy { it.id } }
    val supportsReferenceAudio = providerCatalog.providerStatus.referenceAudioVoice ==
        ProviderConnectionStatus.CONNECTED_CLOUD

    PremiumStudioCard(
        highlighted = state.enabled,
        modifier = modifier
            .fillMaxWidth()
            .testTag("episode_voice_matching_card")
    ) {
        // Header + Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = GlowCyan,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Use Previous Episode Voice Profiles",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Reuse locked character TTS voices from an earlier episode (even across different source languages).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = state.enabled,
                onCheckedChange = onToggleEnabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = TextPrimary,
                    checkedTrackColor = ElectricViolet
                ),
                modifier = Modifier.testTag("episode_voice_matching_toggle")
            )
        }

        AnimatedVisibility(visible = state.enabled) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Reference Episode Selector
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NavyCardElevated,
                    border = BorderStroke(
                        1.dp,
                        if (selectedReference != null) ElectricCyan.copy(alpha = 0.55f) else NavyBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "REFERENCE EPISODE",
                                style = MaterialTheme.typography.labelSmall,
                                color = GlowCyan
                            )
                            if (selectedReference != null) {
                                StatusPill(
                                    text = "${selectedReference.originalLanguageCode.uppercase()} → ${selectedReference.dubbedLanguageCode.uppercase()}",
                                    accentColor = ElectricViolet
                                )
                            }
                        }
                        if (selectedReference != null) {
                            Text(
                                text = "${selectedReference.seriesTitle} • ${selectedReference.displayLabel}",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(
                                    text = if (selectedReference.hasCompletedDubbedVideo) "COMPLETED DUB" else "ORIGINAL SAVED",
                                    accentColor = if (selectedReference.hasCompletedDubbedVideo) StatusReady else StatusWarning
                                )
                                StatusPill(
                                    text = "${selectedReference.savedCharacterCount} SAVED CHARACTER(S)",
                                    accentColor = GlowCyan
                                )
                            }
                        } else {
                            Text(
                                text = if (referenceOptions.isEmpty()) {
                                    "No other episodes exist yet. Add Episode 1 in the Series Manager first."
                                } else {
                                    "Choose an earlier episode (for example, Episode 1 with completed Hindi dubbing) as the voice reference."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        OutlinedButton(
                            onClick = { showReferenceDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("select_reference_episode_button")
                        ) {
                            Text(
                                text = if (selectedReference == null) "Select Reference Episode" else "Change Reference Episode",
                                color = GlowCyan
                            )
                        }
                    }
                }

                // 2. Speaker Detection + Manual Speaker Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onDetectSpeakers,
                        enabled = hasVideoLoaded && state.diarizationState !is SpeakerDiarizationState.Detecting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricViolet,
                            contentColor = TextPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("detect_speakers_button")
                    ) {
                        if (state.diarizationState is SpeakerDiarizationState.Detecting) {
                            CircularProgressIndicator(
                                color = TextPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Detecting...", maxLines = 1)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Detect Speakers", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    OutlinedButton(
                        onClick = { showAddSpeakerDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NavyBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("add_manual_speaker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = GlowCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Speaker", color = TextPrimary)
                    }
                }

                // Diarization status banner (strictly honest — never fakes speakers)
                when (val diar = state.diarizationState) {
                    is SpeakerDiarizationState.Detected -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusReady.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, StatusReady.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Speaker diarization completed via ${diar.providerName}: ${diar.speakerCount} speaker(s) found. Verify and assign each speaker below — speaker order is never assumed identical across episodes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    is SpeakerDiarizationState.Unavailable -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusWarning.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = diar.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    is SpeakerDiarizationState.Error -> {
                        ErrorBanner(message = diar.message)
                    }

                    else -> Unit
                }

                // 3. Character-to-Voice Assignment Table
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NavyCardElevated,
                    border = BorderStroke(1.dp, NavyBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("character_voice_assignment_table")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CHARACTER-TO-VOICE ASSIGNMENTS",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonViolet
                            )
                            Text(
                                text = "${state.speakerRows.count { it.assignedProfileId != null }}/${state.speakerRows.size} ASSIGNED",
                                style = MaterialTheme.typography.labelSmall,
                                color = GlowCyan
                            )
                        }

                        if (state.speakerRows.isEmpty()) {
                            Text(
                                text = "No speakers listed yet. Run \"Detect Speakers\" with a connected diarization provider or tap \"Add Speaker\" to assign characters manually.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        } else {
                            state.speakerRows.forEachIndexed { idx, row ->
                                if (idx > 0) {
                                    HorizontalDivider(color = NavyBorder.copy(alpha = 0.6f))
                                }
                                val assigned = row.assignedProfileId?.let { profilesById[it] }
                                val availability = assigned?.let {
                                    CharacterVoiceValidationEngine.resolveVoiceAvailability(it, providerCatalog)
                                }
                                SpeakerAssignmentTableRow(
                                    row = row,
                                    assignedProfile = assigned,
                                    availability = availability,
                                    onAssignClick = { assigningSpeakerRow = row },
                                    onPreviewClick = {
                                        if (assigned != null) {
                                            onPreviewCharacterVoice(
                                                assigned.ttsVoiceId,
                                                assigned.languageCode,
                                                assigned.pitch,
                                                assigned.speed
                                            )
                                        }
                                    },
                                    onRemoveClick = { onRemoveSpeaker(row.speakerId) }
                                )
                            }
                        }
                    }
                }

                // 4. Reference Audio Option (strictly honest about provider support & rights)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NavyCard,
                    border = BorderStroke(1.dp, NavyBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AudioFile,
                                    contentDescription = null,
                                    tint = if (supportsReferenceAudio) GlowCyan else TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Authorized Reference Audio Option",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                            }
                            StatusPill(
                                text = if (supportsReferenceAudio) "SUPPORTED" else "UNAVAILABLE",
                                accentColor = if (supportsReferenceAudio) StatusReady else StatusWarning
                            )
                        }

                        if (!supportsReferenceAudio) {
                            Text(
                                text = "Reference-audio / voice-cloning generation is not supported by the currently connected TTS provider (${providerCatalog.providerStatus.ttsProviderName}). Standard TTS cannot clone an exact voice from an audio clip — saved Part 5 TTS Voice IDs, pitch, speed, and style settings will be reused instead.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Use authorized voice sample from reference episode",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = state.useReferenceAudio,
                                    onCheckedChange = onToggleReferenceAudio,
                                    modifier = Modifier.testTag("reference_audio_toggle")
                                )
                            }
                            AnimatedVisibility(visible = state.useReferenceAudio) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { referenceAudioPicker.launch(arrayOf("audio/*")) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("select_reference_audio_sample_button")
                                    ) {
                                        Text(
                                            text = if (state.selectedReferenceAudioUri.isNullOrBlank()) {
                                                "Select Voice Sample from Reference Episode"
                                            } else {
                                                "Change Selected Voice Sample"
                                            },
                                            color = GlowCyan
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Checkbox(
                                            checked = state.referenceAudioRightsConfirmed,
                                            onCheckedChange = onReferenceAudioRightsChanged,
                                            colors = CheckboxDefaults.colors(checkedColor = ElectricViolet),
                                            modifier = Modifier.testTag("reference_audio_rights_checkbox")
                                        )
                                        Text(
                                            text = "I confirm I hold appropriate rights and consent to use this reference voice sample.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Validation Error / Status + Confirm Voice Assignments Button
                AnimatedVisibility(visible = state.validationError != null) {
                    ErrorBanner(message = state.validationError.orEmpty())
                }

                if (state.statusMessage != null && state.validationError == null) {
                    Text(
                        text = state.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.assignmentsConfirmed) StatusReady else GlowCyan
                    )
                }

                Button(
                    onClick = onConfirmAssignments,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.assignmentsConfirmed) StatusReady.copy(alpha = 0.25f) else ElectricCyan.copy(alpha = 0.24f),
                        contentColor = TextPrimary
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (state.assignmentsConfirmed) StatusReady else ElectricCyan
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("confirm_episode_voice_assignments_button")
                ) {
                    Icon(
                        imageVector = if (state.assignmentsConfirmed) Icons.Rounded.CheckCircle else Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = if (state.assignmentsConfirmed) StatusReady else GlowCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (state.assignmentsConfirmed) {
                            "Voice Assignments Confirmed & Locked"
                        } else {
                            "Confirm Voice Assignments"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    // Dialog 1: Select Reference Episode
    if (showReferenceDialog) {
        AlertDialog(
            onDismissRequest = { showReferenceDialog = false },
            containerColor = NavyCard,
            title = { Text("Select Reference Episode", color = TextPrimary) },
            text = {
                if (referenceOptions.isEmpty()) {
                    Text(
                        text = "No previous episodes found. Create a series and add Episode 1 in the Series Manager first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        referenceOptions.forEach { option ->
                            val isSelected = option.episodeId == state.referenceEpisodeId
                            Surface(
                                onClick = {
                                    onSelectReferenceEpisode(option)
                                    showReferenceDialog = false
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) ElectricViolet.copy(alpha = 0.24f) else NavyCardElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) ElectricCyan else NavyBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reference_episode_option_${option.episodeId}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${option.seriesTitle} • ${option.displayLabel}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${StudioCatalog.findLanguageByCode(option.originalLanguageCode).name} → ${StudioCatalog.findLanguageByCode(option.dubbedLanguageCode).name} • ${option.savedCharacterCount} character profile(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showReferenceDialog = false }) {
                    Text("Close", color = GlowCyan)
                }
            }
        )
    }

    // Dialog 2: Add Manual Speaker Slot
    if (showAddSpeakerDialog) {
        var speakerLabelInput by remember { mutableStateOf("Speaker ${state.speakerRows.size + 1}") }
        AlertDialog(
            onDismissRequest = { showAddSpeakerDialog = false },
            containerColor = NavyCard,
            title = { Text("Add Speaker Slot", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter a speaker label for this episode (e.g., Speaker 1, Narrator, Hero).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = speakerLabelInput,
                        onValueChange = { speakerLabelInput = it },
                        label = { Text("Speaker Label") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_speaker_label_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAddManualSpeaker(speakerLabelInput)
                        showAddSpeakerDialog = false
                    },
                    modifier = Modifier.testTag("confirm_add_manual_speaker_button")
                ) {
                    Text("Add", color = GlowCyan)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddSpeakerDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    // Dialog 3: Assign Character to Speaker (with Create New Character button)
    assigningSpeakerRow?.let { targetRow ->
        AlertDialog(
            onDismissRequest = { assigningSpeakerRow = null },
            containerColor = NavyCard,
            title = {
                Text("Assign Character • ${targetRow.speakerLabel}", color = TextPrimary)
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            assigningSpeakerRow = null
                            showCreateCharacterDialog = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("create_new_character_from_matching_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = null,
                            tint = GlowCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Create New Character Profile", color = GlowCyan)
                    }

                    if (candidateProfiles.isEmpty()) {
                        Text(
                            text = "No saved character voice profiles yet. Create a character profile above first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    } else {
                        candidateProfiles.forEach { profile ->
                            val isSelected = targetRow.assignedProfileId == profile.id
                            val langName = StudioCatalog.findLanguageByCode(profile.languageCode).name
                            Surface(
                                onClick = {
                                    onAssignCharacterToSpeaker(targetRow.speakerId, profile)
                                    assigningSpeakerRow = null
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) ElectricViolet.copy(alpha = 0.25f) else NavyCardElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) ElectricCyan else NavyBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("assign_profile_option_${profile.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${profile.characterName} ($langName)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${profile.voiceName.ifBlank { profile.ttsVoiceId }} • ${profile.providerName.ifBlank { "TTS" }} • Pitch ${String.format(Locale.US, "%.2fx", profile.pitch)}, Speed ${String.format(Locale.US, "%.2fx", profile.speed)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { assigningSpeakerRow = null }) {
                    Text("Close", color = GlowCyan)
                }
            }
        )
    }

    // Dialog 4: Inline Part 5 Character Creation
    if (showCreateCharacterDialog) {
        VoiceProfileEditorDialog(
            existing = null,
            seriesList = seriesList,
            providerCatalog = providerCatalog,
            onPreviewVoice = onPreviewCharacterVoice,
            onDismiss = { showCreateCharacterDialog = false },
            onSave = { id, remoteId, name, sid, tag, avatar, provider, vid, vName, gender, lang, pitch, speed, style, sPitch, sSpeed, sStyle, speaker, notes ->
                onCreateCharacterProfile(
                    id, remoteId, name, sid, tag, avatar, provider, vid, vName,
                    gender, lang, pitch, speed, style, sPitch, sSpeed, sStyle, speaker, notes
                )
                showCreateCharacterDialog = false
            }
        )
    }
}

@Composable
private fun SpeakerAssignmentTableRow(
    row: EpisodeSpeakerRow,
    assignedProfile: CharacterVoiceProfileEntity?,
    availability: VoiceAvailabilityStatus?,
    onAssignClick: () -> Unit,
    onPreviewClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("speaker_assignment_row_${row.speakerId}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.speakerLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (row.isFromDiarization) {
                        "Detected • ${row.segmentCount} segment(s) • ${row.speakingSeconds}s"
                    } else {
                        "Manual Speaker Slot"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            if (assignedProfile != null) {
                IconButton(
                    onClick = onPreviewClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("preview_assigned_voice_${row.speakerId}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircleOutline,
                        contentDescription = "Preview Character Voice",
                        tint = GlowCyan
                    )
                }
            }
            IconButton(
                onClick = onRemoveClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("remove_speaker_slot_${row.speakerId}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove speaker slot",
                    tint = TextMuted
                )
            }
        }

        if (assignedProfile != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${assignedProfile.characterName} → ${assignedProfile.voiceName.ifBlank { assignedProfile.ttsVoiceId }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = GlowCyan,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "ID: ${assignedProfile.ttsVoiceId} • ${assignedProfile.providerName.ifBlank { "TTS" }} • P ${String.format(Locale.US, "%.2fx", assignedProfile.pitch)} / S ${String.format(Locale.US, "%.2fx", assignedProfile.speed)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                val isReady = availability is VoiceAvailabilityStatus.Available
                StatusPill(
                    text = if (isReady) "VOICE READY" else "UNAVAILABLE",
                    accentColor = if (isReady) StatusReady else StatusDisconnected
                )
            }
        } else {
            Text(
                text = "Not assigned yet — select a saved character profile.",
                style = MaterialTheme.typography.bodySmall,
                color = StatusWarning
            )
        }

        OutlinedButton(
            onClick = onAssignClick,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            border = BorderStroke(
                1.dp,
                if (assignedProfile != null) ElectricViolet.copy(alpha = 0.6f) else ElectricCyan.copy(alpha = 0.6f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("assign_character_button_${row.speakerId}")
        ) {
            Icon(
                imageVector = Icons.Rounded.RecordVoiceOver,
                contentDescription = null,
                tint = GlowCyan,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (assignedProfile == null) "Assign Character" else "Change Character Assignment",
                color = TextPrimary
            )
        }
    }
}
