package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.CharacterVoiceProfileEntity
import com.example.data.local.SeriesWithSeasons
import com.example.data.model.StudioCatalog
import com.example.data.model.VoiceGender
import com.example.data.model.VoiceStyle
import com.example.data.repository.UniversalProviderCatalog
import com.example.data.voices.CharacterVoiceValidationEngine
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyCardElevated
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusDisconnected
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceProfileEditorDialog(
    existing: CharacterVoiceProfileEntity?,
    seriesList: List<SeriesWithSeasons>,
    providerCatalog: UniversalProviderCatalog,
    onPreviewVoice: (voiceId: String, languageCode: String, pitch: Float, speed: Float) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit
) {
    val context = LocalContext.current
    val availableTargetLanguages = providerCatalog.availableTargetLanguages
    val defaultLang = remember(existing, availableTargetLanguages) {
        existing?.languageCode
            ?: availableTargetLanguages.firstOrNull { it.code == "en" }?.code
            ?: availableTargetLanguages.firstOrNull()?.code
            ?: "en"
    }

    var characterName by remember(existing) { mutableStateOf(existing?.characterName.orEmpty()) }
    var selectedSeriesId by remember(existing) { mutableStateOf(existing?.seriesId) }
    var seriesDropdownExpanded by remember { mutableStateOf(false) }
    var avatarUri by remember(existing) { mutableStateOf(existing?.avatarUri) }
    var languageCode by remember(existing, defaultLang) { mutableStateOf(defaultLang) }
    var genderFilter by remember(existing) {
        mutableStateOf(
            existing?.gender?.takeIf { it.isNotBlank() }?.let {
                runCatching { VoiceGender.valueOf(it) }.getOrNull()
            }
        )
    }

    val voicesForLanguage = remember(providerCatalog.availableVoices, languageCode) {
        providerCatalog.availableVoices.filter { it.languageCode.equals(languageCode, ignoreCase = true) }
    }
    val hasGenderMetadata = remember(voicesForLanguage) {
        voicesForLanguage.any { it.gender != null }
    }
    val visibleVoices = remember(voicesForLanguage, genderFilter, hasGenderMetadata) {
        if (hasGenderMetadata && genderFilter != null) {
            voicesForLanguage.filter { it.gender == genderFilter }
        } else {
            voicesForLanguage
        }
    }

    var selectedVoiceId by remember(existing) {
        mutableStateOf(existing?.ttsVoiceId ?: visibleVoices.firstOrNull()?.id.orEmpty())
    }
    val selectedVoice = remember(providerCatalog.availableVoices, selectedVoiceId) {
        providerCatalog.availableVoices.firstOrNull { it.id == selectedVoiceId }
    }
    val supportedControls = remember(selectedVoice) {
        CharacterVoiceValidationEngine.supportedControlsFor(selectedVoice)
    }

    var pitch by remember(existing) { mutableFloatStateOf(existing?.pitch ?: 1.0f) }
    var speed by remember(existing) { mutableFloatStateOf(existing?.speed ?: 1.0f) }
    var style by remember(existing) {
        mutableStateOf(
            existing?.voiceStyle?.let { runCatching { VoiceStyle.valueOf(it) }.getOrNull() }
                ?: VoiceStyle.NEUTRAL
        )
    }
    var assignedSpeaker by remember(existing) { mutableStateOf(existing?.assignedSpeakerLabel.orEmpty()) }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var showLanguagePicker by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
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
            avatarUri = uri.toString()
        }
    }

    val selectedSeriesTitle = seriesList.firstOrNull { it.series.id == selectedSeriesId }?.series?.title
        ?: existing?.seriesTag?.takeIf { selectedSeriesId != null }
        ?: "Standalone (Any Series)"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCardElevated,
        title = {
            Text(
                text = if (existing == null) "Add Character Voice Profile" else "Edit Character Voice Profile",
                color = TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Avatar + Character Name Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(ObsidianBlack),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!avatarUri.isNullOrBlank()) {
                            AsyncImage(
                                model = Uri.parse(avatarUri),
                                contentDescription = "Character avatar preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(28.dp))
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            avatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("profile_avatar_picker_button")
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, tint = GlowCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (!avatarUri.isNullOrBlank()) "Avatar Selected ✓" else "Add Character Image",
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedTextField(
                    value = characterName,
                    onValueChange = { characterName = it },
                    label = { Text("Character Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input")
                )

                // Link to Series selector
                Surface(
                    onClick = { seriesDropdownExpanded = true },
                    shape = RoundedCornerShape(12.dp),
                    color = NavyCard,
                    border = BorderStroke(1.dp, NavyBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("profile_series_selector")
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text("Linked Series (Same Voice in All Episodes)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text(selectedSeriesTitle, style = MaterialTheme.typography.bodyMedium, color = GlowCyan)
                    }
                    DropdownMenu(
                        expanded = seriesDropdownExpanded,
                        onDismissRequest = { seriesDropdownExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Standalone (Any Series)") },
                            onClick = {
                                selectedSeriesId = null
                                seriesDropdownExpanded = false
                            }
                        )
                        seriesList.forEach { s ->
                            DropdownMenuItem(
                                text = { Text(s.series.title) },
                                onClick = {
                                    selectedSeriesId = s.series.id
                                    seriesDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                // Target Language selector (STRICTLY connected TTS languages)
                OutlinedButton(
                    onClick = { showLanguagePicker = true },
                    enabled = availableTargetLanguages.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("profile_language_button")
                ) {
                    val lang = StudioCatalog.findLanguageByCode(languageCode)
                    Text(
                        text = if (availableTargetLanguages.isNotEmpty()) {
                            "Target Language: ${lang.name} (${lang.code.uppercase()})"
                        } else {
                            "No Connected TTS Languages Available"
                        },
                        color = if (availableTargetLanguages.isNotEmpty()) GlowCyan else StatusDisconnected
                    )
                }

                // Gender presentation filter (ONLY shown if voices expose gender metadata)
                if (hasGenderMetadata) {
                    Text("Gender Presentation (Voice Filter)", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = genderFilter == null,
                            onClick = { genderFilter = null },
                            label = { Text("All") }
                        )
                        VoiceGender.entries.forEach { g ->
                            val hasMatch = voicesForLanguage.any { it.gender == g }
                            if (hasMatch) {
                                FilterChip(
                                    selected = genderFilter == g,
                                    onClick = { genderFilter = g },
                                    label = { Text(g.label) }
                                )
                            }
                        }
                    }
                }

                // Connected AI TTS Voice selection
                Text("Supported AI TTS Voices", style = MaterialTheme.typography.labelMedium, color = GlowCyan)
                if (visibleVoices.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusDisconnected.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, StatusDisconnected.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusDisconnected, modifier = Modifier.size(18.dp))
                            Text(
                                text = "No TTS voices are available for ${StudioCatalog.findLanguageByCode(languageCode).name}. Install Android TTS language packs or connect a Cloud TTS provider.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        visibleVoices.forEach { voice ->
                            val isSelected = selectedVoiceId == voice.id
                            Surface(
                                onClick = { selectedVoiceId = voice.id },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) ElectricViolet.copy(alpha = 0.24f) else NavyCard,
                                border = BorderStroke(1.dp, if (isSelected) ElectricViolet else NavyBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_voice_option_${voice.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(voice.displayName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        Text(
                                            text = "${voice.providerName} • ${voice.id}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (voice.supportsPreview) {
                                        TextButton(
                                            onClick = {
                                                selectedVoiceId = voice.id
                                                onPreviewVoice(voice.id, voice.languageCode, pitch, speed)
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Icon(Icons.Rounded.PlayCircleOutline, contentDescription = "Preview voice", tint = GlowCyan, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Preview", color = GlowCyan)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Voice Settings — ONLY show settings genuinely supported by the selected connected TTS voice!
                if (selectedVoice != null) {
                    Text(
                        text = "Supported Settings (${selectedVoice.providerName})",
                        style = MaterialTheme.typography.labelMedium,
                        color = GlowCyan
                    )

                    if (supportedControls.supportsPitch) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Pitch", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(String.format(Locale.US, "%.2fx", pitch), style = MaterialTheme.typography.labelMedium, color = GlowCyan)
                        }
                        Slider(
                            value = pitch,
                            onValueChange = { pitch = it },
                            valueRange = CharacterVoiceValidationEngine.MIN_PITCH..CharacterVoiceValidationEngine.MAX_PITCH,
                            colors = SliderDefaults.colors(thumbColor = GlowCyan, activeTrackColor = ElectricViolet)
                        )
                    }

                    if (supportedControls.supportsSpeed) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Speed", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(String.format(Locale.US, "%.2fx", speed), style = MaterialTheme.typography.labelMedium, color = GlowCyan)
                        }
                        Slider(
                            value = speed,
                            onValueChange = { speed = it },
                            valueRange = CharacterVoiceValidationEngine.MIN_SPEED..CharacterVoiceValidationEngine.MAX_SPEED,
                            colors = SliderDefaults.colors(thumbColor = GlowCyan, activeTrackColor = ElectricCyan)
                        )
                    }

                    if (supportedControls.supportsStyle) {
                        Text("Voice Style", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            VoiceStyle.entries.forEach { st ->
                                FilterChip(
                                    selected = style == st,
                                    onClick = { style = st },
                                    label = { Text(st.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricViolet.copy(alpha = 0.25f)
                                    )
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Voice style presets are hidden because ${selectedVoice.providerName} only supports pitch and speed for this voice.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                // Default Speaker Assignment
                Text("Default Speaker Assignment (Optional)", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CharacterVoiceValidationEngine.standardSpeakerSlots.forEach { slot ->
                        FilterChip(
                            selected = assignedSpeaker.equals(slot, ignoreCase = true),
                            onClick = {
                                assignedSpeaker = if (assignedSpeaker.equals(slot, ignoreCase = true)) "" else slot
                            },
                            label = { Text(slot) }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Directing Notes (Optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Uses the real provider Voice ID (${selectedVoice?.id ?: selectedVoiceId.ifBlank { "none selected" }}). Standard TTS voices are not cloned character voices.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val resolvedProvider = selectedVoice?.providerName
                        ?: existing?.providerName?.takeIf { it.isNotBlank() }
                        ?: "Connected TTS Provider"
                    val resolvedVoiceName = selectedVoice?.displayName
                        ?: existing?.voiceName?.takeIf { it.isNotBlank() }
                        ?: selectedVoiceId
                    val resolvedGender = selectedVoice?.gender?.name
                        ?: genderFilter?.name
                        ?: existing?.gender.orEmpty()
                    onSave(
                        existing?.id ?: 0L,
                        existing?.remoteProfileId,
                        characterName,
                        selectedSeriesId,
                        if (selectedSeriesId != null) selectedSeriesTitle else "",
                        avatarUri,
                        resolvedProvider,
                        selectedVoiceId,
                        resolvedVoiceName,
                        resolvedGender,
                        languageCode,
                        pitch,
                        speed,
                        style,
                        selectedVoice?.supportsPitch ?: existing?.supportsPitch ?: true,
                        selectedVoice?.supportsSpeed ?: existing?.supportsSpeed ?: true,
                        selectedVoice?.supportsStyle ?: existing?.supportsStyle ?: false,
                        assignedSpeaker,
                        notes
                    )
                },
                enabled = characterName.trim().isNotEmpty() && selectedVoiceId.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_save_profile_button")
            ) {
                Text("Save Voice Profile")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = TextSecondary)
            }
        }
    )

    if (showLanguagePicker) {
        LanguagePickerDialog(
            title = "Connected Target Languages",
            selectedCode = languageCode,
            includeAutoDetect = false,
            options = availableTargetLanguages,
            emptyMessage = "No languages are currently available from connected TTS providers.",
            onSelect = { chosen ->
                languageCode = chosen.code
                genderFilter = null
                val nextVoice = providerCatalog.availableVoices.firstOrNull {
                    it.languageCode.equals(chosen.code, ignoreCase = true)
                }
                if (nextVoice != null) {
                    selectedVoiceId = nextVoice.id
                }
            },
            onDismiss = { showLanguagePicker = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssignSpeakerDialog(
    profile: CharacterVoiceProfileEntity,
    onDismiss: () -> Unit,
    onAssign: (speakerLabel: String) -> Unit
) {
    var speakerLabel by remember(profile) { mutableStateOf(profile.assignedSpeakerLabel) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCardElevated,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = GlowCyan)
                Text("Assign Character to Speaker", color = TextPrimary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Assign \"${profile.characterName}\" (${profile.voiceName.ifBlank { profile.ttsVoiceId }}) to a speaker slot reused across episodes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CharacterVoiceValidationEngine.standardSpeakerSlots.forEach { slot ->
                        FilterChip(
                            selected = speakerLabel.equals(slot, ignoreCase = true),
                            onClick = { speakerLabel = slot },
                            label = { Text(slot) }
                        )
                    }
                }
                OutlinedTextField(
                    value = speakerLabel,
                    onValueChange = { speakerLabel = it },
                    label = { Text("Speaker Label (leave blank to unassign)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("assign_speaker_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAssign(speakerLabel) },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_assign_speaker_button")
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
}
