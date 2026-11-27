package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AssignmentInd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.backend.BackendConnectionState
import com.example.data.local.CharacterVoiceProfileEntity
import com.example.data.local.SeriesWithSeasons
import com.example.data.model.StudioCatalog
import com.example.data.model.VoiceGender
import com.example.data.model.VoiceStyle
import com.example.data.repository.UniversalProviderCatalog
import com.example.data.voices.CharacterVoiceValidationEngine
import com.example.data.voices.SeriesVoiceCastEngine
import com.example.data.voices.VoiceAvailabilityStatus
import com.example.ui.components.EmptyStudioState
import com.example.ui.components.PremiumStudioCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusDisconnected
import com.example.ui.theme.StatusReady
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.VoiceProfilesWorkspaceState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceProfilesScreen(
    profiles: List<CharacterVoiceProfileEntity>,
    seriesList: List<SeriesWithSeasons>,
    providerCatalog: UniversalProviderCatalog,
    workspaceState: VoiceProfilesWorkspaceState,
    backendConnectionState: BackendConnectionState,
    onSearchQueryChange: (String) -> Unit,
    onSeriesFilterChange: (Long?) -> Unit,
    onSyncCloudProfiles: () -> Unit,
    onRefreshProviders: () -> Unit,
    onDismissError: () -> Unit,
    onSaveProfile: (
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
    onAssignSpeaker: (CharacterVoiceProfileEntity, String) -> Unit,
    onDeleteProfile: (CharacterVoiceProfileEntity) -> Unit,
    onApplyToDubbing: (CharacterVoiceProfileEntity) -> Unit,
    onPreviewVoice: (voiceId: String, languageCode: String, pitch: Float, speed: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingProfile by remember { mutableStateOf<CharacterVoiceProfileEntity?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var assigningSpeakerProfile by remember { mutableStateOf<CharacterVoiceProfileEntity?>(null) }
    var pendingDeleteProfile by remember { mutableStateOf<CharacterVoiceProfileEntity?>(null) }

    val filteredProfiles = remember(profiles, workspaceState.selectedSeriesFilterId, workspaceState.searchQuery) {
        SeriesVoiceCastEngine.filterProfiles(
            profiles = profiles,
            selectedSeriesId = workspaceState.selectedSeriesFilterId,
            searchQuery = workspaceState.searchQuery
        )
    }

    val isBackendConnected = backendConnectionState is BackendConnectionState.Connected

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            StudioSectionHeader(
                title = "Character Voice Profiles",
                subtitle = "Consistent provider Voice IDs reused across every series episode",
                trailing = {
                    Button(
                        onClick = {
                            editingProfile = null
                            showEditorDialog = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("voice_profile_create_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Character")
                    }
                }
            )
        }

        // Storage, Connected TTS Provider & Sync Status Card
        item {
            PremiumStudioCard(highlighted = isBackendConnected, contentPadding = PaddingValues(14.dp)) {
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
                                imageVector = if (isBackendConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = if (isBackendConnected) StatusReady else StatusWarning,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = if (isBackendConnected) "Cloud + SQLite Character Cast DB" else "SQLite Persistent Cast DB",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = providerCatalog.engineSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = onRefreshProviders,
                                modifier = Modifier.testTag("voices_refresh_providers_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh TTS providers", tint = GlowCyan)
                            }
                            OutlinedButton(
                                onClick = onSyncCloudProfiles,
                                enabled = !workspaceState.isSyncingCloud,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("voices_sync_cloud_button")
                            ) {
                                if (workspaceState.isSyncingCloud) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, color = GlowCyan, modifier = Modifier.size(16.dp))
                                } else {
                                    Icon(Icons.Rounded.Sync, contentDescription = "Sync profiles", tint = GlowCyan, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Sync", color = GlowCyan)
                            }
                        }
                    }

                    // Honest Voice Integrity Policy Notice
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianBlack.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Each character locks its actual TTS provider Voice ID across episodes. Standard TTS voices are never marketed as cloned character voices and unavailable voices are never swapped silently.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }

                    workspaceState.storageErrorBanner?.let { err ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatusDisconnected.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, StatusDisconnected.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = StatusDisconnected, modifier = Modifier.size(18.dp))
                                Text(err, style = MaterialTheme.typography.bodySmall, color = TextPrimary, modifier = Modifier.weight(1f))
                                IconButton(onClick = onDismissError) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss error", tint = TextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Search & Series Filter Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = workspaceState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search characters, voice names, providers, or speakers...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search characters", tint = GlowCyan) },
                    trailingIcon = {
                        if (workspaceState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = TextSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voices_search_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = workspaceState.selectedSeriesFilterId == null,
                            onClick = { onSeriesFilterChange(null) },
                            label = { Text("All (${profiles.size})") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ElectricViolet.copy(alpha = 0.25f))
                        )
                    }
                    items(seriesList, key = { it.series.id }) { s ->
                        val count = profiles.count { it.seriesId == s.series.id }
                        FilterChip(
                            selected = workspaceState.selectedSeriesFilterId == s.series.id,
                            onClick = { onSeriesFilterChange(s.series.id) },
                            label = { Text("${s.series.title} ($count)") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ElectricCyan.copy(alpha = 0.22f))
                        )
                    }
                    item {
                        val unlinkedCount = profiles.count { it.seriesId == null }
                        FilterChip(
                            selected = workspaceState.selectedSeriesFilterId == SeriesVoiceCastEngine.FILTER_UNLINKED_SERIES_ID,
                            onClick = { onSeriesFilterChange(SeriesVoiceCastEngine.FILTER_UNLINKED_SERIES_ID) },
                            label = { Text("Standalone ($unlinkedCount)") }
                        )
                    }
                }
            }
        }

        if (profiles.isEmpty()) {
            item {
                EmptyStudioState(
                    icon = Icons.Rounded.RecordVoiceOver,
                    title = "No Character Voice Profiles Yet",
                    description = "Create a character linked to a series with an avatar, target language, and real connected TTS Voice ID so every episode reuses the exact same voice.",
                    actionLabel = "Add First Character",
                    onAction = {
                        editingProfile = null
                        showEditorDialog = true
                    },
                    actionTestTag = "voice_profile_empty_create_button"
                )
            }
        } else if (filteredProfiles.isEmpty()) {
            item {
                EmptyStudioState(
                    icon = Icons.Rounded.Search,
                    title = "No Matching Characters",
                    description = "No saved character profiles matched your current series or search filter.",
                    actionLabel = "Show All Characters",
                    onAction = {
                        onSearchQueryChange("")
                        onSeriesFilterChange(null)
                    },
                    actionTestTag = "voices_clear_filters_button"
                )
            }
        } else {
            items(filteredProfiles, key = { it.id }) { profile ->
                CharacterProfileCard(
                    profile = profile,
                    providerCatalog = providerCatalog,
                    onEdit = {
                        editingProfile = profile
                        showEditorDialog = true
                    },
                    onDelete = { pendingDeleteProfile = profile },
                    onAssignSpeaker = { assigningSpeakerProfile = profile },
                    onPreview = { onPreviewVoice(profile.ttsVoiceId, profile.languageCode, profile.pitch, profile.speed) },
                    onApplyToDubbing = { onApplyToDubbing(profile) }
                )
            }
        }
    }

    if (showEditorDialog) {
        VoiceProfileEditorDialog(
            existing = editingProfile,
            seriesList = seriesList,
            providerCatalog = providerCatalog,
            onPreviewVoice = onPreviewVoice,
            onDismiss = { showEditorDialog = false },
            onSave = { id, remoteId, name, seriesId, seriesTag, avatarUri, provider, voiceId, voiceName, gender, lang, pitch, speed, style, supPitch, supSpeed, supStyle, speaker, notes ->
                onSaveProfile(
                    id, remoteId, name, seriesId, seriesTag, avatarUri, provider, voiceId, voiceName,
                    gender, lang, pitch, speed, style, supPitch, supSpeed, supStyle, speaker, notes
                )
                showEditorDialog = false
            }
        )
    }

    assigningSpeakerProfile?.let { target ->
        AssignSpeakerDialog(
            profile = target,
            onDismiss = { assigningSpeakerProfile = null },
            onAssign = { speaker ->
                onAssignSpeaker(target, speaker)
                assigningSpeakerProfile = null
            }
        )
    }

    pendingDeleteProfile?.let { target ->
        SeriesConfirmDeleteDialog(
            title = "Delete Character Profile?",
            message = "Delete \"${target.characterName}\" (${target.voiceName.ifBlank { target.ttsVoiceId }})? Future episodes will no longer auto-assign this character voice.",
            onDismiss = { pendingDeleteProfile = null },
            onConfirmDelete = {
                onDeleteProfile(target)
                pendingDeleteProfile = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CharacterProfileCard(
    profile: CharacterVoiceProfileEntity,
    providerCatalog: UniversalProviderCatalog,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAssignSpeaker: () -> Unit,
    onPreview: () -> Unit,
    onApplyToDubbing: () -> Unit
) {
    val lang = StudioCatalog.findLanguageByCode(profile.languageCode)
    val style = runCatching { VoiceStyle.valueOf(profile.voiceStyle) }.getOrDefault(VoiceStyle.NEUTRAL)
    val gender = profile.gender.takeIf { it.isNotBlank() }?.let { runCatching { VoiceGender.valueOf(it) }.getOrNull() }
    val availability = remember(profile, providerCatalog) {
        CharacterVoiceValidationEngine.resolveVoiceAvailability(profile, providerCatalog)
    }
    val isVoiceAvailable = availability is VoiceAvailabilityStatus.Available

    PremiumStudioCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_profile_card_${profile.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(ObsidianBlack),
                contentAlignment = Alignment.Center
            ) {
                if (!profile.avatarUri.isNullOrBlank()) {
                    AsyncImage(
                        model = Uri.parse(profile.avatarUri),
                        contentDescription = "${profile.characterName} avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(28.dp))
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = profile.characterName,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.testTag("voice_profile_edit_${profile.id}")) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit character", tint = GlowCyan, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.testTag("voice_profile_delete_${profile.id}")) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete character", tint = StatusDisconnected, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Text(
                    text = "Voice: ${profile.voiceName.ifBlank { profile.ttsVoiceId }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GlowCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${profile.providerName.ifBlank { "TTS Provider" }} • ID: ${profile.ttsVoiceId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (profile.seriesTag.isNotBlank()) {
                    Text(
                        text = "Series: ${profile.seriesTag}",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonViolet
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (availability is VoiceAvailabilityStatus.Unavailable) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = StatusDisconnected.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, StatusDisconnected.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusDisconnected, modifier = Modifier.size(16.dp))
                    Text(availability.reason, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusPill(
                text = if (isVoiceAvailable) "VOICE READY" else "VOICE UNAVAILABLE",
                accentColor = if (isVoiceAvailable) StatusReady else StatusDisconnected
            )
            StatusPill(text = lang.name.uppercase(), accentColor = GlowCyan)
            if (profile.assignedSpeakerLabel.isNotBlank()) {
                StatusPill(text = profile.assignedSpeakerLabel.uppercase(), accentColor = ElectricViolet)
            }
            if (gender != null) {
                StatusPill(text = gender.label.uppercase(), accentColor = ElectricCyan)
            }
            if (profile.supportsPitch) {
                StatusPill(text = "PITCH ${String.format(Locale.US, "%.2fx", profile.pitch)}", accentColor = TextSecondary)
            }
            if (profile.supportsSpeed) {
                StatusPill(text = "SPEED ${String.format(Locale.US, "%.2fx", profile.speed)}", accentColor = TextSecondary)
            }
            if (profile.supportsStyle) {
                StatusPill(text = style.label.uppercase(), accentColor = NeonViolet)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onApplyToDubbing,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("voice_profile_use_${profile.id}")
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Use in Dubbing")
            }

            OutlinedButton(
                onClick = onPreview,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("voice_profile_preview_${profile.id}")
            ) {
                Icon(Icons.Rounded.PlayCircleOutline, contentDescription = "Preview voice", tint = GlowCyan, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Preview Voice", color = GlowCyan)
            }

            OutlinedButton(
                onClick = onAssignSpeaker,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, NeonViolet.copy(alpha = 0.6f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("voice_profile_assign_speaker_${profile.id}")
            ) {
                Icon(Icons.Rounded.AssignmentInd, contentDescription = "Assign to speaker", tint = NeonViolet, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    if (profile.assignedSpeakerLabel.isNotBlank()) profile.assignedSpeakerLabel else "Assign Speaker",
                    color = TextPrimary
                )
            }
        }
    }
}
