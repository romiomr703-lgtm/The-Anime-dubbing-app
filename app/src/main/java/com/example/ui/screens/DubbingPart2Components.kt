package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Man
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Woman
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioTrackInfo
import com.example.data.model.LanguageDetectionState
import com.example.data.model.PipelineProviderStatus
import com.example.data.model.ProviderConnectionStatus
import com.example.data.model.SubtitlePreference
import com.example.data.model.TtsVoiceDescriptor
import com.example.data.model.VoiceGender
import com.example.data.repository.UniversalProviderCatalog
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PremiumStudioCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlowCyan
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyCardElevated
import com.example.ui.theme.StatusDisconnected
import com.example.ui.theme.StatusReady
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PipelineReadinessStrip(
    providerStatus: PipelineProviderStatus,
    isRefreshing: Boolean,
    onRefreshProviders: () -> Unit,
    modifier: Modifier = Modifier
) {
    PremiumStudioCard(
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("dubbing_pipeline_readiness_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Hub,
                    contentDescription = null,
                    tint = GlowCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Dubbing Pipeline Status",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(
                    text = if (providerStatus.isFullCloudDubbingReady) "CLOUD READY" else "CONFIG NEEDED",
                    accentColor = if (providerStatus.isFullCloudDubbingReady) StatusReady else StatusWarning
                )
                IconButton(
                    onClick = onRefreshProviders,
                    enabled = !isRefreshing,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dubbing_refresh_providers_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            color = GlowCyan,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh connected providers",
                            tint = GlowCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Audio Extraction → Speech Recognition → Translation → Text-to-Speech",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PipelineStageBadge(
                stage = "1. Audio Extract",
                status = providerStatus.audioExtraction
            )
            PipelineStageBadge(
                stage = "2. Speech STT",
                status = providerStatus.speechRecognition
            )
            PipelineStageBadge(
                stage = "3. Translation",
                status = providerStatus.translation
            )
            PipelineStageBadge(
                stage = "4. TTS Voices",
                status = providerStatus.textToSpeech
            )
        }
    }
}

@Composable
private fun PipelineStageBadge(
    stage: String,
    status: ProviderConnectionStatus
) {
    val accent: Color = when (status) {
        ProviderConnectionStatus.CONNECTED_CLOUD -> StatusReady
        ProviderConnectionStatus.CONNECTED_DEVICE -> GlowCyan
        ProviderConnectionStatus.NOT_CONFIGURED -> StatusWarning
    }
    val shortState = when (status) {
        ProviderConnectionStatus.CONNECTED_CLOUD -> "Cloud"
        ProviderConnectionStatus.CONNECTED_DEVICE -> "On-Device"
        ProviderConnectionStatus.NOT_CONFIGURED -> "Not Set"
    }
    StatusPill(
        text = "$stage • $shortState",
        accentColor = accent
    )
}

@Composable
fun DetectedLanguageStatusPanel(
    detectedState: LanguageDetectionState,
    hasVideo: Boolean,
    onDetectClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onDetectClick,
            enabled = hasVideo && detectedState !is LanguageDetectionState.AnalyzingAudio,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                1.dp,
                if (hasVideo) ElectricCyan.copy(alpha = 0.6f) else NavyBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("dubbing_detect_language_button")
        ) {
            if (detectedState is LanguageDetectionState.AnalyzingAudio) {
                CircularProgressIndicator(
                    color = GlowCyan,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Inspecting Video Audio...", color = GlowCyan)
            } else {
                Icon(
                    imageVector = Icons.Rounded.Hearing,
                    contentDescription = null,
                    tint = if (hasVideo) GlowCyan else TextMuted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (hasVideo) {
                        "Detect Spoken Language from Video Audio"
                    } else {
                        "Import a Video to Detect Spoken Language"
                    },
                    color = if (hasVideo) TextPrimary else TextMuted
                )
            }
        }

        when (detectedState) {
            LanguageDetectionState.Idle -> {
                if (hasVideo) {
                    Text(
                        text = "Tap above to inspect the embedded audio stream and request spoken language detection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }

            LanguageDetectionState.AnalyzingAudio -> Unit

            is LanguageDetectionState.Detected -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StatusReady.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, StatusReady.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dubbing_detected_language_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Detected Spoken Language: ${detectedState.languageName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = StatusReady,
                                fontWeight = FontWeight.SemiBold
                            )
                            StatusPill(
                                text = "${detectedState.confidencePercent}% CONF",
                                accentColor = StatusReady
                            )
                        }
                        detectedState.audioTrackInfo?.let { track ->
                            AudioTrackSummaryText(track)
                        }
                    }
                }
            }

            is LanguageDetectionState.ConfigurationRequired -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StatusWarning.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dubbing_detection_config_required_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Audio Track Verified • STT Provider Needed",
                                style = MaterialTheme.typography.titleSmall,
                                color = StatusWarning,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        detectedState.audioTrackInfo?.let { track ->
                            AudioTrackSummaryText(track)
                        }
                        Text(
                            text = detectedState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            is LanguageDetectionState.Error -> {
                ErrorBanner(message = detectedState.message)
            }
        }
    }
}

@Composable
private fun AudioTrackSummaryText(track: AudioTrackInfo) {
    val khz = String.format(Locale.US, "%.1f kHz", track.sampleRateHz / 1000f)
    val channelLabel = when (track.channelCount) {
        1 -> "Mono"
        2 -> "Stereo"
        else -> "${track.channelCount}ch"
    }
    Text(
        text = "Extracted Audio Stream: ${track.mimeType} • $khz • $channelLabel",
        style = MaterialTheme.typography.labelSmall,
        color = GlowCyan
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConnectedVoiceSelectionCard(
    targetLanguageName: String,
    catalog: UniversalProviderCatalog,
    voicesForTarget: List<TtsVoiceDescriptor>,
    selectedGenderFilter: VoiceGender?,
    selectedVoiceId: String,
    onGenderFilterChange: (VoiceGender?) -> Unit,
    onVoiceSelected: (String) -> Unit,
    onPreviewVoice: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val maleCount = voicesForTarget.count { it.gender == VoiceGender.MALE }
    val femaleCount = voicesForTarget.count { it.gender == VoiceGender.FEMALE }
    val untaggedCount = voicesForTarget.count { it.gender == null }
    val supportsGenderCategories = maleCount > 0 || femaleCount > 0

    val displayedVoices = if (selectedGenderFilter != null) {
        voicesForTarget.filter { it.gender == selectedGenderFilter }
    } else {
        voicesForTarget
    }

    PremiumStudioCard(modifier = modifier.fillMaxWidth()) {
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
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = ElectricViolet,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Voice Selection ($targetLanguageName)",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                text = if (voicesForTarget.isNotEmpty()) "${voicesForTarget.size} AVAILABLE" else "NO VOICES",
                accentColor = if (voicesForTarget.isNotEmpty()) GlowCyan else StatusWarning
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Connected Provider: ${catalog.engineSummary}",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )

        if (!catalog.providerErrorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            ErrorBanner(message = catalog.providerErrorMessage)
        }

        if (voicesForTarget.isEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = NavyCardElevated,
                border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No voices are available for $targetLanguageName from connected TTS providers. Select a supported target language or connect a Cloud TTS provider.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            Spacer(modifier = Modifier.height(12.dp))

            // Show Male & Female categories ONLY where supported by the connected provider
            if (supportsGenderCategories) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (untaggedCount > 0 || (maleCount > 0 && femaleCount > 0)) {
                        FilterChip(
                            selected = selectedGenderFilter == null,
                            onClick = { onGenderFilterChange(null) },
                            label = { Text("All (${voicesForTarget.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricViolet.copy(alpha = 0.25f),
                                selectedLabelColor = TextPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dubbing_gender_all")
                        )
                    }
                    if (maleCount > 0) {
                        FilterChip(
                            selected = selectedGenderFilter == VoiceGender.MALE,
                            onClick = { onGenderFilterChange(VoiceGender.MALE) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Man,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            label = { Text("Male ($maleCount)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricViolet.copy(alpha = 0.25f),
                                selectedLabelColor = TextPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dubbing_gender_male")
                        )
                    }
                    if (femaleCount > 0) {
                        FilterChip(
                            selected = selectedGenderFilter == VoiceGender.FEMALE,
                            onClick = { onGenderFilterChange(VoiceGender.FEMALE) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Woman,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            label = { Text("Female ($femaleCount)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricViolet.copy(alpha = 0.25f),
                                selectedLabelColor = TextPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dubbing_gender_female")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            } else {
                Text(
                    text = "Male/Female gender metadata is not exposed by this on-device TTS voice pack. Showing all ${voicesForTarget.size} installed voices.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                displayedVoices.forEach { voice ->
                    val selected = selectedVoiceId == voice.id
                    val isPreviewingThis = catalog.isPreviewPlaying &&
                        catalog.previewingVoiceId == voice.id

                    Surface(
                        onClick = { onVoiceSelected(voice.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) ElectricCyan.copy(alpha = 0.14f) else NavyCardElevated,
                        border = BorderStroke(
                            1.dp,
                            if (selected) ElectricCyan else NavyBorder.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp)
                            .testTag("dubbing_voice_option_${voice.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = voice.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (selected) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected voice",
                                            tint = GlowCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${voice.timbre} • ${voice.localeTag} • ${voice.providerName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Voice ID: ${voice.id}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (voice.supportsPreview) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isPreviewingThis) {
                                        StatusWarning.copy(alpha = 0.2f)
                                    } else {
                                        ElectricViolet.copy(alpha = 0.22f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (isPreviewingThis) StatusWarning else ElectricViolet
                                    )
                                ) {
                                    IconButton(
                                        onClick = { onPreviewVoice(voice.id) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("dubbing_preview_voice_${voice.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (isPreviewingThis) {
                                                Icons.Rounded.Stop
                                            } else {
                                                Icons.Rounded.PlayArrow
                                            },
                                            contentDescription = if (isPreviewingThis) {
                                                "Stop voice preview"
                                            } else {
                                                "Preview voice ${voice.displayName}"
                                            },
                                            tint = if (isPreviewingThis) StatusWarning else GlowCyan
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DubbingSettingsCard(
    originalAudioVolume: Float,
    dubbedAudioVolume: Float,
    subtitlePreference: SubtitlePreference,
    preserveOriginalBgm: Boolean,
    preferencesSaved: Boolean,
    onOriginalAudioVolumeChange: (Float) -> Unit,
    onDubbedAudioVolumeChange: (Float) -> Unit,
    onSubtitlePreferenceChange: (SubtitlePreference) -> Unit,
    onPreserveBgmChange: (Boolean) -> Unit,
    onSavePreferences: () -> Unit,
    modifier: Modifier = Modifier
) {
    PremiumStudioCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dubbing_settings_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = GlowCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Dubbing Audio & Subtitle Settings",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            if (preferencesSaved) {
                StatusPill(text = "SAVED", accentColor = StatusReady)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Original Audio Volume
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Original Audio Volume", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(
                text = "${(originalAudioVolume * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = GlowCyan
            )
        }
        Slider(
            value = originalAudioVolume,
            onValueChange = onOriginalAudioVolumeChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = GlowCyan,
                activeTrackColor = ElectricViolet,
                inactiveTrackColor = NavyBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dubbing_original_volume_slider")
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Dubbed Audio Volume
        val dubbedVolPercent = (dubbedAudioVolume * 100).toInt()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Dubbed Audio Volume", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(
                text = "$dubbedVolPercent%",
                style = MaterialTheme.typography.labelMedium,
                color = if (dubbedVolPercent <= 1) StatusDisconnected else GlowCyan
            )
        }
        Slider(
            value = dubbedAudioVolume,
            onValueChange = onDubbedAudioVolumeChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = GlowCyan,
                activeTrackColor = ElectricCyan,
                inactiveTrackColor = NavyBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dubbing_dubbed_volume_slider")
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Subtitle Preference
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.ClosedCaption,
                contentDescription = null,
                tint = ElectricViolet,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Subtitle Preference",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SubtitlePreference.entries.forEach { pref ->
                val selected = subtitlePreference == pref
                FilterChip(
                    selected = selected,
                    onClick = { onSubtitlePreferenceChange(pref) },
                    label = { Text(pref.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricViolet.copy(alpha = 0.25f),
                        selectedLabelColor = TextPrimary
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("dubbing_subtitle_pref_${pref.name.lowercase()}")
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitlePreference.description,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Preserve Background Music & SFX",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = "Isolate dialogue stem during Audio Synchronization stage",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Switch(
                checked = preserveOriginalBgm,
                onCheckedChange = onPreserveBgmChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = TextPrimary,
                    checkedTrackColor = ElectricCyan
                ),
                modifier = Modifier.testTag("dubbing_preserve_bgm_switch")
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = onSavePreferences,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = NavyCard,
                contentColor = GlowCyan
            ),
            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("dubbing_save_preferences_button")
        ) {
            Icon(
                imageVector = if (preferencesSaved) Icons.Rounded.BookmarkAdded else Icons.Rounded.Save,
                contentDescription = null,
                tint = GlowCyan,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Save Dubbing Preferences",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
